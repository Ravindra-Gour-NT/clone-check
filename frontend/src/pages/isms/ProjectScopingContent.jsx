import React, { useCallback, useEffect, useMemo, useState } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import { Button } from "../../components/button/Button.jsx"
import { Modal } from "../../components/modal/Modal.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { StatusPill } from "../../components/control-workflow/StatusPill.jsx"
import { CommentModal } from "../../components/control-workflow/CommentModal.jsx"
import { ControlHistoryDrawer } from "../../components/control-workflow/ControlHistoryDrawer.jsx"
import { useWorkflowOrganization } from "../../components/control-workflow/useWorkflowOrganization.js"
import { projectApi } from "../../service/projectApi.js"
import { scopingApi } from "../../service/workflowApi.js"
import { templateApi } from "../../service/templateApi.js"
import { getDepartments } from "../../service/departmentApi.js"
import { getApiErrorMessage } from "../../utils/apiError.js"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { hasAnyRole } from "../../utils/authClaims.js"

/** Statuses in which a control can still be scoped out (backend rule, edge case #17). */
const DISABLEABLE = new Set(["ALLOCATED_DEPT", "ALLOCATED_COLLECTOR"])

/**
 * Project Scoping (Org Admin, Portal Admin): choose a project, then
 * - assign controls to departments (bulk),
 * - disable non-applicable controls with an audit reason / re-enable them,
 * - add supplemental controls from the controls library,
 * - view each control's history.
 */
export function ProjectScopingContent() {
  const { claims, orgId, setOrgId, organizations, needsPicker } = useWorkflowOrganization()
  const canEdit = hasAnyRole(claims, "ORG_ADMIN", "PORTAL_ADMIN")
  const isDepartmentHead =
    hasAnyRole(claims, "DEPT_HEAD") &&
    !hasAnyRole(claims, "ORG_ADMIN", "PORTAL_ADMIN")

  const [projects, setProjects] = useState([])
  const [projectId, setProjectId] = useState("")
  const [controls, setControls] = useState([])
  const [departments, setDepartments] = useState([])
  const [projectsLoading, setProjectsLoading] = useState(Boolean(orgId))
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState("")
  const [toast, setToast] = useState("")
  const [assigning, setAssigning] = useState(false)

  const [statusFilter, setStatusFilter] = useState("")
  const [deptFilter, setDeptFilter] = useState("")
  const [selected, setSelected] = useState(new Set())
  const [bulkDeptId, setBulkDeptId] = useState("")

  const [disableTarget, setDisableTarget] = useState(null)
  const [historyTarget, setHistoryTarget] = useState(null)
  const [supplementalOpen, setSupplementalOpen] = useState(false)

  const showToast = (message) => setToast(message)

  // Projects of the organization (archived projects are not scoped)
  useEffect(() => {
    if (!orgId) {
      setProjects([])
      setProjectId("")
      setProjectsLoading(false)
      return
    }
    let cancelled = false
    setProjectsLoading(true)
    setError("")
    setProjects([])
    setProjectId("")
    projectApi
      .getOrgProjects(orgId, { page: 0, size: 100 })
      .then((page) => {
        if (cancelled) return
        const list = (page?.content ?? []).filter((p) => p.status !== "ARCHIVED")
        setProjects(list)
        if (list.length > 0) setProjectId(String(list[0].id))
      })
      .catch((err) => !cancelled && setError(getApiErrorMessage(err, "Could not load projects")))
      .finally(() => !cancelled && setProjectsLoading(false))
    return () => {
      cancelled = true
    }
  }, [orgId])

  // Active departments of the organization (assignment targets)
  useEffect(() => {
    getDepartments()
      .then((list) => setDepartments(list.filter((d) => d.active !== false)))
      .catch(() => setDepartments([]))
  }, [])

  const loadControls = useCallback(async () => {
    if (!projectId) {
      setControls([])
      setLoading(false)
      return
    }
    setLoading(true)
    setError("")
    try {
      const page = await scopingApi.getProjectControls(projectId, {
        status: statusFilter,
        deptId: isDepartmentHead ? undefined : deptFilter,
      })
      setControls(page?.content ?? [])
      setSelected(new Set())
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not load project controls"))
      setControls([])
    } finally {
      setLoading(false)
    }
  }, [projectId, statusFilter, deptFilter, isDepartmentHead])

  useEffect(() => {
    loadControls()
  }, [loadControls])

  const replaceControl = (updated) =>
    setControls((list) => list.map((c) => (c.id === updated.id ? updated : c)))

  const toggleSelected = (id) =>
    setSelected((current) => {
      const next = new Set(current)
      next.has(id) ? next.delete(id) : next.add(id)
      return next
    })

  const assignableIds = useMemo(
    () => controls.filter((c) => !c.isDisabled && c.currentStatus !== "FINALIZED").map((c) => c.id),
    [controls]
  )
  const allSelected = assignableIds.length > 0 && assignableIds.every((id) => selected.has(id))

  const counts = useMemo(() => {
    const disabled = controls.filter((c) => c.isDisabled).length
    const unassigned = controls.filter((c) => !c.isDisabled && !c.assignedDeptId).length
    return { total: controls.length, disabled, unassigned }
  }, [controls])

  const handleBulkAssign = async () => {
    if (!bulkDeptId || selected.size === 0 || assigning) return
    setAssigning(true)
    try {
      const updated = await scopingApi.assignDepartment(projectId, {
        projectControlIds: Array.from(selected),
        departmentId: Number(bulkDeptId),
      })
      updated.forEach(replaceControl)
      setSelected(new Set())
      showToast(`${updated.length} control(s) assigned to department`)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not assign department"))
    } finally {
      setAssigning(false)
    }
  }

  const handleDisable = async (reason) => {
    try {
      replaceControl(await scopingApi.disableControl(projectId, disableTarget.id, reason))
      showToast(`${disableTarget.controlCode} disabled`)
      setDisableTarget(null)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not disable control"))
      throw err
    }
  }

  const handleEnable = async (control) => {
    try {
      replaceControl(await scopingApi.enableControl(projectId, control.id))
      showToast(`${control.controlCode} re-enabled`)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not enable control"))
    }
  }

  return (
    <div className="tsc-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Project Scoping</h2>
          <p className="tsc-subtitle">
            Assign controls to departments, disable controls that do not apply (with a reason), and add supplemental controls.
          </p>
        </div>
        {canEdit && projectId && (
          <div className="tsc-header-actions">
            <Button
              variant="primary"
              className="btn--hover-lift"
              onClick={() => setSupplementalOpen(true)}
            >
              Add Supplemental Control
            </Button>
          </div>
        )}
      </div>

      <div className="cw-toolbar">
        {needsPicker && (
          <label className="cw-field">
            <span>Organization</span>
            <select value={orgId ?? ""} onChange={(e) => setOrgId(Number(e.target.value))}>
              {organizations.map((o) => (
                <option key={o.id} value={o.id}>{o.name}</option>
              ))}
            </select>
          </label>
        )}
        <label className="cw-field">
          <span>Project</span>
          <select value={projectId} onChange={(e) => setProjectId(e.target.value)}>
            {projectsLoading && <option value="">Loading projects...</option>}
            {!projectsLoading && projects.length === 0 && <option value="">No active projects</option>}
            {projects.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} ({p.totalControls} controls)
              </option>
            ))}
          </select>
        </label>
        <label className="cw-field">
          <span>Status</span>
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">All</option>
            <option value="ALLOCATED_DEPT">Allocated to dept</option>
            <option value="ALLOCATED_COLLECTOR">Collector assigned</option>
            <option value="IN_PROGRESS">In progress</option>
            <option value="SUBMITTED">Submitted</option>
            <option value="ORG_REVIEW">Org review</option>
            <option value="EXTERNAL_REVIEW">External review</option>
            <option value="FINALIZED">Finalized</option>
            <option value="DISABLED">Disabled</option>
          </select>
        </label>
        {!isDepartmentHead && (
          <label className="cw-field">
            <span>Department</span>
            <select value={deptFilter} onChange={(e) => setDeptFilter(e.target.value)}>
              <option value="">All</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>{d.name}</option>
              ))}
            </select>
          </label>
        )}
      </div>

      {canEdit && projectId && !projectsLoading && !loading && (
        <div className="cw-toolbar">
          <label className="cw-field">
            <span>Assign {selected.size} selected control(s) to</span>
            <select value={bulkDeptId} onChange={(e) => setBulkDeptId(e.target.value)}>
              <option value="">Select department…</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>{d.name}</option>
              ))}
            </select>
          </label>
          <Button
            variant="primary"
            className="cw-assign-department-button btn--hover-lift"
            onClick={handleBulkAssign}
            disabled={!bulkDeptId || selected.size === 0}
            loading={assigning}
          >
            {assigning ? "Assigning..." : "Assign Department"}
          </Button>
          <span className="cw-muted">
            {counts.total} controls · {counts.unassigned} without department · {counts.disabled} disabled
          </span>
        </div>
      )}

      {error && <div className="cw-error" role="alert">{error}</div>}

      {projectsLoading || loading ? (
        <div className="isms-content-placeholder">
          <LoadingSpinner
            label={projectsLoading ? "Loading projects..." : "Loading project controls..."}
            size="large"
          />
        </div>
      ) : error ? null : controls.length === 0 ? (
        <div className="cw-empty">
          {projectId ? "No controls match these filters." : "Allot a project template to this organization first."}
        </div>
      ) : (
        <div className="cw-table-wrapper">
          <table className="controls-table">
            <thead>
              <tr>
                {canEdit && (
                  <th className="cw-select-all-header">
                    <label>
                      <input
                        type="checkbox"
                        aria-label="Select all assignable controls"
                        checked={allSelected}
                        onChange={() => setSelected(allSelected ? new Set() : new Set(assignableIds))}
                      />
                      <span>Select all</span>
                    </label>
                  </th>
                )}
                <th>Control</th>
                <th>Status</th>
                <th>Department</th>
                <th>Collector</th>
                <th>Evidence</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {controls.map((control) => (
                <tr key={control.id}>
                  {canEdit && (
                    <td>
                      <input
                        type="checkbox"
                        aria-label={`Select ${control.controlCode}`}
                        disabled={!assignableIds.includes(control.id)}
                        checked={selected.has(control.id)}
                        onChange={() => toggleSelected(control.id)}
                      />
                    </td>
                  )}
                  <td>
                    <strong>{control.controlCode}</strong>
                    <div className="cw-control-name">{control.controlName}</div>
                  </td>
                  <td>
                    <StatusPill status={control.currentStatus} />
                  </td>
                  <td>{control.assignedDeptName || <span className="cw-muted">Not assigned</span>}</td>
                  <td>{control.assignedUserName || <span className="cw-muted">—</span>}</td>
                  <td>{control.evidenceCount}</td>
                  <td>
                    <div className="cw-actions">
                      <Button variant="ghost" onClick={() => setHistoryTarget(control)}>History</Button>
                      {canEdit && control.isDisabled && (
                        <Button variant="secondary" onClick={() => handleEnable(control)}>Enable</Button>
                      )}
                      {canEdit && !control.isDisabled && DISABLEABLE.has(control.currentStatus) && (
                        <Button variant="danger" onClick={() => setDisableTarget(control)}>Disable</Button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <CommentModal
        open={Boolean(disableTarget)}
        title={`Disable ${disableTarget?.controlCode ?? ""}`}
        description="Explain why this control does not apply to the organization. The reason is stored in the audit timeline."
        confirmLabel="Disable Control"
        confirmVariant="danger"
        minLength={10}
        maxLength={1000}
        onConfirm={handleDisable}
        onClose={() => setDisableTarget(null)}
      />

      {supplementalOpen && (
        <SupplementalControlModal
          projectId={projectId}
          departments={departments}
          existingLibraryIds={new Set(controls.map((c) => c.controlLibraryId))}
          onClose={() => setSupplementalOpen(false)}
          onAdded={(created) => {
            setControls((list) => [...list, created])
            setSupplementalOpen(false)
            showToast(`${created.controlCode} added to the project`)
          }}
        />
      )}

      <ControlHistoryDrawer control={historyTarget} onClose={() => setHistoryTarget(null)} />

      <Toast visible={Boolean(toast)} message={toast} onClose={() => setToast("")} />
    </div>
  )
}

/** Adds a control from the controls library that the project does not contain yet. */
function SupplementalControlModal({ projectId, departments, existingLibraryIds, onClose, onAdded }) {
  const [library, setLibrary] = useState([])
  const [libraryLoading, setLibraryLoading] = useState(true)
  const [query, setQuery] = useState("")
  const [controlLibraryId, setControlLibraryId] = useState("")
  const [departmentId, setDepartmentId] = useState("")
  const [error, setError] = useState("")
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    templateApi
      .getLibraryControls()
      .then((list) => setLibrary(list.filter((c) => !existingLibraryIds.has(c.id))))
      .catch((err) => setError(getApiErrorMessage(err, "Could not load the controls library")))
      .finally(() => setLibraryLoading(false))
    // existingLibraryIds is recreated on each parent render; load once when the modal opens
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const options = library.filter((c) =>
    `${c.code} ${c.name}`.toLowerCase().includes(query.trim().toLowerCase())
  )

  const submit = async () => {
    if (!controlLibraryId) return
    setBusy(true)
    setError("")
    try {
      onAdded(await scopingApi.addSupplementalControl(projectId, {
        controlLibraryId: Number(controlLibraryId),
        departmentId: departmentId ? Number(departmentId) : null,
      }))
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not add the control"))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open
      onClose={onClose}
      title="Add Supplemental Control"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button variant="primary" onClick={submit} disabled={!controlLibraryId} loading={busy}>
            Add Control
          </Button>
        </>
      }
    >
      <div className="cw-form">
        {error && <div className="cw-error" role="alert">{error}</div>}
        <label className="cw-field">
          <span>Search library</span>
          <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Code or name" />
        </label>
        <label className="cw-field">
          <span>Control *</span>
          <select
            value={controlLibraryId}
            onChange={(e) => setControlLibraryId(e.target.value)}
            size={8}
            disabled={libraryLoading || Boolean(error)}
          >
            {libraryLoading && <option value="">Loading controls library...</option>}
            {!libraryLoading && options.length === 0 && (
              <option value="">No additional controls available</option>
            )}
            {options.map((c) => (
              <option key={c.id} value={c.id}>{c.code} — {c.name}</option>
            ))}
          </select>
          <small className="cw-hint">
            {libraryLoading
              ? "Loading controls available to your organization."
              : "Only controls not already in this project are listed."}
          </small>
        </label>
        <label className="cw-field">
          <span>Department (optional)</span>
          <select value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
            <option value="">Assign later</option>
            {departments.map((d) => (
              <option key={d.id} value={d.id}>{d.name}</option>
            ))}
          </select>
        </label>
      </div>
    </Modal>
  )
}

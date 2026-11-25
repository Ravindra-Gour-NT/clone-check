import React, { useState, useMemo, useEffect, useCallback } from "react"
import { useSelector } from "react-redux"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./project-scoping-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import { AddControlModal } from "../../components/add-control-modal/AddControlModal.jsx"
import { DisableControlDrawer } from "../../components/disable-control-drawer/DisableControlDrawer.jsx"
import { getControls, updateControl, createControl } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { getAllCriteria } from "../../service/trustCriteriaApi.js"
import { getAllPolicies } from "../../service/policyApi.js"
import { projectApi } from "../../service/projectApi.js"
import { projectScopingApi } from "../../service/projectScopingApi.js"
import { getDepartments } from "../../service/departmentApi.js"

const PAGE_SIZE = 10
const DISABLE_FORM_EMPTY = { reason: "" }
const ADD_REASON_EMPTY = { reason: "" }

function normalizeControlFromApi(d) {
  return {
    id: d.id,
    controlCode: d.controlCode ?? null,
    title: d.controlStatement,
    familyId: d.controlFamilyId,
    tscId: d.trustServicesCriteriaId,
    policyId: d.policyId ?? null,
    isActive: d.isActive !== false,
  }
}

/**
 * Org Admin "Project Scoping" screen (PRD MVP2 §3.1 / §5.1).
 * Default state of every inherited control is Active. Org Admin may:
 *  - Disable a control (mandatory reason, logged for the audit trail)
 *  - Add a supplemental control from the Global Library (mandatory reason)
 */
function normalizeProjectControl(pc) {
  return {
    id: pc.id,
    controlCode: pc.controlCode ?? null,
    title: pc.controlName ?? pc.controlDescription ?? "Untitled",
    framework: pc.framework ?? null,
    category: pc.category ?? null,
    currentStatus: pc.currentStatus,
    assignedDeptId: pc.assignedDeptId ?? null,
    assignedDeptName: pc.assignedDeptName ?? null,
    isActive: !pc.isDisabled,
    disableReason: pc.disableReason ?? null,
    isProjectScoped: true,
  }
}

export function ProjectScopingContent() {
  const userObj = useSelector((state) => state.auth?.user)
  const orgId = userObj?.organizationId ?? userObj?.organization?.id ?? userObj?.data?.organizationId

  const [projects, setProjects] = useState([])
  const [selectedProjectId, setSelectedProjectId] = useState("")
  const [departments, setDepartments] = useState([])
  const [selectedControlIds, setSelectedControlIds] = useState(new Set())
  const [bulkDeptId, setBulkDeptId] = useState("")
  const [bulkAssigning, setBulkAssigning] = useState(false)
  const [disablingSubmitting, setDisablingSubmitting] = useState(false)

  const [controlsList, setControlsList] = useState([])
  const [loading, setLoading] = useState(true)
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("all") // "all" | "active" | "inactive"
  const [page, setPage] = useState(1)

  const [apiFamilies, setApiFamilies] = useState([])
  const [apiCriteria, setApiCriteria] = useState([])
  const [apiPolicies, setApiPolicies] = useState([])

  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  const [disableDrawerOpen, setDisableDrawerOpen] = useState(false)
  const [controlToDisable, setControlToDisable] = useState(null)
  const [disableForm, setDisableForm] = useState(DISABLE_FORM_EMPTY)
  const [disableFormErrors, setDisableFormErrors] = useState({})

  const [addReasonDrawerOpen, setAddReasonDrawerOpen] = useState(false)
  const [addReasonForm, setAddReasonForm] = useState(ADD_REASON_EMPTY)
  const [addReasonError, setAddReasonError] = useState(null)
  const [pendingSupplementalReason, setPendingSupplementalReason] = useState("")
  const [addControlModalOpen, setAddControlModalOpen] = useState(false)

  const loadProjectScopedControls = useCallback(async (projId) => {
    setLoading(true)
    setSelectedControlIds(new Set())
    try {
      const pageData = await projectScopingApi.getProjectControls(projId, {
        includeDisabled: true,
        size: 100,
      })
      const items = Array.isArray(pageData?.content) ? pageData.content : []
      setControlsList(items.map(normalizeProjectControl))
    } catch (err) {
      console.error("Failed to load project-scoped controls", err)
      setControlsList([])
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    async function load() {
      try {
        const [familiesRes, criteriaRes, policiesRes, deptsRes, projectsPage] = await Promise.all([
          getAllControlFamilies().catch(() => null),
          getAllCriteria().catch(() => null),
          getAllPolicies().catch(() => null),
          getDepartments().catch(() => []),
          orgId ? projectApi.getOrgProjects(orgId, { page: 0, size: 50 }).catch(() => null) : Promise.resolve(null),
        ])
        if (cancelled) return
        if (Array.isArray(familiesRes)) {
          setApiFamilies(familiesRes.map((f) => ({ id: f.controlFamilyId ?? f.id, title: f.name })))
        }
        if (Array.isArray(criteriaRes)) {
          setApiCriteria(criteriaRes.map((c) => ({ id: c.trustServicesCriteriaId ?? c.id, title: c.name })))
        }
        if (Array.isArray(policiesRes)) {
          setApiPolicies(policiesRes.map((p) => ({ id: p.policyId ?? p.id, name: p.name })))
        }
        const deptList = Array.isArray(deptsRes) ? deptsRes : []
        setDepartments(deptList)
        if (deptList.length > 0) setBulkDeptId(String(deptList[0].id ?? deptList[0].departmentId ?? ""))

        const projList = Array.isArray(projectsPage?.content) ? projectsPage.content : []
        setProjects(projList)
        if (projList.length > 0) {
          const firstId = String(projList[0].id)
          setSelectedProjectId(firstId)
          await loadProjectScopedControls(firstId)
          return
        }

        const controlsRes = await getControls()
        if (cancelled) return
        const list = Array.isArray(controlsRes) ? controlsRes.map(normalizeControlFromApi) : []
        setControlsList(list)
      } catch (err) {
        console.error("Failed to load project scoping data", err)
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    load()
    return () => {
      cancelled = true
    }
  }, [orgId, loadProjectScopedControls])

  const familyLookup = useMemo(() => Object.fromEntries(apiFamilies.map((f) => [f.id, f.title])), [apiFamilies])
  const tscLookup = useMemo(() => Object.fromEntries(apiCriteria.map((c) => [c.id, c.title])), [apiCriteria])

  const filteredControls = useMemo(() => {
    let list = controlsList
    if (searchQuery.trim()) {
      const q = searchQuery.trim().toLowerCase()
      list = list.filter(
        (c) => (c.title || "").toLowerCase().includes(q) || (c.controlCode || "").toLowerCase().includes(q)
      )
    }
    if (statusFilter === "active") list = list.filter((c) => c.isActive === true)
    if (statusFilter === "inactive") list = list.filter((c) => c.isActive === false)
    return list
  }, [controlsList, searchQuery, statusFilter])

  const totalCount = filteredControls.length
  const totalPages = Math.max(1, Math.ceil(totalCount / PAGE_SIZE))
  const safePage = Math.min(Math.max(1, page), totalPages)

  useEffect(() => {
    if (page !== safePage) setPage(safePage)
  }, [safePage, page])

  const paginatedControls = useMemo(
    () => filteredControls.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE),
    [filteredControls, safePage]
  )

  const applyControlUpdate = (updated) => {
    const normalized = updated?.isProjectScoped || selectedProjectId
      ? normalizeProjectControl(updated)
      : normalizeControlFromApi(updated)
    setControlsList((prev) => prev.map((c) => (c.id === normalized.id ? normalized : c)))
  }

  const handleToggleControl = async (control, nextActive) => {
    if (!nextActive) {
      setControlToDisable(control)
      setDisableForm(DISABLE_FORM_EMPTY)
      setDisableFormErrors({})
      setDisableDrawerOpen(true)
      return
    }
    try {
      const updated = selectedProjectId
        ? await projectScopingApi.enableControl(selectedProjectId, control.id)
        : await updateControl(control.id, { isActive: true })
      applyControlUpdate(updated)
      setToastMessage(`"${control.controlCode ?? control.title}" enabled for this project.`)
      setToastVisible(true)
    } catch (err) {
      setToastMessage(err.response?.data?.error?.message ?? err.response?.data?.message ?? err.message ?? "Failed to enable control")
      setToastVisible(true)
    }
  }

  const closeDisableDrawer = () => {
    setDisableDrawerOpen(false)
    setControlToDisable(null)
    setDisableForm(DISABLE_FORM_EMPTY)
    setDisableFormErrors({})
  }

  const handleConfirmDisable = async (reasonOverride) => {
    if (!controlToDisable) return
    const reason = (reasonOverride ?? disableForm.reason ?? "").trim()
    if (reason.length < 10) {
      setDisableFormErrors({ reason: "Minimum 10 characters required for audit trail" })
      return
    }
    setDisablingSubmitting(true)
    try {
      const updated = selectedProjectId
        ? await projectScopingApi.disableControl(selectedProjectId, controlToDisable.id, reason)
        : await updateControl(controlToDisable.id, { isActive: false, reasonForChange: reason })
      applyControlUpdate(updated)
      setToastMessage(`"${controlToDisable.controlCode ?? controlToDisable.title}" disabled. Reason logged for audit.`)
      setToastVisible(true)
      closeDisableDrawer()
    } catch (err) {
      setDisableFormErrors({ reason: null })
      setToastMessage(err.response?.data?.error?.message ?? err.response?.data?.message ?? err.message ?? "Failed to disable control")
      setToastVisible(true)
    } finally {
      setDisablingSubmitting(false)
    }
  }

  const toggleRowSelection = (id) => {
    setSelectedControlIds((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  const handleBulkAssignDept = async () => {
    if (!selectedProjectId || !bulkDeptId || selectedControlIds.size === 0) return
    setBulkAssigning(true)
    try {
      const updatedList = await projectScopingApi.bulkAssignDepartments(selectedProjectId, {
        projectControlIds: Array.from(selectedControlIds),
        departmentId: Number(bulkDeptId),
      })
      const updatedMap = new Map((updatedList || []).map((u) => [u.id, normalizeProjectControl(u)]))
      setControlsList((prev) => prev.map((c) => updatedMap.get(c.id) || c))
      setSelectedControlIds(new Set())
      setToastMessage(`Assigned ${updatedMap.size} control(s) to department.`)
      setToastVisible(true)
    } catch (err) {
      setToastMessage(err.response?.data?.error?.message ?? err.response?.data?.message ?? "Bulk assignment failed")
      setToastVisible(true)
    } finally {
      setBulkAssigning(false)
    }
  }

  const openAddReasonDrawer = () => {
    setAddReasonForm(ADD_REASON_EMPTY)
    setAddReasonError(null)
    setAddReasonDrawerOpen(true)
  }

  const closeAddReasonDrawer = () => {
    setAddReasonDrawerOpen(false)
    setAddReasonForm(ADD_REASON_EMPTY)
    setAddReasonError(null)
  }

  const handleContinueToAddControl = () => {
    const reason = (addReasonForm.reason || "").trim()
    if (!reason) {
      setAddReasonError("Required for audit trail")
      return
    }
    setPendingSupplementalReason(reason)
    setAddReasonDrawerOpen(false)
    setAddControlModalOpen(true)
  }

  const handleAddSupplementalControl = async (payload) => {
    try {
      const created = await createControl({ ...payload, reasonForChange: pendingSupplementalReason })
      const normalized = normalizeControlFromApi(created)
      setControlsList((prev) => [...prev, normalized])
      setToastMessage("Supplemental control added to project.")
      setToastVisible(true)
      setAddControlModalOpen(false)
      setPendingSupplementalReason("")
    } catch (err) {
      setToastMessage(err.response?.data?.message ?? err.message ?? "Failed to add control")
      setToastVisible(true)
    }
  }

  return (
    <div className="tsc-content controls-content project-scoping-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Project Scoping</h2>
          <p className="tsc-subtitle">
            Inherited controls are Active by default. Disable a control that doesn't apply to your
            organization, or add a supplemental control from the Global Library &mdash; both require a
            reason for the audit trail.
          </p>
        </div>
        <div className="tsc-header-actions">
          {projects.length > 0 && (
            <select
              className="controls-status-filter"
              value={selectedProjectId}
              onChange={(e) => {
                const nextId = e.target.value
                setSelectedProjectId(nextId)
                setPage(1)
                if (nextId) loadProjectScopedControls(nextId)
              }}
              aria-label="Select Project"
            >
              {projects.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          )}
          <Searchbar
            placeholder="Search by title or control code"
            value={searchQuery}
            onChange={(value) => {
              setSearchQuery(value)
              setPage(1)
            }}
            ariaLabel="Search Project Controls"
          />
          <select
            className="controls-status-filter"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            aria-label="Filter by Status"
          >
            <option value="all">All statuses</option>
            <option value="active">Active</option>
            <option value="inactive">Disabled</option>
          </select>
          <Button variant="primary" onClick={openAddReasonDrawer}>
            Add Supplemental Control
          </Button>
        </div>
      </div>

      {loading ? (
        <div className="isms-content-placeholder">Loading project controls...</div>
      ) : paginatedControls.length === 0 ? (
        <div className="isms-content-placeholder">
          {searchQuery ? "No controls match your search." : "No controls in this project yet."}
        </div>
      ) : (
        <>
          <div className="controls-table-wrap">
            <table className="controls-table">
              <thead>
                <tr>
                  {selectedProjectId && <th style={{ width: "36px" }}>Select</th>}
                  <th className="controls-table-th-id">Control Code</th>
                  <th className="controls-table-th-title">Title</th>
                  <th className="controls-table-th-family">{selectedProjectId ? "Department" : "Control Family"}</th>
                  <th className="controls-table-th-tsc">{selectedProjectId ? "Workflow Status" : "Trust Service Criteria"}</th>
                  <th className="controls-table-th-status">Status</th>
                  <th className="controls-table-th-actions">Scope</th>
                </tr>
              </thead>
              <tbody>
                {paginatedControls.map((control) => {
                  const familyLabel = selectedProjectId
                    ? control.assignedDeptName || "Unassigned"
                    : (familyLookup[control.familyId] ?? control.familyId) || "—"
                  const tscLabel = selectedProjectId
                    ? control.currentStatus || "ALLOCATED_DEPT"
                    : (tscLookup[control.tscId] ?? control.tscId) || "—"
                  return (
                    <tr key={control.id}>
                      {selectedProjectId && (
                        <td>
                          <input
                            type="checkbox"
                            checked={selectedControlIds.has(control.id)}
                            disabled={!control.isActive}
                            onChange={() => toggleRowSelection(control.id)}
                            aria-label={`Select ${control.controlCode ?? control.id}`}
                          />
                        </td>
                      )}
                      <td className="controls-table-td-id">{control.controlCode ?? control.id}</td>
                      <td className="controls-table-td-title">{control.title}</td>
                      <td className="controls-table-td-family">
                        <span className="controls-table-badge controls-table-badge--family" title={familyLabel}>
                          {familyLabel}
                        </span>
                      </td>
                      <td className="controls-table-td-tsc">
                        <span className="controls-table-badge controls-table-badge--tsc" title={tscLabel}>
                          {tscLabel}
                        </span>
                      </td>
                      <td className="controls-table-td-status">
                        <span
                          className={`controls-table-status-label controls-table-status-label--${
                            control.isActive ? "active" : "inactive"
                          }`}
                        >
                          {control.isActive ? "Active" : "Disabled"}
                        </span>
                      </td>
                      <td className="controls-table-td-actions">
                        <div className="scoping-table-td-toggle">
                          <Toggle
                            checked={control.isActive}
                            onChange={(next) => handleToggleControl(control, next)}
                          />
                          <span className="scoping-toggle-label">
                            {control.isActive ? "Enabled" : "Disabled"}
                          </span>
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          <Pagination
            totalLabel="Project Controls"
            totalCount={totalCount}
            page={safePage}
            totalPages={totalPages}
            onPageChange={setPage}
          />
        </>
      )}

      {selectedProjectId && selectedControlIds.size > 0 && (
        <div
          style={{
            position: "sticky",
            bottom: "16px",
            marginTop: "12px",
            padding: "12px 16px",
            background: "#0f172a",
            color: "#ffffff",
            borderRadius: "10px",
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
            gap: "12px",
            boxShadow: "0 10px 25px rgba(15, 23, 42, 0.25)",
            zIndex: 20,
          }}
        >
          <span style={{ fontWeight: 600 }}>
            {selectedControlIds.size} control{selectedControlIds.size !== 1 ? "s" : ""} selected
          </span>
          <div style={{ display: "flex", alignItems: "center", gap: "10px" }}>
            <select
              value={bulkDeptId}
              onChange={(e) => setBulkDeptId(e.target.value)}
              style={{ padding: "6px 10px", borderRadius: "6px", border: "1px solid #475569", color: "#0f172a" }}
              aria-label="Select Department for Bulk Assignment"
            >
              {departments.map((d) => {
                const id = d.id ?? d.departmentId
                return (
                  <option key={id} value={id}>
                    {d.name ?? d.departmentName}
                  </option>
                )
              })}
            </select>
            <Button variant="primary" size="sm" onClick={handleBulkAssignDept} disabled={bulkAssigning || !bulkDeptId}>
              {bulkAssigning ? "Assigning..." : "Assign to Department"}
            </Button>
          </div>
        </div>
      )}

      <DisableControlDrawer
        open={disableDrawerOpen}
        control={controlToDisable}
        onClose={closeDisableDrawer}
        onConfirm={handleConfirmDisable}
        submitting={disablingSubmitting}
      />

      <Drawer
        open={addReasonDrawerOpen}
        onClose={closeAddReasonDrawer}
        title="Add Supplemental Control"
        footer={
          <>
            <Button variant="ghost" onClick={closeAddReasonDrawer}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleContinueToAddControl}>
              Continue
            </Button>
          </>
        }
      >
        <p className="scoping-reason-hint">
          This control is not part of the original project template. Provide a reason before browsing
          the Global Library &mdash; it will be attached to the new control for the audit trail.
        </p>
        <div className={`drawer-field ${addReasonForm.reason ? "drawer-field--float" : ""}`}>
          <label className="drawer-field-label" htmlFor="scoping-add-reason">
            Reason for Adding <span className="modal-required">*</span>
          </label>
          <textarea
            id="scoping-add-reason"
            className={`drawer-input drawer-textarea ${addReasonError ? "drawer-field--error" : ""}`}
            value={addReasonForm.reason}
            onChange={(e) => {
              setAddReasonForm({ reason: e.target.value })
              if (addReasonError) setAddReasonError(null)
            }}
            placeholder=" "
            rows={3}
            aria-required="true"
            aria-invalid={!!addReasonError}
            aria-describedby={addReasonError ? "scoping-add-reason-error" : undefined}
          />
          {addReasonError && (
            <span id="scoping-add-reason-error" className="drawer-field-error">
              {addReasonError}
            </span>
          )}
        </div>
      </Drawer>

      <AddControlModal
        open={addControlModalOpen}
        onClose={() => {
          setAddControlModalOpen(false)
          setPendingSupplementalReason("")
        }}
        mode="add"
        families={apiFamilies}
        criteria={apiCriteria}
        policies={apiPolicies}
        onSubmit={handleAddSupplementalControl}
        useDrawer={true}
      />

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />
    </div>
  )
}

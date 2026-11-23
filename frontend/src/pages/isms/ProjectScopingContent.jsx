import React, { useState, useMemo, useEffect } from "react"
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
import { CreateCustomProjectModal } from "../../components/create-custom-project-modal/CreateCustomProjectModal.jsx"
import { getControls, updateControl, createControl } from "../../service/controlApi.js"
import { getOrganizationProjects } from "../../service/projectApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { getAllCriteria } from "../../service/trustCriteriaApi.js"
import { getAllPolicies } from "../../service/policyApi.js"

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
export function ProjectScopingContent() {
  const userObj = useSelector((state) => state.user?.userObj)
  const organizationId = userObj?.organizationId ?? userObj?.organization?.id ?? userObj?.data?.organizationId ?? 1

  const [projects, setProjects] = useState([])
  const [selectedProjectId, setSelectedProjectId] = useState("")
  const [customProjectModalOpen, setCustomProjectModalOpen] = useState(false)
  const [loadingProjects, setLoadingProjects] = useState(false)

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

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    async function load() {
      try {
        const [controlsRes, familiesRes, criteriaRes, policiesRes] = await Promise.all([
          getControls(),
          getAllControlFamilies().catch(() => null),
          getAllCriteria().catch(() => null),
          getAllPolicies().catch(() => null),
        ])
        if (cancelled) return
        const list = Array.isArray(controlsRes) ? controlsRes.map(normalizeControlFromApi) : []
        setControlsList(list)
        if (Array.isArray(familiesRes)) {
          setApiFamilies(familiesRes.map((f) => ({ id: f.controlFamilyId ?? f.id, title: f.name })))
        }
        if (Array.isArray(criteriaRes)) {
          setApiCriteria(criteriaRes.map((c) => ({ id: c.trustServicesCriteriaId ?? c.id, title: c.name })))
        }
        if (Array.isArray(policiesRes)) {
          setApiPolicies(policiesRes.map((p) => ({ id: p.policyId ?? p.id, name: p.name })))
        }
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
  }, [])

  const loadProjects = async () => {
    if (!organizationId) return
    setLoadingProjects(true)
    try {
      const data = await getOrganizationProjects(organizationId)
      const list = Array.isArray(data) ? data : []
      setProjects(list)
      if (list.length > 0 && !selectedProjectId) {
        setSelectedProjectId(String(list[0].id))
      }
    } catch (err) {
      console.error("Could not load organization projects", err)
    } finally {
      setLoadingProjects(false)
    }
  }

  useEffect(() => {
    loadProjects()
  }, [organizationId])

  const currentProject = useMemo(() => {
    return projects.find((p) => String(p.id) === String(selectedProjectId)) || projects[0] || null
  }, [projects, selectedProjectId])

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
    const normalized = normalizeControlFromApi(updated)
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
      const updated = await updateControl(control.id, { isActive: true })
      applyControlUpdate(updated)
      setToastMessage(`"${control.controlCode ?? control.title}" enabled for this project.`)
      setToastVisible(true)
    } catch (err) {
      setToastMessage(err.response?.data?.message ?? err.message ?? "Failed to enable control")
      setToastVisible(true)
    }
  }

  const closeDisableDrawer = () => {
    setDisableDrawerOpen(false)
    setControlToDisable(null)
    setDisableForm(DISABLE_FORM_EMPTY)
    setDisableFormErrors({})
  }

  const handleConfirmDisable = async () => {
    if (!controlToDisable) return
    const reason = (disableForm.reason || "").trim()
    if (!reason) {
      setDisableFormErrors({ reason: "Required for audit trail" })
      return
    }
    try {
      const updated = await updateControl(controlToDisable.id, { isActive: false, reasonForChange: reason })
      applyControlUpdate(updated)
      setToastMessage(`"${controlToDisable.controlCode ?? controlToDisable.title}" disabled. Reason logged for audit.`)
      setToastVisible(true)
      closeDisableDrawer()
    } catch (err) {
      setDisableFormErrors({ reason: null })
      setToastMessage(err.response?.data?.message ?? err.message ?? "Failed to disable control")
      setToastVisible(true)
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

      <div className="scoping-project-selector-bar">
        <div className="scoping-project-selector-group">
          <span className="scoping-project-selector-label">Active Project:</span>
          {loadingProjects ? (
            <span>Loading projects...</span>
          ) : projects.length === 0 ? (
            <span style={{ color: "#64748b", fontSize: "14px" }}>No projects allotted yet.</span>
          ) : (
            <select
              className="scoping-project-dropdown"
              value={selectedProjectId}
              onChange={(e) => setSelectedProjectId(e.target.value)}
              aria-label="Select active compliance project"
            >
              {projects.map((proj) => (
                <option key={proj.id} value={proj.id}>
                  {proj.title || proj.name}
                </option>
              ))}
            </select>
          )}

          {currentProject && (
            <div className="scoping-project-selector-group">
              <span className="scoping-badge-framework">{currentProject.targetFramework || currentProject.framework || "FRAMEWORK"}</span>
              <span className="scoping-badge-status">{currentProject.status || "IN_PROGRESS"}</span>
            </div>
          )}
        </div>

        <Button variant="secondary" onClick={() => setCustomProjectModalOpen(true)}>
          + Create Custom Project
        </Button>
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
                  <th className="controls-table-th-id">Control Code</th>
                  <th className="controls-table-th-title">Title</th>
                  <th className="controls-table-th-family">Control Family</th>
                  <th className="controls-table-th-tsc">Trust Service Criteria</th>
                  <th className="controls-table-th-status">Status</th>
                  <th className="controls-table-th-actions">Scope</th>
                </tr>
              </thead>
              <tbody>
                {paginatedControls.map((control) => {
                  const familyLabel = (familyLookup[control.familyId] ?? control.familyId) || "—"
                  const tscLabel = (tscLookup[control.tscId] ?? control.tscId) || "—"
                  return (
                    <tr key={control.id}>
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

      <Drawer
        open={disableDrawerOpen}
        onClose={closeDisableDrawer}
        title="Disable Control"
        variant="danger"
        footer={
          <>
            <Button variant="ghost" onClick={closeDisableDrawer}>
              Cancel
            </Button>
            <Button variant="danger" onClick={handleConfirmDisable}>
              Disable
            </Button>
          </>
        }
      >
        {controlToDisable && (
          <>
            <div className="drawer-danger-alert" role="alert">
              Disabling "{controlToDisable.controlCode ?? controlToDisable.title}" removes it from this
              project's active scope. This is logged for the audit trail.
            </div>
            <div className={`drawer-field ${disableForm.reason ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="scoping-disable-reason">
                Reason for Disabling <span className="modal-required">*</span>
              </label>
              <textarea
                id="scoping-disable-reason"
                className={`drawer-input drawer-textarea ${disableFormErrors.reason ? "drawer-field--error" : ""}`}
                value={disableForm.reason}
                onChange={(e) => {
                  setDisableForm({ reason: e.target.value })
                  if (disableFormErrors.reason) setDisableFormErrors({})
                }}
                placeholder=" "
                rows={3}
                aria-required="true"
                aria-invalid={!!disableFormErrors.reason}
                aria-describedby={disableFormErrors.reason ? "scoping-disable-reason-error" : undefined}
              />
              {disableFormErrors.reason && (
                <span id="scoping-disable-reason-error" className="drawer-field-error">
                  {disableFormErrors.reason}
                </span>
              )}
            </div>
          </>
        )}
      </Drawer>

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

      <CreateCustomProjectModal
        open={customProjectModalOpen}
        organizationId={organizationId}
        onClose={() => setCustomProjectModalOpen(false)}
        onSuccess={(newProject) => {
          setToastMessage(`Custom project "${newProject?.title || "New Project"}" created successfully!`)
          setToastVisible(true)
          loadProjects()
          if (newProject?.id) {
            setSelectedProjectId(String(newProject.id))
          }
        }}
      />

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />
    </div>
  )
}

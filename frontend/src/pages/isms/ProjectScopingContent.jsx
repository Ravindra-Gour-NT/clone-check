import React, { useEffect, useMemo, useState } from "react"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "../../components/controls-table/controls-table.css"
import "./project-scoping-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Modal } from "../../components/modal/Modal.jsx"
import { ControlDetailsDrawer } from "../../components/control-details-drawer/ControlDetailsDrawer.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import iconEye from "../../assets/icons/eye.svg"
import { getDepartments } from "../../service/departmentApi.js"
import { getProjects } from "../../service/projectApi.js"
import { scopingApi, workflowApi } from "../../service/workflowApi.js"

const PAGE_SIZE = 10

function normalizeProjectControl(control) {
  return {
    ...control,
    title: control.controlName ?? control.controlDescription ?? control.controlCode,
    isActive: control.isDisabled !== true,
  }
}

function getErrorMessage(error, fallback) {
  return error.response?.data?.message ?? error.message ?? fallback
}

function formatProjectCreatedAt(value) {
  if (!value) return ""
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? ""
    : date.toLocaleDateString(undefined, { month: "short", year: "numeric" })
}

export function ProjectScopingContent() {
  const [projects, setProjects] = useState([])
  const [selectedProjectId, setSelectedProjectId] = useState("")
  const [departments, setDepartments] = useState([])
  const [controls, setControls] = useState([])
  const [loading, setLoading] = useState(true)
  const [projectControlsLoading, setProjectControlsLoading] = useState(false)
  const [errorMessage, setErrorMessage] = useState("")
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("all")
  const [page, setPage] = useState(1)

  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
  const [disableDrawerOpen, setDisableDrawerOpen] = useState(false)
  const [controlToDisable, setControlToDisable] = useState(null)
  const [disableReason, setDisableReason] = useState("")
  const [disableError, setDisableError] = useState("")
  const [controlForDetails, setControlForDetails] = useState(null)

  // Option B: Add Control to Project modal (cached library + global & Org Admin custom controls)
  const [addDrawerOpen, setAddDrawerOpen] = useState(false)
  const [libraryControls, setLibraryControls] = useState([])
  const [libraryLoaded, setLibraryLoaded] = useState(false)
  const [libraryLoading, setLibraryLoading] = useState(false)
  const [librarySearch, setLibrarySearch] = useState("")
  const [libraryFilter, setLibraryFilter] = useState("all")
  const [selectedLibraryId, setSelectedLibraryId] = useState("")
  const [addDeptIds, setAddDeptIds] = useState([])
  const [addBusy, setAddBusy] = useState(false)
  const [addError, setAddError] = useState("")

  // Option B: Edit Departments drawer (multi-department sync per control in project)
  const [editGroup, setEditGroup] = useState(null)
  const [editDeptIds, setEditDeptIds] = useState([])
  const [editBusy, setEditBusy] = useState(false)
  const [editError, setEditError] = useState("")

  const selectedProject = projects.find((project) => String(project.id) === String(selectedProjectId))

  useEffect(() => {
    let cancelled = false
    async function loadWorkspace() {
      setLoading(true)
      setErrorMessage("")
      try {
        const [firstPage, departmentList] = await Promise.all([
          getProjects({ page: 0, size: 50 }),
          getDepartments(),
        ])
        if (cancelled) return
        const additionalPages = await Promise.all(
          Array.from({ length: Math.max(0, (firstPage?.totalPages ?? 1) - 1) }, (_, index) =>
            getProjects({ page: index + 1, size: 50 }),
          ),
        )
        if (cancelled) return
        const projectList = [
          ...(Array.isArray(firstPage?.content) ? firstPage.content : []),
          ...additionalPages.flatMap((result) => (Array.isArray(result?.content) ? result.content : [])),
        ]
        setProjects(projectList)
        setDepartments(departmentList.filter((department) => department.active !== false))
        setSelectedProjectId((current) => {
          if (projectList.some((project) => String(project.id) === String(current))) return current
          return projectList.length ? String(projectList[0].id) : ""
        })
      } catch (error) {
        if (!cancelled) setErrorMessage(getErrorMessage(error, "Unable to load projects and departments."))
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    loadWorkspace()
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    let cancelled = false
    if (!selectedProjectId) {
      setControls([])
      setProjectControlsLoading(false)
      return () => {
        cancelled = true
      }
    }

    async function loadProjectControls() {
      setProjectControlsLoading(true)
      setErrorMessage("")
      try {
        const result = await scopingApi.getProjectControls(selectedProjectId)
        const projectControls = Array.isArray(result) ? result : result?.content ?? []
        if (!cancelled) setControls(projectControls.map(normalizeProjectControl))
      } catch (error) {
        if (!cancelled) setErrorMessage(getErrorMessage(error, "Unable to load this project's controls."))
      } finally {
        if (!cancelled) setProjectControlsLoading(false)
      }
    }
    loadProjectControls()
    return () => {
      cancelled = true
    }
  }, [selectedProjectId])

  const filteredControls = useMemo(() => {
    let result = controls
    const query = searchQuery.trim().toLowerCase()
    if (query) {
      result = result.filter(
        (control) =>
          (control.title || "").toLowerCase().includes(query) ||
          (control.controlCode || "").toLowerCase().includes(query),
      )
    }
    if (statusFilter === "active") result = result.filter((control) => control.isActive)
    if (statusFilter === "inactive") result = result.filter((control) => !control.isActive)
    return result
  }, [controls, searchQuery, statusFilter])

  const groupedByLibrary = useMemo(() => {
    const map = new Map()
    filteredControls.forEach((control) => {
      const key = control.controlLibraryId ?? control.controlCode ?? control.id
      if (!map.has(key)) {
        map.set(key, {
          key,
          controlLibraryId: control.controlLibraryId,
          controlCode: control.controlCode,
          title: control.title,
          instances: [],
        })
      }
      map.get(key).instances.push(control)
    })
    return Array.from(map.values())
  }, [filteredControls])

  const totalPages = Math.max(1, Math.ceil(groupedByLibrary.length / PAGE_SIZE))
  const safePage = Math.min(Math.max(1, page), totalPages)
  const pageGroups = groupedByLibrary.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE)

  const showToast = (message) => {
    setToastMessage(message)
    setToastVisible(true)
  }

  const saveScope = async (control, isDisabled, reason = "") => {
    const updated = isDisabled
      ? await scopingApi.disableControl(selectedProjectId, control.id, reason)
      : await scopingApi.enableControl(selectedProjectId, control.id)
    setControls((current) =>
      current.map((item) =>
        item.id === control.id ? normalizeProjectControl(updated) : item,
      ),
    )
  }

  const handleToggle = async (control, isActive) => {
    if (!isActive) {
      setControlToDisable(control)
      setDisableReason("")
      setDisableError("")
      setDisableDrawerOpen(true)
      return
    }
    try {
      await saveScope(control, false)
      showToast(`"${control.controlCode ?? control.title}" enabled for this project.`)
    } catch (error) {
      showToast(getErrorMessage(error, "Failed to enable the project control."))
    }
  }

  const handleDisable = async () => {
    const reason = disableReason.trim()
    if (reason.length < 10) {
      setDisableError("Enter at least 10 characters for the audit trail.")
      return
    }
    try {
      await saveScope(controlToDisable, true, reason)
      showToast(`"${controlToDisable.controlCode ?? controlToDisable.title}" disabled.`)
      setDisableDrawerOpen(false)
      setControlToDisable(null)
    } catch (error) {
      showToast(getErrorMessage(error, "Failed to disable the project control."))
    }
  }

  const handleDepartmentChange = async (control, departmentId) => {
    if (!departmentId) return
    try {
      const updated = await scopingApi.assignDepartment(selectedProjectId, {
        projectControlIds: [control.id],
        departmentId: Number(departmentId),
      })
      setControls((current) =>
        current.map((item) => {
          const changed = updated.find((projectControl) => projectControl.id === item.id)
          return changed ? normalizeProjectControl(changed) : item
        }),
      )
      showToast("Control assigned to the selected department.")
    } catch (error) {
      showToast(getErrorMessage(error, "Failed to assign the department."))
    }
  }

  const refreshProjectControls = async () => {
    if (!selectedProjectId) return
    const result = await scopingApi.getProjectControls(selectedProjectId)
    const projectControls = Array.isArray(result) ? result : result?.content ?? []
    setControls(projectControls.map(normalizeProjectControl))
  }

  const loadLibraryControls = async (forceRefresh = false) => {
    if (!forceRefresh && libraryLoaded) return
    setLibraryLoading(true)
    setAddError("")
    try {
      const items = await scopingApi.listLibraryControls()
      setLibraryControls(Array.isArray(items) ? items : [])
      setLibraryLoaded(true)
    } catch (error) {
      setAddError(getErrorMessage(error, "Unable to load available controls."))
    } finally {
      setLibraryLoading(false)
    }
  }

  const openAddControlDrawer = () => {
    setAddDrawerOpen(true)
    setAddError("")
    setSelectedLibraryId("")
    setAddDeptIds([])
    setLibrarySearch("")
    setLibraryFilter("all")
    if (!libraryLoaded) {
      loadLibraryControls(false)
    }
  }

  const toggleDeptSelection = (setter, deptId) => {
    const id = Number(deptId)
    setter((prev) => (prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]))
  }

  const handleAddSupplemental = async () => {
    if (!selectedLibraryId) {
      setAddError("Please select a control to add.")
      return
    }
    setAddBusy(true)
    setAddError("")
    try {
      await scopingApi.addSupplementalControl(selectedProjectId, {
        controlLibraryId: Number(selectedLibraryId),
        departmentIds: addDeptIds,
      })
      await refreshProjectControls()
      setAddDrawerOpen(false)
      showToast(
        addDeptIds.length > 0
          ? `Control added and assigned to ${addDeptIds.length} department(s).`
          : "Control added to project."
      )
    } catch (error) {
      setAddError(getErrorMessage(error, "Failed to add control to project."))
    } finally {
      setAddBusy(false)
    }
  }

  const openEditDepartments = (group) => {
    const activeDeptIds = group.instances
      .filter((item) => item.isActive && item.assignedDeptId != null)
      .map((item) => Number(item.assignedDeptId))
    setEditGroup(group)
    setEditDeptIds(Array.from(new Set(activeDeptIds)))
    setEditError("")
  }

  const handleSaveEditDepartments = async () => {
    if (!editGroup?.controlLibraryId) return
    setEditBusy(true)
    setEditError("")
    try {
      await scopingApi.syncControlDepartments(
        selectedProjectId,
        editGroup.controlLibraryId,
        editDeptIds
      )
      await refreshProjectControls()
      setEditGroup(null)
      showToast(`Updated department assignments for ${editGroup.controlCode}.`)
    } catch (error) {
      setEditError(getErrorMessage(error, "Failed to update department assignments."))
    } finally {
      setEditBusy(false)
    }
  }

  const existingLibraryDepts = useMemo(() => {
    const byId = new Map()
    const byCode = new Map()
    controls.forEach((control) => {
      if (!control.isActive || control.assignedDeptId == null || !control.assignedDeptName) return
      const entry = {
        id: control.id,
        deptId: Number(control.assignedDeptId),
        name: control.assignedDeptName,
        status: control.currentStatus,
      }
      if (control.controlLibraryId != null) {
        const list = byId.get(control.controlLibraryId) ?? []
        if (!list.some((d) => d.deptId === entry.deptId)) list.push(entry)
        byId.set(control.controlLibraryId, list)
      }
      if (control.controlCode) {
        const list = byCode.get(control.controlCode) ?? []
        if (!list.some((d) => d.deptId === entry.deptId)) list.push(entry)
        byCode.set(control.controlCode, list)
      }
    })
    return {
      getFor(item) {
        if (!item) return []
        return byId.get(item.id) ?? (item.code ? byCode.get(item.code) ?? [] : [])
      },
    }
  }, [controls])

  const selectedLibraryItem = useMemo(
    () => libraryControls.find((item) => String(item.id) === String(selectedLibraryId)) ?? null,
    [libraryControls, selectedLibraryId]
  )

  const selectedItemExistingDepts = useMemo(
    () => existingLibraryDepts.getFor(selectedLibraryItem),
    [existingLibraryDepts, selectedLibraryItem]
  )

  const selectedItemExistingDeptIds = useMemo(
    () => new Set(selectedItemExistingDepts.map((d) => d.deptId)),
    [selectedItemExistingDepts]
  )

  const libraryCounts = useMemo(() => {
    let added = 0
    libraryControls.forEach((item) => {
      if (existingLibraryDepts.getFor(item).length > 0) added += 1
    })
    return {
      all: libraryControls.length,
      added,
      new: libraryControls.length - added,
    }
  }, [libraryControls, existingLibraryDepts])

  const filteredLibraryControls = useMemo(() => {
    const q = librarySearch.trim().toLowerCase()
    return libraryControls.filter((item) => {
      const assignedCount = existingLibraryDepts.getFor(item).length
      if (libraryFilter === "added" && assignedCount === 0) return false
      if (libraryFilter === "new" && assignedCount > 0) return false
      if (!q) return true
      return (
        (item.code || "").toLowerCase().includes(q) ||
        (item.name || "").toLowerCase().includes(q) ||
        existingLibraryDepts
          .getFor(item)
          .some((d) => (d.name || "").toLowerCase().includes(q))
      )
    })
  }, [libraryControls, librarySearch, libraryFilter, existingLibraryDepts])

  return (
    <div className="tsc-content controls-content project-scoping-content">
      <div className="tsc-header-row">
        <div>
          {selectedProject && (
            <p className="scoping-project-context">
              {[selectedProject.name, selectedProject.organizationName, formatProjectCreatedAt(selectedProject.createdAt)]
                .filter(Boolean)
                .join(" · ")}
            </p>
          )}
          <h2 className="tsc-title">Project Scope</h2>
          <p className="tsc-subtitle">
            Scope controls within an assigned project. Changes and reasons are recorded on that
            project; they do not change the reusable template or global control library.
          </p>
        </div>
        <div className="tsc-header-actions">
          <select
            className="controls-status-filter scoping-project-select"
            value={selectedProjectId}
            onChange={(event) => {
              setSelectedProjectId(event.target.value)
              setPage(1)
            }}
            aria-label="Select project"
            disabled={loading || projects.length === 0}
          >
            {projects.length === 0 && <option value="">No assigned projects</option>}
            {projects.map((project) => (
              <option key={project.id} value={project.id}>
                {project.name}
              </option>
            ))}
          </select>
          <Searchbar
            placeholder="Search by title or control code"
            value={searchQuery}
            onChange={(value) => {
              setSearchQuery(value)
              setPage(1)
            }}
            ariaLabel="Search project controls"
          />
          <select
            className="controls-status-filter scoping-status-select"
            value={statusFilter}
            onChange={(event) => setStatusFilter(event.target.value)}
            aria-label="Filter by scope status"
          >
            <option value="all">All statuses</option>
            <option value="active">Enabled</option>
            <option value="inactive">Disabled</option>
          </select>
          {selectedProjectId && (
            <Button variant="primary" onClick={openAddControlDrawer}>
              + Add Control to Project
            </Button>
          )}
        </div>
      </div>

      {errorMessage ? (
        <div className="isms-content-placeholder" role="alert">{errorMessage}</div>
      ) : loading || projectControlsLoading ? (
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading project controls..." size="large" />
        </div>
      ) : projects.length === 0 ? (
        <div className="isms-content-placeholder">No projects are assigned to your organization.</div>
      ) : pageGroups.length === 0 ? (
        <div className="isms-content-placeholder">
          {searchQuery ? "No controls match your search." : "No controls in this project yet."}
        </div>
      ) : (
        <>
          <div className="controls-table-wrap">
            <table className="controls-table">
              <thead>
                <tr>
                  <th className="controls-table-th-id scoping-th-code">Control Code</th>
                  <th className="controls-table-th-title scoping-th-control">Control</th>
                  <th className="scoping-th-department">Department</th>
                  <th className="scoping-th-scope">Scope</th>
                  <th className="scoping-th-actions">Actions</th>
                </tr>
              </thead>
              <tbody>
                {pageGroups.map((group) => {
                  const primaryInstance = group.instances[0]
                  const activeDeptInstances = group.instances.filter(
                    (inst) => inst.isActive && inst.assignedDeptId != null
                  )
                  const anyActive = group.instances.some((inst) => inst.isActive)
                  return (
                    <tr key={group.key}>
                      <td className="controls-table-td-id scoping-td-code">
                        <button
                          type="button"
                          className="control-code-link"
                          onClick={() => setControlForDetails({ control: primaryInstance, instances: group.instances })}
                          aria-label={`View details for ${group.controlCode ?? "control"}`}
                        >
                          {group.controlCode ?? primaryInstance?.controlId}
                        </button>
                      </td>
                      <td className="controls-table-td-title">{group.title}</td>
                      <td className="scoping-td-department">
                        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px", alignItems: "center" }}>
                          {activeDeptInstances.length === 0 ? (
                            <span style={{ color: "#94a3b8", fontSize: "13px" }}>Unassigned</span>
                          ) : (
                            activeDeptInstances.map((inst) => (
                              <span
                                key={inst.id}
                                title={`${inst.assignedDeptName}: ${inst.currentStatus}`}
                                style={{
                                  display: "inline-flex",
                                  alignItems: "center",
                                  gap: "5px",
                                  padding: "2px 9px",
                                  borderRadius: "999px",
                                  fontSize: "12px",
                                  fontWeight: 600,
                                  background: inst.currentStatus === "FINALIZED" ? "#dcfce7" : "#f1f5f9",
                                  color: inst.currentStatus === "FINALIZED" ? "#166534" : "#334155",
                                  border: "1px solid #e2e8f0",
                                }}
                              >
                                {inst.assignedDeptName}
                              </span>
                            ))
                          )}
                          <Button
                            variant="ghost"
                            onClick={() => openEditDepartments(group)}
                            aria-label={`Edit departments for ${group.controlCode}`}
                            style={{ padding: "2px 8px", fontSize: "12px" }}
                          >
                            {activeDeptInstances.length === 0 ? "Assign" : "Edit"}
                          </Button>
                        </div>
                      </td>
                      <td className="scoping-td-scope">
                        <div className="scoping-table-td-toggle">
                          <Toggle
                            checked={anyActive}
                            onChange={(next) => handleToggle(primaryInstance, next)}
                          />
                          <span className="scoping-toggle-label">
                            {anyActive ? "Enabled" : "Disabled"}
                          </span>
                        </div>
                      </td>
                      <td className="scoping-td-actions">
                        <Button
                          variant="secondary"
                          className="scoping-view-details"
                          onClick={() => setControlForDetails({ control: primaryInstance, instances: group.instances })}
                          aria-label={`View details for ${group.controlCode ?? "control"}`}
                        >
                          <img src={iconEye} alt="" aria-hidden="true" />
                          View Details
                        </Button>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <Pagination
            totalLabel="Project Controls"
            totalCount={groupedByLibrary.length}
            page={safePage}
            totalPages={totalPages}
            onPageChange={setPage}
          />
        </>
      )}

      <Drawer
        open={disableDrawerOpen}
        onClose={() => setDisableDrawerOpen(false)}
        title="Disable Control"
        variant="danger"
        footer={
          <>
            <Button variant="ghost" onClick={() => setDisableDrawerOpen(false)}>Cancel</Button>
            <Button variant="danger" onClick={handleDisable}>Disable</Button>
          </>
        }
      >
        {controlToDisable && (
          <>
            <div className="drawer-danger-alert" role="alert">
              Disabling "{controlToDisable.controlCode ?? controlToDisable.title}" removes it from
              this project's active scope.
            </div>
            <div className="drawer-field">
              <label className="drawer-field-label" htmlFor="scoping-disable-reason">
                Reason for disabling <span className="modal-required">*</span>
              </label>
              <textarea
                id="scoping-disable-reason"
                className="drawer-input drawer-textarea"
                value={disableReason}
                onChange={(event) => {
                  setDisableReason(event.target.value)
                  setDisableError("")
                }}
                maxLength={1000}
                rows={4}
                aria-invalid={Boolean(disableError)}
              />
              {disableError && <span className="drawer-field-error">{disableError}</span>}
            </div>
          </>
        )}
      </Drawer>

      <Modal
        open={addDrawerOpen}
        onClose={() => !addBusy && setAddDrawerOpen(false)}
        title="Add Control to Project"
        className="scoping-add-modal"
        footer={
          <>
            <span className="scoping-add-footer-note">
              {selectedLibraryItem ? (
                <>
                  Selected: <strong>{selectedLibraryItem.code}</strong>
                  {addDeptIds.length > 0 && ` · +${addDeptIds.length} new department(s)`}
                </>
              ) : (
                "Select a control from the table above."
              )}
            </span>
            <Button variant="secondary" onClick={() => setAddDrawerOpen(false)} disabled={addBusy}>
              Cancel
            </Button>
            <Button
              variant="primary"
              onClick={handleAddSupplemental}
              loading={addBusy}
              disabled={!selectedLibraryId}
            >
              Add to Project
            </Button>
          </>
        }
      >
        {addError && (
          <div className="drawer-danger-alert" role="alert">
            {addError}
          </div>
        )}

        <div className="scoping-add-toolbar">
          <input
            id="scoping-library-search"
            className="scoping-add-search"
            type="text"
            placeholder="Search by code, title, or assigned department..."
            value={librarySearch}
            onChange={(event) => setLibrarySearch(event.target.value)}
            aria-label="Search library controls"
          />
          <div className="scoping-filter-group" role="tablist" aria-label="Filter controls">
            {[
              { id: "all", label: `All (${libraryCounts.all})` },
              { id: "new", label: `Not in Project (${libraryCounts.new})` },
              { id: "added", label: `In Project (${libraryCounts.added})` },
            ].map((tab) => (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={libraryFilter === tab.id}
                className={`scoping-filter-btn ${libraryFilter === tab.id ? "is-active" : ""}`}
                onClick={() => setLibraryFilter(tab.id)}
              >
                {tab.label}
              </button>
            ))}
          </div>
          <button
            type="button"
            className="scoping-refresh-btn"
            onClick={() => loadLibraryControls(true)}
            disabled={libraryLoading}
            title="Reload controls from server"
          >
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8" />
              <path d="M3 3v5h5" />
              <path d="M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16" />
              <path d="M16 16h5v5" />
            </svg>
            Refresh
          </button>
        </div>

        {libraryLoading ? (
          <div style={{ padding: "24px 0" }}>
            <LoadingSpinner label="Loading available controls..." />
          </div>
        ) : (
          <div className="scoping-lib-table-wrap">
            <table className="scoping-lib-table">
              <colgroup>
                <col style={{ width: "42px" }} />
                <col style={{ width: "130px" }} />
                <col />
                <col style={{ width: "240px" }} />
                <col style={{ width: "105px" }} />
              </colgroup>
              <thead>
                <tr>
                  <th aria-label="Select" />
                  <th>Code</th>
                  <th>Control</th>
                  <th>Already Assigned Departments</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {filteredLibraryControls.length === 0 ? (
                  <tr>
                    <td colSpan={5} style={{ textAlign: "center", color: "#64748b", padding: "20px" }}>
                      No matching controls found.
                    </td>
                  </tr>
                ) : (
                  filteredLibraryControls.map((item) => {
                    const isSelected = String(selectedLibraryId) === String(item.id)
                    const assignedDepts = existingLibraryDepts.getFor(item)
                    const inProject = assignedDepts.length > 0
                    return (
                      <tr
                        key={item.id}
                        className={isSelected ? "is-selected" : ""}
                        onClick={() => {
                          setSelectedLibraryId(String(item.id))
                          setAddDeptIds((prev) =>
                            prev.filter((id) => !assignedDepts.some((d) => d.deptId === id))
                          )
                          setAddError("")
                        }}
                      >
                        <td>
                          <input
                            type="radio"
                            name="supplemental-control"
                            checked={isSelected}
                            onChange={() => {
                              setSelectedLibraryId(String(item.id))
                              setAddDeptIds((prev) =>
                                prev.filter((id) => !assignedDepts.some((d) => d.deptId === id))
                              )
                              setAddError("")
                            }}
                            onClick={(e) => e.stopPropagation()}
                            aria-label={`Select ${item.code}`}
                          />
                        </td>
                        <td className="scoping-lib-code">{item.code}</td>
                        <td className="scoping-lib-title">{item.name}</td>
                        <td>
                          <div className="scoping-dept-pills">
                            {inProject ? (
                              assignedDepts.map((d) => (
                                <span
                                  key={d.deptId}
                                  className={`scoping-dept-pill ${d.status === "FINALIZED" ? "scoping-dept-pill--finalized" : ""}`}
                                  title={`${d.name} · ${(d.status || "").replaceAll("_", " ")}`}
                                >
                                  {d.name}
                                </span>
                              ))
                            ) : (
                              <span className="scoping-dept-pill scoping-dept-pill--unassigned">
                                Not assigned
                              </span>
                            )}
                          </div>
                        </td>
                        <td>
                          <span className={`scoping-status-badge ${inProject ? "is-added" : "is-new"}`}>
                            {inProject ? `${assignedDepts.length} dept(s)` : "Available"}
                          </span>
                        </td>
                      </tr>
                    )
                  })
                )}
              </tbody>
            </table>
          </div>
        )}

        <div className="scoping-assign-card">
          <div className="scoping-assign-header">
            <span className="scoping-assign-title">
              Assign to Department(s)
            </span>
            <span className="scoping-assign-meta">
              {selectedLibraryItem
                ? selectedItemExistingDepts.length > 0
                  ? `${selectedItemExistingDepts.length} already assigned · ${addDeptIds.length} new selected`
                  : `${addDeptIds.length} department(s) selected`
                : "Choose a control above to see existing assignments"}
            </span>
          </div>
          <div className="scoping-dept-grid">
            {departments.map((dept) => {
              const deptId = Number(dept.id)
              const alreadyAssigned = selectedItemExistingDeptIds.has(deptId)
              const checked = alreadyAssigned || addDeptIds.includes(deptId)
              return (
                <label
                  key={dept.id}
                  className={`scoping-dept-option ${alreadyAssigned ? "is-locked" : checked ? "is-checked" : ""}`}
                  title={alreadyAssigned ? "Already assigned to this control in this project" : undefined}
                >
                  <input
                    type="checkbox"
                    checked={checked}
                    disabled={alreadyAssigned}
                    onChange={() => toggleDeptSelection(setAddDeptIds, deptId)}
                  />
                  <span>{dept.name}</span>
                  {alreadyAssigned && (
                    <span className="scoping-dept-option-tag">Assigned</span>
                  )}
                </label>
              )
            })}
          </div>
        </div>
      </Modal>

      <Drawer
        open={Boolean(editGroup)}
        onClose={() => !editBusy && setEditGroup(null)}
        title={`Edit Departments — ${editGroup?.controlCode ?? ""}`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setEditGroup(null)} disabled={editBusy}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleSaveEditDepartments} loading={editBusy}>
              Save Departments
            </Button>
          </>
        }
      >
        {editError && <div className="drawer-danger-alert" role="alert" style={{ marginBottom: "12px" }}>{editError}</div>}
        <p style={{ margin: "0 0 12px", color: "#475569", fontSize: "13px" }}>
          Each selected department gets its own independent collector, evidence, review, and finalized lock for <strong>{editGroup?.controlCode}</strong>.
        </p>
        <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
          {departments.map((dept) => {
            const checked = editDeptIds.includes(Number(dept.id))
            const existing = editGroup?.instances.find(
              (inst) => Number(inst.assignedDeptId) === Number(dept.id) && inst.isActive
            )
            const lockedInWorkflow = existing && !["ALLOCATED_DEPT", "ALLOCATED_COLLECTOR"].includes(existing.currentStatus)
            return (
              <label
                key={dept.id}
                style={{
                  display: "flex",
                  alignItems: "center",
                  justifyContent: "space-between",
                  gap: "10px",
                  padding: "10px 12px",
                  borderRadius: "8px",
                  border: checked ? "1px solid #991b1b" : "1px solid #e2e8f0",
                  background: checked ? "#fef2f2" : "#fff",
                  cursor: lockedInWorkflow ? "not-allowed" : "pointer",
                  opacity: lockedInWorkflow ? 0.85 : 1,
                }}
              >
                <span style={{ display: "inline-flex", alignItems: "center", gap: "8px", fontSize: "14px", color: "#1e293b" }}>
                  <input
                    type="checkbox"
                    checked={checked}
                    disabled={Boolean(lockedInWorkflow)}
                    onChange={() => toggleDeptSelection(setEditDeptIds, dept.id)}
                  />
                  <span>{dept.name}</span>
                </span>
                {existing && (
                  <span style={{ fontSize: "11px", color: "#64748b", fontWeight: 600 }}>
                    {existing.currentStatus.replaceAll("_", " ")}
                  </span>
                )}
              </label>
            )
          })}
        </div>
      </Drawer>

      <ControlDetailsDrawer
        control={controlForDetails?.control ?? null}
        instances={controlForDetails?.instances}
        projectName={selectedProject?.name}
        onClose={() => setControlForDetails(null)}
      />

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />
    </div>
  )
}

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
import { Toggle } from "../../components/toggle/Toggle.jsx"
import iconEye from "../../assets/icons/eye.svg"
import { getDepartments } from "../../service/departmentApi.js"
import { getProjects } from "../../service/projectApi.js"
import { scopingApi } from "../../service/workflowApi.js"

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

  const totalPages = Math.max(1, Math.ceil(filteredControls.length / PAGE_SIZE))
  const safePage = Math.min(Math.max(1, page), totalPages)
  const pageControls = filteredControls.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE)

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
      ) : pageControls.length === 0 ? (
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
                {pageControls.map((control) => (
                  <tr key={control.id}>
                    <td className="controls-table-td-id scoping-td-code">
                      {control.controlCode ?? control.controlId}
                    </td>
                    <td className="controls-table-td-title">{control.title}</td>
                    <td className="scoping-td-department">
                      <select
                        className="controls-status-filter"
                        value={control.assignedDeptId ?? ""}
                        onChange={(event) => handleDepartmentChange(control, event.target.value)}
                        aria-label={`Assign ${control.controlCode ?? "control"} to department`}
                      >
                        <option value="" disabled>Select department</option>
                        {departments.map((department) => (
                          <option key={department.id} value={department.id}>
                            {department.name}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td className="scoping-td-scope">
                      <div className="scoping-table-td-toggle">
                        <Toggle
                          checked={control.isActive}
                          onChange={(next) => handleToggle(control, next)}
                        />
                        <span className="scoping-toggle-label">
                          {control.isActive ? "Enabled" : "Disabled"}
                        </span>
                      </div>
                    </td>
                    <td className="scoping-td-actions">
                      <Button
                        variant="secondary"
                        className="scoping-view-details"
                        onClick={() => setControlForDetails(control)}
                        aria-label={`View details for ${control.controlCode ?? "control"}`}
                      >
                        <img src={iconEye} alt="" aria-hidden="true" />
                        View Details
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination
            totalLabel="Project Controls"
            totalCount={filteredControls.length}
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

      <Drawer
        open={Boolean(controlForDetails)}
        onClose={() => setControlForDetails(null)}
        title="Control Details"
      >
        {controlForDetails && (
          <div className="scoping-details">
            <div className="scoping-details-heading">
              <span className="scoping-details-code">{controlForDetails.controlCode ?? "—"}</span>
              <h3>{controlForDetails.title ?? "Control"}</h3>
            </div>
            <p className="scoping-details-description">
              {controlForDetails.controlDescription || "No additional description is available."}
            </p>
            <dl className="scoping-details-list">
              <div><dt>Project</dt><dd>{selectedProject?.name ?? "—"}</dd></div>
              <div><dt>Framework</dt><dd>{controlForDetails.framework ?? "—"}</dd></div>
              <div><dt>Category</dt><dd>{controlForDetails.category ?? "—"}</dd></div>
              <div><dt>Policy</dt><dd>{controlForDetails.policyName ?? "—"}</dd></div>
              <div><dt>Department</dt><dd>{controlForDetails.assignedDeptName ?? "Not assigned"}</dd></div>
              <div><dt>Scope status</dt><dd>{controlForDetails.isActive ? "Enabled" : "Disabled"}</dd></div>
              <div><dt>Priority</dt><dd>{controlForDetails.priority ?? "—"}</dd></div>
              <div><dt>Due date</dt><dd>{controlForDetails.dueDate ?? "—"}</dd></div>
            </dl>
          </div>
        )}
      </Drawer>

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />
    </div>
  )
}

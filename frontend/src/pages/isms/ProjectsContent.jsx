ProjectsContent.jsx
import React, { useCallback, useEffect, useRef, useState } from "react"
import { Button } from "../../components/button/Button.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import { SearchableSelect } from "../../components/searchable-select/SearchableSelect.jsx"
import { CustomProjectModal } from "../../components/custom-project-modal/CustomProjectModal.jsx"
import iconPencil from "../../assets/icons/pencil.svg"
import { getOrganizationsPage } from "../../service/OrganizationApi.js"
import {
  getProjects,
  projectApi,
} from "../../service/projectApi.js"
import { templateApi } from "../../service/templateApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"
import "../../components/controls-table/controls-table.css"
import "./projects-content.css"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"

const PAGE_SIZE = 10
const PROJECT_STATUS_FILTERS = [
  { value: "ALL", label: "All" },
  { value: "ACTIVE", label: "Active" },
  { value: "INACTIVE", label: "Inactive" },
]

const EMPTY_FORM = {
  organizationId: "",
  templateId: "",
  name: "",
  status: "ACTIVE",
}

function getErrorMessage(error, fallback) {
  return error?.response?.data?.message ?? error?.message ?? fallback
}

function normalizeProjectStatus(status) {
  return String(status ?? "").toUpperCase() === "ACTIVE" ? "ACTIVE" : "INACTIVE"
}

function formatProjectDate(value) {
  if (!value) return "—"
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? "—"
    : date.toLocaleString(undefined, {
        dateStyle: "medium",
        timeStyle: "short",
      })
}

export function ProjectsContent() {
  const dialog = useDialog()
  const claims = getAuthClaims()
  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isOrgAdmin = hasAnyRole(claims, "ORG_ADMIN")
  const organizationId = claims.organizationId
  const canViewProjects = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN", "ORG_ADMIN")

  const [projects, setProjects] = useState([])
  const [organizations, setOrganizations] = useState([])
  const [organizationSearchQuery, setOrganizationSearchQuery] = useState("")
  const [templates, setTemplates] = useState([])
  const [assignmentOptionsLoaded, setAssignmentOptionsLoaded] = useState(false)
  const [organizationSearchLoading, setOrganizationSearchLoading] = useState(false)
  const [form, setForm] = useState(EMPTY_FORM)
  const [formOpen, setFormOpen] = useState(false)
  const [editingProject, setEditingProject] = useState(null)
  const [searchQuery, setSearchQuery] = useState("")
  const [searchTerm, setSearchTerm] = useState("")
  const [statusFilter, setStatusFilter] = useState("ALL")
  const [loading, setLoading] = useState(true)
  const [projectsLoadFailed, setProjectsLoadFailed] = useState(false)
  const [optionsLoading, setOptionsLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [page, setPage] = useState(1)
  const [totalPages, setTotalPages] = useState(1)
  const [totalProjects, setTotalProjects] = useState(0)
  const [errorMessage, setErrorMessage] = useState("")
  const [toastMessage, setToastMessage] = useState("")
  const [toastVisible, setToastVisible] = useState(false)
  const [customProjectModalOpen, setCustomProjectModalOpen] = useState(false)
  const projectRequestSequence = useRef(0)
  const organizationSearchSequence = useRef(0)
  const lastOrganizationSearch = useRef("")
  const [updatingProjectIds, setUpdatingProjectIds] = useState(() => new Set())

  const loadProjects = useCallback(async (pageNumber, query, status) => {
    const requestId = ++projectRequestSequence.current
    setLoading(true)
    setProjectsLoadFailed(false)
    setErrorMessage("")

    try {
      const response = await getProjects({
        page: pageNumber - 1,
        size: PAGE_SIZE,
        search: query,
        status,
      })
      if (requestId !== projectRequestSequence.current) return
      const content = Array.isArray(response) ? response : response.content ?? []
      const lastPage = Array.isArray(response)
        ? 1
        : Math.max(1, response.totalPages ?? 1)
      setTotalPages(lastPage)
      if (pageNumber > lastPage) {
        setPage(lastPage)
        return
      }
      setProjects(content)
      setTotalProjects(
        Array.isArray(response)
          ? response.length
          : response.totalElements ?? content.length
      )
    } catch (error) {
      if (requestId !== projectRequestSequence.current) return
      setProjectsLoadFailed(true)
      setErrorMessage(getErrorMessage(error, "Could not load projects."))
    } finally {
      if (requestId === projectRequestSequence.current) setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (canViewProjects) {
      loadProjects(page, searchTerm, statusFilter)
    } else {
      setLoading(false)
    }
  }, [canViewProjects, loadProjects, page, searchTerm, statusFilter])

  useEffect(() => {
    const timeoutId = window.setTimeout(() => {
      setPage(1)
      setSearchTerm(searchQuery.trim())
    }, 300)

    return () => window.clearTimeout(timeoutId)
  }, [searchQuery])

  const loadAssignmentOptions = async () => {
    setOptionsLoading(true)
    setErrorMessage("")
    try {
      const [organizationPage, templateList] = await Promise.all([
        getOrganizationsPage({ page: 0, size: 10, status: "ACTIVE" }),
        templateApi.getAllTemplates({ activeOnly: true }),
      ])
      setOrganizations(organizationPage.content ?? [])
      setTemplates(templateList)
      lastOrganizationSearch.current = ""
      setAssignmentOptionsLoaded(true)
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not load organization and template options."))
    } finally {
      setOptionsLoading(false)
    }
  }

  useEffect(() => {
    if (!formOpen || editingProject || !assignmentOptionsLoaded) return undefined

    const query = organizationSearchQuery.trim()
    if (query.toLocaleLowerCase() === lastOrganizationSearch.current.toLocaleLowerCase()) {
      setOrganizationSearchLoading(false)
      return undefined
    }

    const timeoutId = window.setTimeout(async () => {
      const requestId = ++organizationSearchSequence.current
      try {
        const result = await getOrganizationsPage({
          page: 0,
          size: 10,
          search: query,
          status: "ACTIVE",
        })
        if (requestId !== organizationSearchSequence.current) return
        setOrganizations(result.content ?? [])
        lastOrganizationSearch.current = query
      } catch (error) {
        if (requestId === organizationSearchSequence.current) {
          setErrorMessage(getErrorMessage(error, "Could not search organizations."))
        }
      } finally {
        if (requestId === organizationSearchSequence.current) {
          setOrganizationSearchLoading(false)
        }
      }
    }, 450)

    return () => {
      window.clearTimeout(timeoutId)
      organizationSearchSequence.current += 1
    }
  }, [assignmentOptionsLoaded, editingProject, formOpen, organizationSearchQuery])

  const openCreateForm = async () => {
    setEditingProject(null)
    setForm(EMPTY_FORM)
    setOrganizationSearchQuery("")
    setFormOpen(true)
    if (!assignmentOptionsLoaded) {
      await loadAssignmentOptions()
    }
  }

  const closeForm = () => {
    organizationSearchSequence.current += 1
    setOrganizationSearchLoading(false)
    setFormOpen(false)
    setEditingProject(null)
    setForm(EMPTY_FORM)
    setOrganizationSearchQuery("")
    setErrorMessage("")
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setErrorMessage("")

    if (
      !editingProject &&
      (!form.organizationId || !form.templateId)
    ) {
      setErrorMessage("Select an organization and an active project template.")
      return
    }

    setSaving(true)

    try {
      // Org-scoped v1 API: allot deep-clones the template’s controls into the project
      if (editingProject) {
        await projectApi.updateProject(editingProject.organizationId, editingProject.id, {
          name: form.name.trim(),
          status: form.status,
        })
        setToastMessage("Project updated.")
      } else {
        const savedProject = await projectApi.allotProject(Number(form.organizationId), {
          templateId: Number(form.templateId),
          name: form.name.trim(),
        })
        const count = savedProject?.totalControls
        setToastMessage(
          count != null ? `Project assigned with ${count} controls.` : "Project assigned."
        )
      }
      if (page === 1) {
        await loadProjects(1, searchTerm, statusFilter)
      } else {
        setPage(1)
      }

      setToastVisible(true)
      closeForm()
    } catch (error) {
      setErrorMessage(
        getErrorMessage(error, editingProject ? "Could not update the project." : "Could not assign the project.")
      )
    } finally {
      setSaving(false)
    }
  }

  const handleEdit = (project) => {
    setEditingProject(project)
    setForm({
      organizationId: String(project.organizationId ?? ""),
      templateId: project.templateId != null ? String(project.templateId) : "",
      name: project.name ?? "",
      status: normalizeProjectStatus(project.status),
    })
    setFormOpen(true)
    setErrorMessage("")
  }

  const handleProjectStatusChange = async (project, isActive) => {
    if (updatingProjectIds.has(project.id)) return

    const confirmed = await dialog.confirm({
      title: "Confirm project status change",
      message: isActive
        ? `Activate "${project.name}"?`
        : `Deactivate "${project.name}"? The project, controls, and evidence will be retained.`,
      actionLabel: "Confirm",
      cancelLabel: "Cancel",
    })
    if (!confirmed) return

    setUpdatingProjectIds((current) => new Set(current).add(project.id))
    setErrorMessage("")
    const nextStatus = isActive ? "ACTIVE" : "INACTIVE"
    try {
      await projectApi.updateProject(project.organizationId, project.id, {
        name: project.name,
        status: nextStatus,
      })
      if (statusFilter === "ALL" || statusFilter === nextStatus) {
        setProjects((current) =>
          current.map((item) =>
            item.id === project.id ? { ...item, status: nextStatus } : item
          )
        )
      } else {
        setProjects((current) => current.filter((item) => item.id !== project.id))
        setTotalProjects((current) => Math.max(0, current - 1))
      }
      setToastMessage(`Project ${nextStatus === "ACTIVE" ? "activated" : "deactivated"}.`)
      setToastVisible(true)
      await loadProjects(page, searchTerm, statusFilter)
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not update the project status."))
    } finally {
      setUpdatingProjectIds((current) => {
        const next = new Set(current)
        next.delete(project.id)
        return next
      })
    }
  }

  const organizationOptions = organizations.map((organization) => ({
    value: organization.id,
    label: organization.name,
  }))
  const templateOptions = templates.map((template) => ({
    value: template.id,
    label: `${template.name}${template.version ? ` (v${template.version})` : ""}`,
  }))

  if (!canViewProjects) {
    return (
      <div className="tsc-content projects-content">
        <div className="projects-error" role="alert">
          You do not have permission to view project assignments.
        </div>
      </div>
    )
  }

  return (
    <div className="tsc-content projects-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Projects</h2>
          {/* <p className="tsc-subtitle">
            {isPortalAdmin
              ? "Assign audit projects to organizations using active project templates."
              : "Projects assigned to your organization."}
          </p> */}
        </div>
        <div className="projects-header-actions">
          <div className="projects-search-form">
            <Searchbar
              placeholder="Search projects, organizations, templates, or creators..."
              value={searchQuery}
              onChange={setSearchQuery}
              ariaLabel="Search projects"
              maxLength={255}
            />
          </div>
          <label className="projects-status-filter">
            Status
            <select
              value={statusFilter}
              onChange={(event) => {
                setPage(1)
                setStatusFilter(event.target.value)
              }}
            >
              {PROJECT_STATUS_FILTERS.map((filter) => (
                <option key={filter.value} value={filter.value}>
                  {filter.label}
                </option>
              ))}
            </select>
          </label>
          {isOrgAdmin && organizationId && (
            <Button variant="primary" onClick={() => setCustomProjectModalOpen(true)}>
              Add Project
            </Button>
          )}
          {isPortalAdmin && !formOpen && (
            <Button
              variant="primary"
              className="btn--hover-lift"
              onClick={openCreateForm}
            >
              Assign Project
            </Button>
          )}
        </div>
      </div>

      {errorMessage && (
        <div className="projects-error" role="alert">
          <span>{errorMessage}</span>
          {projectsLoadFailed && (
            <Button
              variant="secondary"
              onClick={() => loadProjects(page, searchTerm, statusFilter)}
            >
              Retry
            </Button>
          )}
        </div>
      )}

      {loading && projects.length === 0 ? (
        <div className="projects-loading">
          <LoadingSpinner label="Loading projects..." size="large" />
        </div>
      ) : projects.length === 0 ? (
        <>
          <div className="isms-content-placeholder">
            {searchTerm
              ? "No projects match your search. Try another term."
              : statusFilter !== "ALL"
                ? `No ${statusFilter.toLowerCase()} projects.`
                : isPortalAdmin
                  ? "No projects yet. Assign a project to get started."
                  : "No projects have been assigned to your organization yet."}
          </div>
        </>
      ) : (
        <>
          {loading && (
            <div className="projects-refreshing" role="status">
              Updating projects...
            </div>
          )}
          <div className="projects-table-wrapper">
            <table
              className={`controls-table projects-table ${
                isPortalAdmin ? "projects-table--portal-admin" : ""
              }`}
            >
              <thead>
                <tr>
                  <th className="projects-table__project">Project</th>
                  {isPortalAdmin && (
                    <th className="projects-table__organization">Organization</th>
                  )}
                  <th className="projects-table__template">Template</th>
                  <th className="projects-table__status">Status</th>
                  <th className="projects-table__created-at">Created At</th>
                  {isPortalAdmin && (
                    <th className="projects-table__actions">Actions</th>
                  )}
                </tr>
              </thead>
              <tbody>
                {projects.map((project) => {
                  const status = normalizeProjectStatus(project.status)
                  const isActive = status === "ACTIVE"
                  const isUpdatingStatus = updatingProjectIds.has(project.id)

                  return (
                    <tr key={project.id}>
                      <td className="projects-table__project" data-label="Project">
                        <span className="projects-table__cell-text" title={project.name}>
                          {project.name}
                        </span>
                      </td>
                      {isPortalAdmin && (
                        <td className="projects-table__organization" data-label="Organization">
                          <span
                            className="projects-table__cell-text"
                            title={project.organizationName || "Organization unavailable"}
                          >
                            {project.organizationName || "Organization unavailable"}
                          </span>
                        </td>
                      )}
                      <td className="projects-table__template" data-label="Template">
                        <span
                          className="projects-table__cell-text"
                          title={project.templateName || "Template unavailable"}
                        >
                          {project.templateName || "Template unavailable"}
                        </span>
                      </td>
                      <td className="projects-table__status" data-label="Status">
                        <div className="projects-status-control" aria-busy={isUpdatingStatus}>
                          {isPortalAdmin && (
                            <Toggle
                              checked={isActive}
                              disabled={isUpdatingStatus}
                              onChange={(active) =>
                                handleProjectStatusChange(project, active)
                              }
                              ariaLabel={`${isActive ? "Deactivate" : "Activate"} ${project.name}`}
                            />
                          )}
                          <span
                            className={`projects-status-label ${
                              isUpdatingStatus
                                ? "projects-status-label--updating"
                                : isActive
                                  ? "projects-status-label--active"
                                  : "projects-status-label--inactive"
                            }`}
                          >
                            {isUpdatingStatus
                              ? "Updating..."
                              : isActive
                                ? "Active"
                                : "Inactive"}
                          </span>
                        </div>
                      </td>
                      <td className="projects-table__created-at" data-label="Created At">
                        <time
                          className="projects-table__cell-text"
                          dateTime={project.createdAt ?? undefined}
                          title={project.createdAt ?? ""}
                        >
                          {formatProjectDate(project.createdAt)}
                        </time>
                      </td>
                      {isPortalAdmin && (
                        <td className="projects-table__actions" data-label="Actions">
                          <div className="projects-row-actions">
                            <Button
                              variant="icon"
                              icon={iconPencil}
                              aria-label={`Edit ${project.name}`}
                              title="Edit project"
                              onClick={() => handleEdit(project)}
                            />
                          </div>
                        </td>
                      )}
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

{totalPages > 1 && (
            <Pagination
              totalLabel="Projects"
              totalCount={totalProjects}
              page={page}
              totalPages={totalPages}
              onPageChange={setPage}
            />
          )}
        </>
      )}

      <Drawer
        open={formOpen && isPortalAdmin}
        onClose={closeForm}
        title={editingProject ? "Edit Project" : "Assign Project"}
        panelClassName="projects-drawer--compact"
        footer={
          <>
            <Button variant="ghost" onClick={closeForm} disabled={saving}>
              Cancel
            </Button>
            <Button
              variant="primary"
              type="submit"
              form="project-assignment-form"
              disabled={optionsLoading || (!editingProject && !assignmentOptionsLoaded)}
              loading={saving}
            >
              {editingProject ? "Save changes" : "Assign project"}
            </Button>
          </>
        }
      >
        <form
          id="project-assignment-form"
          className="projects-form projects-form--drawer"
          onSubmit={handleSubmit}
        >
          <div className="projects-form-grid">
            {!editingProject && (
              <>
                <SearchableSelect
                  id="assign-project-organization"
                  label="Organization"
                  options={organizationOptions}
                  value={form.organizationId}
                  onChange={(value) =>
                    setForm((current) => ({ ...current, organizationId: value }))
                  }
                  onSearchChange={(query) => {
                    organizationSearchSequence.current += 1
                    const isCurrentSearch =
                      query.trim().toLocaleLowerCase() ===
                      lastOrganizationSearch.current.toLocaleLowerCase()
                    setOrganizationSearchLoading(!isCurrentSearch)
                    if (!isCurrentSearch) setOrganizations([])
                    setOrganizationSearchQuery(query)
                  }}
                  remoteSearch
                  loading={organizationSearchLoading}
                  disabled={optionsLoading}
                  required
                  placeholder="Search active organizations..."
                  emptyMessage="No active organizations found."
                />

                <SearchableSelect
                  id="assign-project-template"
                  label="Project template"
                  options={templateOptions}
                  value={form.templateId}
                  onChange={(value) =>
                    setForm((current) => ({ ...current, templateId: value }))
                  }
                  disabled={optionsLoading}
                  required
                  placeholder="Search active templates..."
                  emptyMessage="No active project templates found."
                />
              </>
            )}

            <label>
              Project Name
              <input
                required
                maxLength={255}
                value={form.name}
                onChange={(event) =>
                  setForm((current) => ({ ...current, name: event.target.value }))
                }
                placeholder="e.g. BluePeak SOC 2 FY2026"
              />
            </label>

            {editingProject && (
              <label>
                Project status
                <select
                  value={form.status}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, status: event.target.value }))
                  }
                >
                  <option value="ACTIVE">Active</option>
                  <option value="INACTIVE">Inactive</option>
                </select>
              </label>
            )}

            {editingProject && (
              <label>
                Created At
                <input
                  className="projects-readonly-field"
                  value={formatProjectDate(editingProject.createdAt)}
                  readOnly
                  aria-readonly="true"
                />
              </label>
            )}
          </div>

          {optionsLoading && (
            <div className="isms-content-placeholder">
              <LoadingSpinner label="Loading assignment options..." size="large" />
            </div>
          )}
        </form>
      </Drawer>

      <CustomProjectModal
        open={customProjectModalOpen}
        organizationId={organizationId}
        onClose={() => setCustomProjectModalOpen(false)}
        onSuccess={(created) => {
          setToastMessage(`Project "${created.name}" created.`)
          setToastVisible(true)
          setStatusFilter("ACTIVE")
          setSearchQuery("")
          setSearchTerm("")
          setPage(1)
          loadProjects(1, "", "ACTIVE")
        }}
      />

      <Toast
        message={toastMessage}
        visible={toastVisible}
        onClose={() => setToastVisible(false)}
      />
    </div>
  )
}
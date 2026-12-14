import React, { useCallback, useEffect, useState } from "react"
import { Button } from "../../components/button/Button.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { CustomProjectModal } from "../../components/custom-project-modal/CustomProjectModal.jsx"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import { getOrganizations } from "../../service/OrganizationApi.js"
import {
  getProjects,
  projectApi,
} from "../../service/projectApi.js"
import { templateApi } from "../../service/templateApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"
import "./projects-content.css"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"

const PAGE_SIZE = 20
const PROJECT_STATUS_FILTERS = [
  { value: "ACTIVE", label: "Active" },
  { value: "INACTIVE", label: "Inactive" },
  { value: "ALL", label: "All" },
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
  const [form, setForm] = useState(EMPTY_FORM)
  const [formOpen, setFormOpen] = useState(false)
  const [editingProject, setEditingProject] = useState(null)
  const [searchQuery, setSearchQuery] = useState("")
  const [searchTerm, setSearchTerm] = useState("")
  const [statusFilter, setStatusFilter] = useState("ACTIVE")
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
  const filteredOrganizations = organizations.filter((organization) =>
    String(organization.name ?? organization.organization?.name ?? "")
      .toLowerCase()
      .includes(organizationSearchQuery.trim().toLowerCase())
  )

  const loadProjects = useCallback(async (pageNumber, query, status) => {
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
      const content = Array.isArray(response) ? response : response.content ?? []
      setProjects(content)
      setTotalPages(Array.isArray(response) ? 1 : Math.max(1, response.totalPages ?? 1))
      setTotalProjects(
        Array.isArray(response)
          ? response.length
          : response.totalElements ?? content.length
      )
    } catch (error) {
      setProjectsLoadFailed(true)
      setErrorMessage(getErrorMessage(error, "Could not load projects."))
    } finally {
      setLoading(false)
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
        getOrganizations({ page: 0, size: 10000, status: "ALL" }),
        templateApi.getAllTemplates({ activeOnly: true }),
      ])
      setOrganizations(organizationPage.content)
      setTemplates(templateList)
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not load organization and template options."))
    } finally {
      setOptionsLoading(false)
    }
  }

  const openCreateForm = async () => {
    setEditingProject(null)
    setForm(EMPTY_FORM)
    setOrganizationSearchQuery("")
    setFormOpen(true)
    if (organizations.length === 0 || templates.length === 0) {
      await loadAssignmentOptions()
    }
  }

  const closeForm = () => {
    setFormOpen(false)
    setEditingProject(null)
    setForm(EMPTY_FORM)
    setOrganizationSearchQuery("")
    setErrorMessage("")
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setErrorMessage("")

    setSaving(true)

    try {
      // Org-scoped v1 API: allot deep-clones the template's controls into the project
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
      status: project.status ?? "ACTIVE",
    })
    setFormOpen(true)
    setErrorMessage("")
  }

  const handleDelete = async (project) => {
    const confirmed = await dialog.confirm({
      title: "Archive project?",
      message: `Archive "${project.name}"? Its controls and evidence will be kept.`,
      actionLabel: "Archive",
      cancelLabel: "Cancel",
    })
    if (!confirmed) return

    setErrorMessage("")
    try {
      // Soft delete: status becomes ARCHIVED, nothing is removed
      await projectApi.archiveProject(project.organizationId, project.id)
      setToastMessage("Project archived.")
      setToastVisible(true)
      await loadProjects(page, searchTerm, statusFilter)
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not delete the project."))
    }
  }

  const statusTabs = (
    <div className="projects-status-tabs" role="tablist" aria-label="Filter projects by status">
      {PROJECT_STATUS_FILTERS.map((filter) => (
        <button
          key={filter.value}
          type="button"
          role="tab"
          aria-selected={statusFilter === filter.value}
          className={`projects-status-tab ${
            statusFilter === filter.value ? "projects-status-tab--active" : ""
          }`}
          onClick={() => {
            setPage(1)
            setStatusFilter(filter.value)
          }}
        >
          {filter.label}
        </button>
      ))}
    </div>
  )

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

      {loading ? (
        <div className="projects-loading">
          <LoadingSpinner label="Loading projects..." size="large" />
        </div>
      ) : projectsLoadFailed ? (
        null
      ) : projects.length === 0 ? (
        <>
          {statusTabs}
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
          {statusTabs}
          <div className="projects-table-wrapper">
            <table
              className={`controls-table projects-table ${
                isPortalAdmin ? "projects-table--portal-admin" : ""
              }`}
            >
              <thead>
                <tr>
                  <th className="projects-table__project">Project</th>
                  <th className="projects-table__organization">Organization</th>
                  <th className="projects-table__template">Template</th>
                  <th className="projects-table__status">Status</th>
                  <th className="projects-table__created-by">Created By</th>
                  {isPortalAdmin && (
                    <th className="projects-table__actions">Actions</th>
                  )}
                </tr>
              </thead>
              <tbody>
                {projects.map((project) => (
                  <tr key={project.id}>
                    <td className="projects-table__project" data-label="Project">
                      <span className="projects-table__cell-text" title={project.name}>
                        {project.name}
                      </span>
                    </td>
                    <td className="projects-table__organization" data-label="Organization">
                      <span
                        className="projects-table__cell-text"
                        title={project.organizationName || project.organizationId}
                      >
                        {project.organizationName || project.organizationId}
                      </span>
                    </td>
                    <td className="projects-table__template" data-label="Template">
                      <span
                        className="projects-table__cell-text"
                        title={project.templateName || project.templateId}
                      >
                        {project.templateName || project.templateId}
                      </span>
                    </td>
                    <td className="projects-table__status" data-label="Status">
                      <span className="projects-table__cell-text" title={project.status}>
                        {project.status}
                      </span>
                    </td>
                    <td className="projects-table__created-by" data-label="Created By">
                      <span
                        className="projects-table__cell-text"
                        title={project.createdByUserName || project.createdByUserId}
                      >
                        {project.createdByUserName || project.createdByUserId}
                      </span>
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
                          <Button
                            variant="icon"
                            icon={iconTrash}
                            aria-label={`Archive ${project.name}`}
                            title="Archive project"
                            onClick={() => handleDelete(project)}
                          />
                        </div>
                      </td>
                    )}
                  </tr>
                ))}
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
        panelClassName="drawer-panel--wide"
        footer={
          <>
            <Button variant="ghost" onClick={closeForm} disabled={saving}>
              Cancel
            </Button>
            <Button
              variant="primary"
              type="submit"
              form="project-assignment-form"
              disabled={optionsLoading}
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
                <label>
                  Search organizations
                  <input
                    type="search"
                    value={organizationSearchQuery}
                    onChange={(event) => setOrganizationSearchQuery(event.target.value)}
                    placeholder="Type an organization name..."
                    disabled={optionsLoading}
                    aria-label="Search organizations for project assignment"
                  />
                </label>

                <label>
                  Organization
                  <select
                    required
                    value={form.organizationId}
                    disabled={optionsLoading}
                    onChange={(event) =>
                      setForm((current) => ({
                        ...current,
                        organizationId: event.target.value,
                      }))
                    }
                  >
                    <option value="">Select an organization</option>
                    {filteredOrganizations.map((organization) => (
                      <option key={organization.id} value={organization.id}>
                        {organization.name ?? organization.organization?.name}
                      </option>
                    ))}
                  </select>
                  {filteredOrganizations.length === 0 && organizationSearchQuery.trim() && (
                    <small role="status">No organizations match your search.</small>
                  )}
                </label>

                <label>
                  Project template
                  <select
                    required
                    value={form.templateId}
                    disabled={optionsLoading}
                    onChange={(event) =>
                      setForm((current) => ({
                        ...current,
                        templateId: event.target.value,
                      }))
                    }
                  >
                    <option value="">Select a template</option>
                    {templates.map((template) => (
                      <option key={template.id} value={template.id}>
                        {template.name} (v{template.version})
                      </option>
                    ))}
                  </select>
                </label>
              </>
            )}

            <label>
              Project name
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
                  <option value="SUSPENDED">Suspended</option>
                  <option value="ARCHIVED">Archived</option>
                </select>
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

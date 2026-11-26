import React, { useCallback, useEffect, useState } from "react"
import { useSelector } from "react-redux"
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import { getOrganizations } from "../../service/OrganizationApi.js"
import {
  createProject,
  deleteProject,
  getProjects,
  updateProject,
} from "../../service/projectApi.js"
import { getAllProjectTemplates } from "../../service/projectTemplateApi.js"
import "./projects-content.css"

const PAGE_SIZE = 20
const ORGANIZATION_OPTIONS_PAGE_SIZE = 20
const EMPTY_FORM = {
  organizationId: "",
  templateId: "",
  name: "",
  status: "ACTIVE",
}

function getErrorMessage(error, fallback) {
  return error?.response?.data?.message ?? error?.message ?? fallback
}

function getRoleName(role) {
  if (typeof role === "string") {
    return role.trim().toUpperCase().replace(/^ROLE_/, "")
  }

  return String(role?.roleName ?? role?.name ?? role?.authority ?? "")
    .trim()
    .toUpperCase()
    .replace(/^ROLE_/, "")
}

export function ProjectsContent() {
  const userState = useSelector((state) => state.user || {})
  const userObj = userState.userObj
  const currentUserId =
    userObj?.userId ??
    userObj?.data?.userId ??
    userObj?.user?.userId ??
    userObj?.data?.user?.userId
  const role = getRoleName(
    userState.role ??
      userObj?.role ??
      userObj?.data?.role
  )
  const isPortalAdmin = role === "PORTAL_ADMIN" || role === "ADMIN"
  const canViewProjects = isPortalAdmin || role === "ORG_ADMIN"

  const [projects, setProjects] = useState([])
  const [organizations, setOrganizations] = useState([])
  const [organizationSearch, setOrganizationSearch] = useState("")
  const [organizationOptionsSearch, setOrganizationOptionsSearch] = useState("")
  const [organizationOptionsPage, setOrganizationOptionsPage] = useState(0)
  const [organizationOptionsTotalPages, setOrganizationOptionsTotalPages] = useState(1)
  const [organizationOptionsTotal, setOrganizationOptionsTotal] = useState(0)
  const [templates, setTemplates] = useState([])
  const [form, setForm] = useState(EMPTY_FORM)
  const [formOpen, setFormOpen] = useState(false)
  const [editingProject, setEditingProject] = useState(null)
  const [loading, setLoading] = useState(true)
  const [optionsLoading, setOptionsLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [page, setPage] = useState(1)
  const [totalPages, setTotalPages] = useState(1)
  const [totalProjects, setTotalProjects] = useState(0)
  const [errorMessage, setErrorMessage] = useState("")
  const [toastMessage, setToastMessage] = useState("")
  const [toastVisible, setToastVisible] = useState(false)

  const loadProjects = useCallback(async (pageNumber) => {
    setLoading(true)
    setErrorMessage("")

    try {
      const response = await getProjects({
        page: pageNumber - 1,
        size: PAGE_SIZE,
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
      setErrorMessage(getErrorMessage(error, "Could not load projects."))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (canViewProjects) {
      loadProjects(page)
    } else {
      setLoading(false)
    }
  }, [canViewProjects, loadProjects, page])

  const loadAssignmentOptions = async () => {
    setOptionsLoading(true)
    setErrorMessage("")
    try {
      const [organizationPage, templateList] = await Promise.all([
        getOrganizations({
          page: 0,
          size: ORGANIZATION_OPTIONS_PAGE_SIZE,
          status: "ALL",
        }),
        getAllProjectTemplates(),
      ])
      setOrganizations(organizationPage.content)
      setOrganizationOptionsPage(organizationPage.page)
      setOrganizationOptionsTotalPages(organizationPage.totalPages)
      setOrganizationOptionsTotal(organizationPage.totalElements)
      setTemplates((templateList ?? []).filter((template) => template.isActive !== false))
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not load organization and template options."))
    } finally {
      setOptionsLoading(false)
    }
  }

  const loadOrganizationOptions = async ({
    pageNumber,
    search = organizationOptionsSearch,
    append = false,
  }) => {
    setOptionsLoading(true)
    setErrorMessage("")
    try {
      const result = await getOrganizations({
        page: pageNumber,
        size: ORGANIZATION_OPTIONS_PAGE_SIZE,
        search,
        status: "ALL",
      })
      if (!append && pageNumber === 0) {
        setOrganizationOptionsSearch(search)
      }
      setOrganizations((current) => {
        const options = append ? [...current, ...result.content] : result.content
        return Array.from(
          new Map(options.map((organization) => [organization.id, organization])).values()
        )
      })
      setOrganizationOptionsPage(result.page)
      setOrganizationOptionsTotalPages(result.totalPages)
      setOrganizationOptionsTotal(result.totalElements)
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not load organizations."))
    } finally {
      setOptionsLoading(false)
    }
  }

  const searchOrganizationOptions = () => {
    const search = organizationSearch.trim()
    setForm((current) => ({ ...current, organizationId: "" }))
    return loadOrganizationOptions({
      pageNumber: 0,
      search,
    })
  }

  const openCreateForm = async () => {
    setEditingProject(null)
    setForm(EMPTY_FORM)
    setOrganizationSearch("")
    setOrganizationOptionsSearch("")
    setFormOpen(true)
    await loadAssignmentOptions()
  }

  const closeForm = () => {
    setFormOpen(false)
    setEditingProject(null)
    setForm(EMPTY_FORM)
    setErrorMessage("")
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setErrorMessage("")

    if (
      !editingProject &&
      (!Number.isSafeInteger(Number(currentUserId)) || Number(currentUserId) <= 0)
    ) {
      setErrorMessage("Your user ID was not found. Sign in again before assigning a project.")
      return
    }

    setSaving(true)

    try {
      if (editingProject) {
        const savedProject = await updateProject(editingProject.id, {
          name: form.name.trim(),
          status: form.status,
        })
        setProjects((current) =>
          current.map((project) =>
            project.id === savedProject.id ? savedProject : project
          )
        )
        setToastMessage("Project updated.")
      } else {
        const savedProject = await createProject({
          organizationId: Number(form.organizationId),
          templateId: Number(form.templateId),
          name: form.name.trim(),
          status: "ACTIVE",
          createdByUserId: Number(currentUserId),
        })
        setToastMessage("Project assigned.")
        if (page === 1) {
          setProjects((current) =>
            [savedProject, ...current.filter((project) => project.id !== savedProject.id)]
              .slice(0, PAGE_SIZE)
          )
          setTotalProjects((current) => current + 1)
        } else {
          setPage(1)
        }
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
      organizationId: String(project.organizationId),
      templateId: String(project.templateId),
      name: project.name,
      status: project.status,
    })
    setFormOpen(true)
    setErrorMessage("")
  }

  const handleDelete = async (project) => {
    if (!window.confirm(`Delete "${project.name}"? This cannot be undone.`)) return

    setErrorMessage("")
    try {
      await deleteProject(project.id)
      setToastMessage("Project deleted.")
      setToastVisible(true)
      await loadProjects(page)
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not delete the project."))
    }
  }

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
          <p className="tsc-subtitle">
            {isPortalAdmin
              ? "Assign audit projects to organizations using active project templates."
              : "Projects assigned to your organization."}
          </p>
        </div>
        {isPortalAdmin && !formOpen && (
          <Button variant="primary" onClick={openCreateForm}>
            Assign Project
          </Button>
        )}
      </div>

      {errorMessage && (
        <div className="projects-error" role="alert">
          {errorMessage}
        </div>
      )}

      {loading ? (
        <div className="projects-loading">
          <LoadingSpinner label="Loading projects..." size="large" />
        </div>
      ) : projects.length === 0 ? (
        <div className="isms-content-placeholder">
          {isPortalAdmin
            ? "No projects yet. Assign a project to get started."
            : "No projects have been assigned to your organization yet."}
        </div>
      ) : (
        <>
          <div className="projects-table-wrapper">
            <table className="controls-table">
              <thead>
                <tr>
                  <th>Project</th>
                  <th>Organization</th>
                  <th>Template</th>
                  <th>Status</th>
                  <th>Created By</th>
                  {isPortalAdmin && <th>Actions</th>}
                </tr>
              </thead>
              <tbody>
                {projects.map((project) => (
                  <tr key={project.id}>
                    <td>{project.name}</td>
                    <td>{project.organizationName || project.organizationId}</td>
                    <td>{project.templateName || project.templateId}</td>
                    <td>{project.status}</td>
                    <td>{project.createdByUserName || project.createdByUserId}</td>
                    {isPortalAdmin && (
                      <td className="projects-row-actions">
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
                          aria-label={`Delete ${project.name}`}
                          title="Delete project"
                          onClick={() => handleDelete(project)}
                        />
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
                <div className="projects-organization-options">
                  <label>
                    Search organizations
                    <input
                      type="search"
                      value={organizationSearch}
                      disabled={optionsLoading}
                      onChange={(event) => setOrganizationSearch(event.target.value)}
                      onKeyDown={(event) => {
                        if (event.key === "Enter") {
                          event.preventDefault()
                          searchOrganizationOptions()
                        }
                      }}
                    />
                  </label>
                  <Button
                    variant="secondary"
                    disabled={optionsLoading}
                    loading={optionsLoading}
                    onClick={searchOrganizationOptions}
                  >
                    Search
                  </Button>
                </div>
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
                    {organizations.map((organization) => (
                      <option key={organization.id} value={organization.id}>
                        {organization.name}
                      </option>
                    ))}
                  </select>
                </label>
                <div className="projects-organization-options-meta">
                  <span>
                    Showing {organizations.length} of {organizationOptionsTotal} organizations
                  </span>
                  {organizationOptionsPage + 1 < organizationOptionsTotalPages && (
                    <Button
                      variant="secondary"
                      disabled={
                        optionsLoading ||
                        organizationSearch.trim() !== organizationOptionsSearch
                      }
                      loading={optionsLoading}
                      onClick={() => loadOrganizationOptions({
                        pageNumber: organizationOptionsPage + 1,
                        append: true,
                      })}
                    >
                      Load more
                    </Button>
                  )}
                </div>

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
                  <option value="INACTIVE">Inactive</option>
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

      <Toast
        message={toastMessage}
        visible={toastVisible}
        onClose={() => setToastVisible(false)}
      />
    </div>
  )
}

import React, { useEffect, useState } from "react"
import { useSelector } from "react-redux"
import { Button } from "../../components/button/Button.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { getOrganizations } from "../../service/OrganizationApi.js"
import {
  createProject,
  deleteProject,
  getProjects,
  updateProject,
} from "../../service/projectApi.js"
import { getAllProjectTemplates } from "../../service/projectTemplateApi.js"
import "./projects-content.css"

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
  const userObj = useSelector((state) => state.user?.userObj)
  const currentUserId =
    userObj?.userId ??
    userObj?.data?.userId ??
    userObj?.user?.userId ??
    userObj?.data?.user?.userId
  const [projects, setProjects] = useState([])
  const [organizations, setOrganizations] = useState([])
  const [templates, setTemplates] = useState([])
  const [form, setForm] = useState(EMPTY_FORM)
  const [editingProject, setEditingProject] = useState(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [errorMessage, setErrorMessage] = useState("")
  const [toastMessage, setToastMessage] = useState("")
  const [toastVisible, setToastVisible] = useState(false)

  useEffect(() => {
    let cancelled = false

    async function loadPageData() {
      setLoading(true)
      setErrorMessage("")

      try {
        const [projectList, organizationPage, templateList] = await Promise.all([
          getProjects(),
          getOrganizations({ page: 0, size: 1000, status: "ALL" }),
          getAllProjectTemplates(),
        ])

        if (cancelled) return

        setProjects(projectList)
        setOrganizations(organizationPage.content)
        setTemplates(templateList)

        const userOrganizationId =
          userObj?.organizationId ?? userObj?.data?.organizationId
        if (userOrganizationId != null) {
          setForm((current) => ({
            ...current,
            organizationId: current.organizationId || String(userOrganizationId),
          }))
        }
      } catch (error) {
        if (!cancelled) {
          setErrorMessage(getErrorMessage(error, "Could not load projects."))
        }
      } finally {
        if (!cancelled) setLoading(false)
      }
    }

    loadPageData()
    return () => {
      cancelled = true
    }
  }, [userObj])

  const resetForm = () => {
    setForm(EMPTY_FORM)
    setEditingProject(null)
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setErrorMessage("")

    const creatorUserId =
      editingProject?.createdByUserId ?? currentUserId

    if (!Number.isSafeInteger(Number(creatorUserId)) || Number(creatorUserId) <= 0) {
      setErrorMessage("A valid user ID was not found. Sign in again before saving a project.")
      return
    }

    const payload = {
      organizationId: Number(form.organizationId),
      templateId: Number(form.templateId),
      name: form.name.trim(),
      status: form.status,
      createdByUserId: Number(creatorUserId),
    }

    setSaving(true)
    try {
      const savedProject = editingProject
        ? await updateProject(editingProject.id, payload)
        : await createProject(payload)

      setProjects((current) =>
        editingProject
          ? current.map((project) =>
              project.id === savedProject.id ? savedProject : project
            )
          : [savedProject, ...current]
      )
      setToastMessage(editingProject ? "Project updated." : "Project created.")
      setToastVisible(true)
      resetForm()
    } catch (error) {
      setErrorMessage(
        getErrorMessage(error, "Could not save the project. Check the selected IDs and try again.")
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
    setErrorMessage("")
  }

  const handleDelete = async (project) => {
    if (!window.confirm(`Delete "${project.name}"? This cannot be undone.`)) return

    setErrorMessage("")
    try {
      await deleteProject(project.id)
      setProjects((current) =>
        current.filter((item) => item.id !== project.id)
      )
      if (editingProject?.id === project.id) resetForm()
      setToastMessage("Project deleted.")
      setToastVisible(true)
    } catch (error) {
      setErrorMessage(getErrorMessage(error, "Could not delete the project."))
    }
  }

  return (
    <div className="tsc-content projects-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Projects</h2>
          <p className="tsc-subtitle">
            Create and manage projects linked to an organization and project template.
          </p>
        </div>
      </div>

      <form className="projects-form" onSubmit={handleSubmit}>
        <h3>{editingProject ? "Edit project" : "Create project"}</h3>
        <div className="projects-form-grid">
          <label>
            Organization
            <select
              required
              value={form.organizationId}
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
                  {organization.name} (ID: {organization.id})
                </option>
              ))}
            </select>
          </label>

          <label>
            Project template
            <select
              required
              value={form.templateId}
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
                  {template.name} (ID: {template.id})
                </option>
              ))}
            </select>
          </label>

          <label>
            Project name
            <input
              required
              maxLength={255}
              value={form.name}
              onChange={(event) =>
                setForm((current) => ({ ...current, name: event.target.value }))
              }
              placeholder="e.g. Quarterly ISMS Review"
            />
          </label>

          <label>
            Status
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
        </div>

        <div className="projects-form-actions">
          <Button variant="primary" type="submit" disabled={saving}>
            {saving ? "Saving..." : editingProject ? "Save changes" : "Create project"}
          </Button>
          {editingProject && (
            <Button variant="ghost" onClick={resetForm} disabled={saving}>
              Cancel
            </Button>
          )}
        </div>
      </form>

      {errorMessage && (
        <div className="projects-error" role="alert">
          {errorMessage}
        </div>
      )}

      {loading ? (
        <div className="isms-content-placeholder">Loading projects...</div>
      ) : projects.length === 0 ? (
        <div className="isms-content-placeholder">No projects yet. Create one above.</div>
      ) : (
        <div className="projects-table-wrapper">
          <table className="controls-table">
            <thead>
              <tr>
                <th>Project</th>
                <th>Organization</th>
                <th>Template</th>
                <th>Status</th>
                <th>Created By</th>
                <th>Actions</th>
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
                  <td className="projects-row-actions">
                    <Button variant="ghost" onClick={() => handleEdit(project)}>
                      Edit
                    </Button>
                    <Button
                      variant="danger"
                      onClick={() => handleDelete(project)}
                    >
                      Delete
                    </Button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Toast
        message={toastMessage}
        visible={toastVisible}
        onClose={() => setToastVisible(false)}
      />
    </div>
  )
}

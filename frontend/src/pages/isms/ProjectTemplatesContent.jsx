import React, { useState, useEffect, useCallback } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./project-templates-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { CreateProjectTemplateDrawer } from "../../components/create-project-template-drawer/CreateProjectTemplateDrawer.jsx"
import {
  getTemplates,
  createTemplate,
  deleteTemplate,
  toggleTemplateStatus,
} from "../../service/templateApi.js"

const PAGE_SIZE = 10

export function ProjectTemplatesContent() {
  const [templates, setTemplates] = useState([])
  const [loading, setLoading] = useState(false)
  const [searchQuery, setSearchQuery] = useState("")
  const [page, setPage] = useState(1)
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
  const [toastType, setToastType] = useState("success")

  const showToast = (message, type = "success") => {
    setToastMessage(message)
    setToastType(type)
    setToastVisible(true)
  }

  const loadTemplates = useCallback(async () => {
    setLoading(true)
    try {
      const data = await getTemplates()
      setTemplates(Array.isArray(data) ? data : [])
    } catch (err) {
      console.error("Failed to load templates:", err)
      showToast(err.response?.data?.message || "Failed to load project templates", "error")
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    loadTemplates()
  }, [loadTemplates])

  // Filter templates based on search query
  const filteredTemplates = templates.filter(
    (template) =>
      template.name?.toLowerCase().includes(searchQuery.toLowerCase()) ||
      template.framework?.toLowerCase().includes(searchQuery.toLowerCase())
  )

  const totalPages = Math.max(1, Math.ceil(filteredTemplates.length / PAGE_SIZE))
  const paginatedTemplates = filteredTemplates.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  const handleCreateTemplate = async (templateData) => {
    try {
      await createTemplate(templateData)
      showToast("Project Template created successfully!", "success")
      setCreateModalOpen(false)
      loadTemplates()
    } catch (err) {
      console.error("Failed to create template:", err)
      showToast(err.response?.data?.message || "Failed to create project template", "error")
      throw err
    }
  }

  const handleDeleteTemplate = async (templateId) => {
    if (!window.confirm("Are you sure you want to deactivate this project template?")) return
    try {
      await deleteTemplate(templateId, "Deactivated by Portal Admin")
      showToast("Project Template deactivated successfully!", "success")
      loadTemplates()
    } catch (err) {
      console.error("Failed to delete template:", err)
      showToast(err.response?.data?.message || "Failed to delete project template", "error")
    }
  }

  const handleToggleStatus = async (templateId) => {
    try {
      await toggleTemplateStatus(templateId)
      showToast("Template status updated!", "success")
      loadTemplates()
    } catch (err) {
      console.error("Failed to toggle template status:", err)
      showToast(err.response?.data?.message || "Failed to update template status", "error")
    }
  }

  return (
    <div className="tsc-content project-templates">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Project Templates</h2>
        </div>
        <div className="tsc-header-actions">
          <Searchbar
            placeholder="Search templates by name or framework..."
            value={searchQuery}
            onChange={(value) => {
              setSearchQuery(value)
              setPage(1)
            }}
            aria-label="Search Project Templates"
          />
          <Button variant="primary" onClick={() => setCreateModalOpen(true)}>
            Add Project Template
          </Button>
        </div>
      </div>

      {loading ? (
        <div className="isms-content-placeholder">Loading project templates...</div>
      ) : paginatedTemplates.length === 0 ? (
        <div className="isms-content-placeholder">
          {searchQuery
            ? "No templates match your search. Try adjusting your filters."
            : "No project templates yet. Create one to get started!"}
        </div>
      ) : (
        <>
          <div className="templates-table-wrapper">
            <table className="controls-table">
              <thead>
                <tr>
                  <th>Template Name</th>
                  <th>Framework</th>
                  <th>Version</th>
                  <th>Controls</th>
                  <th>Status</th>
                  <th>Created Date</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {paginatedTemplates.map((template) => {
                  const frameworkKey = (template.framework || "").toLowerCase().replace(/[^a-z0-9]/g, "_")
                  const createdDate = template.createdAt
                    ? new Date(template.createdAt).toLocaleDateString()
                    : "—"

                  return (
                    <tr key={template.id}>
                      <td className="template-name">{template.name}</td>
                      <td>
                        <span className={`framework-badge ${frameworkKey}`}>
                          {template.framework}
                        </span>
                      </td>
                      <td className="template-version">{template.version || "—"}</td>
                      <td className="control-count">{template.controlCount ?? 0}</td>
                      <td>
                        <button
                          type="button"
                          className={`status-badge ${template.isActive ? "active" : "inactive"}`}
                          style={{ cursor: "pointer", border: "none" }}
                          title="Click to toggle active status"
                          onClick={() => handleToggleStatus(template.id)}
                        >
                          {template.isActive ? "Active" : "Inactive"}
                        </button>
                      </td>
                      <td className="template-date">{createdDate}</td>
                      <td className="template-actions">
                        <button
                          className="action-btn delete-btn"
                          title="Deactivate template"
                          onClick={() => handleDeleteTemplate(template.id)}
                        >
                          🗑️
                        </button>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          <Pagination
            currentPage={page}
            totalPages={totalPages}
            onPageChange={setPage}
            pageSize={PAGE_SIZE}
            totalItems={filteredTemplates.length}
          />
        </>
      )}

      {createModalOpen && (
        <CreateProjectTemplateDrawer
          open={createModalOpen}
          onClose={() => setCreateModalOpen(false)}
          onSubmit={handleCreateTemplate}
        />
      )}

      {toastVisible && (
        <Toast
          message={toastMessage}
          type={toastType}
          onClose={() => setToastVisible(false)}
        />
      )}
    </div>
  )
}

import React, { useState, useEffect, useCallback } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./project-templates-content.css"
import { Button } from "../../components/button/Button.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import { CreateProjectTemplateDrawer } from "../../components/create-project-template-drawer/CreateProjectTemplateDrawer.jsx"
import { templateApi } from "../../service/templateApi.js"
import { getApiErrorMessage } from "../../utils/apiError.js"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import iconPencil from "../../assets/icons/pencil.svg"

const PAGE_SIZE = 10

export function ProjectTemplatesContent() {
  const dialog = useDialog()
  const [templates, setTemplates] = useState([])
  const [loading, setLoading] = useState(true)
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("all")
  const [page, setPage] = useState(1)
  const [createModalOpen, setCreateModalOpen] = useState(false)
  // Template detail being viewed/edited (null = drawer in create mode)
  const [editingTemplate, setEditingTemplate] = useState(null)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
  const [toastType, setToastType] = useState("success")
  const [statusChangingId, setStatusChangingId] = useState(null)

  const showToast = (msg, type = "success") => {
    setToastMessage(msg)
    setToastType(type)
    setToastVisible(true)
  }

  const loadTemplates = useCallback(async () => {
    setLoading(true)
    try {
      const list = await templateApi.getAllTemplates()
      setTemplates(Array.isArray(list) ? list : [])
    } catch (err) {
      console.error("Failed to fetch project templates:", err)
      setTemplates([])
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    loadTemplates()
  }, [loadTemplates])

  // Filter templates based on search query
  const normalizedSearch = searchQuery.trim().toLowerCase()
  const filteredTemplates = templates.filter((template) => {
    const matchesSearch =
      (template.name || "").toLowerCase().includes(normalizedSearch) ||
      (template.framework || "").toLowerCase().includes(normalizedSearch)
    const matchesStatus =
      statusFilter === "all" ||
      (statusFilter === "active" ? template.isActive === true : template.isActive !== true)
    return matchesSearch && matchesStatus
  })

  const totalPages = Math.max(1, Math.ceil(filteredTemplates.length / PAGE_SIZE))
  const paginatedTemplates = filteredTemplates.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  const closeDrawer = () => {
    setCreateModalOpen(false)
    setEditingTemplate(null)
  }

  const openEdit = async (templateId) => {
    try {
      setEditingTemplate(await templateApi.getTemplateById(templateId))
      setCreateModalOpen(true)
    } catch (err) {
      console.error("Failed to load template:", err)
      showToast(getApiErrorMessage(err, "Failed to load project template"), "error")
    }
  }

  // Drawer stays open (keeping the user's input) when the save fails
  const handleSaveTemplate = async (templateData) => {
    try {
      if (editingTemplate) {
        const updated = await templateApi.updateTemplate(editingTemplate.id, templateData)
        setTemplates((prev) => prev.map((t) => (t.id === updated.id ? updated : t)))
        showToast(`Project Template "${updated.name}" updated (${updated.controlCount} controls)`)
      } else {
        const created = await templateApi.createTemplate(templateData)
        setTemplates((prev) => [created, ...prev])
        showToast(`Project Template "${created.name}" created with ${created.controlCount} controls`)
      }
      setPage(1)
      closeDrawer()
    } catch (err) {
      console.error("Failed to save template:", err)
      showToast(getApiErrorMessage(err, "Failed to save project template"), "error")
    }
  }

  const handleToggleStatus = async (template) => {
    const nextIsActive = !template.isActive
    const action = nextIsActive ? "activate" : "deactivate"
    const confirmed = await dialog.confirm({
      title: `Confirm template ${action}`,
      message: `Are you sure you want to ${action} "${template.name}"?`,
      actionLabel: nextIsActive ? "Activate" : "Deactivate",
    })
    if (!confirmed) return

    setStatusChangingId(template.id)
    try {
      const updated = await templateApi.toggleTemplateStatus(template.id)
      setTemplates((prev) => prev.map((t) => (t.id === template.id ? updated : t)))
      setPage(1)
      showToast(`Template "${updated.name}" is now ${updated.isActive ? "Active" : "Inactive"}`)
    } catch (err) {
      console.error("Failed to toggle template status:", err)
      showToast(getApiErrorMessage(err, `Failed to ${action} project template`), "error")
    } finally {
      setStatusChangingId(null)
    }
  }

  return (
    <div className="tsc-content project-templates">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Project Templates</h2>
        </div>
        <div className="tsc-header-actions catalog-status-toolbar">
          <Searchbar
            placeholder="Search templates by name or framework..."
            value={searchQuery}
            onChange={(value) => {
              setSearchQuery(value)
              setPage(1)
            }}
            aria-label="Search Project Templates"
          />
          <select
            className="controls-status-filter"
            value={statusFilter}
            onChange={(event) => {
              setStatusFilter(event.target.value)
              setPage(1)
            }}
            aria-label="Filter by Status"
          >
            <option value="all">All</option>
            <option value="active">Active</option>
            <option value="inactive">Inactive</option>
          </select>
          <Button variant="primary" onClick={() => setCreateModalOpen(true)}>
            Add Project Template
          </Button>
        </div>
      </div>

      {loading && templates.length === 0 ? (
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading project templates..." size="large" />
        </div>
      ) : paginatedTemplates.length === 0 ? (
        <div className="isms-content-placeholder">
          {searchQuery
            ? "No templates match your search and status filter."
            : statusFilter !== "all"
              ? `No ${statusFilter} project templates.`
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
                  <th className="template-controls-heading">Controls</th>
                  <th>Status</th>
                  <th>Created Date</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {paginatedTemplates.map((template) => (
                  <tr key={template.id}>
                    <td className="template-name">{template.name}</td>
                    <td>
                      <span className="framework-badge">
                        {template.framework}
                      </span>
                    </td>
                    <td className="template-version">{template.version || "—"}</td>
                    <td className="control-count template-controls-count">
                      {template.controlCount ?? 0}
                    </td>
                    <td className="template-status-cell">
                      <div className="template-status-control">
                        <Toggle
                          checked={Boolean(template.isActive)}
                          onChange={() => handleToggleStatus(template)}
                          loading={statusChangingId === template.id}
                          ariaLabel={`${template.isActive ? "Deactivate" : "Activate"} ${template.name}`}
                          disabled={statusChangingId === template.id}
                        />
                        <span className={template.isActive ? "template-status-label is-active" : "template-status-label"}>
                          {statusChangingId === template.id ? "Updating..." : template.isActive ? "Active" : "Inactive"}
                        </span>
                      </div>
                    </td>
                    <td className="template-date">
                      {template.createdAt ? new Date(template.createdAt).toLocaleDateString() : "—"}
                    </td>
                    <td className="template-actions">
                      <div className="template-actions__inner">
                        <Button
                          variant="icon"
                          icon={iconPencil}
                          aria-label={`View or edit ${template.name}`}
                          title="View / Edit"
                          onClick={() => openEdit(template.id)}
                        />
                      </div>
                    </td>
                  </tr>
                ))}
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
          template={editingTemplate}
          onClose={closeDrawer}
          onSubmit={handleSaveTemplate}
        />
      )}

      <Toast
        visible={toastVisible}
        message={toastMessage}
        type={toastType}
        onClose={() => setToastVisible(false)}
      />
    </div>
  )
}

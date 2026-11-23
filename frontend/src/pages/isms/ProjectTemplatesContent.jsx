import React, { useState, useEffect } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./project-templates-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import iconPencil from "../../assets/icons/pencil.svg"
import { DateDisplay } from "../../components/date-display/DateDisplay.jsx"
import { CreateProjectTemplateDrawer } from "../../components/create-project-template-drawer/CreateProjectTemplateDrawer.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import { matchesSearch } from "../../utils/search.js"
import {
  getAllProjectTemplates,
  createProjectTemplate,
  updateProjectTemplate,
  getProjectTemplateById,
  getProjectTemplateControls,
  toggleProjectTemplateStatus,
} from "../../service/projectTemplateApi.js"

const PAGE_SIZE = 10

/**
 * Backend errors look like { message: "BAD_REQUEST", error: { message: "<real reason>" } },
 * so prefer error.message (e.g. "Project template 'X' with version 'Y' already exists").
 */
const getApiErrorMessage = (err, fallback) =>
  err?.response?.data?.error?.message || err?.response?.data?.message || err?.message || fallback

const formatTemplate = (t) => ({
  id: t.id,
  name: t.name,
  framework: t.framework,
  version: t.version,
  controlCount: t.controlCount ?? t.templateControlCount ?? 0,
  isActive: t.isActive,
  createdAt: t.createdAt,
})

export function ProjectTemplatesContent() {
  const dialog = useDialog()
  const [templates, setTemplates] = useState([])
  const [loading, setLoading] = useState(false)
  const [statusUpdatingId, setStatusUpdatingId] = useState(null)
  const [searchQuery, setSearchQuery] = useState("")
  const [page, setPage] = useState(1)
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [editingTemplate, setEditingTemplate] = useState(null)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
  const [toastType, setToastType] = useState("success")

  const loadTemplates = async () => {
    setLoading(true)
    try {
      const res = await getAllProjectTemplates()
      setTemplates(res.map(formatTemplate))
    } catch (err) {
      setToastMessage("Failed to load project templates")
      setToastType("error")
      setToastVisible(true)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadTemplates()
  }, [])

  // Filter templates based on search query
  // Case-insensitive, ignores extra spaces, words can be in any order
  // (e.g. "iso 2022" matches name "ISO 27001" + version "2022")
  const filteredTemplates = templates.filter((template) =>
    matchesSearch(searchQuery, [template.name, template.framework, template.version])
  )

  const totalPages = Math.ceil(filteredTemplates.length / PAGE_SIZE)
  const paginatedTemplates = filteredTemplates.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  const handleSubmitTemplate = async (templateData) => {
    const payload = {
      name: templateData.name,
      description: templateData.description,
      framework: templateData.framework,
      version: templateData.version,
      reason: templateData.reason,
      controlIds: templateData.selectedControlIds,
    }
    const isEdit = !!editingTemplate
    try {
      if (isEdit) {
        await updateProjectTemplate(editingTemplate.id, payload)
      } else {
        await createProjectTemplate(payload)
      }
      await loadTemplates()
      setCreateModalOpen(false)
      setEditingTemplate(null)
      setToastMessage(
        isEdit ? "Project Template updated successfully!" : "Project Template created successfully!"
      )
      setToastType("success")
      setToastVisible(true)
    } catch (err) {
      // e.g. "Project template 'ISO 27001' with version '2022' already exists"
      setToastMessage(
        getApiErrorMessage(
          err,
          isEdit ? "Failed to update project template" : "Failed to create project template"
        )
      )
      setToastType("error")
      setToastVisible(true)
    }
  }

  const handleDeleteTemplate = async (template) => {
    const confirmed = await dialog.confirm({
      title: "Confirm project template deletion",
      message: `Are you sure you want to delete "${template.name}" (v${template.version})?`,
      actionLabel: "Delete",
    })
    if (!confirmed) return

    // TODO: Call API to delete template
    console.log("Deleting template:", template.id)
    
    // Mock: Remove from list
    setTemplates((current) => current.filter((t) => t.id !== template.id))
    setToastMessage("Project Template deleted successfully!")
    setToastType("success")
    setToastVisible(true)
  }

  const handleToggleTemplateStatus = async (template) => {
    if (statusUpdatingId !== null) return

    const nextIsActive = !template.isActive
    setStatusUpdatingId(template.id)
    try {
      const confirmed = await dialog.confirm({
        title: "Confirm project template status change",
        message: nextIsActive
          ? `Activate "${template.name}" (v${template.version})?`
          : `Mark "${template.name}" (v${template.version}) as inactive?`,
        actionLabel: nextIsActive ? "Activate" : "Deactivate",
      })
      if (!confirmed) return

      const updatedTemplate = await toggleProjectTemplateStatus(template.id)
      setTemplates((current) =>
        current.map((item) =>
          item.id === updatedTemplate.id ? formatTemplate(updatedTemplate) : item
        )
      )
      setToastMessage(
        `"${template.name}" (v${template.version}) ${nextIsActive ? "activated" : "deactivated"} successfully.`
      )
      setToastType("success")
      setToastVisible(true)
    } catch (err) {
      setToastMessage(
        getApiErrorMessage(
          err,
          `Failed to ${nextIsActive ? "activate" : "deactivate"} project template`
        )
      )
      setToastType("error")
      setToastVisible(true)
    } finally {
      setStatusUpdatingId(null)
    }
  }

  const handleEditTemplate = async (templateId) => {
    try {
      const [template, controls] = await Promise.all([
        getProjectTemplateById(templateId),
        getProjectTemplateControls(templateId),
      ])
      setEditingTemplate({
        id: template.id,
        name: template.name,
        description: template.description ?? "",
        framework: template.framework,
        version: template.version,
        selectedControlIds: (controls ?? []).map((c) => c.id),
      })
      setCreateModalOpen(true)
    } catch (err) {
      setToastMessage(getApiErrorMessage(err, "Failed to load template details"))
      setToastType("error")
      setToastVisible(true)
    }
  }

  const handleCloseDrawer = () => {
    setCreateModalOpen(false)
    setEditingTemplate(null)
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
          <Button
            variant="primary"
            onClick={() => {
              setEditingTemplate(null)
              setCreateModalOpen(true)
            }}
          >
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
                {paginatedTemplates.map((template) => (
                  <tr key={template.id}>
                    <td className="template-name">{template.name}</td>
                    <td>
                      <span className={`framework-badge ${template.framework.toLowerCase()}`}>
                        {template.framework}
                      </span>
                    </td>
                    <td className="template-version">{template.version}</td>
                    <td className="control-count">{template.controlCount}</td>
                    <td className="template-status-cell">
                      <div className="template-status-control">
                        <Toggle
                          checked={template.isActive}
                          onChange={() => handleToggleTemplateStatus(template)}
                          disabled={statusUpdatingId !== null}
                          ariaLabel={`${template.isActive ? "Deactivate" : "Activate"} ${template.name}`}
                        />
                        <span className={`template-status-label${template.isActive ? " is-active" : ""}`}>
                          {template.isActive ? "Active" : "Inactive"}
                        </span>
                      </div>
                    </td>
                    <td className="template-date">
                      <DateDisplay value={template.createdAt} />
                    </td>
                    <td className="template-actions">
                      <Button
                        variant="icon"
                        icon={iconPencil}
                        className="template-edit-btn"
                        title={`Edit ${template.name}`}
                        aria-label={`Edit ${template.name}`}
                        onClick={() => handleEditTemplate(template.id)}
                      />
                      <button
                        className="action-btn delete-btn"
                        title={`Delete ${template.name}`}
                        aria-label={`Delete ${template.name}`}
                        onClick={() => handleDeleteTemplate(template)}
                      >
                        🗑️
                      </button>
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
          onClose={handleCloseDrawer}
          onSubmit={handleSubmitTemplate}
          editTemplate={editingTemplate}
        />
      )}

      {toastVisible && (
        <Toast
          visible={toastVisible}
          message={toastMessage}
          type={toastType}
          onClose={() => setToastVisible(false)}
        />
      )}
    </div>
  )
}

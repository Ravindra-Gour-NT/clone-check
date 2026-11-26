import React, { useState, useEffect } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./project-templates-content.css"
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Table } from "../../components/table/Table.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { CreateProjectTemplateDrawer } from "../../components/create-project-template-drawer/CreateProjectTemplateDrawer.jsx"
import iconEye from "../../assets/icons/eye.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import {
  getAllProjectTemplates,
  createProjectTemplate,
  updateProjectTemplate,
  getProjectTemplateById,
  getProjectTemplateControls,
} from "../../service/projectTemplateApi.js"

const TEMPLATE_COLUMNS = [
  { id: "name", label: "Template Name" },
  { id: "framework", label: "Framework" },
  { id: "version", label: "Version" },
  { id: "controlCount", label: "Controls" },
  {
    id: "isActive",
    label: "Status",
    renderCell: (isActive) => (isActive ? "Active" : "Inactive"),
  },
  { id: "createdAt", label: "Created Date", type: "date" },
  { id: "_action", label: "Actions", type: "action" },
]

const formatTemplate = (t) => ({
  id: t.id,
  name: t.name,
  framework: t.framework ?? "",
  version: t.version,
  controlCount: t.controlCount ?? t.templateControlCount ?? 0,
  isActive: t.isActive,
  createdAt: t.createdAt,
})

export function ProjectTemplatesContent() {
  const dialog = useDialog()
  const [templates, setTemplates] = useState([])
  const [loading, setLoading] = useState(false)
  const [searchQuery, setSearchQuery] = useState("")
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [editingTemplate, setEditingTemplate] = useState(null)
  const [detailsOpen, setDetailsOpen] = useState(false)
  const [detailsLoading, setDetailsLoading] = useState(false)
  const [selectedTemplate, setSelectedTemplate] = useState(null)
  const [templateControls, setTemplateControls] = useState([])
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
  const filteredTemplates = templates.filter(
    (template) =>
      template.name.toLowerCase().includes(searchQuery.toLowerCase()) ||
      template.framework.toLowerCase().includes(searchQuery.toLowerCase())
  )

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
      setToastMessage(
        err?.response?.data?.message ||
          (isEdit ? "Failed to update project template" : "Failed to create project template")
      )
      setToastType("error")
      setToastVisible(true)
    }
  }

  const handleDeleteTemplate = async (template) => {
    const confirmed = await dialog.confirm({
      title: "Delete project template?",
      message: `Are you sure you want to delete "${template.name}"? This action cannot be undone.`,
      actionLabel: "Delete",
    })
    if (!confirmed) return

    // TODO: Call API to delete template
    console.log("Deleting template:", template.id)

    // Mock: Remove from list
    setTemplates((currentTemplates) => currentTemplates.filter((item) => item.id !== template.id))
    setToastMessage("Project Template deleted successfully!")
    setToastType("success")
    setToastVisible(true)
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
      setToastMessage(err?.response?.data?.message || "Failed to load template details")
      setToastType("error")
      setToastVisible(true)
    }
  }

  const handleViewTemplate = async (templateId) => {
    setDetailsOpen(true)
    setDetailsLoading(true)
    setSelectedTemplate(null)
    setTemplateControls([])

    try {
      const [template, controls] = await Promise.all([
        getProjectTemplateById(templateId),
        getProjectTemplateControls(templateId),
      ])
      setSelectedTemplate(template)
      setTemplateControls(controls ?? [])
    } catch (err) {
      setDetailsOpen(false)
      setToastMessage(err?.response?.data?.message || "Failed to load template details")
      setToastType("error")
      setToastVisible(true)
    } finally {
      setDetailsLoading(false)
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
            onChange={setSearchQuery}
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
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading project templates..." size="large" />
        </div>
      ) : filteredTemplates.length === 0 ? (
        <div className="isms-content-placeholder">
          {searchQuery
            ? "No templates match your search. Try adjusting your filters."
            : "No project templates yet. Create one to get started!"}
        </div>
      ) : (
        <Table
          columns={TEMPLATE_COLUMNS}
          data={filteredTemplates}
          getRowId={(template) => template.id}
          totalLabel="Project Templates"
          itemsPerPage={10}
          renderActions={(template) => (
            <div className="project-template-actions">
              <Button
                variant="icon"
                icon={iconEye}
                aria-label={`View ${template.name}`}
                title="View details"
                onClick={() => handleViewTemplate(template.id)}
              />
              <Button
                variant="icon"
                icon={iconPencil}
                aria-label={`Edit ${template.name}`}
                title="Edit"
                onClick={() => handleEditTemplate(template.id)}
              />
              <Button
                variant="icon"
                icon={iconTrash}
                aria-label={`Delete ${template.name}`}
                title="Delete"
                onClick={() => handleDeleteTemplate(template)}
              />
            </div>
          )}
        />
      )}

      <Drawer
        open={detailsOpen}
        onClose={() => setDetailsOpen(false)}
        title={selectedTemplate?.name || "Project Template Details"}
        panelClassName="drawer-panel--wide"
        footer={<Button variant="primary" onClick={() => setDetailsOpen(false)}>Close</Button>}
      >
        {detailsLoading ? (
          <div className="isms-content-placeholder">
            <LoadingSpinner label="Loading template details..." size="large" />
          </div>
        ) : selectedTemplate ? (
          <div className="project-template-details">
            <section>
              <h3>Template Details</h3>
              <div className="project-template-detail-row">
                <span>Template ID</span>
                <strong>{selectedTemplate.id ?? "—"}</strong>
              </div>
              <div className="project-template-detail-row">
                <span>Framework</span>
                <strong>{selectedTemplate.framework || "—"}</strong>
              </div>
              <div className="project-template-detail-row">
                <span>Version</span>
                <strong>{selectedTemplate.version || "—"}</strong>
              </div>
              <div className="project-template-detail-row">
                <span>Status</span>
                <strong>{selectedTemplate.isActive ? "Active" : "Inactive"}</strong>
              </div>
              <div className="project-template-detail-row">
                <span>Created Date</span>
                <strong>{selectedTemplate.createdAt ? new Date(selectedTemplate.createdAt).toLocaleString() : "—"}</strong>
              </div>
            </section>

            <section>
              <h3>Controls ({templateControls.length})</h3>
              {templateControls.length > 0 ? (
                <ul className="project-template-control-list">
                  {templateControls.map((control) => (
                    <li key={control.id}>
                      <strong>{control.controlCode || `Control ${control.id}`}</strong>
                      <span>{control.controlStatement || "Untitled control"}</span>
                    </li>
                  ))}
                </ul>
              ) : (
                <p>No controls are assigned to this template.</p>
              )}
            </section>
          </div>
        ) : null}
      </Drawer>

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
          message={toastMessage}
          type={toastType}
          onClose={() => setToastVisible(false)}
        />
      )}
    </div>
  )
}

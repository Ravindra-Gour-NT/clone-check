import React, { useState, useEffect } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./project-templates-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { CreateProjectTemplateDrawer } from "../../components/create-project-template-drawer/CreateProjectTemplateDrawer.jsx"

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

  // Filter templates based on search query
  const filteredTemplates = templates.filter(
    (template) =>
      template.name.toLowerCase().includes(searchQuery.toLowerCase()) ||
      template.framework.toLowerCase().includes(searchQuery.toLowerCase())
  )

  const totalPages = Math.ceil(filteredTemplates.length / PAGE_SIZE)
  const paginatedTemplates = filteredTemplates.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  const handleCreateTemplate = (templateData) => {
    // TODO: Call API to create template
    console.log("Creating template:", templateData)
    
    // Mock: Add to list
    const newTemplate = {
      id: templates.length + 1,
      ...templateData,
      controlCount: 0,
      createdAt: new Date().toISOString().split("T")[0],
    }
    setTemplates([newTemplate, ...templates])
    setCreateModalOpen(false)
    setToastMessage("Project Template created successfully!")
    setToastType("success")
    setToastVisible(true)
  }

  const handleDeleteTemplate = (templateId) => {
    // TODO: Call API to delete template
    console.log("Deleting template:", templateId)
    
    // Mock: Remove from list
    setTemplates(templates.filter((t) => t.id !== templateId))
    setToastMessage("Project Template deleted successfully!")
    setToastType("success")
    setToastVisible(true)
  }

  const handleEditTemplate = (templateId) => {
    // TODO: Navigate to edit view or open edit modal
    console.log("Editing template:", templateId)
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

      {paginatedTemplates.length === 0 ? (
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
                    <td>
                      <span className={`status-badge ${template.isActive ? "active" : "inactive"}`}>
                        {template.isActive ? "Active" : "Inactive"}
                      </span>
                    </td>
                    <td className="template-date">{template.createdAt}</td>
                    <td className="template-actions">
                      <button
                        className="action-btn edit-btn"
                        title="Edit template"
                        onClick={() => handleEditTemplate(template.id)}
                      >
                        ✏️
                      </button>
                      <button
                        className="action-btn delete-btn"
                        title="Delete template"
                        onClick={() => handleDeleteTemplate(template.id)}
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

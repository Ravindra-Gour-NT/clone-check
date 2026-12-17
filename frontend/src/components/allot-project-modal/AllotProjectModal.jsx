import React, { useEffect, useState } from "react"
import { Modal } from "../modal/Modal.jsx"
import { Button } from "../button/Button.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import { SearchableSelect } from "../searchable-select/SearchableSelect.jsx"
import { templateApi } from "../../service/templateApi.js"
import { projectApi } from "../../service/projectApi.js"
import "./allot-project-modal.css"

/**
 * Portal Admin modal to allot (deep-clone) an active Project Template to an Organization.
 */
export function AllotProjectModal({ open, organization, onClose, onSuccess }) {
  const [templates, setTemplates] = useState([])
  const [loadingTemplates, setLoadingTemplates] = useState(false)
  const [templateId, setTemplateId] = useState("")
  const [name, setName] = useState("")
  const [description, setDescription] = useState("")
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState("")

  useEffect(() => {
    if (!open) return
    setError("")
    setName(organization?.name ? `${organization.name} Compliance Audit` : "")
    setDescription("")
    setTemplateId("")

    let cancelled = false
    setLoadingTemplates(true)
    templateApi
      .getAllTemplates({ activeOnly: true })
      .then((list) => {
        if (cancelled) return
        const active = Array.isArray(list) ? list : []
        setTemplates(active)
        if (active.length > 0) {
          setTemplateId(String(active[0].id))
        }
      })
      .catch((err) => {
        if (!cancelled) setError(err.response?.data?.message || "Failed to load active templates")
      })
      .finally(() => {
        if (!cancelled) setLoadingTemplates(false)
      })

    return () => {
      cancelled = true
    }
  }, [open, organization])

  const selectedTemplate = templates.find((t) => String(t.id) === String(templateId))
  const selectedControlCount = selectedTemplate?.controlCount ?? 0
  const templateOptions = templates.map((template) => ({
    value: template.id,
    label: `${template.name} (${template.framework}${template.version ? ` v${template.version}` : ""}) — ${template.controlCount ?? 0} controls`,
  }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!templateId) {
      setError("Please select an active project template")
      return
    }
    if (!name.trim() || name.trim().length < 2) {
      setError("Project name must be at least 2 characters")
      return
    }

    setSubmitting(true)
    setError("")
    try {
      const created = await projectApi.allotProject(organization.id, {
        templateId: Number(templateId),
        name: name.trim(),
        description: description.trim() || null,
      })
      onSuccess?.(created)
      onClose()
    } catch (err) {
      setError(
        err.response?.data?.error?.message ||
          err.response?.data?.message ||
          "Failed to allot project"
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={`Assign Project — ${organization?.name ?? "Organization"}`}
      className="allot-project-modal"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            variant="primary"
            onClick={handleSubmit}
            disabled={loadingTemplates || templates.length === 0}
            loading={submitting}
          >
            Assign Project
          </Button>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="allot-project-form">
        <div className="allot-project-field">
          {loadingTemplates ? (
            <LoadingSpinner size="small" label="Loading active templates..." />
          ) : templates.length === 0 ? (
            <span className="allot-project-empty">
              No active templates found. Create an active template first.
            </span>
          ) : (
            <SearchableSelect
              id="organization-project-template"
              label="Project Template"
              options={templateOptions}
              required
              value={templateId}
              onChange={setTemplateId}
              placeholder="Search active templates..."
              emptyMessage="No active project templates found."
            />
          )}
          {selectedTemplate && (
            <span role="note" className={`allot-project-template-note ${
              selectedControlCount > 0 ? "is-ready" : "is-empty"
            }`}>
              {selectedControlCount > 0
                ? `${selectedControlCount} control${selectedControlCount !== 1 ? "s" : ""} will be copied into this project and become visible in Project Scope, where the Org Admin assigns them to departments.`
                : "This template has no controls, so the project will have no controls to scope or assign. Add controls to the template first (Project Templates → Edit)."}
            </span>
          )}
        </div>

        <label className="allot-project-field">
          <span>Project Name <span className="allot-project-required">*</span></span>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="e.g. Acme Corp SOC2 2026"
            maxLength={255}
            required
          />
        </label>

        <label className="allot-project-field">
          <span>Description (optional)</span>
          <textarea
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Annual compliance scope and objectives..."
          />
        </label>

        {error && (
          <div className="allot-project-error" role="alert">
            {error}
          </div>
        )}
      </form>
    </Modal>
  )
}

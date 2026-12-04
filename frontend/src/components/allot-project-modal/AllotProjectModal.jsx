import React, { useEffect, useState } from "react"
import { Modal } from "../modal/Modal.jsx"
import { Button } from "../button/Button.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import { templateApi } from "../../service/templateApi.js"
import { projectApi } from "../../service/projectApi.js"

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
      title={`Allot Project — ${organization?.name ?? "Organization"}`}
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
            Allot Project
          </Button>
        </>
      }
    >
      <form onSubmit={handleSubmit} style={{ display: "flex", flexDirection: "column", gap: "14px" }}>
        <label style={{ display: "flex", flexDirection: "column", gap: "6px", fontSize: "0.875rem", fontWeight: 500 }}>
          <span>Project Template *</span>
          {loadingTemplates ? (
            <LoadingSpinner size="small" label="Loading active templates..." />
          ) : templates.length === 0 ? (
            <span style={{ color: "#dc2626", fontWeight: 400 }}>
              No active templates found. Create an active template first.
            </span>
          ) : (
            <select
              value={templateId}
              onChange={(e) => setTemplateId(e.target.value)}
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            >
              {templates.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name} ({t.framework}
                  {t.version ? ` v${t.version}` : ""}) — {t.controlCount ?? 0} controls
                </option>
              ))}
            </select>
          )}
          {selectedTemplate && (
            <span
              role="note"
              style={{
                fontWeight: 400,
                fontSize: "0.8125rem",
                color: selectedControlCount > 0 ? "#166534" : "#b45309",
              }}
            >
              {selectedControlCount > 0
                ? `${selectedControlCount} control${selectedControlCount !== 1 ? "s" : ""} will be copied into this project and become visible in Project Scoping, where the Org Admin assigns them to departments.`
                : "This template has no controls, so the project will have no controls to scope or assign. Add controls to the template first (Project Templates → Edit)."}
            </span>
          )}
        </label>

        <label style={{ display: "flex", flexDirection: "column", gap: "6px", fontSize: "0.875rem", fontWeight: 500 }}>
          <span>Project Name *</span>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="e.g. Acme Corp SOC2 2026"
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
          />
        </label>

        <label style={{ display: "flex", flexDirection: "column", gap: "6px", fontSize: "0.875rem", fontWeight: 500 }}>
          <span>Description (optional)</span>
          <textarea
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Annual compliance scope and objectives..."
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
          />
        </label>

        {error && (
          <div role="alert" style={{ color: "#dc2626", fontSize: "0.85rem" }}>
            {error}
          </div>
        )}
      </form>
    </Modal>
  )
}

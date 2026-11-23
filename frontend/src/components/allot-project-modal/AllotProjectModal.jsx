import React, { useState, useEffect } from "react"
import { Modal } from "../modal/Modal.jsx"
import { Button } from "../button/Button.jsx"
import { getTemplates } from "../../service/templateApi.js"
import { allotProject } from "../../service/projectApi.js"
import "./allot-project-modal.css"

const FRAMEWORKS = [
  { value: "SOC2", label: "SOC 2 Type II" },
  { value: "ISO27001", label: "ISO 27001:2022" },
  { value: "HIPAA", label: "HIPAA Security Rule" },
  { value: "PCI_DSS", label: "PCI DSS v4.0" },
  { value: "NIST", label: "NIST CSF" },
  { value: "CIS", label: "CIS Controls" },
]

export function AllotProjectModal({ open, organization, onClose, onSuccess }) {
  const [templates, setTemplates] = useState([])
  const [loadingTemplates, setLoadingTemplates] = useState(false)
  const [selectedTemplateId, setSelectedTemplateId] = useState("")
  const [title, setTitle] = useState("")
  const [targetFramework, setTargetFramework] = useState("SOC2")
  const [description, setDescription] = useState("")
  const [submitting, setSubmitting] = useState(false)
  const [errors, setErrors] = useState({})
  const [selectedTemplate, setSelectedTemplate] = useState(null)

  useEffect(() => {
    if (!open) {
      setSelectedTemplateId("")
      setTitle("")
      setTargetFramework("SOC2")
      setDescription("")
      setErrors({})
      setSelectedTemplate(null)
      return
    }

    let active = true
    setLoadingTemplates(true)
    getTemplates({ activeOnly: true })
      .then((data) => {
        if (!active) return
        const list = Array.isArray(data) ? data : []
        setTemplates(list)
        if (list.length > 0) {
          const first = list[0]
          setSelectedTemplateId(String(first.id))
          setSelectedTemplate(first)
          setTargetFramework(first.framework || "SOC2")
          setTitle(`${organization?.name || "Organization"} - ${first.name || "Audit Project"}`)
          setDescription(first.description || "")
        }
      })
      .catch((err) => {
        console.error("Failed to fetch templates for allotment", err)
      })
      .finally(() => {
        if (active) setLoadingTemplates(false)
      })

    return () => {
      active = false
    }
  }, [open, organization])

  const handleTemplateChange = (e) => {
    const id = e.target.value
    setSelectedTemplateId(id)
    const tpl = templates.find((t) => String(t.id) === String(id))
    setSelectedTemplate(tpl || null)
    if (tpl) {
      setTargetFramework(tpl.framework || "SOC2")
      setTitle(`${organization?.name || "Organization"} - ${tpl.name || "Audit Project"}`)
      setDescription(tpl.description || "")
    }
  }

  const validate = () => {
    const errs = {}
    if (!selectedTemplateId) errs.template = "Please select a template to allot."
    if (!title.trim()) errs.title = "Project title is required."
    if (!targetFramework) errs.framework = "Target framework is required."
    setErrors(errs)
    return Object.keys(errs).length === 0
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!validate()) return
    if (!organization?.id) return

    setSubmitting(true)
    try {
      const payload = {
        templateId: Number(selectedTemplateId),
        projectName: title.trim(),
        title: title.trim(),
        description: description.trim(),
        targetFramework,
      }
      const created = await allotProject(organization.id, payload)
      if (onSuccess) onSuccess(created)
      onClose()
    } catch (err) {
      const msg = err.response?.data?.message || err.message || "Failed to allot project."
      setErrors((prev) => ({ ...prev, api: msg }))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Allot Global Project Template">
      <form onSubmit={handleSubmit}>
        <div className="allot-project-modal-body">
          <div className="allot-project-org-banner">
            <span>Target Organization</span>
            <strong>{organization?.name || `Organization #${organization?.id}`}</strong>
          </div>

          {errors.api && <div className="allot-project-error">{errors.api}</div>}

          <div className="allot-project-form-group">
            <label htmlFor="allot-template-select">
              Select Template <span className="required">*</span>
            </label>
            {loadingTemplates ? (
              <div className="allot-project-hint">Loading active templates...</div>
            ) : templates.length === 0 ? (
              <div className="allot-project-error">No active templates found. Please create one first.</div>
            ) : (
              <select
                id="allot-template-select"
                className="allot-project-select"
                value={selectedTemplateId}
                onChange={handleTemplateChange}
                disabled={submitting}
              >
                {templates.map((tpl) => (
                  <option key={tpl.id} value={tpl.id}>
                    {tpl.name} ({tpl.framework}) - {tpl.controlCount ?? 0} controls
                  </option>
                ))}
              </select>
            )}
            {errors.template && <span className="allot-project-error">{errors.template}</span>}
          </div>

          {selectedTemplate && (
            <div className="allot-project-controls-preview">
              ℹ️ Allotting this template will deep-clone <strong>{selectedTemplate.controlCount ?? 0} controls</strong> into this organization's active project scoping space.
            </div>
          )}

          <div className="allot-project-form-group">
            <label htmlFor="allot-project-title">
              Project Title <span className="required">*</span>
            </label>
            <input
              id="allot-project-title"
              type="text"
              className="allot-project-input"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. Acme Corp - SOC 2 Type II 2026 Audit"
              disabled={submitting}
            />
            {errors.title && <span className="allot-project-error">{errors.title}</span>}
          </div>

          <div className="allot-project-form-group">
            <label htmlFor="allot-framework-select">
              Target Framework <span className="required">*</span>
            </label>
            <select
              id="allot-framework-select"
              className="allot-project-select"
              value={targetFramework}
              onChange={(e) => setTargetFramework(e.target.value)}
              disabled={submitting}
            >
              {FRAMEWORKS.map((fw) => (
                <option key={fw.value} value={fw.value}>
                  {fw.label}
                </option>
              ))}
            </select>
            {errors.framework && <span className="allot-project-error">{errors.framework}</span>}
          </div>

          <div className="allot-project-form-group">
            <label htmlFor="allot-project-desc">Project Description</label>
            <textarea
              id="allot-project-desc"
              className="allot-project-textarea"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Brief summary or scope details for the compliance engagement..."
              disabled={submitting}
            />
          </div>
        </div>

        <div className="allot-project-modal-footer">
          <Button variant="secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button variant="primary" type="submit" disabled={submitting || loadingTemplates || templates.length === 0}>
            {submitting ? "Allotting..." : "Allot Template to Org"}
          </Button>
        </div>
      </form>
    </Modal>
  )
}

import React, { useState, useEffect } from "react"
import { Modal } from "../modal/Modal.jsx"
import { Button } from "../button/Button.jsx"
import { createCustomProject } from "../../service/projectApi.js"
import "./create-custom-project-modal.css"

const FRAMEWORKS = [
  { value: "SOC2", label: "SOC 2 Type II" },
  { value: "ISO27001", label: "ISO 27001:2022" },
  { value: "HIPAA", label: "HIPAA Security Rule" },
  { value: "PCI_DSS", label: "PCI DSS v4.0" },
  { value: "NIST", label: "NIST CSF" },
  { value: "CIS", label: "CIS Controls" },
]

export function CreateCustomProjectModal({ open, organizationId, onClose, onSuccess }) {
  const [title, setTitle] = useState("")
  const [targetFramework, setTargetFramework] = useState("SOC2")
  const [description, setDescription] = useState("")
  const [submitting, setSubmitting] = useState(false)
  const [errors, setErrors] = useState({})

  useEffect(() => {
    if (!open) {
      setTitle("")
      setTargetFramework("SOC2")
      setDescription("")
      setErrors({})
    }
  }, [open])

  const validate = () => {
    const errs = {}
    if (!title.trim()) errs.title = "Project title is required."
    if (!targetFramework) errs.framework = "Target framework is required."
    setErrors(errs)
    return Object.keys(errs).length === 0
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!validate()) return
    if (!organizationId) return

    setSubmitting(true)
    try {
      const payload = {
        name: title.trim(),
        title: title.trim(),
        description: description.trim(),
        targetFramework,
      }
      const created = await createCustomProject(organizationId, payload)
      if (onSuccess) onSuccess(created)
      onClose()
    } catch (err) {
      const msg = err.response?.data?.message || err.message || "Failed to create custom project."
      setErrors((prev) => ({ ...prev, api: msg }))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Create Custom Organization Project">
      <form onSubmit={handleSubmit}>
        <div className="custom-project-modal-body">
          <div className="custom-project-info-banner">
            ✨ Custom projects allow Org Admins to tailor-build compliance frameworks and assemble controls directly from the controls library.
          </div>

          {errors.api && <div className="custom-project-error">{errors.api}</div>}

          <div className="custom-project-form-group">
            <label htmlFor="custom-project-title">
              Project Title <span className="required">*</span>
            </label>
            <input
              id="custom-project-title"
              type="text"
              className="custom-project-input"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. Internal HIPAA Compliance 2026"
              disabled={submitting}
            />
            {errors.title && <span className="custom-project-error">{errors.title}</span>}
          </div>

          <div className="custom-project-form-group">
            <label htmlFor="custom-framework-select">
              Target Framework <span className="required">*</span>
            </label>
            <select
              id="custom-framework-select"
              className="custom-project-select"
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
            {errors.framework && <span className="custom-project-error">{errors.framework}</span>}
          </div>

          <div className="custom-project-form-group">
            <label htmlFor="custom-project-desc">Description</label>
            <textarea
              id="custom-project-desc"
              className="custom-project-textarea"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Scope, objectives, and audit expectations for this custom project..."
              disabled={submitting}
            />
          </div>
        </div>

        <div className="custom-project-modal-footer">
          <Button variant="secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button variant="primary" type="submit" disabled={submitting}>
            {submitting ? "Creating..." : "Create Project"}
          </Button>
        </div>
      </form>
    </Modal>
  )
}

import React, { useState, useEffect } from "react"
import { Button } from "../button/Button.jsx"
import "./create-project-template-modal.css"

const FRAMEWORKS = [
  { value: "SOC2", label: "SOC2 Type I / Type II" },
  { value: "ISO27001", label: "ISO 27001:2022" },
  { value: "HIPAA", label: "HIPAA" },
  { value: "PCI_DSS", label: "PCI DSS" },
  { value: "NIST", label: "NIST Cybersecurity Framework" },
  { value: "CIS", label: "CIS Controls" },
]

const EMPTY_FORM = {
  name: "",
  framework: "",
  version: "1.0",
  description: "",
}

const EMPTY_ERRORS = {
  name: "",
  framework: "",
  version: "",
}

/**
 * CreateProjectTemplateModal
 * Allows Portal Admin to create a new project template
 * Step 1: Basic template info
 * Step 2: Select controls from global library (WIP)
 */
export function CreateProjectTemplateModal({ onClose, onSubmit }) {
  const [form, setForm] = useState(EMPTY_FORM)
  const [errors, setErrors] = useState(EMPTY_ERRORS)
  const [step, setStep] = useState(1) // Step 1: Template info, Step 2: Select controls
  const [submitting, setSubmitting] = useState(false)

  const validateForm = () => {
    const newErrors = { ...EMPTY_ERRORS }

    if (!form.name.trim()) {
      newErrors.name = "Template name is required"
    } else if (form.name.length < 3) {
      newErrors.name = "Template name must be at least 3 characters"
    }

    if (!form.framework) {
      newErrors.framework = "Framework is required"
    }

    if (!form.version.trim()) {
      newErrors.version = "Version is required"
    }

    setErrors(newErrors)
    return Object.values(newErrors).every((err) => !err)
  }

  const handleInputChange = (field, value) => {
    setForm((prev) => ({
      ...prev,
      [field]: value,
    }))
    // Clear error for this field
    if (errors[field]) {
      setErrors((prev) => ({
        ...prev,
        [field]: "",
      }))
    }
  }

  const handleNext = () => {
    if (validateForm()) {
      setStep(2)
    }
  }

  const handleSubmit = async () => {
    if (validateForm()) {
      setSubmitting(true)
      try {
        // TODO: Call API to create template
        // For now, just call the onSubmit callback
        await onSubmit(form)
      } catch (error) {
        console.error("Error creating template:", error)
        // TODO: Show error toast
      } finally {
        setSubmitting(false)
      }
    }
  }

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal-content create-template-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>Create Project Template</h2>
          <button className="modal-close-btn" onClick={onClose} aria-label="Close modal">
            ×
          </button>
        </div>

        <div className="modal-body">
          {step === 1 ? (
            // Step 1: Basic Template Info
            <div className="template-form-step">
              <div className="step-indicator">
                <span className="step-number active">1</span>
                <span className="step-label">Template Information</span>
              </div>

              <div className="form-group">
                <label htmlFor="template-name">Template Name *</label>
                <input
                  id="template-name"
                  type="text"
                  placeholder="e.g., SOC2 Type II 2026"
                  value={form.name}
                  onChange={(e) => handleInputChange("name", e.target.value)}
                  className={errors.name ? "input-error" : ""}
                />
                {errors.name && <span className="error-message">{errors.name}</span>}
              </div>

              <div className="form-row">
                <div className="form-group col">
                  <label htmlFor="framework">Framework *</label>
                  <select
                    id="framework"
                    value={form.framework}
                    onChange={(e) => handleInputChange("framework", e.target.value)}
                    className={errors.framework ? "input-error" : ""}
                  >
                    <option value="">-- Select Framework --</option>
                    {FRAMEWORKS.map((fw) => (
                      <option key={fw.value} value={fw.value}>
                        {fw.label}
                      </option>
                    ))}
                  </select>
                  {errors.framework && <span className="error-message">{errors.framework}</span>}
                </div>

                <div className="form-group col">
                  <label htmlFor="version">Version *</label>
                  <input
                    id="version"
                    type="text"
                    placeholder="e.g., 1.0"
                    value={form.version}
                    onChange={(e) => handleInputChange("version", e.target.value)}
                    className={errors.version ? "input-error" : ""}
                  />
                  {errors.version && <span className="error-message">{errors.version}</span>}
                </div>
              </div>

              <div className="form-group">
                <label htmlFor="description">Description (Optional)</label>
                <textarea
                  id="description"
                  placeholder="Add a description of what this template covers..."
                  value={form.description}
                  onChange={(e) => handleInputChange("description", e.target.value)}
                  rows="4"
                />
              </div>

              <div className="template-info-box">
                <strong>Next Step:</strong> You'll select controls from the global library to add to this template.
              </div>
            </div>
          ) : (
            // Step 2: Select Controls (Coming Soon)
            <div className="template-form-step">
              <div className="step-indicator">
                <span className="step-number active">2</span>
                <span className="step-label">Select Controls</span>
              </div>

              <div className="template-info-box">
                <strong>Selected Template:</strong>
                <p>{form.name}</p>
                <p className="framework-tag">{form.framework} v{form.version}</p>
              </div>

              <div className="controls-selection">
                <h3>Available Controls</h3>
                <p className="coming-soon">Control selection interface coming soon...</p>
                <p style={{ fontSize: "12px", color: "#666", marginTop: "10px" }}>
                  You can add controls after creating the template.
                </p>
              </div>
            </div>
          )}
        </div>

        <div className="modal-footer">
          {step === 2 && (
            <Button
              label="← Back"
              className="btn btn-secondary"
              onClick={() => setStep(1)}
              disabled={submitting}
            />
          )}
          {step === 1 ? (
            <Button
              label="Next: Select Controls →"
              className="btn btn-primary"
              onClick={handleNext}
            />
          ) : (
            <>
              <Button
                label="Skip & Create"
                className="btn btn-secondary"
                onClick={handleSubmit}
                disabled={submitting}
              />
              <Button
                label="Create Template"
                className="btn btn-primary"
                onClick={handleSubmit}
                loading={submitting}
              />
            </>
          )}
        </div>
      </div>
    </div>
  )
}

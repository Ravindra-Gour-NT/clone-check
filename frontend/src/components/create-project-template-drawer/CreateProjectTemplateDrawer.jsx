import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import { templateApi } from "../../service/templateApi.js"
import "../drawer/drawer.css"
import "./create-project-template-drawer.css"

const EMPTY_FORM = {
  name: "",
  framework: "ISO27001",
  version: "",
  description: "",
  selectedControlIds: new Set(),
}

function formFromTemplate(template) {
  if (!template) return EMPTY_FORM
  return {
    name: template.name ?? "",
    framework: template.framework ?? EMPTY_FORM.framework,
    version: template.version ?? "",
    description: template.description ?? "",
    selectedControlIds: new Set((template.controls ?? []).map((c) => c.id)),
  }
}

/**
 * Project Template drawer used by Portal Admins to create a template, or to view/edit one.
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {object} [template] Template detail (GET /api/v1/templates/{id}); when given the drawer edits it
 * @param {(data: { name: string, framework: string, version: string|null, description: string, controlLibraryIds: number[] }) => Promise<boolean>} onSubmit
 *        Resolves true on success; the parent closes the drawer. On failure the drawer stays open with the user's input.
 */
export function CreateProjectTemplateDrawer({ open, onClose, onSubmit, template = null }) {
  const isEdit = Boolean(template)
  const [form, setForm] = useState(() => formFromTemplate(template))
  const [errors, setErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const [controls, setControls] = useState([])
  const [loading, setLoading] = useState(false)
  const [showControlDropdown, setShowControlDropdown] = useState(false)
  const [controlSearchQuery, setControlSearchQuery] = useState("")
  const nameInputRef = useRef(null)
  const controlDropdownRef = useRef(null)

  // Fetch controls on mount
  useEffect(() => {
    const fetchControls = async () => {
      setLoading(true)
      try {
        // Template controls must come from the controls library (ids are controls_library ids)
        const libraryControls = await templateApi.getLibraryControls()
        const formatted = libraryControls.map((c) => ({
          id: c.id,
          code: c.code ?? "N/A",
          title: c.name ?? "Untitled",
        }))
        setControls(formatted)
      } catch (err) {
        console.error("Failed to fetch controls:", err)
        setControls([])
      } finally {
        setLoading(false)
      }
    }

    if (open) {
      fetchControls()
    }
  }, [open])

  // Reset form when drawer opens
  useEffect(() => {
    if (open) {
      setForm(formFromTemplate(template))
      setErrors({})
      setControlSearchQuery("")
      setShowControlDropdown(false)
      setTimeout(() => nameInputRef.current?.focus(), 100)
    }
  }, [open, template])

  // Close dropdown when clicking outside
  useEffect(() => {
    const handleClickOutside = (event) => {
      if (controlDropdownRef.current && !controlDropdownRef.current.contains(event.target)) {
        setShowControlDropdown(false)
      }
    }

    if (showControlDropdown) {
      document.addEventListener("mousedown", handleClickOutside)
      return () => document.removeEventListener("mousedown", handleClickOutside)
    }
  }, [showControlDropdown])

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: null }))
  }

  const handleControlToggle = (controlId) => {
    setForm((prev) => {
      const newSelected = new Set(prev.selectedControlIds)
      if (newSelected.has(controlId)) {
        newSelected.delete(controlId)
      } else {
        newSelected.add(controlId)
      }
      return { ...prev, selectedControlIds: newSelected }
    })
  }

  // Filter controls based on search query
  const filteredControls = controls.filter((control) => {
    const query = controlSearchQuery.toLowerCase()
    return (
      control.code.toLowerCase().includes(query) ||
      control.title.toLowerCase().includes(query)
    )
  })

  const nameTrim = (form.name || "").trim()
  const frameworkTrim = (form.framework || "").trim()
  const isNameFilled = nameTrim.length > 0
  const isFrameworkFilled = frameworkTrim.length > 0
  const isControlsSelected = form.selectedControlIds.size > 0
  const isFormValid = isNameFilled && isFrameworkFilled && isControlsSelected

  const selectedControls = controls.filter((c) => form.selectedControlIds.has(c.id))

  const handleSubmit = async () => {
    const err = {}
    if (!isNameFilled) err.name = "Template name is required"
    if (!isFrameworkFilled) err.framework = "Framework is required"
    if (!isControlsSelected) err.controls = "At least one control must be selected"

    setErrors(err)
    if (Object.keys(err).length > 0) return

    setSubmitting(true)
    try {
      await onSubmit({
        name: nameTrim,
        framework: frameworkTrim,
        version: (form.version || "").trim() || null,
        description: (form.description || "").trim(),
        controlLibraryIds: Array.from(form.selectedControlIds),
      })
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title={isEdit ? "Edit Project Template" : "Create Project Template"}
      panelClassName="drawer-panel--wide"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleSubmit} disabled={!isFormValid} loading={submitting}>
            {isEdit ? "Save Changes" : "Create Template"}
          </Button>
        </>
      }
    >
      <div className={`drawer-field ${form.name ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="template-name">
          Template Name <span className="modal-required">*</span>
        </label>
        <input
          ref={nameInputRef}
          type="text"
          id="template-name"
          className={`drawer-input ${errors.name ? "drawer-field--error" : ""}`}
          value={form.name}
          onChange={(e) => handleChange("name", e.target.value)}
          placeholder=" "
          aria-required="true"
          aria-invalid={!!errors.name}
          aria-describedby={errors.name ? "template-name-error" : undefined}
        />
        {errors.name && (
          <span id="template-name-error" className="drawer-field-error">
            {errors.name}
          </span>
        )}
      </div>

      <div className="drawer-field drawer-field--float">
        <label className="drawer-field-label" htmlFor="template-framework">
          Framework <span className="modal-required">*</span>
        </label>
        <select
          id="template-framework"
          className={`drawer-input ${errors.framework ? "drawer-field--error" : ""}`}
          value={form.framework}
          onChange={(e) => handleChange("framework", e.target.value)}
        >
          <option value="ISO27001">ISO 27001</option>
          <option value="SOC2">SOC 2</option>
          <option value="GDPR">GDPR</option>
          <option value="HIPAA">HIPAA</option>
          <option value="NIST">NIST</option>
          <option value="PCI_DSS">PCI DSS</option>
        </select>
        {errors.framework && (
          <span className="drawer-field-error">{errors.framework}</span>
        )}
      </div>

      <div className={`drawer-field ${form.version ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="template-version">
          Version <span className="drawer-field-optional">(optional, e.g. 2022)</span>
        </label>
        <input
          type="text"
          id="template-version"
          className="drawer-input"
          value={form.version}
          onChange={(e) => handleChange("version", e.target.value)}
          placeholder=" "
        />
      </div>

      <div className={`drawer-field ${form.description ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="template-description">
          Description <span className="drawer-field-optional">(optional)</span>
        </label>
        <textarea
          id="template-description"
          className={`drawer-input drawer-textarea ${errors.description ? "drawer-field--error" : ""}`}
          value={form.description}
          onChange={(e) => handleChange("description", e.target.value)}
          placeholder=" "
          rows={3}
          aria-label="Template description (optional)"
          aria-invalid={!!errors.description}
          aria-describedby={errors.description ? "template-description-error" : undefined}
        />
        {errors.description && (
          <span id="template-description-error" className="drawer-field-error">
            {errors.description}
          </span>
        )}
      </div>

      <div className="drawer-field">
        <label className="drawer-field-group-label" htmlFor="controls-search">
          Select Controls <span className="modal-required">*</span>
        </label>
        <div className="drawer-multiselect-wrapper" ref={controlDropdownRef}>
          <div className="drawer-multiselect-input-wrapper">
            <input
              type="text"
              id="controls-search"
              className="drawer-multiselect-input"
              placeholder="Search controls by code or name..."
              value={controlSearchQuery}
              onChange={(e) => setControlSearchQuery(e.target.value)}
              onFocus={() => setShowControlDropdown(true)}
              aria-required="true"
              aria-invalid={!!errors.controls}
              aria-describedby={errors.controls ? "controls-error" : undefined}
            />
            <span className="drawer-multiselect-count">
              {form.selectedControlIds.size > 0 && (
                <span className="drawer-multiselect-badge">{form.selectedControlIds.size}</span>
              )}
            </span>
          </div>

          {showControlDropdown && (
            <div className="drawer-multiselect-dropdown">
              {loading ? (
                <div className="drawer-multiselect-loading">
                  <LoadingSpinner label="Loading controls..." />
                </div>
              ) : filteredControls.length === 0 ? (
                <div className="drawer-multiselect-empty">
                  {controlSearchQuery ? "No controls match your search" : "No controls available"}
                </div>
              ) : (
                <div className="drawer-multiselect-list">
                  {filteredControls.map((control) => (
                    <label key={control.id} className="drawer-multiselect-item">
                      <input
                        type="checkbox"
                        className="drawer-multiselect-checkbox"
                        checked={form.selectedControlIds.has(control.id)}
                        onChange={() => handleControlToggle(control.id)}
                        aria-label={`Select ${control.code} - ${control.title}`}
                      />
                      <span className="drawer-multiselect-item-content">
                        <span className="drawer-multiselect-code">{control.code}</span>
                        <span className="drawer-multiselect-title">{control.title}</span>
                      </span>
                    </label>
                  ))}
                </div>
              )}
            </div>
          )}
        </div>
        {errors.controls && (
          <span id="controls-error" className="drawer-field-error">
            {errors.controls}
          </span>
        )}
        {form.selectedControlIds.size > 0 && (
          <div className="drawer-selected-controls-summary">
            <strong>{form.selectedControlIds.size}</strong> control{form.selectedControlIds.size !== 1 ? 's' : ''} selected
            {selectedControls.length > 0 && (
              <ul className="drawer-selected-controls-list">
                {selectedControls.map((control) => (
                  <li key={control.id}>
                    <span className="drawer-multiselect-code">{control.code}</span>
                    <span className="drawer-multiselect-title">{control.title}</span>
                    <button
                      type="button"
                      className="drawer-selected-controls-remove"
                      onClick={() => handleControlToggle(control.id)}
                      aria-label={`Remove ${control.code}`}
                      title="Remove"
                    >
                      ×
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}
      </div>
    </Drawer>
  )
}

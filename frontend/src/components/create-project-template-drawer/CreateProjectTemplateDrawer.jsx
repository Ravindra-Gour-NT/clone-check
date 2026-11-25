import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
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

/**
 * Create Project Template drawer: Portal Admins create templates with controls.
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {(data: { name: string, description: string, selectedControlIds: string[] }) => void} onSubmit
 */
export function CreateProjectTemplateDrawer({ open, onClose, onSubmit }) {
  const [form, setForm] = useState(EMPTY_FORM)
  const [errors, setErrors] = useState({})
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
      setForm(EMPTY_FORM)
      setErrors({})
      setControlSearchQuery("")
      setShowControlDropdown(false)
      setTimeout(() => nameInputRef.current?.focus(), 100)
    }
  }, [open])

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

  const handleSubmit = () => {
    const err = {}
    if (!isNameFilled) err.name = "Template name is required"
    if (!isFrameworkFilled) err.framework = "Framework is required"
    if (!isControlsSelected) err.controls = "At least one control must be selected"

    setErrors(err)
    if (Object.keys(err).length > 0) return

    onSubmit({
      name: nameTrim,
      framework: frameworkTrim,
      version: (form.version || "").trim() || null,
      description: (form.description || "").trim(),
      controlLibraryIds: Array.from(form.selectedControlIds),
    })
    onClose()
  }

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title="Create Project Template"
      panelClassName="drawer-panel--wide"
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleSubmit} disabled={!isFormValid}>
            Create Template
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
                <div className="drawer-multiselect-loading">Loading controls...</div>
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
          </div>
        )}
      </div>
    </Drawer>
  )
}

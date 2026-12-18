import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import { useDialog } from "../dialog/DialogProvider.jsx"
import { templateApi } from "../../service/templateApi.js"
import "../drawer/drawer.css"
import "./create-project-template-drawer.css"

const EMPTY_FORM = {
  name: "",
  framework: "ISO27001",
  version: "1.0",
  description: "",
  selectedControlIds: new Set(),
}

function formFromTemplate(template) {
  if (!template) return EMPTY_FORM
  return {
    name: template.name ?? "",
    framework: template.framework ?? EMPTY_FORM.framework,
    version: template.version ?? "1.0",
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
 * @param {(data: { name: string, framework: string, version: string, description: string, controlLibraryIds: number[] }) => Promise<boolean>} onSubmit
 *        Resolves true on success; the parent closes the drawer. On failure the drawer stays open with the user's input.
 */
export function CreateProjectTemplateDrawer({ open, onClose, onSubmit, template = null }) {
  const isEdit = Boolean(template)
  const dialog = useDialog()
  const [form, setForm] = useState(() => formFromTemplate(template))
  const [errors, setErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const [controls, setControls] = useState([])
  const [loading, setLoading] = useState(false)
  const [showControlDropdown, setShowControlDropdown] = useState(false)
  const [showSelectedControls, setShowSelectedControls] = useState(false)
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
      setShowSelectedControls(false)
      setTimeout(() => nameInputRef.current?.focus(), 100)
    }
  }, [open, template])

  // Close dropdown when clicking outside
  useEffect(() => {
    const handleClickOutside = (event) => {
      if (controlDropdownRef.current && !controlDropdownRef.current.contains(event.target)) {
        setShowControlDropdown(false)
        setShowSelectedControls(false)
      }
    }

    if (showControlDropdown || showSelectedControls) {
      document.addEventListener("mousedown", handleClickOutside)
      return () => document.removeEventListener("mousedown", handleClickOutside)
    }
  }, [showControlDropdown, showSelectedControls])

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: null }))
  }

  const handleControlToggle = (controlId) => {
    if (!form.selectedControlIds.has(controlId) && errors.controls) {
      setErrors((current) => ({ ...current, controls: null }))
    }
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
  const versionTrim = (form.version || "").trim()
  const descriptionTrim = (form.description || "").trim()
  const isNameFilled = nameTrim.length > 0
  const isFrameworkFilled = frameworkTrim.length > 0
  const isVersionFilled = versionTrim.length > 0
  const isDescriptionFilled = descriptionTrim.length > 0
  const isControlsSelected = form.selectedControlIds.size > 0

  const selectedControls = controls.filter((c) => form.selectedControlIds.has(c.id))

  const handleSubmit = async () => {
    const err = {}
    if (!isNameFilled) err.name = "Template name is required"
    if (!isFrameworkFilled) err.framework = "Framework is required"
    if (!isVersionFilled) err.version = "Version is required"
    if (!isDescriptionFilled) err.description = "Description is required"
    if (!isControlsSelected) err.controls = "At least one control must be selected"

    setErrors(err)
    if (Object.keys(err).length > 0) {
      await dialog.alert({
        title: "Required details missing",
        message: "You need to fill in the details.",
      })
      return
    }

    setSubmitting(true)
    try {
      await onSubmit({
        name: nameTrim,
        framework: frameworkTrim,
        version: versionTrim,
        description: descriptionTrim,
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
          <Button variant="primary" onClick={handleSubmit} disabled={submitting} loading={submitting}>
            {submitting ? (isEdit ? "Updating..." : "Creating...") : (isEdit ? "Save Changes" : "Create Template")}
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
          Version <span className="modal-required">*</span>
        </label>
        <input
          type="text"
          id="template-version"
          className={`drawer-input ${errors.version ? "drawer-field--error" : ""}`}
          value={form.version}
          onChange={(e) => handleChange("version", e.target.value)}
          placeholder=" "
          maxLength={50}
          aria-required="true"
          aria-invalid={!!errors.version}
          aria-describedby={errors.version ? "template-version-error" : undefined}
        />
        {errors.version && (
          <span id="template-version-error" className="drawer-field-error">
            {errors.version}
          </span>
        )}
      </div>

      <div className={`drawer-field ${form.description ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="template-description">
          Description <span className="modal-required">*</span>
        </label>
        <textarea
          id="template-description"
          className={`drawer-input drawer-textarea ${errors.description ? "drawer-field--error" : ""}`}
          value={form.description}
          onChange={(e) => handleChange("description", e.target.value)}
          placeholder=" "
          rows={3}
          aria-required="true"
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
              onFocus={() => {
                setShowSelectedControls(false)
                setShowControlDropdown(true)
              }}
              aria-required="true"
              aria-invalid={!!errors.controls}
              aria-describedby={errors.controls ? "controls-error" : undefined}
            />
            <span className="drawer-multiselect-count">
              {form.selectedControlIds.size > 0 && (
                <button
                  type="button"
                  className="drawer-multiselect-badge"
                  aria-label={`Preview ${form.selectedControlIds.size} selected controls`}
                  aria-expanded={showSelectedControls}
                  onClick={() => {
                    setShowControlDropdown(false)
                    setShowSelectedControls((visible) => !visible)
                  }}
                >
                  {form.selectedControlIds.size}
                </button>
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
                    <label
                      key={control.id}
                      className={`drawer-multiselect-item ${
                        form.selectedControlIds.has(control.id)
                          ? "drawer-multiselect-item--selected"
                          : ""
                      }`}
                    >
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

          {showSelectedControls && (
            <div
              className="drawer-selected-controls-preview"
              role="region"
              aria-label="Selected controls preview"
            >
              <strong>
                {form.selectedControlIds.size} selected control
                {form.selectedControlIds.size === 1 ? "" : "s"}
              </strong>
              {selectedControls.length > 0 ? (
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
              ) : (
                <p className="drawer-selected-controls-empty">
                  {loading
                    ? "Selected controls are loading."
                    : "Selected controls could not be loaded."}
                </p>
              )}
            </div>
          )}
        </div>
        {errors.controls && (
          <span id="controls-error" className="drawer-field-error">
            {errors.controls}
          </span>
        )}
      </div>
    </Drawer>
  )
}

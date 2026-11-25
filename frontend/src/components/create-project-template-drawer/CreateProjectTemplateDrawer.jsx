import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { getControls } from "../../service/controlApi.js"
import { normalizeSearchText, normalizeCode } from "../../utils/search.js"
import "../drawer/drawer.css"
import "./create-project-template-drawer.css"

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
  description: "",
  framework: "",
  version: "1.0",
  reason: "",
  selectedControlIds: new Set(),
}

/**
 * Create / Edit Project Template drawer: Portal Admins create or update templates with controls.
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {(data: { name: string, description: string, framework: string, version: string, reason: string, selectedControlIds: string[] }) => void} onSubmit
 * @param {{ name?: string, description?: string, framework?: string, version?: string, selectedControlIds?: number[] }} [editTemplate] When provided, the drawer opens in edit mode prefilled with this data.
 */
export function CreateProjectTemplateDrawer({ open, onClose, onSubmit, editTemplate = null }) {
  const isEditMode = !!editTemplate
  const [form, setForm] = useState(EMPTY_FORM)
  const [errors, setErrors] = useState({})
  const [controls, setControls] = useState([])
  const [loading, setLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [showControlDropdown, setShowControlDropdown] = useState(false)
  const [controlSearchQuery, setControlSearchQuery] = useState("")
  const nameInputRef = useRef(null)
  const controlDropdownRef = useRef(null)

  // Fetch controls on mount
  useEffect(() => {
    const fetchControls = async () => {
      setLoading(true)
      try {
        const controlsRes = await getControls()
        const formatted = controlsRes.map((c) => ({
          id: c.id,
          code: c.controlCode ?? "N/A",
          title: c.controlStatement ?? "Untitled",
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

  // Reset (or prefill in edit mode) form when drawer opens
  useEffect(() => {
    if (open) {
      if (editTemplate) {
        setForm({
          name: editTemplate.name ?? "",
          description: editTemplate.description ?? "",
          framework: editTemplate.framework ?? "",
          version: editTemplate.version ?? "1.0",
          reason: "",
          selectedControlIds: new Set(editTemplate.selectedControlIds ?? []),
        })
      } else {
        setForm(EMPTY_FORM)
      }
      setErrors({})
      setControlSearchQuery("")
      setShowControlDropdown(false)
      setTimeout(() => nameInputRef.current?.focus(), 100)
    }
  }, [open, editTemplate])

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

  // Filter controls: every word typed must appear in the code or the statement
  // (any order, any case, extra spaces ignored; "cc61" / "CC 6.1" also match "CC6.1")
  const searchWords = normalizeSearchText(controlSearchQuery).split(" ").filter(Boolean)

  const filteredControls = controls.filter((control) => {
    if (searchWords.length === 0) return true

    const title = normalizeSearchText(control.title)
    const code = normalizeSearchText(control.code)
    const compactCode = normalizeCode(control.code)

    return searchWords.every((word) => {
      const compactWord = normalizeCode(word)
      return (
        title.includes(word) ||
        code.includes(word) ||
        (compactWord !== "" && compactCode.includes(compactWord))
      )
    })
  })

  const nameTrim = (form.name || "").trim()
  const versionTrim = (form.version || "").trim()
  const isNameFilled = nameTrim.length > 0
  const isFrameworkFilled = !!form.framework
  const isVersionFilled = versionTrim.length > 0
  const isControlsSelected = form.selectedControlIds.size > 0
  const isFormValid = isNameFilled && isFrameworkFilled && isVersionFilled && isControlsSelected

  const handleSubmit = async () => {
    if (!isFormValid || submitting) return
    const err = {}
    if (!isNameFilled) err.name = "Template name is required"
    if (!isFrameworkFilled) err.framework = "Framework is required"
    if (!isVersionFilled) err.version = "Version is required"
    if (!isControlsSelected) err.controls = "At least one control must be selected"

    setErrors(err)
    if (Object.keys(err).length > 0) return

    // The parent closes the drawer only when the save succeeds; on an error
    // (e.g. same name + version already exists) the drawer stays open with the
    // user's input so they can correct it.
    setSubmitting(true)
    try {
      await onSubmit({
        name: nameTrim,
        description: (form.description || "").trim(),
        framework: form.framework,
        version: versionTrim,
        reason: (form.reason || "").trim(),
        selectedControlIds: Array.from(form.selectedControlIds),
      })
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title={isEditMode ? "Edit Project Template" : "Create Project Template"}
      panelClassName="drawer-panel--wide"
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleSubmit} disabled={!isFormValid || submitting}>
            {isEditMode ? "Update Template" : "Create Template"}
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
        <label className="drawer-field-group-label" htmlFor="template-framework">
          Framework <span className="modal-required">*</span>
        </label>
        <select
          id="template-framework"
          className={`drawer-select ${errors.framework ? "drawer-field--error" : ""}`}
          value={form.framework}
          onChange={(e) => handleChange("framework", e.target.value)}
          aria-required="true"
          aria-invalid={!!errors.framework}
          aria-describedby={errors.framework ? "template-framework-error" : undefined}
        >
          <option value="">-- Select Framework --</option>
          {FRAMEWORKS.map((fw) => (
            <option key={fw.value} value={fw.value}>
              {fw.label}
            </option>
          ))}
        </select>
        {errors.framework && (
          <span id="template-framework-error" className="drawer-field-error">
            {errors.framework}
          </span>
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

      <div className={`drawer-field ${form.reason ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="template-reason">
          Reason <span className="drawer-field-optional">(optional)</span>
        </label>
        <textarea
          id="template-reason"
          className="drawer-input drawer-textarea"
          value={form.reason}
          onChange={(e) => handleChange("reason", e.target.value)}
          placeholder=" "
          rows={2}
          aria-label="Reason for creating this template (optional)"
        />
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

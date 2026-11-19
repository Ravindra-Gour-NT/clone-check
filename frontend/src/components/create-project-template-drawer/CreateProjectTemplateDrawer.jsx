import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { getControls } from "../../service/controlApi.js"
import "../drawer/drawer.css"
import "./create-project-template-drawer.css"

const FRAMEWORK_OPTIONS = [
  { value: "SOC2", label: "SOC 2" },
  { value: "ISO27001", label: "ISO 27001" },
  { value: "HIPAA", label: "HIPAA" },
  { value: "PCI_DSS", label: "PCI-DSS" },
  { value: "NIST", label: "NIST CSF" },
  { value: "CIS", label: "CIS Controls" },
]

const EMPTY_FORM = {
  name: "",
  framework: "SOC2",
  version: "2026.1",
  description: "",
  selectedControlIds: new Set(),
}

/**
 * Create Project Template drawer: Portal Admins create templates with controls.
 */
export function CreateProjectTemplateDrawer({ open, onClose, onSubmit }) {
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
        const formatted = Array.isArray(controlsRes)
          ? controlsRes.map((c) => ({
              id: c.id,
              code: c.controlCode ?? "N/A",
              title: c.controlStatement ?? "Untitled",
            }))
          : []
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
      setSubmitting(false)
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
  const isNameFilled = nameTrim.length > 0
  const isControlsSelected = form.selectedControlIds.size > 0
  const isFormValid = isNameFilled && isControlsSelected

  const handleSubmit = async () => {
    if (!isFormValid || submitting) return
    const err = {}
    if (!isNameFilled) err.name = "Template name is required"
    if (!isControlsSelected) err.controls = "At least one control must be selected"

    setErrors(err)
    if (Object.keys(err).length > 0) return

    setSubmitting(true)
    try {
      await onSubmit({
        name: nameTrim,
        framework: form.framework,
        version: (form.version || "").trim(),
        description: (form.description || "").trim(),
        controlLibraryIds: Array.from(form.selectedControlIds),
      })
      onClose()
    } catch (e) {
      console.error(e)
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title="Create Project Template"
      panelClassName="drawer-panel--wide"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleSubmit} disabled={!isFormValid || submitting}>
            {submitting ? "Creating..." : "Create Template"}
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
          placeholder="e.g. SOC 2 Type II - Core"
          aria-required="true"
        />
        {errors.name && <span className="drawer-field-error">{errors.name}</span>}
      </div>

      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "16px", marginBottom: "16px" }}>
        <div className="drawer-field drawer-field--float">
          <label className="drawer-field-label" htmlFor="template-framework">
            Framework <span className="modal-required">*</span>
          </label>
          <select
            id="template-framework"
            className="drawer-input"
            value={form.framework}
            onChange={(e) => handleChange("framework", e.target.value)}
          >
            {FRAMEWORK_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
        </div>

        <div className={`drawer-field ${form.version ? "drawer-field--float" : ""}`}>
          <label className="drawer-field-label" htmlFor="template-version">
            Version
          </label>
          <input
            type="text"
            id="template-version"
            className="drawer-input"
            value={form.version}
            onChange={(e) => handleChange("version", e.target.value)}
            placeholder="e.g. 2026.1"
          />
        </div>
      </div>

      <div className={`drawer-field ${form.description ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="template-description">
          Description <span className="drawer-field-optional">(optional)</span>
        </label>
        <textarea
          id="template-description"
          className="drawer-input drawer-textarea"
          value={form.description}
          onChange={(e) => handleChange("description", e.target.value)}
          placeholder="Purpose and scope of this template..."
          rows={3}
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
        {errors.controls && <span className="drawer-field-error">{errors.controls}</span>}
        {form.selectedControlIds.size > 0 && (
          <div className="drawer-selected-controls-summary">
            <strong>{form.selectedControlIds.size}</strong> control{form.selectedControlIds.size !== 1 ? "s" : ""} selected
          </div>
        )}
      </div>
    </Drawer>
  )
}

CreateEntityDrawer 
import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import "../drawer/drawer.css"
import {validateDescription, validateTitle} from "../../utils/validations.js"

const FORM_EMPTY = { name: "", description: "", status: true, creationNote: "" }
const UNIQUE_NAME_ERROR = "This name is already in use."

/**
 * Reusable "Create Entity" right-side drawer with floating labels, unique-name validation, and sticky footer.
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {string} title - e.g. "Create New Control Family"
 * @param {string} submitButtonLabel - e.g. "Create Control Family"
 * @param {string[]} existingNames - Names already in use (for real-time unique validation)
 * @param {(data: { name: string, description: string, status: boolean, creationNote: string }) => Promise<boolean | void>} onSubmit
 * @param {string} [nameLabel="Name"]
 * @param {string} [descriptionLabel="Description"]
 * @param {string} [loadingButtonLabel="Creating..."]
 * @param {React.ReactNode} [children] - Optional additional fields
 * @param {boolean} [isAdditionalFieldsValid=true] - Additional-field validity for submit
 */
export function CreateEntityDrawer({
  open,
  onClose,
  title,
  submitButtonLabel,
  existingNames = [],
  onSubmit,
  nameLabel = "Name",
  descriptionLabel = "Description",
  loadingButtonLabel = "Creating...",
  children,
  isAdditionalFieldsValid = true,
}) {
  const [form, setForm] = useState(FORM_EMPTY)
  const [errors, setErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const nameInputRef = useRef(null)

  useEffect(() => {
    if (open) {
      setForm(FORM_EMPTY)
      setErrors({})
      setTimeout(() => nameInputRef.current?.focus(), 100)
    }
  }, [open])

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: null }))
  }

  const nameTrim = (form.name || "").trim()
  const isDuplicateName =
    nameTrim.length > 0 &&
    existingNames.some((existing) => (existing || "").trim().toLowerCase() === nameTrim.toLowerCase())
  const nameError = isDuplicateName ? UNIQUE_NAME_ERROR : errors.name
  const descriptionTrim = (form.description || "").trim()
  const isNameFilled = nameTrim.length > 0
  const isDescriptionFilled = descriptionTrim.length > 0
  const isFormValid =
    isNameFilled &&
    !isDuplicateName &&
    isDescriptionFilled &&
    isAdditionalFieldsValid

  const handleSubmit = async () => {
    if (!isFormValid || submitting) return
    const err = {}
    const nameError = validateTitle(form.name)
    if (nameError) err.name = nameError
    if (isDuplicateName) err.name = UNIQUE_NAME_ERROR
    const descError = validateDescription(form.description)
    if (descError) err.description = descError
    setErrors(err)
    if (Object.keys(err).length > 0) return
    setSubmitting(true)
    try {
      const succeeded = await onSubmit({
        name: nameTrim,
        description: descriptionTrim,
        status: form.status,
        creationNote: (form.creationNote || "").trim(),
      })
      if (succeeded !== false) onClose()
    } finally {
      setSubmitting(false)
    }
  }

  const handleClose = () => {
    if (!submitting) onClose()
  }

  return (
    <Drawer
      open={open}
      onClose={handleClose}
      title={title}
      footer={
        <>
          <Button variant="ghost" onClick={handleClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            variant="primary"
            onClick={handleSubmit}
            disabled={!isFormValid || submitting}
            loading={submitting}
            loadingLabel={loadingButtonLabel}
          >
            {submitButtonLabel}
          </Button>
        </>
      }
    >
      <div className={`drawer-field ${form.name ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="create-entity-name">
          {nameLabel} <span className="modal-required">*</span>
        </label>
        <input
          ref={nameInputRef}
          type="text"
          id="create-entity-name"
          className={`drawer-input ${nameError ? "drawer-field--error" : ""}`}
          value={form.name}
          maxLength={200}
          onChange={(e) => handleChange("name", e.target.value)}
          placeholder=" "
          aria-required="true"
          aria-invalid={!!nameError}
          aria-describedby={nameError ? "create-entity-name-error" : undefined}
        />
        {nameError && (
          <span id="create-entity-name-error" className="drawer-field-error">
            {nameError}
          </span>
        )}
      </div>

      {children}

      <div className={`drawer-field ${form.description ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="create-entity-description">
          {descriptionLabel} <span className="modal-required">*</span>
        </label>
        <textarea
          id="create-entity-description"
          className={`drawer-input drawer-textarea ${errors.description ? "drawer-field--error" : ""}`}
          value={form.description}
          onChange={(e) => handleChange("description", e.target.value)}
          placeholder=" "
          rows={3}
          maxLength={1000}
          aria-required="true"
          aria-invalid={!!errors.description}
          aria-describedby={errors.description ? "create-entity-desc-error" : undefined}
        />
        {errors.description && (
          <span id="create-entity-desc-error" className="drawer-field-error">
            {errors.description}
          </span>
        )}
      </div>

      <div className="drawer-field-group-label">Status</div>
      <div className="drawer-status-row">
        <span
          className={`drawer-status-badge ${form.status ? "drawer-status-badge--active" : "drawer-status-badge--inactive"}`}
          aria-hidden
        >
          {form.status ? "Active" : "Inactive"}
        </span>
        <Toggle checked={form.status} onChange={(active) => handleChange("status", active)} variant="primary" />
      </div>

      <div className={`drawer-field ${form.creationNote ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="create-entity-note">
          Creation Note <span className="drawer-field-optional">(optional)</span>
        </label>
        <textarea
          id="create-entity-note"
          className="drawer-input drawer-textarea"
          value={form.creationNote}
          onChange={(e) => handleChange("creationNote", e.target.value)}
          placeholder="Enter creation note (optional)"
          rows={2}
          aria-label="Creation note (optional)"
        />
      </div>
    </Drawer>
  )
}
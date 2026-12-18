import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import "../drawer/drawer.css"
import { validateTitle, validateDescription } from "../../utils/validations.js"

const UNIQUE_NAME_ERROR = "This name is already in use."

/**
 * Edit Policy drawer: name, description, status (below description). Status badge (Green/Grey) + toggle.
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {{ id: string, name: string, description: string, status: string | boolean }} policy - Policy being edited
 * @param {string[]} existingNames - Other policy names (exclude current) for unique validation
 * @param {(data: { name: string, description: string, status: boolean }) => Promise<boolean | void>} onSubmit
 */
export function EditPolicyDrawer({
  open,
  onClose,
  policy,
  existingNames = [],
  onSubmit,
}) {
  const isActive =
    policy?.status === true ||
    policy?.status === "ACTIVE" ||
    policy?.status === "Active"
  const [form, setForm] = useState({
    name: policy?.name ?? "",
    description: policy?.description ?? "",
    status: isActive,
  })
  const [errors, setErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const nameInputRef = useRef(null)

  useEffect(() => {
    if (open && policy) {
      const active =
        policy.status === true ||
        policy.status === "ACTIVE" ||
        policy.status === "Active"
      setForm({
        name: policy.name ?? "",
        description: policy.description ?? "",
        status: active,
      })
      setErrors({})
      setTimeout(() => nameInputRef.current?.focus(), 100)
    }
  }, [open, policy])

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: null }))
  }

  const nameTrim = (form.name || "").trim()
  const othersNames = (existingNames || []).filter((n) => (n || "").trim().toLowerCase() !== (policy?.name || "").trim().toLowerCase())
  const isDuplicateName =
    nameTrim.length > 0 &&
    othersNames.some((existing) => (existing || "").trim().toLowerCase() === nameTrim.toLowerCase())
  const nameError = isDuplicateName ? UNIQUE_NAME_ERROR : errors.name
  const descriptionTrim = (form.description || "").trim()
  const isNameFilled = nameTrim.length > 0
  const isDescriptionFilled = descriptionTrim.length > 0
  const isFormValid = isNameFilled && !isDuplicateName && isDescriptionFilled

  const handleSubmit = async () => {
    if (!isFormValid || submitting) return
    const err = {}
    const titleError = validateTitle(form.name)
    if (titleError) err.name = titleError
    if (isDuplicateName) err.name = UNIQUE_NAME_ERROR
    const descError = validateDescription(form.description)
    if (descError) err.description = descError
    setErrors(err)
    if (Object.keys(err).length > 0) return
    setSubmitting(true)
    let succeeded
    try {
      succeeded = await onSubmit({
        name: nameTrim,
        description: descriptionTrim,
        status: form.status,
      })
    } finally {
      setSubmitting(false)
    }
    if (succeeded !== false) onClose()
  }

  const handleClose = () => {
    if (!submitting) onClose()
  }

  if (!policy) return null

  return (
    <Drawer
      open={open}
      onClose={handleClose}
      title="Edit Policy"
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
            loadingLabel="Updating..."
          >
            Save Changes
          </Button>
        </>
      }
    >
      <div className={`drawer-field ${form.name ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="edit-policy-name">
          Policy Name <span className="modal-required">*</span>
        </label>
        <input
          ref={nameInputRef}
          type="text"
          id="edit-policy-name"
          className={`drawer-input ${nameError ? "drawer-field--error" : ""}`}
          value={form.name}
          onChange={(e) => handleChange("name", e.target.value)}
          disabled={submitting}
          placeholder=" "
          aria-required="true"
          aria-invalid={!!nameError}
          aria-describedby={nameError ? "edit-policy-name-error" : undefined}
        />
        {nameError && (
          <span id="edit-policy-name-error" className="drawer-field-error">
            {nameError}
          </span>
        )}
      </div>

      <div className={`drawer-field ${form.description ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="edit-policy-description">
          Description <span className="modal-required">*</span>
        </label>
        <textarea
          id="edit-policy-description"
          className={`drawer-input drawer-textarea ${errors.description ? "drawer-field--error" : ""}`}
          value={form.description}
          onChange={(e) => handleChange("description", e.target.value)}
          disabled={submitting}
          placeholder=" "
          rows={3}
          aria-required="true"
          aria-invalid={!!errors.description}
          aria-describedby={errors.description ? "edit-policy-desc-error" : undefined}
        />
        {errors.description && (
          <span id="edit-policy-desc-error" className="drawer-field-error">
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
        <Toggle checked={form.status} onChange={(active) => handleChange("status", active)} variant="primary" disabled={submitting} />
      </div>
    </Drawer>
  )
}
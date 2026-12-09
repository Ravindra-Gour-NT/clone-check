import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import "../drawer/drawer.css"
import "./create-policy-drawer.css"
import { validateTitle, validateDescription } from "../../utils/validations.js"

const FORM_EMPTY = { name: "", description: "", status: true, creationNote: "" }
const UNIQUE_NAME_ERROR = "This name is already in use."
const ALLOWED_POLICY_FILE_EXTENSIONS = new Set([
  "pdf",
  "doc",
  "docx",
  "xls",
  "xlsx",
  "csv",
  "png",
  "jpg",
  "jpeg",
])
const POLICY_FILE_TYPES_LABEL =
  "PDF, DOC, DOCX, XLS, XLSX, CSV, PNG, JPG, or JPEG"

/**
 * Add Policy drawer: basic details (name, description, status) plus a required document upload.
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {string[]} existingNames - Names already in use (for unique validation)
 * @param {(data: { name: string, description: string, status: boolean, creationNote: string, file: File }) => void} onSubmit
 */
export function CreatePolicyDrawer({
  open,
  onClose,
  existingNames = [],
  onSubmit,
  submitting = false,
}) {
  const [form, setForm] = useState(FORM_EMPTY)
  const [file, setFile] = useState(/** @type {File | null} */ (null))
  const [errors, setErrors] = useState({})
  const [fileError, setFileError] = useState("")
  const nameInputRef = useRef(null)
  const fileInputRef = useRef(null)

  useEffect(() => {
    if (open) {
      setForm(FORM_EMPTY)
      setFile(null)
      setErrors({})
      setFileError("")
      setTimeout(() => nameInputRef.current?.focus(), 100)
    }
  }, [open])

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: null }))
  }

  const handleFileChange = (e) => {
    const chosen = e.target.files?.[0]
    if (!chosen) {
      setFile(null)
      return
    }

    const extension = chosen.name.split(".").pop()?.toLowerCase()
    if (!extension || !ALLOWED_POLICY_FILE_EXTENSIONS.has(extension)) {
      setFile(null)
      setFileError(`Unsupported file type. Choose ${POLICY_FILE_TYPES_LABEL}.`)
      e.target.value = ""
      return
    }

    setFile(chosen)
    setFileError("")
  }

  const openFileBrowse = () => fileInputRef.current?.click()

  const nameTrim = (form.name || "").trim()
  const isDuplicateName =
    nameTrim.length > 0 &&
    existingNames.some((existing) => (existing || "").trim().toLowerCase() === nameTrim.toLowerCase())
  const nameError = isDuplicateName ? UNIQUE_NAME_ERROR : errors.name
  const descriptionTrim = (form.description || "").trim()
  const isNameFilled = nameTrim.length > 0
  const isDescriptionFilled = descriptionTrim.length > 0
  const isFileFilled = file != null
  const isFormValid = isNameFilled && !isDuplicateName && isDescriptionFilled && isFileFilled

  const handleSubmit = async () => {
    if (!isFormValid || submitting) return
    const err = {}
    const titleError = validateTitle(form.name)
    if (titleError) err.name = titleError
    if (isDuplicateName) err.name = UNIQUE_NAME_ERROR

    const descError = validateDescription(form.description)
    if (descError) err.description = descError
    setErrors(err)
    setFileError(isFileFilled ? "" : "Required")
    if (Object.keys(err).length > 0 || !isFileFilled) return
    const submitted = await onSubmit({
      name: nameTrim,
      description: descriptionTrim,
      status: form.status,
      creationNote: (form.creationNote || "").trim(),
      file: file ?? undefined,
    })
    if (submitted !== false) onClose()
  }

  return (
    <Drawer
      open={open}
      onClose={() => !submitting && onClose()}
      title="Add New Policy"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            variant="primary"
            onClick={handleSubmit}
            disabled={!isFormValid}
            loading={submitting}
          >
            {submitting ? "Uploading..." : "Create Policy"}
          </Button>
        </>
      }
    >
      <div className={`drawer-field ${form.name ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="create-policy-name">
          Policy Name <span className="modal-required">*</span>
        </label>
        <input
          ref={nameInputRef}
          type="text"
          id="create-policy-name"
          className={`drawer-input ${nameError ? "drawer-field--error" : ""}`}
          value={form.name}
          onChange={(e) => handleChange("name", e.target.value)}
          disabled={submitting}
          placeholder=" "
          aria-required="true"
          aria-invalid={!!nameError}
          aria-describedby={nameError ? "create-policy-name-error" : undefined}
        />
        {nameError && (
          <span id="create-policy-name-error" className="drawer-field-error">
            {nameError}
          </span>
        )}
      </div>

      <div className={`drawer-field ${form.description ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="create-policy-description">
          Description <span className="modal-required">*</span>
        </label>
        <textarea
          id="create-policy-description"
          className={`drawer-input drawer-textarea ${errors.description ? "drawer-field--error" : ""}`}
          value={form.description}
          onChange={(e) => handleChange("description", e.target.value)}
          disabled={submitting}
          placeholder=" "
          rows={3}
          aria-required="true"
          aria-invalid={!!errors.description}
          aria-describedby={errors.description ? "create-policy-desc-error" : undefined}
        />
        {errors.description && (
          <span id="create-policy-desc-error" className="drawer-field-error">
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
        <Toggle
          checked={form.status}
          onChange={(active) => handleChange("status", active)}
          variant="primary"
          disabled={submitting}
        />
      </div>

      <div className="create-policy-drawer-file">
        <span className="drawer-field-group-label">Upload file<span className="modal-required">*</span></span>
        <div className="create-policy-drawer-file-row">
          <input
            ref={fileInputRef}
            type="file"
            accept=".pdf,.doc,.docx,.xls,.xlsx,.csv,.png,.jpg,.jpeg"
            onChange={handleFileChange}
            className="create-policy-drawer-file-input"
            disabled={submitting}
            aria-label="Choose policy document (required)"
            aria-required="true"
            aria-invalid={Boolean(fileError)}
          />
          <Button
            variant="secondary"
            type="button"
            onClick={openFileBrowse}
            disabled={submitting}
          >
            Browse
          </Button>
          {file && (
            <span className="create-policy-drawer-file-name" title={file.name}>
              {file.name}
            </span>
          )}
        </div>
        {fileError && <span className="drawer-field-error">{fileError}</span>}
        <p className="create-policy-drawer-file-hint">
          Accepted: {POLICY_FILE_TYPES_LABEL}
        </p>
      </div>

      <div className={`drawer-field ${form.creationNote ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="create-policy-note">
          Creation Note <span className="drawer-field-optional">(optional)</span>
        </label>
        <textarea
          id="create-policy-note"
          className="drawer-input drawer-textarea"
          value={form.creationNote}
          onChange={(e) => handleChange("creationNote", e.target.value)}
          disabled={submitting}
          placeholder=" "
          rows={2}
          aria-label="Creation note (optional)"
        />
      </div>
    </Drawer>
  )
}

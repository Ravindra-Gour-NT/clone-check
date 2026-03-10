import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import "../drawer/drawer.css"
import "./control-form-drawer.css"

const EMPTY_FORM = {
  controlCode: "",
  title: "",
  description: "",
  familyId: "",
  tscId: "",
  policyId: "",
  status: true,
  reasonForChange: "",
}

/**
 * Add/Edit Control slide-over drawer.
 * Reason for Change is required when (edit mode and (status toggled or any metadata updated)).
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {"add" | "edit"} mode
 * @param {{ id: string, title: string, description?: string, familyId: string, tscId: string, policyId?: string | null, status?: boolean } | null} control - For edit mode
 * @param {Array<{ id: string, title: string }>} families
 * @param {Array<{ id: string, title: string }>} criteria - TSC list
 * @param {Array<{ id: string, name: string }>} policies
 * @param {(data: { title: string, description: string, familyId: string, tscId: string, policyId: string | null, status: boolean, reasonForChange?: string }) => void} onSubmit
 */
export function ControlFormDrawer({
  open,
  onClose,
  mode,
  control = null,
  families = [],
  criteria = [],
  policies = [],
  onSubmit,
}) {
  const initialRef = useRef(null)
  const [form, setForm] = useState(EMPTY_FORM)
  const [errors, setErrors] = useState({})
  const titleRef = useRef(null)

  const isEdit = mode === "edit"

  useEffect(() => {
    if (open) {
      if (isEdit && control) {
        const initial = {
          controlCode: control.controlCode ?? "",
          title: control.title ?? "",
          description: control.description ?? "",
          familyId: control.familyId ?? "",
          tscId: control.tscId ?? "",
          policyId: control.policyId ?? "",
          status: control.status !== false,
          reasonForChange: "",
        }
        initialRef.current = { ...initial, status: initial.status }
        setForm(initial)
      } else {
        initialRef.current = null
        setForm({
          ...EMPTY_FORM,
          familyId: "",
          tscId: "",
        })
      }
      setErrors({})
      setTimeout(() => titleRef.current?.focus(), 100)
    }
  }, [open, isEdit, control, families, criteria])

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: null }))
  }

  const hasMetadataOrStatusChanged = () => {
    if (!isEdit || !initialRef.current) return false
    const i = initialRef.current
    return (
      (form.title || "").trim() !== (i.title || "").trim() ||
      (form.description || "").trim() !== (i.description || "").trim() ||
      form.familyId !== i.familyId ||
      form.tscId !== i.tscId ||
      (form.policyId || "") !== (i.policyId || "") ||
      form.status !== i.status
    )
  }

  const requiresReason = hasMetadataOrStatusChanged()
  const titleTrim = (form.title || "").trim()
  const isTitleFilled = titleTrim.length > 0
  const isReasonFilled = (form.reasonForChange || "").trim().length > 0
  const isFormValid = isTitleFilled && (!requiresReason || isReasonFilled)

  const handleSubmit = () => {
    const err = {}
    if (!(form.controlCode || "").trim())
      err.controlCode = "Required"
    if (!isTitleFilled) err.title = "Required"
    if (requiresReason && !isReasonFilled) err.reasonForChange = "Required when status or metadata is updated"
    setErrors(err)
    if (Object.keys(err).length > 0) return

    onSubmit({
      controlCode: (form.controlCode || "").trim(),
      title: titleTrim,
      description: (form.description || "").trim(),
      familyId: form.familyId || "",
      tscId: form.tscId || "",
      policyId: form.policyId && form.policyId !== "" ? form.policyId : null,
      status: form.status,
      reasonForChange: requiresReason ? (form.reasonForChange || "").trim() : undefined,
    })
    onClose()
  }

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title={isEdit ? "Edit Control" : "Add Control"}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleSubmit} disabled={!isFormValid}>
            {isEdit ? "Save Changes" : "Add Control"}
          </Button>
        </>
      }
    >
      <div className={`drawer-field ${form.controlCode ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="control-form-code">
          Control Code <span className="modal-required">*</span>
        </label>
        <input
            type="text"
            id="control-form-code"
            className={`drawer-input ${errors.controlCode ? "drawer-field--error" : ""}`}
            value={form.controlCode}
            onChange={(e) => handleChange("controlCode", e.target.value)}
            placeholder=" "
            aria-required="true"
        />
        {errors.controlCode && <span className="drawer-field-error">{errors.controlCode}</span>}
      </div>

      <div className={`drawer-field ${form.title ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="control-form-title">
          Title <span className="modal-required">*</span>
        </label>
        <input
          ref={titleRef}
          type="text"
          id="control-form-title"
          className={`drawer-input ${errors.title ? "drawer-field--error" : ""}`}
          value={form.title}
          onChange={(e) => handleChange("title", e.target.value)}
          placeholder=" "
          aria-required="true"
          aria-invalid={!!errors.title}
        />
        {errors.title && <span className="drawer-field-error">{errors.title}</span>}
      </div>

      <div className={`drawer-field ${form.description ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="control-form-description">
          Description
        </label>
        <textarea
          id="control-form-description"
          className="drawer-input drawer-textarea"
          value={form.description}
          onChange={(e) => handleChange("description", e.target.value)}
          placeholder=" "
          rows={3}
        />
      </div>

      <div className="drawer-field">
        <label className="drawer-field-group-label" htmlFor="control-form-family">
          Family
        </label>
        <select
          id="control-form-family"
          className="drawer-select"
          value={form.familyId}
          onChange={(e) => handleChange("familyId", e.target.value)}
        >
          <option value="">NA</option>
          {families.map((f) => (
            <option key={f.id} value={f.id}>
              {f.title}
            </option>
          ))}
        </select>
      </div>

      <div className="drawer-field">
        <label className="drawer-field-group-label" htmlFor="control-form-tsc">
          Trust Service Criteria
        </label>
        <select
          id="control-form-tsc"
          className="drawer-select"
          value={form.tscId}
          onChange={(e) => handleChange("tscId", e.target.value)}
        >
          <option value="">NA</option>
          {criteria.map((c) => (
            <option key={c.id} value={c.id}>
              {c.title}
            </option>
          ))}
        </select>
      </div>

      <div className="drawer-field">
        <label className="drawer-field-group-label" htmlFor="control-form-policy">
          Policy Mapping
        </label>
        <select
          id="control-form-policy"
          className="drawer-select"
          value={form.policyId || ""}
          onChange={(e) => handleChange("policyId", e.target.value)}
        >
          <option value="">NA</option>
          {policies.map((p) => (
            <option key={p.id} value={p.id}>
              {p.name}
            </option>
          ))}
        </select>
      </div>

      <div className="drawer-field-group-label">Status</div>
      <div className="drawer-status-row">
        <span
          className={`drawer-status-badge ${form.status ? "drawer-status-badge--active" : "drawer-status-badge--inactive"}`}
          aria-hidden
        >
          {form.status ? "Active" : "Inactive"}
        </span>
        <Toggle checked={form.status} onChange={(on) => handleChange("status", on)} variant="primary" />
      </div>

      {isEdit && (
        <div className={`drawer-field ${form.reasonForChange ? "drawer-field--float" : ""}`}>
          <label className="drawer-field-label" htmlFor="control-form-reason">
            Reason for Edit {requiresReason && <span className="modal-required">*</span>}
          </label>
          <textarea
            id="control-form-reason"
            className={`drawer-input drawer-textarea ${errors.reasonForChange ? "drawer-field--error" : ""}`}
            value={form.reasonForChange}
            onChange={(e) => handleChange("reasonForChange", e.target.value)}
            placeholder=" "
            rows={2}
            aria-required={requiresReason}
          />
          {errors.reasonForChange && <span className="drawer-field-error">{errors.reasonForChange}</span>}
        </div>
      )}
    </Drawer>
  )
}

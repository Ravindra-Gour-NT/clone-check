import React, { useState, useEffect } from "react"
import { Button } from "../button/Button.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import { Drawer } from "../drawer/Drawer.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import { getControlById } from "../../service/controlApi.js"
import "./add-control-modal.css"
import {
  validateTitle,
  validateDescription,
  validateControlCode
} from "../../utils/validations.js"

const SECTIONS = [
  { id: "basics", label: "0. Control Basics", step: 0 },
  { id: "definition", label: "1. Simple Definition", step: 1 },
  { id: "purpose", label: "2. Purpose / Why It Matters", step: 2 },
  { id: "key-components", label: "3. Key Components / Elements", step: 3 },
  { id: "implementation", label: "4. Common Implementation Examples", step: 4 },
  { id: "evidence", label: "5. Evidence Examples", step: 5 },
  { id: "faq", label: "6. FAQ", step: 6 },
  { id: "relationship", label: "7. Relationship To Other Controls / Criteria", step: 7 },
  { id: "checklist", label: "8. Actionable Steps / Checklist", step: 8 },
  { id: "pitfalls", label: "9. Potential Pitfalls / Common Mistakes", step: 9 },
]

const CONTENT_SECTIONS = [
  { label: "1. Simple Definition", field: "controlDefinition", placeholder: "This control requires that your SaaS platform...", rows: 5 },
  { label: "2. Purpose / Why It Matters", field: "controlPurpose", placeholder: "The purpose of this control is to maintain...", rows: 5 },
  { label: "3. Key Components / Elements", field: "keyComponents", placeholder: "SaaS Solutions, Error Message Generation, Triggers...", rows: 5 },
  { label: "4. Common Implementation Examples", field: "implementation", placeholder: "Front-end validation, Back-end validation, Clear error messages...", rows: 5 },
  { label: "5. Evidence Examples", field: "evidenceExamples", placeholder: "Application design documentation, UI screenshots, test cases...", rows: 5 },
  { label: "6. FAQ", field: "faq", placeholder: "Q: Is client-side validation enough? A: No, never...", rows: 5 },
  { label: "7. Relationship To Other Controls / Criteria", field: "relationshipToOtherControls", placeholder: "Common Criteria, Integrity Criteria, Processing Integrity...", rows: 5 },
  { label: "8. Actionable Steps / Checklist", field: "checklist", placeholder: "Define validation requirements, Implement server-side validation...", rows: 5 },
  { label: "9. Potential Pitfalls / Common Mistakes", field: "pitfalls", placeholder: "Relying only on client-side validation, Generic error messages...", rows: 5 },
]

const EMPTY_FORM = {
  controlCode: "",
  controlStatement: "",
  controlFamilyId: "",
  trustServicesCriteriaId: "",
  policyId: "",
  controlDefinition: "",
  controlPurpose: "",
  keyComponents: "",
  implementation: "",
  primaryEvidence: [""],
  supplementaryEvidence: [""],
  faq: "",
  relationshipToOtherControls: "",
  checklist: "",
  pitfalls: "",
  isActive: true,
  reasonForEdit: "",
}

/**
 * Add or Edit Control: left nav (sections 1–9), right content with all fields.
 * useDrawer=true: opens as slide-over drawer. useDrawer=false: opens as centered modal.
 * mode='edit' with controlId: prefills from API and requires "Reason for edit". Control ID is read-only.
 */
export function AddControlModal({
  open,
  onClose,
  mode = "add",
  controlId = null,
  families = [],
  criteria = [],
  policies = [],
  allowIndependentMappings = false,
  onSubmit,
  useDrawer = false,
  organizationCopyMode = false,
  organizationCopyExists = false,
}) {
  const isEdit = mode === "edit"
  const [form, setForm] = useState(EMPTY_FORM)
  const [errors, setErrors] = useState({})
  const [loadingEdit, setLoadingEdit] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const closeForm = () => {
    if (!submitting) onClose()
  }
  const availableFamilies = allowIndependentMappings
    ? families
    : families.filter((family) => String(family.policyId) === String(form.policyId))
  const availableCriteria = allowIndependentMappings
    ? criteria
    : criteria.filter((criterion) => String(criterion.policyId) === String(form.policyId))

  useEffect(() => {
    if (!open) return
    if (isEdit && controlId) {
      setLoadingEdit(true)
      setErrors({})
      getControlById(controlId)
        .then((c) => {
          const primary = (c.evidencePoints || []).filter((p) => (p.type || "").toUpperCase() === "PRIMARY").map((p) => (p.description || "").trim())
          const supplementary = (c.evidencePoints || []).filter((p) => (p.type || "").toUpperCase() === "SUPPLEMENTARY").map((p) => (p.description || "").trim())
          setForm({
            controlCode: c.controlCode ?? "",
            controlStatement: c.controlStatement ?? "",
            controlFamilyId: c.controlFamilyId ?? "",
            trustServicesCriteriaId: c.trustServicesCriteriaId ?? "",
            policyId: c.policyId ?? "",
            controlDefinition: c.controlDefinition ?? "",
            controlPurpose: c.controlPurpose ?? "",
            keyComponents: c.keyComponents ?? "",
            implementation: c.implementation ?? "",
            primaryEvidence: primary.length ? primary : [""],
            supplementaryEvidence: supplementary.length ? supplementary : [""],
            faq: c.faq ?? "",
            relationshipToOtherControls: c.relationshipToOtherControls ?? "",
            checklist: c.checklist ?? "",
            pitfalls: c.pitfalls ?? "",
            isActive: c.isActive !== false,
            reasonForEdit: "",
          })
        })
        .catch(() => setErrors({ fetch: "Failed to load control" }))
        .finally(() => setLoadingEdit(false))
    } else {
      const firstSelectablePolicy = policies.find((policy) => policy.canSelect !== false)
      setForm({
        ...EMPTY_FORM,
        policyId: firstSelectablePolicy?.id ?? "",
        reasonForEdit: "",
      })
      setErrors({})
    }
  }, [open, isEdit, controlId])

  const handleChange = (field, value) => {
    setForm((prev) => {
      if (field !== "policyId" || allowIndependentMappings) {
        return { ...prev, [field]: value }
      }
      const familyMatches = families.some(
        (family) =>
          String(family.id) === String(prev.controlFamilyId) &&
          String(family.policyId) === String(value)
      )
      const criteriaMatches = criteria.some(
        (criterion) =>
          String(criterion.id) === String(prev.trustServicesCriteriaId) &&
          String(criterion.policyId) === String(value)
      )
      return {
        ...prev,
        policyId: value,
        controlFamilyId: familyMatches ? prev.controlFamilyId : "",
        trustServicesCriteriaId: criteriaMatches ? prev.trustServicesCriteriaId : "",
      }
    })
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: null }))
  }

  const setPrimaryEvidencePoint = (index, value) => {
    setForm((prev) => ({
      ...prev,
      primaryEvidence: prev.primaryEvidence.map((p, i) => (i === index ? value : p)),
    }))
    if (errors.evidenceExamples) setErrors((prev) => ({ ...prev, evidenceExamples: null }))
  }
  const addPrimaryEvidencePoint = () => {
    setForm((prev) => ({ ...prev, primaryEvidence: [...prev.primaryEvidence, ""] }))
  }
  const removePrimaryEvidencePoint = (index) => {
    setForm((prev) => {
      const next = prev.primaryEvidence.filter((_, i) => i !== index)
      return { ...prev, primaryEvidence: next.length ? next : [""] }
    })
  }

  const setSupplementaryEvidencePoint = (index, value) => {
    setForm((prev) => ({
      ...prev,
      supplementaryEvidence: prev.supplementaryEvidence.map((s, i) => (i === index ? value : s)),
    }))
    if (errors.evidenceExamples) setErrors((prev) => ({ ...prev, evidenceExamples: null }))
  }
  const addSupplementaryEvidencePoint = () => {
    setForm((prev) => ({ ...prev, supplementaryEvidence: [...prev.supplementaryEvidence, ""] }))
  }
  const removeSupplementaryEvidencePoint = (index) => {
    setForm((prev) => {
      const next = prev.supplementaryEvidence.filter((_, i) => i !== index)
      return { ...prev, supplementaryEvidence: next.length ? next : [""] }
    })
  }

  const REQUIRED_CONTENT_FIELDS = [
    "controlDefinition",
    "controlPurpose",
    "keyComponents",
    "implementation",
    "evidenceExamples",
    "faq",
    "relationshipToOtherControls",
    "checklist",
    "pitfalls",
  ]

  const validate = () => {
    const err = {}
    if (!isEdit) {
      const code = (form.controlCode || "").trim()
      const codeError = validateControlCode(form.controlCode)
      if (codeError) err.controlCode = codeError
      else if (code.length > 50) err.controlCode = "Control Code must be 50 characters or less"
    }

    const title = (form.controlStatement || "").trim()
    const titleError = validateTitle(form.controlStatement)
    if (titleError) err.controlStatement = titleError

    if (!form.controlFamilyId) err.controlFamilyId = "Control Family is required"
    if (!form.trustServicesCriteriaId) err.trustServicesCriteriaId = "Trust Service Criteria is required"
    if (!form.policyId) err.policyId = "Policy Mapping is required"

    const primaryHasContent = (form.primaryEvidence || []).some((p) => (p || "").trim().length > 0)
    const supplementaryHasContent = (form.supplementaryEvidence || []).some((s) => (s || "").trim().length > 0)
    if (!primaryHasContent && !supplementaryHasContent) {
      err.evidenceExamples = "Add at least one Primary or Supplementary evidence point"
    }

    for (const field of REQUIRED_CONTENT_FIELDS) {
      if (field === "evidenceExamples") continue
      const val = (form[field] || "").trim()
      if (!val) err[field] = "This field is required"
    }

    if (isEdit) {
      const reason = (form.reasonForEdit || "").trim()
      if (!reason) err.reasonForEdit = "Reason for edit is required"
    }

    setErrors(err)
    return { valid: Object.keys(err).length === 0, err }
  }

  const nineSectionFields = REQUIRED_CONTENT_FIELDS
  const evidenceFilled =
    (form.primaryEvidence || []).some((p) => (p || "").trim().length > 0) ||
    (form.supplementaryEvidence || []).some((s) => (s || "").trim().length > 0)
  const allNineSectionsFilled = nineSectionFields.every((field) => {
    if (field === "evidenceExamples") return evidenceFilled
    return (form[field] || "").trim().length > 0
  })
  const basicRequiredFilled =
    (isEdit || (form.controlCode || "").trim().length > 0) &&
    (form.controlStatement || "").trim().length > 0 &&
    !!form.controlFamilyId &&
    !!form.trustServicesCriteriaId &&
    !!form.policyId
  const reasonForEditFilled = !isEdit || (form.reasonForEdit || "").trim().length > 0
  const canSubmit = basicRequiredFilled && allNineSectionsFilled && reasonForEditFilled

  const handleSubmit = async () => {
    if (submitting) return
    const { valid, err } = validate()
    if (!valid) {
      const firstErrorField = Object.keys(err)[0]
      if (firstErrorField) {
        const el =
          firstErrorField === "reasonForEdit"
            ? document.getElementById("section-reason-for-edit")
            : ["controlCode", "controlStatement", "controlFamilyId", "trustServicesCriteriaId", "policyId"].includes(firstErrorField)
              ? document.getElementById("section-basics")
              : document.getElementById(`section-${firstErrorField}`)
        if (el) el.scrollIntoView({ behavior: "smooth", block: "start" })
      }
      return
    }
    const evidencePoints = (() => {
      const primary = (form.primaryEvidence || []).map((p) => (p || "").trim()).filter(Boolean)
      const supplementary = (form.supplementaryEvidence || []).map((s) => (s || "").trim()).filter(Boolean)
      const points = []
      primary.forEach((desc, i) => points.push({ type: "PRIMARY", description: desc, sortOrder: i }))
      supplementary.forEach((desc, i) => points.push({ type: "SUPPLEMENTARY", description: desc, sortOrder: primary.length + i }))
      return points
    })()
    const evidenceExamplesBlob =
      evidencePoints.length === 0
        ? undefined
        : (() => {
            const primary = (form.primaryEvidence || []).map((p) => (p || "").trim()).filter(Boolean)
            const supplementary = (form.supplementaryEvidence || []).map((s) => (s || "").trim()).filter(Boolean)
            const parts = []
            if (primary.length) parts.push("Primary Evidence:\n" + primary.join("\n\n"))
            if (supplementary.length) parts.push("Supplementary Evidence:\n" + supplementary.join("\n\n"))
            return parts.join("\n\n")
          })()

    const payload = isEdit
      ? {
        controlStatement: (form.controlStatement || "").trim(),
        controlFamilyId: Number(form.controlFamilyId),
        trustServicesCriteriaId: form.trustServicesCriteriaId ? Number(form.trustServicesCriteriaId) : null,
        policyId: form.policyId ? Number(form.policyId) : null,
        controlDefinition: (form.controlDefinition || "").trim() || undefined,
        controlPurpose: (form.controlPurpose || "").trim() || undefined,
        keyComponents: (form.keyComponents || "").trim() || undefined,
        implementation: (form.implementation || "").trim() || undefined,
        faq: (form.faq || "").trim() || undefined,
        relationshipToOtherControls: (form.relationshipToOtherControls || "").trim() || undefined,
        checklist: (form.checklist || "").trim() || undefined,
        pitfalls: (form.pitfalls || "").trim() || undefined,
        isActive: form.isActive,
        reasonForChange: (form.reasonForEdit || "").trim(),
        evidenceExamples: evidenceExamplesBlob,
        evidencePoints
      }
      : {
        controlCode: (form.controlCode || "").trim(),
        controlStatement: (form.controlStatement || "").trim(),
        controlFamilyId: Number(form.controlFamilyId),
        trustServicesCriteriaId: form.trustServicesCriteriaId ? Number(form.trustServicesCriteriaId) : null,
        policyId: form.policyId ? Number(form.policyId) : null,
        controlDefinition: (form.controlDefinition || "").trim() || undefined,
        controlPurpose: (form.controlPurpose || "").trim() || undefined,
        keyComponents: (form.keyComponents || "").trim() || undefined,
        implementation: (form.implementation || "").trim() || undefined,
        evidenceExamples: evidenceExamplesBlob,
        evidencePoints,
        faq: (form.faq || "").trim() || undefined,
        relationshipToOtherControls: (form.relationshipToOtherControls || "").trim() || undefined,
        checklist: (form.checklist || "").trim() || undefined,
        pitfalls: (form.pitfalls || "").trim() || undefined,
        isActive: form.isActive,
      }

    setSubmitting(true)
    setErrors((previous) => ({ ...previous, submit: null }))
    try {
      const saved = await onSubmit(payload)
      if (saved === false) {
        setErrors((previous) => ({
          ...previous,
          submit: "The control could not be saved. Review the error message and try again.",
        }))
      }
    } catch (error) {
      setErrors((previous) => ({
        ...previous,
        submit: error?.response?.data?.message || error?.message || "The control could not be saved.",
      }))
    } finally {
      setSubmitting(false)
    }
  }

  if (!open) return null

  if (isEdit && loadingEdit && useDrawer) {
    return (
      <Drawer open={open} onClose={closeForm} title="Edit Control" panelClassName="drawer-panel--wide" footer={null}>
        <div className="add-control-modal-body" style={{ padding: "2rem", textAlign: "center" }}>
          <LoadingSpinner label="Loading control..." size="large" />
        </div>
      </Drawer>
    )
  }

  if (isEdit && errors.fetch && useDrawer) {
    return (
      <Drawer open={open} onClose={closeForm} title="Edit Control" panelClassName="drawer-panel--wide" footer={<Button variant="ghost" onClick={closeForm}>Close</Button>}>
        <div className="add-control-modal-body" style={{ padding: "2rem", color: "var(--color-danger, #c00)" }}>{errors.fetch}</div>
      </Drawer>
    )
  }

  const footerContent = (
    <>
      <Button variant="ghost" onClick={closeForm} disabled={submitting}>
        Cancel
      </Button>
      <Button variant="primary" onClick={handleSubmit} loading={loadingEdit || submitting}>
        {submitting ? (isEdit ? "Saving..." : "Creating...") : isEdit ? "Save Changes" : "Add Control"}
      </Button>
    </>
  )

  const bodyContent = (
    <div className="add-control-modal-body">
          <nav className="add-control-modal-nav" aria-label="Control Sections">
            {SECTIONS.map((s) => (
              <button
                key={s.id}
                type="button"
                className="add-control-nav-item"
                onClick={() => {
                  const el = s.step === 0
                    ? document.getElementById("section-basics")
                    : document.getElementById(`section-${CONTENT_SECTIONS[s.step - 1].field}`)
                  el?.scrollIntoView({ behavior: "smooth", block: "start" })
                }}
              >
                {s.label}
              </button>
            ))}
            {isEdit && (
              <button
                type="button"
                className="add-control-nav-item"
                onClick={() => document.getElementById("section-reason-for-edit")?.scrollIntoView({ behavior: "smooth", block: "start" })}
              >
                10. Reason for edit
              </button>
            )}
          </nav>

          <div className="add-control-modal-content add-control-contents-scroll">
            {organizationCopyMode && (
              <div className="add-control-scope-notice" role="note">
                <strong>Organization-specific changes</strong>
                <span>
                  {organizationCopyExists
                    ? "Changes apply only to your organization’s customized control. The original Portal Admin control and other organizations’ controls remain unchanged."
                    : "Saving creates or updates your organization’s private copy. The original Portal Admin control and other organizations’ controls remain unchanged."}
                </span>
              </div>
            )}
            {errors.submit && (
              <div className="add-control-submit-error" role="alert">
                {errors.submit}
              </div>
            )}
            <div className="add-control-content-block" id="section-basics">
              <h3 className="add-control-block-title">0. Control Basics</h3>
              <div className="add-control-general-fields">
                <div className="add-control-field">
                  <label htmlFor="control-code">
                    Control Code {!isEdit && <span className="required">*</span>}
                  </label>
                  <input
                    id="control-code"
                    type="text"
                    maxLength={50}
                    className={`add-control-input ${errors.controlCode ? "add-control-input--error" : ""}`}
                    value={form.controlCode}
                    onChange={(e) => handleChange("controlCode", e.target.value.replace(/[^a-zA-Z0-9 ._-]/g, ""))}
                    placeholder="e.g. PI1.5.2"
                    readOnly={isEdit}
                    aria-required={!isEdit}
                    aria-invalid={!!errors.controlCode}
                    aria-describedby={errors.controlCode ? "control-code-error" : undefined}
                  />
                  {errors.controlCode && (
                    <span id="control-code-error" className="add-control-field-error" role="alert">
                      {errors.controlCode}
                    </span>
                  )}
                </div>
                <div className="add-control-field">
                  <label htmlFor="control-title">
                    Control Title <span className="required">*</span>
                  </label>
                  <input
                    id="control-title"
                    type="text"
                    className={`add-control-input ${errors.controlStatement ? "add-control-input--error" : ""}`}
                    value={form.controlStatement}
                    maxLength={200}
                    onChange={(e) => handleChange("controlStatement", e.target.value)}
                    placeholder="e.g. SaaS solutions are configured to generate error messages..."
                    aria-required="true"
                    aria-invalid={!!errors.controlStatement}
                    aria-describedby={errors.controlStatement ? "control-title-error" : undefined}
                  />
                  {errors.controlStatement && (
                    <span id="control-title-error" className="add-control-field-error" role="alert">
                      {errors.controlStatement}
                    </span>
                  )}
                </div>
                <div className="add-control-field">
                  <label htmlFor="control-policy">Control Policy <span className="required">*</span></label>
                  <select
                    id="control-policy"
                    className={`add-control-select ${errors.policyId ? "add-control-input--error" : ""}`}
                    value={form.policyId}
                    onChange={(e) => handleChange("policyId", e.target.value)}
                    aria-required="true"
                    aria-invalid={!!errors.policyId}
                    aria-describedby={errors.policyId ? "control-policy-error" : undefined}
                  >
                    <option value="">{policies.length ? "Select a Policy" : "No policies loaded"}</option>
                    {policies.map((p) => (
                      <option key={p.id} value={p.id} disabled={p.canSelect === false}>
                        {p.name}{p.labelSuffix ?? ""}
                      </option>
                    ))}
                  </select>
                  {errors.policyId && (
                    <span id="control-policy-error" className="add-control-field-error" role="alert">
                      {errors.policyId}
                    </span>
                  )}
                  {!errors.policyId && (
                    <span className="add-control-field-hint">
                      Policy, Control Family, and Trust Service Criteria are independent mappings; their source Policies can differ.
                    </span>
                  )}
                </div>
                <div className="add-control-field">
                  <label htmlFor="control-family">Control Family <span className="required">*</span></label>
                  <select
                    id="control-family"
                    className={`add-control-select ${errors.controlFamilyId ? "add-control-input--error" : ""}`}
                    value={form.controlFamilyId}
                    onChange={(e) => handleChange("controlFamilyId", e.target.value)}
                    disabled={!allowIndependentMappings && !form.policyId}
                    aria-required="true"
                    aria-invalid={!!errors.controlFamilyId}
                    aria-describedby={errors.controlFamilyId ? "control-family-error" : undefined}
                  >
                    <option value="">
                      {!form.policyId && !allowIndependentMappings
                        ? "Select Policy first"
                        : availableFamilies.length
                          ? "Select Control Family"
                          : allowIndependentMappings
                            ? "No control families available"
                            : "No families for this Policy"}
                    </option>
                    {availableFamilies.map((f) => (
                      <option key={f.id} value={f.id}>
                        {f.title ?? f.name}{f.policyName ? ` (Policy: ${f.policyName})` : ""}
                      </option>
                    ))}
                  </select>
                  {errors.controlFamilyId && (
                    <span id="control-family-error" className="add-control-field-error" role="alert">
                      {errors.controlFamilyId}
                    </span>
                  )}
                </div>
                <div className="add-control-field">
                  <label htmlFor="control-tsc">Trust Service Criteria <span className="required">*</span></label>
                  <select
                    id="control-tsc"
                    className={`add-control-select ${errors.trustServicesCriteriaId ? "add-control-input--error" : ""}`}
                    value={form.trustServicesCriteriaId}
                    onChange={(e) => handleChange("trustServicesCriteriaId", e.target.value)}
                    disabled={!allowIndependentMappings && !form.policyId}
                    aria-required="true"
                    aria-invalid={!!errors.trustServicesCriteriaId}
                    aria-describedby={errors.trustServicesCriteriaId ? "control-tsc-error" : undefined}
                  >
                    <option value="">
                      {!form.policyId && !allowIndependentMappings
                        ? "Select Policy first"
                        : availableCriteria.length
                          ? "Select Trust Service Criteria"
                          : allowIndependentMappings
                            ? "No Trust Service Criteria available"
                            : "No criteria for this Policy"}
                    </option>
                    {availableCriteria.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.title ?? c.name}{c.policyName ? ` (Policy: ${c.policyName})` : ""}
                      </option>
                    ))}
                  </select>
                  {errors.trustServicesCriteriaId && (
                    <span id="control-tsc-error" className="add-control-field-error" role="alert">
                      {errors.trustServicesCriteriaId}
                    </span>
                  )}
                </div>
                <div className="add-control-field add-control-field--status">
                  <span className="add-control-field-label">Status</span>
                  <div className="add-control-status-row">
                    <Toggle
                      checked={form.isActive}
                      onChange={(active) => handleChange("isActive", active)}
                      variant="primary"
                      aria-label={form.isActive ? "Active" : "Inactive"}
                    />
                    <span className="add-control-status-label">{form.isActive ? "Active" : "Inactive"}</span>
                  </div>
                </div>
              </div>
            </div>

            {CONTENT_SECTIONS.map((sec) =>
              sec.field === "evidenceExamples" ? (
                <div key={sec.field} className="add-control-content-block add-control-evidence-block" id={`section-${sec.field}`}>
                  <label className="add-control-evidence-main-label">{sec.label} <span className="required">*</span></label>

                  <div className="add-control-evidence-group">
                    <h4 className="add-control-evidence-subtitle">Primary Evidence</h4>
                    {(form.primaryEvidence || [""]).map((point, index) => (
                      <div key={`primary-${index}`} className="add-control-evidence-point">
                        <textarea
                          className={`add-control-textarea add-control-evidence-textarea ${errors.evidenceExamples ? "add-control-input--error" : ""}`}
                          value={point}
                          onChange={(e) => setPrimaryEvidencePoint(index, e.target.value)}
                          placeholder="e.g. Application Design Documentation: Design specifications, wireframes..."
                          rows={3}
                          aria-label={`Primary evidence point ${index + 1}`}
                        />
                        {(form.primaryEvidence || []).length > 1 && (
                          <button
                            type="button"
                            className="add-control-evidence-remove-btn"
                            onClick={() => removePrimaryEvidencePoint(index)}
                            title="Remove this point"
                            aria-label="Remove primary evidence point"
                          >
                            Remove
                          </button>
                        )}
                      </div>
                    ))}
                    <button
                      type="button"
                      className="add-control-evidence-add-btn"
                      onClick={addPrimaryEvidencePoint}
                      title="Add another primary evidence point"
                      aria-label="Add primary evidence point"
                    >
                      + Add point
                    </button>
                  </div>

                  <div className="add-control-evidence-group">
                    <h4 className="add-control-evidence-subtitle">Supplementary Evidence</h4>
                    {(form.supplementaryEvidence || [""]).map((point, index) => (
                      <div key={`supp-${index}`} className="add-control-evidence-point">
                        <textarea
                          className={`add-control-textarea add-control-evidence-textarea ${errors.evidenceExamples ? "add-control-input--error" : ""}`}
                          value={point}
                          onChange={(e) => setSupplementaryEvidencePoint(index, e.target.value)}
                          placeholder="e.g. Code Review Records: Evidence of code reviews focused on input validation..."
                          rows={3}
                          aria-label={`Supplementary evidence point ${index + 1}`}
                        />
                        {(form.supplementaryEvidence || []).length > 1 && (
                          <button
                            type="button"
                            className="add-control-evidence-remove-btn"
                            onClick={() => removeSupplementaryEvidencePoint(index)}
                            title="Remove this point"
                            aria-label="Remove supplementary evidence point"
                          >
                            Remove
                          </button>
                        )}
                      </div>
                    ))}
                    <button
                      type="button"
                      className="add-control-evidence-add-btn"
                      onClick={addSupplementaryEvidencePoint}
                      title="Add another supplementary evidence point"
                      aria-label="Add supplementary evidence point"
                    >
                      + Add point
                    </button>
                  </div>

                  {errors.evidenceExamples && (
                    <span id="evidenceExamples-error" className="add-control-field-error" role="alert">
                      {errors.evidenceExamples}
                    </span>
                  )}
                </div>
              ) : (
                <div key={sec.field} className="add-control-content-block" id={`section-${sec.field}`}>
                  <label htmlFor={`control-${sec.field}`}>{sec.label} <span className="required">*</span></label>
                  <textarea
                    id={`control-${sec.field}`}
                    className={`add-control-textarea ${errors[sec.field] ? "add-control-input--error" : ""}`}
                    value={form[sec.field] ?? ""}
                    onChange={(e) => handleChange(sec.field, e.target.value)}
                    placeholder={sec.placeholder}
                    rows={sec.rows}
                    aria-required="true"
                    aria-invalid={!!errors[sec.field]}
                    aria-describedby={errors[sec.field] ? `${sec.field}-error` : undefined}
                  />
                  {errors[sec.field] && (
                    <span id={`${sec.field}-error`} className="add-control-field-error" role="alert">
                      {errors[sec.field]}
                    </span>
                  )}
                </div>
              )
            )}

            {isEdit && (
              <div className="add-control-content-block" id="section-reason-for-edit">
                <label htmlFor="control-reason-for-edit">
                  10. Reason for edit <span className="required">*</span>
                </label>
                <textarea
                  id="control-reason-for-edit"
                  className={`add-control-textarea ${errors.reasonForEdit ? "add-control-input--error" : ""}`}
                  value={form.reasonForEdit ?? ""}
                  onChange={(e) => handleChange("reasonForEdit", e.target.value)}
                  placeholder="Explain why this control is being updated (required for audit)."
                  rows={3}
                  aria-required="true"
                  aria-invalid={!!errors.reasonForEdit}
                  aria-describedby={errors.reasonForEdit ? "reason-for-edit-error" : undefined}
                />
                {errors.reasonForEdit && (
                  <span id="reason-for-edit-error" className="add-control-field-error" role="alert">
                    {errors.reasonForEdit}
                  </span>
                )}
              </div>
            )}
          </div>
        </div>
  )

  if (useDrawer) {
    return (
      <Drawer
        open={open}
        onClose={closeForm}
        title={isEdit ? "Edit Control" : "Add New Control"}
        panelClassName="drawer-panel--wide"
        footer={footerContent}
      >
        {bodyContent}
      </Drawer>
    )
  }

  return (
    <div
      className="add-control-modal-overlay"
      onClick={closeForm}
      role="dialog"
      aria-modal="true"
      aria-labelledby="add-control-modal-title"
    >
      <div className="add-control-modal" onClick={(e) => e.stopPropagation()}>
        <div className="add-control-modal-header">
          <h2 id="add-control-modal-title" className="add-control-modal-title">
            {isEdit ? "Edit Control" : "Add New Control"}
          </h2>
          <button
            type="button"
            className="add-control-modal-close"
            onClick={closeForm}
            aria-label="Close"
          >
            ×
          </button>
        </div>
        {bodyContent}
        <div className="add-control-modal-footer">
          {footerContent}
        </div>
      </div>
    </div>
  )
}

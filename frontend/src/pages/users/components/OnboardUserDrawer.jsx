/**
 * OnboardUserDrawer.jsx
 * Slide-in drawer for onboarding (creating) a new user.
 * Pure presentational — all state & handlers come from useUsersPage via props.
 */
import React from "react"
import { Drawer } from "../../../components/drawer/Drawer.jsx"
import { Button } from "../../../components/button/Button.jsx"
import { ROLE_LABELS } from "../constants/usersConstants.js"

/**
 * @param {object}   props
 * @param {boolean}  props.open                       - Is the drawer open?
 * @param {object}   props.form                       - { firstName, lastName, email, roleName, departmentId }
 * @param {object}   props.errors                     - Matching error strings
 * @param {boolean}  props.loading                    - Submit in progress?
 * @param {object[]} props.creatableRoles             - Backend roles this user can create
 * @param {object[]} props.availableDepartments       - Departments this user can onboard to
 * @param {Function} props.onClose                    - () => void
 * @param {Function} props.onChange                   - (field, value) => void
 * @param {Function} props.onSubmit                   - () => void
 */
export function OnboardUserDrawer({
  open,
  form,
  errors,
  loading,
  creatableRoles,
  availableDepartments,
  onClose,
  onChange,
  onSubmit,
}) {
  return (
    <Drawer
      open={open}
      onClose={onClose}
      title="Onboard New User"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={loading}>
            Cancel
          </Button>
          <Button variant="primary" onClick={onSubmit} disabled={loading}>
            {loading ? "Onboarding…" : "Onboard User"}
          </Button>
        </>
      }
    >
      {/* First Name */}
      <div className={`drawer-field ${form.firstName ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="ob-first-name">
          First Name <span className="modal-required">*</span>
        </label>
        <input
          type="text"
          id="ob-first-name"
          className={`drawer-input ${errors.firstName ? "drawer-field--error" : ""}`}
          value={form.firstName}
          onChange={(e) => onChange("firstName", e.target.value.replace(/[^a-zA-Z]/g, ""))}
          placeholder=" "
          autoComplete="given-name"
          aria-required="true"
          aria-invalid={!!errors.firstName}
          aria-describedby={errors.firstName ? "ob-fn-error" : undefined}
        />
        {errors.firstName && (
          <span id="ob-fn-error" className="drawer-field-error">
            {errors.firstName}
          </span>
        )}
      </div>

      {/* Last Name */}
      <div className={`drawer-field ${form.lastName ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="ob-last-name">
          Last Name <span className="modal-required">*</span>
        </label>
        <input
          type="text"
          id="ob-last-name"
          className={`drawer-input ${errors.lastName ? "drawer-field--error" : ""}`}
          value={form.lastName}
          onChange={(e) => onChange("lastName", e.target.value.replace(/[^a-zA-Z]/g, ""))}
          placeholder=" "
          autoComplete="family-name"
          aria-required="true"
          aria-invalid={!!errors.lastName}
          aria-describedby={errors.lastName ? "ob-ln-error" : undefined}
        />
        {errors.lastName && (
          <span id="ob-ln-error" className="drawer-field-error">
            {errors.lastName}
          </span>
        )}
      </div>

      {/* Email */}
      <div className={`drawer-field ${form.email ? "drawer-field--float" : ""}`}>
        <label className="drawer-field-label" htmlFor="ob-email">
          Email <span className="modal-required">*</span>
        </label>
        <input
          type="email"
          id="ob-email"
          className={`drawer-input ${errors.email ? "drawer-field--error" : ""}`}
          value={form.email}
          onChange={(e) => onChange("email", e.target.value)}
          placeholder=" "
          autoComplete="email"
          aria-required="true"
          aria-invalid={!!errors.email}
          aria-describedby={errors.email ? "ob-email-error" : undefined}
        />
        {errors.email && (
          <span id="ob-email-error" className="drawer-field-error">
            {errors.email}
          </span>
        )}
      </div>

      {/* Role select */}
      <div className="drawer-field drawer-field--select">
        <label className="drawer-field-label drawer-field-select-label" htmlFor="ob-role">
          Role <span className="modal-required">*</span>
        </label>
        <select
          id="ob-role"
          className={`drawer-select ${errors.roleName ? "drawer-field--error" : ""}`}
          value={form.roleName}
          onChange={(e) => onChange("roleName", e.target.value)}
          aria-required="true"
          aria-invalid={!!errors.roleName}
          aria-describedby={errors.roleName ? "ob-role-error" : undefined}
        >
          <option value="">Select a role…</option>
          {creatableRoles.map((r) => (
            <option key={r.id} value={r.name}>
              {ROLE_LABELS[r.name] ?? r.name}
            </option>
          ))}
        </select>
        {errors.roleName && (
          <span id="ob-role-error" className="drawer-field-error">
            {errors.roleName}
          </span>
        )}
      </div>

      {/* Department select — scoped to what this user can onboard to */}
      <div className="drawer-field drawer-field--select">
        <label className="drawer-field-label drawer-field-select-label" htmlFor="ob-dept">
          Department <span className="modal-required">*</span>
        </label>
        <select
          id="ob-dept"
          className={`drawer-select ${errors.departmentId ? "drawer-field--error" : ""}`}
          value={form.departmentId}
          onChange={(e) => onChange("departmentId", e.target.value)}
          aria-required="true"
          aria-invalid={!!errors.departmentId}
          aria-describedby={errors.departmentId ? "ob-dept-error" : undefined}
        >
          <option value="">Select a department…</option>
          {availableDepartments.map((dept) => (
            <option key={dept.id} value={dept.id}>
              {dept.name}{dept.global ? " (Portal default)" : " (Organization)"}
            </option>
          ))}
        </select>
        {errors.departmentId && (
          <span id="ob-dept-error" className="drawer-field-error">
            {errors.departmentId}
          </span>
        )}
      </div>
    </Drawer>
  )
}

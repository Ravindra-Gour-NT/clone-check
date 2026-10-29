/**
 * EditUserDrawer.jsx
 * Slide-in drawer for editing an existing user's details.
 * Pure presentational — all state & handlers come from useUsersPage via props.
 */
import React from "react"
import { Drawer } from "../../../components/drawer/Drawer.jsx"
import { Button } from "../../../components/button/Button.jsx"
import { Toggle } from "../../../components/toggle/Toggle.jsx"
import { ROLE_LABELS } from "../constants/usersConstants.js"

/**
 * @param {object}   props
 * @param {boolean}  props.open           - Is the drawer open?
 * @param {object|null} props.editTarget  - The user being edited (null = not open)
 * @param {object}   props.form           - { firstName, lastName, email, roleName, departmentId, status }
 * @param {object}   props.errors         - Matching error strings
 * @param {boolean}  props.loading        - Submit in progress?
 * @param {string[]} props.creatableRoles - Roles this admin can assign
 * @param {object[]} props.departments    - All departments list
 * @param {Function} props.onClose        - () => void
 * @param {Function} props.onChange       - (field, value) => void
 * @param {Function} props.onSubmit       - () => void
 */
export function EditUserDrawer({
  open,
  editTarget,
  form,
  errors,
  loading,
  creatableRoles,
  departments,
  onClose,
  onChange,
  onSubmit,
}) {
  return (
    <Drawer
      open={open}
      onClose={onClose}
      title={editTarget ? `Edit User — ${editTarget.firstName} ${editTarget.lastName}` : "Edit User"}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={loading}>
            Cancel
          </Button>
          <Button variant="primary" onClick={onSubmit} disabled={loading}>
            {loading ? "Saving…" : "Save Changes"}
          </Button>
        </>
      }
    >
      {editTarget && (
        <>
          {/* First Name */}
          <div className={`drawer-field ${form.firstName ? "drawer-field--float" : ""}`}>
            <label className="drawer-field-label" htmlFor="edit-first-name">
              First Name <span className="modal-required">*</span>
            </label>
            <input
              type="text"
              id="edit-first-name"
              className={`drawer-input ${errors.firstName ? "drawer-field--error" : ""}`}
              value={form.firstName}
              onChange={(e) => onChange("firstName", e.target.value.replace(/[^a-zA-Z]/g, ""))}
              placeholder=" "
              aria-required="true"
              aria-invalid={!!errors.firstName}
            />
            {errors.firstName && (
              <span className="drawer-field-error">{errors.firstName}</span>
            )}
          </div>

          {/* Last Name */}
          <div className={`drawer-field ${form.lastName ? "drawer-field--float" : ""}`}>
            <label className="drawer-field-label" htmlFor="edit-last-name">
              Last Name <span className="modal-required">*</span>
            </label>
            <input
              type="text"
              id="edit-last-name"
              className={`drawer-input ${errors.lastName ? "drawer-field--error" : ""}`}
              value={form.lastName}
              onChange={(e) => onChange("lastName", e.target.value.replace(/[^a-zA-Z]/g, ""))}
              placeholder=" "
              aria-required="true"
              aria-invalid={!!errors.lastName}
            />
            {errors.lastName && (
              <span className="drawer-field-error">{errors.lastName}</span>
            )}
          </div>

          {/* Email */}
          <div className={`drawer-field ${form.email ? "drawer-field--float" : ""}`}>
            <label className="drawer-field-label" htmlFor="edit-email">
              Email <span className="modal-required">*</span>
            </label>
            <input
              type="email"
              id="edit-email"
              className={`drawer-input ${errors.email ? "drawer-field--error" : ""}`}
              value={form.email}
              onChange={(e) => onChange("email", e.target.value)}
              placeholder=" "
              aria-required="true"
              aria-invalid={!!errors.email}
            />
            {errors.email && (
              <span className="drawer-field-error">{errors.email}</span>
            )}
          </div>

          {/* Role select */}
          <div className="drawer-field drawer-field--select">
            <label className="drawer-field-label drawer-field-select-label" htmlFor="edit-role">
              Role <span className="modal-required">*</span>
            </label>
            <select
              id="edit-role"
              className={`drawer-select ${errors.roleName ? "drawer-field--error" : ""}`}
              value={form.roleName}
              onChange={(e) => onChange("roleName", e.target.value)}
            >
              <option value="">Select a role…</option>
              {creatableRoles.map((r) => (
                <option key={r} value={r}>
                  {ROLE_LABELS[r] ?? r}
                </option>
              ))}
            </select>
            {errors.roleName && (
              <span className="drawer-field-error">{errors.roleName}</span>
            )}
          </div>

          {/* Department select */}
          <div className="drawer-field drawer-field--select">
            <label className="drawer-field-label drawer-field-select-label" htmlFor="edit-dept">
              Department <span className="modal-required">*</span>
            </label>
            <select
              id="edit-dept"
              className={`drawer-select ${errors.departmentId ? "drawer-field--error" : ""}`}
              value={form.departmentId}
              onChange={(e) => onChange("departmentId", e.target.value)}
            >
              <option value="">Select a department…</option>
              {departments.map((dept) => (
                <option key={dept.id} value={dept.id}>
                  {dept.name}
                </option>
              ))}
            </select>
            {errors.departmentId && (
              <span className="drawer-field-error">{errors.departmentId}</span>
            )}
          </div>

          {/* Account Status toggle */}
          <div className="drawer-field-group-label" style={{ marginTop: "var(--space-16)" }}>
            Account Status
          </div>
          <div className="drawer-status-row">
            <span
              className={`drawer-status-badge ${
                form.status === "ACTIVE"
                  ? "drawer-status-badge--active"
                  : "drawer-status-badge--inactive"
              }`}
            >
              {form.status === "ACTIVE" ? "Active" : "Inactive"}
            </span>
            <Toggle
              checked={form.status === "ACTIVE"}
              onChange={(checked) => onChange("status", checked ? "ACTIVE" : "INACTIVE")}
              variant="success"
            />
          </div>
        </>
      )}
    </Drawer>
  )
}

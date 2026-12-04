/**
 * Slide-in drawer for assigning an additional role to a Dept Head user.
 * Pure presentational — all state & handlers come from useUsersPage via props.
 *
 * Business rules enforced:
 *  - Org Admins select Dept Head users; Department Heads select users in their managed departments
 *  - ORG_ADMIN can assign:
 *      1) DEPT_HEAD (to a new department the user is NOT already part of)
 *      2) ORG_INTERNAL_AUDITOR (to a department the user is ALREADY part of)
 *  - DEPT_HEAD can assign EVIDENCE_COLLECTOR within a department they manage.
 *  - Existing roles and departments are preserved (strictly additive).
 */
import React from "react"
import { Drawer } from "../../../components/drawer/Drawer.jsx"
import { Button } from "../../../components/button/Button.jsx"
import { getUserRoles, getDepartmentDisplay } from "../utils/usersHelpers.js"
import { ROLE_LABELS } from "../constants/usersConstants.js"

/**
 * @param {object}      props
 * @param {boolean}     props.open                            - Is the drawer open?
 * @param {string}      props.currentRole                     - "ORG_ADMIN" | "DEPT_HEAD"
 * @param {object}      props.form                            - { targetUserId, roleName, departmentId }
 * @param {object}      props.errors                          - Matching error strings
 * @param {boolean}     props.loading                         - Submit in progress?
 * @param {object[]}    props.deptHeadUsers                   - Eligible DEPT_HEAD target users
 * @param {object|null} props.selectedAssignUser              - The user object matching targetUserId
 * @param {object[]}    props.availableAssignDepartments      - Departments target is NOT part of (for DEPT_HEAD)
 * @param {object[]}    props.selectedUserCurrentDepartments  - Departments target ALREADY belongs to (for ORG_INTERNAL_AUDITOR)
 * @param {object[]}    props.collectorAssignableDepartments  - Departments the current Department Head manages
 * @param {object[]}    props.departments                     - Full departments list
 * @param {Function}    props.onClose                         - () => void
 * @param {Function}    props.onChange                        - (field, value) => void
 * @param {Function}    props.onSubmit                        - () => void
 */
export function AssignRoleDrawer({
  open,
  currentRole,
  form,
  errors,
  loading,
  deptHeadUsers,
  selectedAssignUser,
  availableAssignDepartments,
  selectedUserCurrentDepartments = [],
  collectorAssignableDepartments = [],
  departments,
  onClose,
  onChange,
  onSubmit,
}) {
  const isOrgAdmin = currentRole === "ORG_ADMIN"
  const isDeptHeadRoleSelected = form.roleName === "DEPT_HEAD"
  const isAuditorRoleSelected = form.roleName === "ORG_INTERNAL_AUDITOR"
  const isCollectorRoleSelected = currentRole === "DEPT_HEAD"

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title="Assign Additional Role"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={loading}>
            Cancel
          </Button>
          <Button variant="primary" onClick={onSubmit} loading={loading}>
            Assign Role
          </Button>
        </>
      }
    >
      {/* Step 1 — Select a user who can receive the role */}
      <div className="drawer-field drawer-field--select">
        <label className="drawer-field-label drawer-field-select-label" htmlFor="assign-target-user">
          {isOrgAdmin ? "Select Dept Head User" : "Select Department User"}{" "}
          <span className="modal-required">*</span>
        </label>
        <select
          id="assign-target-user"
          className={`drawer-select ${errors.targetUserId ? "drawer-field--error" : ""}`}
          value={form.targetUserId}
          onChange={(e) => onChange("targetUserId", e.target.value)}
        >
          <option value="">
            {isOrgAdmin ? "Select a Dept Head user…" : "Select a department user…"}
          </option>
          {deptHeadUsers.map((u) => (
            <option key={u.userId} value={u.userId}>
              {u.firstName} {u.lastName} ({u.email})
            </option>
          ))}
        </select>
        {errors.targetUserId && (
          <span className="drawer-field-error">{errors.targetUserId}</span>
        )}
      </div>

      {/* Steps 2 & 3 — Shown only after a user is selected */}
      {selectedAssignUser && (
        <>
          {/* Current roles badge display */}
          <div className="drawer-field-group-label">Current Role(s)</div>
          <div className="users-current-roles" style={{ marginBottom: "var(--space-12)" }}>
            {getUserRoles(selectedAssignUser).map((r, idx) => (
              <span key={idx} className="users-role-badge">
                {ROLE_LABELS[r] ?? r}
              </span>
            ))}
          </div>

          {/* Current departments display */}
          <div className="drawer-field-group-label">Current Department(s)</div>
          <div className="users-current-roles" style={{ marginBottom: "var(--space-20)" }}>
            <span className="users-role-badge">
              {getDepartmentDisplay(selectedAssignUser, departments)}
            </span>
          </div>

          {/* Step 2 — Role to assign (Scoped by logged-in user role) */}
          <div className="drawer-field drawer-field--select">
            <label className="drawer-field-label drawer-field-select-label" htmlFor="assign-role-select">
              Role to Assign <span className="modal-required">*</span>
            </label>
            <select
              id="assign-role-select"
              className={`drawer-select ${errors.roleName ? "drawer-field--error" : ""}`}
              value={form.roleName}
              onChange={(e) => onChange("roleName", e.target.value)}
            >
              <option value="">Select role to assign…</option>
              {/* Only Org Admin can assign DEPT_HEAD of another department */}
              {isOrgAdmin && (
                <option value="DEPT_HEAD">Dept Head (Head of another Department)</option>
              )}
              {isOrgAdmin && (
                <option value="ORG_INTERNAL_AUDITOR">Org Internal Auditor</option>
              )}
              {!isOrgAdmin && (
                <option value="EVIDENCE_COLLECTOR">Evidence Collector</option>
              )}
            </select>
            {errors.roleName && (
              <span className="drawer-field-error">{errors.roleName}</span>
            )}
          </div>

          {/* Step 3A — When assigning DEPT_HEAD: Select NEW / unassigned department */}
          {isDeptHeadRoleSelected && (
            <div className="drawer-field drawer-field--select">
              <label
                className="drawer-field-label drawer-field-select-label"
                htmlFor="assign-dept-select"
              >
                Additional Department <span className="modal-required">*</span>
              </label>
              <select
                id="assign-dept-select"
                className={`drawer-select ${errors.departmentId ? "drawer-field--error" : ""}`}
                value={form.departmentId}
                onChange={(e) => onChange("departmentId", e.target.value)}
              >
                <option value="">Select a new department…</option>
                {availableAssignDepartments.map((dept) => (
                  <option key={dept.id} value={dept.id}>
                    {dept.name}
                  </option>
                ))}
              </select>
              {errors.departmentId && (
                <span className="drawer-field-error">{errors.departmentId}</span>
              )}
            </div>
          )}

          {/* Step 3B — When assigning ORG_INTERNAL_AUDITOR: Select from EXISTING department(s) only */}
          {isAuditorRoleSelected && (
            <div className="drawer-field drawer-field--select">
              <label
                className="drawer-field-label drawer-field-select-label"
                htmlFor="assign-auditor-dept-select"
              >
                Department for Internal Auditor <span className="modal-required">*</span>
              </label>
              <select
                id="assign-auditor-dept-select"
                className={`drawer-select ${errors.departmentId ? "drawer-field--error" : ""}`}
                value={form.departmentId}
                onChange={(e) => onChange("departmentId", e.target.value)}
              >
                <option value="">Select associated department…</option>
                {selectedUserCurrentDepartments.map((dept) => (
                  <option key={dept.id} value={dept.id}>
                    {dept.name}
                  </option>
                ))}
              </select>
              {errors.departmentId && (
                <span className="drawer-field-error">{errors.departmentId}</span>
              )}
              <div
                style={{
                  fontSize: "var(--font-size-base, 0.75rem)",
                  color: "var(--color-text-muted)",
                  marginTop: "var(--space-4)",
                }}
              >
                Note: An Internal Auditor must be associated with a department this Dept Head is already part of.
              </div>
            </div>
          )}

          {isCollectorRoleSelected && (
            <div className="drawer-field drawer-field--select">
              <label
                className="drawer-field-label drawer-field-select-label"
                htmlFor="assign-collector-dept-select"
              >
                Department <span className="modal-required">*</span>
              </label>
              <select
                id="assign-collector-dept-select"
                className={`drawer-select ${errors.departmentId ? "drawer-field--error" : ""}`}
                value={form.departmentId}
                onChange={(e) => onChange("departmentId", e.target.value)}
              >
                <option value="">Select a department you manage…</option>
                {collectorAssignableDepartments.map((dept) => (
                  <option key={dept.id} value={dept.id}>
                    {dept.name}
                  </option>
                ))}
              </select>
              {errors.departmentId && (
                <span className="drawer-field-error">{errors.departmentId}</span>
              )}
            </div>
          )}

          {/* Informational note */}
          <div className="drawer-warning" role="note" style={{ marginTop: "var(--space-16)" }}>
            Assigning an additional role will preserve all existing roles and departments for this user.
          </div>
        </>
      )}
    </Drawer>
  )
}

/**
 * UserProfileModal.jsx
 * Reusable modal component that displays rich user profile details,
 * specifically highlighting multi-role and associated department mappings.
 *
 * Adheres strictly to the ISMS design system tokens.
 */
import React from "react"
import { Modal } from "../modal/Modal.jsx"
import { Button } from "../button/Button.jsx"
import { getInitials, getUserRoleBreakdown } from "../../pages/users/utils/usersHelpers.js"
import { ROLE_LABELS } from "../../pages/users/constants/usersConstants.js"
import "./user-profile-modal.css"

/**
 * @param {object} props
 * @param {boolean} props.open - Whether the modal is visible
 * @param {object|null} props.user - The user object to display
 * @param {Array<{ id: number, name: string }>} [props.departments] - Organization departments
 * @param {() => void} props.onClose - Modal close handler
 */
export function UserProfileModal({ open, user, departments = [], onClose }) {
  if (!open || !user) return null

  const isActive = user.status === "ACTIVE"
  const roleBreakdown = getUserRoleBreakdown(user, departments)

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="User Profile Details"
      className="user-profile-modal"
      footer={
        <div style={{ display: "flex", justifyContent: "flex-end", width: "100%" }}>
          <Button variant="primary" onClick={onClose}>
            Close
          </Button>
        </div>
      }
    >
      {/* Header: Avatar, Name, Email, Status & Role Count */}
      <div className="user-profile-header">
        <div className="user-profile-avatar" aria-hidden="true">
          {getInitials(user.firstName, user.lastName)}
        </div>
        <div className="user-profile-summary">
          <h3 className="user-profile-name">
            {user.firstName} {user.lastName}
          </h3>
          <span className="user-profile-email">{user.email}</span>
          <div className="user-profile-badges-row">
            <span
              className={`users-status-label users-status-label--${
                isActive ? "active" : "inactive"
              }`}
            >
              <span
                className={`users-status-dot users-status-dot--${
                  isActive ? "active" : "inactive"
                }`}
              />
              {isActive ? "Active" : "Inactive"}
            </span>
            <span className="user-profile-role-count-badge">
              {roleBreakdown.length} {roleBreakdown.length === 1 ? "Role" : "Roles"}
            </span>
          </div>
        </div>
      </div>

      {/* Roles & Associated Departments Breakdown */}
      <div className="user-profile-roles-section">
        <h4 className="user-profile-section-title">Assigned Roles</h4>

        <div className="user-profile-roles-list">
          {roleBreakdown.map((item, idx) => (
            <div key={idx} className="user-profile-role-card">
              <div className="user-profile-role-card-header">
                <span className="user-profile-role-pill">
                  {ROLE_LABELS[item.roleName] ?? item.roleName}
                </span>
                <span className="user-profile-role-count">
                  {item.departmentNames.length}{" "}
                  {item.departmentNames.length === 1 ? "Department" : "Departments"}
                </span>
              </div>

              <div className="user-profile-depts-row">
                {item.departmentNames.map((deptName, dIdx) => (
                  <span key={dIdx} className="user-profile-dept-pill">
                    {deptName}
                  </span>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </Modal>
  )
}

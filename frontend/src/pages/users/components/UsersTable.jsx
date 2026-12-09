/**
 * UsersTable.jsx
 * Renders the users list table, loading state, and empty state.
 * Supports:
 *   1) Double-clicking anywhere on the row
 *   2) Double-tapping on mobile / touchscreen / trackpad
 *   3) Single-clicking the user's name directly
 */
import React, { useRef, useState } from "react"
import { Toggle } from "../../../components/toggle/Toggle.jsx"
import { Button } from "../../../components/button/Button.jsx"
import { CommentModal } from "../../../components/control-workflow/CommentModal.jsx"
import { LoadingSpinner } from "../../../components/loading-spinner/LoadingSpinner.jsx"
import { getInitials, getUserRoles, getDepartmentDisplay } from "../utils/usersHelpers.js"
import { ROLE_LABELS } from "../constants/usersConstants.js"

/**
 * @param {object} props
 * @param {object[]} props.users              - Current page of users
 * @param {object[]} props.departments        - Full departments list (for name resolution)
 * @param {boolean}  props.loading            - Show loading state?
 * @param {string}   props.searchQuery        - Active search query (for empty message)
 * @param {boolean}  props.canManageUsers     - Whether to show status toggle
 * @param {Function} props.canToggleUserStatus - Whether this actor can change this user's status
 * @param {number}   props.page               - Current 1-based page (for row numbering)
 * @param {number}   props.pageSize           - Items per page (for row numbering)
 * @param {Function} props.onToggleStatus     - (user) => void
 * @param {boolean} props.canReactivateUsers  - Whether the actor can reactivate accounts
 * @param {Function} [props.onRowDoubleClick] - (user) => void (triggered to open user profile modal)
 */
export function UsersTable({
  users,
  departments,
  loading,
  searchQuery,
  canManageUsers,
  canToggleUserStatus,
  canReactivateUsers,
  page,
  pageSize,
  onToggleStatus,
  onRowDoubleClick,
}) {
  // Track timestamps for reliable double-click and double-tap detection on any device
  const lastClickRef = useRef({ time: 0, userId: null })
  const [reactivationTarget, setReactivationTarget] = useState(null)

  async function submitReactivation(reason) {
    const succeeded = await onToggleStatus(reactivationTarget, reason)
    if (succeeded) setReactivationTarget(null)
  }

  function handleRowClick(e, user) {
    // Ignore clicks on form controls (toggle, button, input)
    if (e.target.closest(".toggle") || e.target.closest("button") || e.target.closest("input")) {
      return
    }

    const now = Date.now()
    const { time: lastTime, userId: lastUserId } = lastClickRef.current

    // If two clicks happen within 400ms on the same user row, treat as double click/tap
    if (lastUserId === user.userId && now - lastTime < 450 && now - lastTime > 40) {
      lastClickRef.current = { time: 0, userId: null }
      onRowDoubleClick && onRowDoubleClick(user)
    } else {
      lastClickRef.current = { time: now, userId: user.userId }
    }
  }

  if (loading) {
    return (
      <div className="users-table-wrap">
        <div className="users-loading">
          <LoadingSpinner label="Loading users..." size="large" />
        </div>
      </div>
    )
  }

  if (users.length === 0) {
    return (
      <div className="users-table-wrap">
        <div className="users-empty">
          {searchQuery ? `No users found matching "${searchQuery}".` : "No users found."}
        </div>
      </div>
    )
  }

  const pageOffset = (page - 1) * pageSize

  return (
    <div className="users-table-wrap">
      <table className="users-table" aria-label="Users list">
        <thead>
          <tr>
            <th>S.No.</th>
            <th>Name</th>
            <th>Email</th>
            <th>Role</th>
            <th>Department</th>
            <th>Status</th>
          </tr>
        </thead>
        <tbody>
          {users.map((user, index) => {
            const isActive = user.status === "ACTIVE"
            const userRoles = getUserRoles(user)

            return (
              <tr
                key={user.userId}
                className="users-table-row users-table-row--clickable"
                onClick={(e) => handleRowClick(e, user)}
                onDoubleClick={(e) => {
                  e.preventDefault()
                  onRowDoubleClick && onRowDoubleClick(user)
                }}
                onTouchEnd={(e) => handleRowClick(e, user)}
                title="Double-click row (or click user name) to view profile details"
              >
                {/* Serial number — sequential across pages (e.g. 1, 2, 3...) */}
                <td>{pageOffset + index + 1}</td>

                {/* Name — avatar + full name button */}
                <td>
                  <div className="users-name-cell">
                    <div
                      className="users-avatar"
                      aria-hidden="true"
                      onClick={(e) => {
                        e.stopPropagation()
                        onRowDoubleClick && onRowDoubleClick(user)
                      }}
                    >
                      {getInitials(user.firstName, user.lastName)}
                    </div>
                    <div>
                      <button
                        type="button"
                        className="users-name-btn"
                        onClick={(e) => {
                          e.stopPropagation()
                          onRowDoubleClick && onRowDoubleClick(user)
                        }}
                        title="Click to view user profile details"
                      >
                        {user.firstName} {user.lastName}
                      </button>
                    </div>
                  </div>
                </td>

                {/* Email */}
                <td>{user.email}</td>

                {/* Role badges (supports multiple roles) */}
                <td>
                  <div className="users-role-badges">
                    {userRoles.length > 0 ? (
                      userRoles.map((r, rIdx) => (
                        <span key={rIdx} className="users-role-badge">
                          {ROLE_LABELS[r] ?? r}
                        </span>
                      ))
                    ) : (
                      <span className="users-role-badge">—</span>
                    )}
                  </div>
                </td>

                {/* Department (supports multiple) */}
                <td>
                  <span className="users-dept-text">
                    {getDepartmentDisplay(user, departments)}
                  </span>
                </td>

                {/* Status — badge + toggle */}
                <td>
                  <div className="users-status-cell">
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
                    {isActive && canManageUsers && (!canToggleUserStatus || canToggleUserStatus(user)) && (
                      <Toggle
                        checked={isActive}
                        onChange={() => onToggleStatus(user)}
                        variant="success"
                      />
                    )}
                    {!isActive && canManageUsers && canReactivateUsers && (
                      <Button
                        variant="secondary"
                        onClick={(event) => {
                          event.stopPropagation()
                          setReactivationTarget(user)
                        }}
                      >
                        Reactivate
                      </Button>
                    )}
                    {!isActive && canManageUsers && !canReactivateUsers && (
                      <span className="users-reactivation-note">
                        Only an organization admin can reactivate
                      </span>
                    )}
                  </div>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
      <CommentModal
        open={Boolean(reactivationTarget)}
        title="Reactivate account"
        description={`Reactivate ${reactivationTarget?.email}? This decision and reason will be recorded in the audit log.`}
        confirmLabel="Reactivate"
        minLength={5}
        maxLength={1000}
        onConfirm={submitReactivation}
        onClose={() => setReactivationTarget(null)}
      />
    </div>
  )
}

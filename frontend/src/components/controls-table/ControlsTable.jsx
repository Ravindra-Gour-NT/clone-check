import React, { useEffect, useRef, useState } from "react"
import { Link, useNavigate } from "react-router-dom"
import iconAttachment from "../../assets/icons/attachment.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import "./controls-table.css"

/** Evidence % = (evidence points with file attached / total evidence points) * 100. */
function EvidencePercentBar({ total, withFile }) {
  const totalNum = Number(total) || 0
  const withFileNum = Number(withFile) || 0
  const percent = totalNum === 0 ? 0 : Math.round((withFileNum / totalNum) * 100)
  const isComplete = totalNum > 0 && percent === 100
  return (
    <div
      className="controls-table-evidence-bar"
      role="img"
      aria-label={`Evidence ${percent}%${isComplete ? ", all files attached" : ""}`}
    >
      <span
        className={`controls-table-evidence-bar-label ${isComplete ? "controls-table-evidence-bar-label--complete" : ""}`}
      >
        {percent}%
      </span>
      <div className="controls-table-evidence-bar-track">
        <div
          className={`controls-table-evidence-bar-fill ${isComplete ? "controls-table-evidence-bar-fill--complete" : ""}`}
          style={{ width: `${percent}%` }}
        />
      </div>
    </div>
  )
}

function EyeIcon() {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z" />
      <circle cx="12" cy="12" r="3" />
    </svg>
  )
}

/**
 * Controls table: Control Code (sticky left), Title, Project(s), Family,
 * Evidence %, Status, and Actions (sticky right).
 */
export function ControlsTable({
  data,
  familyLookup = {},
  onEdit,
  onManageEvidence,
  onDelete,
  isDeleteDisabled,
  deleteDisabledReason,
  canManageRow = () => true,
  canEditRow,
  canDeleteRow,
  canManageEvidenceRow,
}) {
  const navigate = useNavigate()
  const [openMenuId, setOpenMenuId] = useState(null)
  const [unavailableMenuId, setUnavailableMenuId] = useState(null)
  const menuRootRef = useRef(null)

  const resolvePermissions = (row) => {
    const fallback = Boolean(canManageRow(row))
    const canEdit = canEditRow ? Boolean(canEditRow(row)) : fallback
    const canDelete = canDeleteRow ? Boolean(canDeleteRow(row)) : fallback
    const canManageEvidence = canManageEvidenceRow
      ? Boolean(canManageEvidenceRow(row))
      : fallback
    return {
      canEdit,
      canDelete,
      canManageEvidence,
      hasAnyAction: true, // View details is always available for visible controls
      hasManageAction: canEdit || canDelete || canManageEvidence,
    }
  }

  useEffect(() => {
    const closeMenus = (event) => {
      if (menuRootRef.current && !menuRootRef.current.contains(event.target)) {
        setOpenMenuId(null)
        setUnavailableMenuId(null)
      }
    }
    const closeOnEscape = (event) => {
      if (event.key === "Escape") {
        setOpenMenuId(null)
        setUnavailableMenuId(null)
      }
    }

    document.addEventListener("mousedown", closeMenus)
    document.addEventListener("keydown", closeOnEscape)
    return () => {
      document.removeEventListener("mousedown", closeMenus)
      document.removeEventListener("keydown", closeOnEscape)
    }
  }, [])

  const toggleMenu = (row) => {
    const { hasAnyAction } = resolvePermissions(row)
    if (!hasAnyAction) {
      setOpenMenuId(null)
      setUnavailableMenuId((current) => (current === row.id ? null : row.id))
      return
    }

    setUnavailableMenuId(null)
    setOpenMenuId((current) => (current === row.id ? null : row.id))
  }

  return (
    <div className="controls-table-wrap" ref={menuRootRef}>
      <table className="controls-table">
        <thead>
          <tr>
            <th scope="col" className="controls-table-th-id">Control Code</th>
            <th scope="col" className="controls-table-th-title">Title</th>
            <th scope="col" className="controls-table-th-projects">Project(s)</th>
            <th scope="col" className="controls-table-th-family">Control Family</th>
            <th scope="col" className="controls-table-th-evidence">Evidence %</th>
            <th scope="col" className="controls-table-th-status">Status</th>
            <th scope="col" className="controls-table-th-actions">Actions</th>
          </tr>
        </thead>
        <tbody>
          {data.map((row) => {
            const rowId = row.id
            const displayId = row.controlCode ?? row.id
            const familyLabel = (familyLookup[row.familyId] ?? row.familyId) || "—"
            const deleteDisabled = isDeleteDisabled?.(row) ?? false
            const deleteTitle = deleteDisabled
              ? deleteDisabledReason?.(row) || "You do not have permission to delete this control."
              : undefined
            const {
              canEdit,
              canDelete,
              canManageEvidence,
              hasAnyAction,
            } = resolvePermissions(row)

            return (
              <tr key={rowId}>
                <td className="controls-table-td-id">
                  <Link
                    to={`/isms/controls/${rowId}`}
                    className="controls-table-id-link"
                    title="View control details"
                  >
                    {displayId}
                  </Link>
                </td>
                <td className="controls-table-td-title">{row.title}</td>
                <td className="controls-table-td-projects">
                  {(row.projectNames ?? []).length > 0 ? (
                    <span title={row.projectNames.join(", ")}>
                      {row.projectNames.join(", ")}
                    </span>
                  ) : (
                    <span className="controls-table-projects-none">—</span>
                  )}
                </td>
                <td className="controls-table-td-family">
                  <span
                    className="controls-table-badge controls-table-badge--family"
                    title={familyLabel}
                  >
                    {familyLabel}
                  </span>
                </td>
                <td
                  className="controls-table-td-evidence"
                  title={`${row.evidencePointsWithFileCount ?? 0} of ${row.evidencePointCount ?? 0} evidence point(s) with file attached`}
                >
                  <EvidencePercentBar
                    total={row.evidencePointCount ?? 0}
                    withFile={row.evidencePointsWithFileCount ?? 0}
                  />
                </td>
                <td className="controls-table-td-status">
                  <span
                    className={`controls-table-status-label controls-table-status-label--${row.isActive ? "active" : "inactive"}`}
                  >
                    {row.isActive ? "Active" : "Inactive"}
                  </span>
                </td>
                <td className="controls-table-td-actions">
                  <div
                    className="controls-table-actions-row"
                    onMouseEnter={() => {
                      if (!hasAnyAction) {
                        setUnavailableMenuId(rowId)
                      }
                    }}
                    onMouseLeave={() => {
                      if (!hasAnyAction) {
                        setUnavailableMenuId((current) => (current === rowId ? null : current))
                      }
                    }}
                  >
                    <button
                      type="button"
                      className="controls-actions-trigger"
                      aria-label={
                        hasAnyAction
                          ? `Open actions for ${row.title}`
                          : `Actions unavailable for ${row.title}`
                      }
                      aria-haspopup={hasAnyAction ? "menu" : undefined}
                      aria-expanded={
                        hasAnyAction
                          ? openMenuId === rowId
                          : unavailableMenuId === rowId
                      }
                      onClick={(event) => {
                        event.stopPropagation()
                        toggleMenu(row)
                      }}
                    >
                      <span aria-hidden="true">⋯</span>
                    </button>

                    {hasAnyAction && openMenuId === rowId && (
                      <div className="controls-actions-menu" role="menu">
                        <button
                          type="button"
                          role="menuitem"
                          onClick={(event) => {
                            event.stopPropagation()
                            setOpenMenuId(null)
                            navigate(`/isms/controls/${rowId}`)
                          }}
                        >
                          <EyeIcon />
                          <span>View details</span>
                        </button>

                        {canEdit && (
                          <button
                            type="button"
                            role="menuitem"
                            onClick={(event) => {
                              event.stopPropagation()
                              setOpenMenuId(null)
                              onEdit?.(row)
                            }}
                          >
                            <img src={iconPencil} alt="" aria-hidden="true" />
                            <span>Edit control</span>
                          </button>
                        )}

                        {canManageEvidence && (
                          <button
                            type="button"
                            role="menuitem"
                            onClick={(event) => {
                              event.stopPropagation()
                              setOpenMenuId(null)
                              onManageEvidence?.(row)
                            }}
                          >
                            <img src={iconAttachment} alt="" aria-hidden="true" />
                            <span>Manage evidence</span>
                          </button>
                        )}

                        {canDelete && (
                          <button
                            type="button"
                            role="menuitem"
                            className="controls-actions-menu__delete"
                            title={deleteTitle}
                            onClick={(event) => {
                              event.stopPropagation()
                              event.preventDefault()
                              if (deleteDisabled) return
                              setOpenMenuId(null)
                              onDelete?.(row)
                            }}
                            disabled={deleteDisabled}
                          >
                            <img src={iconTrash} alt="" aria-hidden="true" />
                            <span>Delete control</span>
                          </button>
                        )}
                      </div>
                    )}

                    {!hasAnyAction && unavailableMenuId === rowId && (
                      <div className="controls-actions-unavailable" role="tooltip">
                        Actions are unavailable. You do not have permission to manage this control.
                      </div>
                    )}
                  </div>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
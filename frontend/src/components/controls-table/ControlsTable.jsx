import React, { useEffect, useRef, useState } from "react"
import { Link } from "react-router-dom"
import { DateDisplay } from "../date-display/DateDisplay.jsx"
import { formatDateTime } from "../../utility/formatDate.js"
import iconDocument from "../../assets/icons/document.svg"
import iconAttachment from "../../assets/icons/attachment.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import "./controls-table.css"

function ControlDateDisplay({ value }) {
  const formatted = value ? formatDateTime(value) : ""
  if (!formatted) return <DateDisplay value={value} />

  const [date, time] = formatted.split(" ")
  return (
    <time
      className="controls-table-date"
      dateTime={value ? new Date(value).toISOString() : undefined}
      title={formatted}
    >
      <span className="controls-table-date-value">{date}</span>
      <span className="controls-table-time-value">{time}</span>
    </time>
  )
}

/** Evidence % = (evidence points with file attached / total evidence points) * 100. */
function EvidencePercentBar({ total, withFile }) {
  const totalNum = Number(total) || 0
  const withFileNum = Number(withFile) || 0
  const percent = totalNum === 0 ? 0 : Math.round((withFileNum / totalNum) * 100)
  const isComplete = totalNum > 0 && percent === 100
  return (
    <div className="controls-table-evidence-bar" role="img" aria-label={`Evidence ${percent}%${isComplete ? ", all files attached" : ""}`}>
      <span className={`controls-table-evidence-bar-label ${isComplete ? "controls-table-evidence-bar-label--complete" : ""}`}>{percent}%</span>
      <div className="controls-table-evidence-bar-track">
        <div
          className={`controls-table-evidence-bar-fill ${isComplete ? "controls-table-evidence-bar-fill--complete" : ""}`}
          style={{ width: `${percent}%` }}
        />
      </div>
    </div>
  )
}

/**
 * High-density controls table: ID (locked), Title, Family (badge), TSC (badge), Policy (icon or None), Evidence %, Status (read-only), Actions.
 *
 * @param {Array<{ id: string, title: string, description?: string, familyId: string, tscId: string, policyId?: string | null, status?: boolean }>} data
 * @param {{ [id: string]: string }} familyLookup - familyId -> display title
 * @param {{ [id: string]: string }} tscLookup - tscId -> display title
 * @param {(row: object) => void} onEdit
 * @param {(row: object) => void} onManageEvidence - Opens Manage Evidence drawer for the control
 * @param {(row: object) => void} onDelete
 * @param {(row: object) => boolean} [isDeleteDisabled]
 */
export function ControlsTable({
  data,
  familyLookup = {},
  tscLookup = {},
  onEdit,
  onManageEvidence,
  onDelete,
  isDeleteDisabled,
  canManageRow = () => true,
}) {
  const [openMenuId, setOpenMenuId] = useState(null)
  const [unavailableMenuId, setUnavailableMenuId] = useState(null)
  const menuRootRef = useRef(null)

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
    const canManage = canManageRow(row)
    if (!canManage) {
      setOpenMenuId(null)
      setUnavailableMenuId((current) => current === row.id ? null : row.id)
      return
    }

    setUnavailableMenuId(null)
    setOpenMenuId((current) => current === row.id ? null : row.id)
  }

  return (
    <div className="controls-table-wrap" ref={menuRootRef}>
      <table className="controls-table">
        <thead>
          <tr>
            <th scope="col" className="controls-table-th-id">Control Code</th>
            <th scope="col" className="controls-table-th-title">Title</th>
            <th scope="col" className="controls-table-th-family">Control Family</th>
            <th scope="col" className="controls-table-th-tsc">Trust Service Criteria</th>
            <th scope="col" className="controls-table-th-policy">Policy</th>
            <th scope="col" className="controls-table-th-date">Created Date</th>
            <th scope="col" className="controls-table-th-date">Last Updated Date</th>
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
            const tscLabel = (tscLookup[row.tscId] ?? row.tscId) || "—"
            const policyId = row.policyId ?? null
            const deleteDisabled = isDeleteDisabled?.(row) ?? false
            const canManage = canManageRow(row)

            return (
              <tr key={rowId}>
                <td className="controls-table-td-id">
                  <Link to={`/isms/controls/${rowId}`} className="controls-table-id-link" title="View control details">
                    {displayId}
                  </Link>
                </td>
                <td className="controls-table-td-title">{row.title}</td>
                <td className="controls-table-td-family">
                  <span className="controls-table-badge controls-table-badge--family" title={familyLabel}>
                    {familyLabel}
                  </span>
                </td>
                <td className="controls-table-td-tsc">
                  <span className="controls-table-badge controls-table-badge--tsc" title={tscLabel}>
                    {tscLabel}
                  </span>
                </td>
                <td className="controls-table-td-policy">
                  {policyId ? (
                    <Link
                      to={`/isms/policy-repository`}
                      className="controls-table-policy-link"
                      title="View policy"
                    >
                      <img src={iconDocument} alt="" className="controls-table-policy-icon" aria-hidden="true" />
                    </Link>
                  ) : (
                    <span className="controls-table-policy-none">None</span>
                  )}
                </td>
                <td className="controls-table-td-date">
                  <ControlDateDisplay value={row.createdDate} />
                </td>
                <td className="controls-table-td-date">
                  <ControlDateDisplay value={row.updatedDate} />
                </td>
                <td className="controls-table-td-evidence" title={`${row.evidencePointsWithFileCount ?? 0} of ${row.evidencePointCount ?? 0} evidence point(s) with file attached`}>
                  <EvidencePercentBar total={row.evidencePointCount ?? 0} withFile={row.evidencePointsWithFileCount ?? 0} />
                </td>
                <td className="controls-table-td-status">
                  <span className={`controls-table-status-label controls-table-status-label--${row.isActive ? "active":"inactive"}`}>
                    {row.isActive ? "Active" : "Inactive"}
                  </span>
                </td>
                <td className="controls-table-td-actions">
                  <div
                    className="controls-table-actions-row"
                    onMouseEnter={() => {
                      if (!canManage) setUnavailableMenuId(rowId)
                    }}
                    onMouseLeave={() => {
                      if (!canManage) setUnavailableMenuId((current) => current === rowId ? null : current)
                    }}
                  >
                    <button
                      type="button"
                      className="controls-actions-trigger"
                      aria-label={canManage ? `Open actions for ${row.title}` : `Actions unavailable for ${row.title}`}
                      aria-haspopup={canManage ? "menu" : undefined}
                      aria-expanded={canManage ? openMenuId === rowId : unavailableMenuId === rowId}
                      onClick={(event) => {
                        event.stopPropagation()
                        toggleMenu(row)
                      }}
                    >
                      <span aria-hidden="true">⋯</span>
                    </button>

                    {canManage && openMenuId === rowId && (
                      <div className="controls-actions-menu" role="menu">
                        <button
                          type="button"
                          role="menuitem"
                          onClick={(event) => {
                            event.stopPropagation()
                            setOpenMenuId(null)
                            onEdit(row)
                          }}
                        >
                          <img src={iconPencil} alt="" aria-hidden="true" />
                          <span>Edit control</span>
                        </button>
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
                        <button
                          type="button"
                          role="menuitem"
                          className="controls-actions-menu__delete"
                          onClick={(event) => {
                            event.stopPropagation()
                            event.preventDefault()
                            setOpenMenuId(null)
                            onDelete?.(row)
                          }}
                          disabled={deleteDisabled}
                        >
                          <img src={iconTrash} alt="" aria-hidden="true" />
                          <span>Delete control</span>
                        </button>
                      </div>
                    )}

                    {!canManage && unavailableMenuId === rowId && (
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

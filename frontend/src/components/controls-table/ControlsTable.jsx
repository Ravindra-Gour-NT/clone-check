import React, { useState } from "react"
import { Link } from "react-router-dom"
import { Button } from "../button/Button.jsx"
import iconDocument from "../../assets/icons/document.svg"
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

function ControlTitleCell({ title, description }) {
  const [expanded, setExpanded] = useState(false)

  return (
    <div className="controls-table-title">
      <div className={expanded ? "controls-table-title-text" : "controls-table-title-text controls-table-title-text--clamped"}>
        {title}
      </div>
      <button
        type="button"
        className="controls-table-title-toggle"
        aria-expanded={expanded}
        onClick={() => setExpanded((current) => !current)}
      >
        {expanded ? "Show less" : "Show full description"}
      </button>
      {expanded && description && (
        <p className="controls-table-title-description">{description}</p>
      )}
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
  canManageEvidenceRow = () => true,
  showEvidencePercent = true,
}) {
  return (
    <div className="controls-table-wrap">
      <table className="controls-table">
        <thead>
          <tr>
            <th scope="col" className="controls-table-th-id">Control Code</th>
            <th scope="col" className="controls-table-th-title">Title</th>
            <th scope="col" className="controls-table-th-family">Control Family</th>
            <th scope="col" className="controls-table-th-tsc">Trust Service Criteria</th>
            <th scope="col" className="controls-table-th-policy">Policy</th>
            {showEvidencePercent && (
              <th scope="col" className="controls-table-th-evidence">Evidence %</th>
            )}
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
            const canManageEvidence = canManageEvidenceRow(row)

            return (
              <tr key={rowId}>
                <td className="controls-table-td-id">
                  <Link to={`/isms/controls/${rowId}`} className="controls-table-id-link" title="View control details">
                    {displayId}
                  </Link>
                </td>
                <td className="controls-table-td-title">
                  <ControlTitleCell title={row.title} description={row.description} />
                </td>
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
                {showEvidencePercent && (
                  <td className="controls-table-td-evidence" title={`${row.evidencePointsWithFileCount ?? 0} of ${row.evidencePointCount ?? 0} evidence point(s) with file attached`}>
                    <EvidencePercentBar total={row.evidencePointCount ?? 0} withFile={row.evidencePointsWithFileCount ?? 0} />
                  </td>
                )}
                <td className="controls-table-td-status">
                  <span className={`controls-table-status-label controls-table-status-label--${row.isActive ? "active":"inactive"}`}>
                    {row.isActive ? "Active" : "Inactive"}
                  </span>
                </td>
                <td className="controls-table-td-actions">
                  <div className="controls-table-actions-row">
                    {canManage && (
                      <>
                        <Button
                          variant="icon"
                          icon={iconPencil}
                          aria-label="Edit Control"
                          title="Edit control"
                          onClick={(e) => {
                            e.stopPropagation()
                            onEdit(row)
                          }}
                        />
                        {canManageEvidence && (
                          <Button
                            variant="icon"
                            icon={iconAttachment}
                            aria-label="Manage Evidence"
                            title="Attach evidences"
                            onClick={(e) => {
                              e.stopPropagation()
                              onManageEvidence?.(row)
                            }}
                          />
                        )}
                        <Button
                          variant="icon"
                          icon={iconTrash}
                          aria-label="Delete Control"
                          onClick={(e) => {
                            e.stopPropagation()
                            e.preventDefault()
                            onDelete?.(row)
                          }}
                          disabled={deleteDisabled}
                          title={deleteDisabled ? "Cannot delete active control mapped to policy" : "Delete control"}
                        />
                      </>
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

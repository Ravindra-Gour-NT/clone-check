import React from "react"
import { Link } from "react-router-dom"
import { Button } from "../button/Button.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import iconDocument from "../../assets/icons/document.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import "./controls-table.css"

/**
 * High-density controls table: ID (locked), Title, Family (badge), TSC (badge), Policy (icon or None), Status (toggle), Actions.
 *
 * @param {Array<{ id: string, title: string, description?: string, familyId: string, tscId: string, policyId?: string | null, status?: boolean }>} data
 * @param {{ [id: string]: boolean }} statusByRow
 * @param {(id: string, active: boolean) => void} onStatusChange
 * @param {{ [id: string]: string }} familyLookup - familyId -> display title
 * @param {{ [id: string]: string }} tscLookup - tscId -> display title
 * @param {(id: string) => void} onEdit
 * @param {(id: string) => void} onDelete
 * @param {(row: object) => boolean} [isDeleteDisabled]
 */
export function ControlsTable({
  data,
  statusByRow = {},
  onStatusChange,
  familyLookup = {},
  tscLookup = {},
  onEdit,
  onDelete,
  isDeleteDisabled,
}) {
  return (
    <div className="controls-table-wrap">
      <table className="controls-table">
        <thead>
          <tr>
            <th className="controls-table-th-id">Control ID</th>
            <th>Title</th>
            <th className="controls-table-th-family">Control family</th>
            <th className="controls-table-th-tsc">Trust Service Criteria</th>
            <th>Policy</th>
            <th className="controls-table-th-date">Created date</th>
            <th className="controls-table-th-date">Last updated date</th>
            <th>Status</th>
            <th className="controls-table-th-actions">Actions</th>
          </tr>
        </thead>
        <tbody>
          {data.map((row) => {
            const rowId = row.id
            const displayId = row.controlCode ?? row.id
            const active = statusByRow[rowId] !== false
            const familyLabel = (familyLookup[row.familyId] ?? row.familyId) || "—"
            const tscLabel = (tscLookup[row.tscId] ?? row.tscId) || "—"
            const policyId = row.policyId ?? null
            const deleteDisabled = isDeleteDisabled?.(row) ?? false

            return (
              <tr key={rowId}>
                <td className="controls-table-td-id">
                  <Link to={`/isms/controls/${rowId}`} className="controls-table-id-link" title="View control detail">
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
                <td>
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
                <td className="controls-table-td-date">{row.createdDate ?? "—"}</td>
                <td className="controls-table-td-date">{row.lastUpdated ?? "—"}</td>
                <td>
                  <span className="controls-table-cell-status">
                    <Toggle
                      checked={active}
                      onChange={(on) => onStatusChange(rowId, on)}
                      variant="primary"
                      aria-label={active ? "Set inactive" : "Set active"}
                    />
                    <span className="controls-table-status-label">{active ? "Active" : "Inactive"}</span>
                  </span>
                </td>
                <td className="controls-table-td-actions">
                  <Button
                    variant="icon"
                    icon={iconPencil}
                    aria-label="Edit control"
                    onClick={() => onEdit(row)}
                  />
                  <Button
                    variant="icon"
                    icon={iconTrash}
                    aria-label="Delete control"
                    onClick={() => onDelete(row)}
                    disabled={deleteDisabled}
                    title={deleteDisabled ? "Cannot delete active control mapped to policy" : undefined}
                  />
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

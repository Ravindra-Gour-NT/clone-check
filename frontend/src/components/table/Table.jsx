import React, { useState, useMemo, useEffect } from "react"
import { Pagination } from "../pagination/Pagination.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import { DateDisplay } from "../date-display/DateDisplay.jsx"
import "./table.css"

const DEFAULT_ITEMS_PER_PAGE = 10

/**
 * Shared table with optional status column (toggle) and action column, plus pagination.
 *
 * @param {Array<{ id: string, label: string, type?: ‘status’ | ‘action’ | ‘link’ | ‘date’, linkHref?: (row: object) => string }>} columns
 * @param {Array<object>} data - Full list (component paginates internally)
 * @param {(row: object) => string|number} getRowId
 * @param {string} totalLabel - e.g. "Trust Service Criteria" -> "Total Trust Service Criteria: N"
 * @param {number} [itemsPerPage]
 * @param {{ [id: string]: boolean }} [statusByRow] - For status column
 * @param {(id: string|number, active: boolean) => void} [onStatusChange]
 * @param {(row: object) => React.ReactNode} [renderActions] - For action column
 * @param {"primary" | "success"} [toggleVariant] - Toggle variant in status column
 */
export function Table({
  columns,
  data,
  getRowId,
  totalLabel,
  itemsPerPage = DEFAULT_ITEMS_PER_PAGE,
  statusByRow = {},
  onStatusChange,
  renderActions,
  toggleVariant = "primary",
  showPagination = true,
}) {
  const [page, setPage] = useState(1)
  const totalCount = data.length
  const totalPages = Math.ceil(totalCount / itemsPerPage) || 1
  const safePage = Math.max(1, Math.min(page, totalPages))
  const startIndex = (safePage - 1) * itemsPerPage
  const paginatedRows = useMemo(
    () => data.slice(startIndex, startIndex + itemsPerPage),
    [data, startIndex, itemsPerPage]
  )

  useEffect(() => {
    if (totalPages > 0 && page > totalPages) {
      setPage(totalPages)
    }
  }, [totalPages, page])

  return (
    <>
      <div className="table-wrap">
        <table className="table">
          <thead>
            <tr>
              {columns.map((col) => (
                <th key={col.id} scope="col">{col.label}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {paginatedRows.length === 0 ? (
              <tr>
                <td className="table-empty-state" colSpan={columns.length}>
                  No records to display.
                </td>
              </tr>
            ) : paginatedRows.map((row) => {
              const rowId = getRowId(row)
              return (
                <tr key={rowId}>
                  {columns.map((col) => {
                    if (col.type === "status") {
                      const checked = statusByRow[rowId] !== false
                      return (
                        <td key={col.id}>
                          <span className="table-cell-status">
                            <Toggle
                              checked={checked}
                              onChange={(active) => onStatusChange?.(rowId, active)}
                              variant={toggleVariant}
                            />
                            <span className="table-status-label">{checked ? "Active" : "Inactive"}</span>
                          </span>
                        </td>
                      )
                    }
                    if (col.type === "action") {
                      return (
                        <td key={col.id}>
                          <span className="table-cell-actions">{renderActions?.(row) ?? null}</span>
                        </td>
                      )
                    }
                    if (col.type === "link") {
                      const value = row[col.id] ?? 0
                      const href = typeof col.linkHref === "function" ? col.linkHref(row) : "#"
                      return (
                        <td key={col.id}>
                          <a href={href} className="table-cell-link">
                            {value}
                          </a>
                        </td>
                      )
                    }
                    if (col.type === "date") {
                      return (
                        <td key={col.id}>
                          <DateDisplay value={row[col.id]} />
                        </td>
                      )
                    }
                    if (col.renderCell) {
                      return <td key={col.id}>{col.renderCell(row[col.id], row)}</td>
                    }

                    return <td key={col.id}>{row[col.id]}</td>
                  })}
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>

      {showPagination && (
        <Pagination
          totalLabel={totalLabel}
          totalCount={totalCount}
          page={safePage}
          totalPages={totalPages}
          onPageChange={setPage}
        />
      )}
    </>
  )
}
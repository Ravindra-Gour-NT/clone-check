import React, { useState, useMemo, useEffect } from "react"
import { Pagination } from "../pagination/Pagination.jsx"
import { Toggle } from "../toggle/Toggle.jsx"
import { DateDisplay } from "../date-display/DateDisplay.jsx"
import "./table.css"

const DEFAULT_ITEMS_PER_PAGE = 10

/**
 * Shared table with optional status column (toggle) and action column, plus pagination.
 *
 * @param {Array<{ id: string, label: string, type?: 'status' | 'action' | 'link' | 'date', linkHref?: (row: object) => string }>} columns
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
  serverPagination = false,
  currentPage = 1,
  totalCount: serverTotalCount,
  totalPages: serverTotalPages,
  onPageChange,
}) {
  const [localPage, setLocalPage] = useState(1)
  const totalCount = serverPagination ? serverTotalCount ?? data.length : data.length
  const totalPages = serverPagination
    ? Math.max(1, serverTotalPages ?? 1)
    : Math.ceil(totalCount / itemsPerPage) || 1
  const page = serverPagination ? currentPage : localPage
  const safePage = Math.max(1, Math.min(page, totalPages))
  const startIndex = (safePage - 1) * itemsPerPage
  const paginatedRows = useMemo(
    () => serverPagination ? data : data.slice(startIndex, startIndex + itemsPerPage),
    [data, serverPagination, startIndex, itemsPerPage]
  )

  useEffect(() => {
    if (!serverPagination && totalPages > 0 && localPage > totalPages) {
      setLocalPage(totalPages)
    }
  }, [localPage, serverPagination, totalPages])

  return (
    <>
      <div className="table-wrap">
        <table className="table">
          <thead>
            <tr>
              {columns.map((col) => (
                <th key={col.id}>{col.label}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {paginatedRows.map((row) => {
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

      <Pagination
        totalLabel={totalLabel}
        totalCount={totalCount}
        page={safePage}
        totalPages={totalPages}
        onPageChange={serverPagination ? onPageChange : setLocalPage}
      />
    </>
  )
}

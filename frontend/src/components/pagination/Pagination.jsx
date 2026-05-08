import React from "react"
import { Button } from "../button/Button.jsx"
import "./pagination.css"

/**
 * Footer with total count and page controls.
 *
 * @param {string} totalLabel - e.g. "Trust Service Criteria" -> "Total Trust Service Criteria: N"
 * @param {number} totalCount
 * @param {number} page - Current page (1-based)
 * @param {number} totalPages
 * @param {(page: number) => void} onPageChange
 */
export function Pagination({
  totalLabel,
  totalCount,
  page,
  totalPages,
  onPageChange,
}) {
  return (
    <footer className="pagination">
      <span className="pagination-total">
        Total {totalLabel}: {totalCount}
      </span>
      <div className="pagination-controls">
        <Button
          variant="page"
          disabled={page <= 1}
          onClick={() => onPageChange(Math.max(1, page - 1))}
          aria-label="Previous page"
        >
          &lt;
        </Button>
        {Array.from({ length: totalPages }, (_, i) => i + 1).map((n) => (
          <Button
            key={n}
            variant="page"
            active={page === n}
            onClick={() => onPageChange(n)}
          >
            {n}
          </Button>
        ))}
        <Button
          variant="page"
          disabled={page >= totalPages}
          onClick={() => onPageChange(Math.min(totalPages, page + 1))}
          aria-label="Next page"
        >
          &gt;
        </Button>
        <span className="pagination-info">
          Page{" "}
          <input
            type="text"
            className="pagination-input"
            value={page}
            readOnly
            aria-label="Current page"
          />{" "}
          Of {totalPages}
        </span>
      </div>
    </footer>
  )
}

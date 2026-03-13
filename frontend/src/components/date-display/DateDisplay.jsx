import React from "react"
import { formatDateTime } from "../../utility/formatDate.js"
import "./date-display.css"

/**
 * Renders a date in a single format everywhere: YYYY-MM-DD HH:mm.
 * @param {{ value: string|Date|number|null|undefined, prefix?: string, suffix?: string, emptyLabel?: string, className?: string }} props
 */
export function DateDisplay({ value, prefix = "", suffix = "", emptyLabel = "—", className = "" }) {
  const formatted = value ? formatDateTime(new Date(value)) : ""
  if (!formatted) {
    return <span className={`date-display date-display--empty ${className}`.trim()}>{emptyLabel}</span>
  }
  return (
    <span className={`date-display ${className}`.trim()} title={formatted}>
      {prefix}
      {formatted}
      {suffix}
    </span>
  )
}

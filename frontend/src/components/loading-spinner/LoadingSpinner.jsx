import React from "react"
import "./loading-spinner.css"

export function LoadingSpinner({ label, size = "medium", className = "" }) {
  const classes = ["loading-spinner", `loading-spinner--${size}`, className]
    .filter(Boolean)
    .join(" ")

  return (
    <span
      className={classes}
      role={label ? "status" : undefined}
      aria-label={label || undefined}
      aria-hidden={label ? undefined : "true"}
    >
      <span className="loading-spinner__icon" />
      {label && <span className="loading-spinner__label">{label}</span>}
    </span>
  )
}

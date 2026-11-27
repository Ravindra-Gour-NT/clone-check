import React from "react"
import "./loading-spinner.css"

/**
 * Shared loading indicator.
 *
 * @param {string} [label] - Text shown with the spinner and announced to screen readers.
 * @param {"small" | "medium" | "large"} [size="medium"]
 *   small  – inline use (buttons, field hints); inherits the surrounding text colour.
 *   medium – inline section loaders; brand colour.
 *   large  – page / panel loaders; brand colour, label stacked underneath.
 * @param {string} [className]
 */
export function LoadingSpinner({ label, size = "medium", className = "" }) {
  const classes = ["loading-spinner", `loading-spinner--${size}`, className]
    .filter(Boolean)
    .join(" ")

  return (
    <span
      className={classes}
      role={label ? "status" : undefined}
      aria-live={label ? "polite" : undefined}
      aria-hidden={label ? undefined : "true"}
    >
      <svg className="loading-spinner__icon" viewBox="0 0 50 50" focusable="false" aria-hidden="true">
        <circle className="loading-spinner__track" cx="25" cy="25" r="20" />
        <circle className="loading-spinner__arc" cx="25" cy="25" r="20" />
      </svg>
      {label && <span className="loading-spinner__label">{label}</span>}
    </span>
  )
}

import React from "react"
import "./toggle.css"

/**
 * @param {boolean} checked - Controlled on state
 * @param {function(boolean): void} onChange - Called with new value when toggled
 * @param {"primary" | "success"} [variant="primary"] - Visual variant (primary = red when on, success = green when on)
 * @param {string} [className] - Optional extra class names
 */
export function Toggle({
  checked,
  onChange,
  variant = "primary",
  className = "",
  ariaLabel,
  disabled = false,
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      className={`toggle toggle--${variant} ${className}`.trim()}
      onClick={() => onChange(!checked)}
      aria-label={ariaLabel ?? (checked ? "On" : "Off")}
      disabled={disabled}
    >
      <span className="toggle__track" />
    </button>
  )
}

Toggle.jsx
import React, { useState } from "react"
import "./toggle.css"

/**
 * @param {boolean} checked - Controlled on state
 * @param {(value: boolean) => void | Promise<unknown>} onChange - Called with new value when toggled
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
  loading = false,
}) {
  const [isUpdating, setIsUpdating] = useState(false)
  const isPending = isUpdating || loading
  const handleClick = async () => {
    if (disabled || isPending) return
    const result = onChange(!checked)
    if (!result || typeof result.then !== "function") return result

    setIsUpdating(true)
    try {
      return await result
    } finally {
      setIsUpdating(false)
    }
  }

  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      className={`toggle toggle--${variant} ${isPending ? "toggle--pending" : ""} ${className}`.trim()}
      onClick={handleClick}
      aria-label={`${ariaLabel ?? (checked ? "On" : "Off")}${isPending ? ", updating" : ""}`}
      aria-busy={isPending || undefined}
      disabled={disabled || isPending}
    >
      <span className="toggle__track" />
      {isPending && <span className="toggle__spinner" aria-hidden="true" />}
    </button>
  )
}
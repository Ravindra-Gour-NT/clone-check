Button.jsx
import React, { useState } from "react"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import "./button.css"

/**
 * @param {"primary" | "secondary" | "ghost" | "danger" | "icon" | "close" | "page" | "save"} [variant="primary"]
 * @param {string} [icon] - For variant="icon", image src for the icon
 * @param {boolean} [active] - For variant="page", active state (current page)
 * @param {string} [className]
 * @param {React.ReactNode} [children]
 * @param {boolean} [loading] - Show a spinner and disable the button
 * @param {string} [loadingLabel] - Button text while an async action is running
 * @param {string} [label] - Button text when children are not provided
 */
export function Button({
  variant = "primary",
  icon,
  active = false,
  disabled,
  loading = false,
  loadingLabel,
  className = "",
  children,
  label,
  onClick,
  ...rest
}) {
  const [autoLoading, setAutoLoading] = useState(false)
  const isLoading = loading || autoLoading
  const base = "btn"
  const variantClass = variant === "save" ? "btn--save" : `btn--${variant}`
  const activeClass = variant === "page" && active ? "btn--active" : ""
  const combined = [base, variantClass, activeClass, className].filter(Boolean).join(" ")
  const accessibleLabel = rest["aria-label"]
  const handleClick = async (event) => {
    const result = onClick?.(event)
    if (!result || typeof result.then !== "function") return result

    setAutoLoading(true)
    try {
      return await result
    } finally {
      setAutoLoading(false)
    }
  }

  if (variant === "icon" && icon != null && !isLoading) {
    return (
      <button type="button" className={combined} disabled={disabled} onClick={handleClick} {...rest}>
        <img src={icon} alt="" className="btn__icon" aria-hidden="true" />
      </button>
    )
  }

  return (
    <button
      type="button"
      className={combined}
      disabled={disabled || isLoading}
      aria-busy={isLoading || undefined}
      onClick={handleClick}
      {...rest}
      aria-label={
        isLoading && variant === "icon"
          ? `${accessibleLabel ?? "Action"} in progress`
          : accessibleLabel
      }
    >
      {isLoading && <LoadingSpinner size="small" />}
      {isLoading
        ? loadingLabel ?? (variant === "icon" ? null : children ?? label ?? "Working...")
        : children ?? label}
    </button>
  )
}
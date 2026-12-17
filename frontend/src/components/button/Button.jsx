import React from "react"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import "./button.css"

/**
 * @param {"primary" | "secondary" | "ghost" | "danger" | "icon" | "close" | "page" | "save"} [variant="primary"]
 * @param {string} [icon] - For variant="icon", image src for the icon
 * @param {boolean} [active] - For variant="page", active state (current page)
 * @param {string} [className]
 * @param {React.ReactNode} [children]
 * @param {boolean} [loading] - Show a spinner and disable the button
 * @param {string} [label] - Button text when children are not provided
 */
export function Button({
  variant = "primary",
  icon,
  active = false,
  disabled,
  loading = false,
  className = "",
  children,
  label,
  ...rest
}) {
  const base = "btn"
  const variantClass = variant === "save" ? "btn--save" : `btn--${variant}`
  const activeClass = variant === "page" && active ? "btn--active" : ""
  const combined = [base, variantClass, activeClass, className].filter(Boolean).join(" ")

  if (variant === "icon" && icon != null && !loading) {
    return (
      <button type="button" className={combined} disabled={disabled} {...rest}>
        <img src={icon} alt="" className="btn__icon" aria-hidden="true" />
      </button>
    )
  }

  return (
    <button
      type="button"
      className={combined}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...rest}
    >
      {loading && <LoadingSpinner size="small" />}
      {children ?? label}
    </button>
  )
}

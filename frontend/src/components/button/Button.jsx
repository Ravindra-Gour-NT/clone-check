import React from "react"
import "./button.css"

/**
 * @param {"primary" | "secondary" | "ghost" | "danger" | "icon" | "close" | "page" | "save"} [variant="primary"]
 * @param {string} [icon] - For variant="icon", image src for the icon
 * @param {boolean} [active] - For variant="page", active state (current page)
 * @param {string} [className]
 * @param {React.ReactNode} [children]
 */
export function Button({
  variant = "primary",
  icon,
  active = false,
  disabled,
  className = "",
  children,
  ...rest
}) {
  const base = "btn"
  const variantClass = variant === "save" ? "btn--save" : `btn--${variant}`
  const activeClass = variant === "page" && active ? "btn--active" : ""
  const combined = [base, variantClass, activeClass, className].filter(Boolean).join(" ")

  if (variant === "icon" && icon != null) {
    return (
      <button type="button" className={combined} disabled={disabled} {...rest}>
        <img src={icon} alt="" className="btn__icon" aria-hidden="true" />
      </button>
    )
  }

  return (
    <button type="button" className={combined} disabled={disabled} {...rest}>
      {children}
    </button>
  )
}

import React from "react"
import "./searchbar.css"

/**
 * @param {string} [placeholder]
 * @param {string} [value]
 * @param {(value: string) => void} [onChange]
 * @param {string} [ariaLabel]
 * @param {string} [className]
 */
export function Searchbar({
  placeholder = "Search",
  value = "",
  onChange,
  ariaLabel = "Search",
  className = "",
  ...rest
}) {
  return (
    <div className={`searchbar ${className}`.trim()}>
      <input
        type="search"
        className="searchbar__input"
        placeholder={placeholder}
        value={value}
        onChange={(e) => onChange?.(e.target.value)}
        aria-label={ariaLabel}
        {...rest}
      />
      <span className="searchbar__icon" aria-hidden="true">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <circle cx="11" cy="11" r="8" />
          <path d="m21 21-4.35-4.35" />
        </svg>
      </span>
    </div>
  )
}

import React from "react"
import { Button } from "../button/Button.jsx"
import "./drawer.css"

/**
 * Right slide-over drawer. Table/content stays visible on the left.
 *
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {string} title
 * @param {"default" | "danger"} [variant="default"] - "danger" for delete/destructive (red header)
 * @param {string} [panelClassName] - Extra class for the panel (e.g. "drawer-panel--wide")
 * @param {React.ReactNode} children - Body content
 * @param {React.ReactNode} footer - Sticky footer (e.g. Cancel + Save)
 */
export function Drawer({ open, onClose, title, variant = "default", panelClassName, children, footer }) {
  if (!open) return null

  const baseClass = variant === "danger" ? "drawer-panel drawer-panel--danger" : "drawer-panel"
  const panelClass = panelClassName ? `${baseClass} ${panelClassName}` : baseClass

  return (
    <>
      <div className="drawer-overlay" onClick={onClose} aria-hidden="true" />
      <div className={panelClass.trim()} role="dialog" aria-modal="true" aria-labelledby="drawer-title">
        <div className="drawer-header">
          <h2 id="drawer-title" className="drawer-title">
            {title}
          </h2>
          <Button variant="close" onClick={onClose} aria-label="Close">
            &times;
          </Button>
        </div>
        {children != null && <div className="drawer-body">{children}</div>}
        {footer != null && <div className="drawer-footer">{footer}</div>}
      </div>
    </>
  )
}

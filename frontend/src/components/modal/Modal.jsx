import React from "react"
import { Button } from "../button/Button.jsx"
import "./modal.css"

/**
 * @param {boolean} open
 * @param {() => void} onClose
 * @param {string} title
 * @param {string} [titleId] - For aria-labelledby (should match id on the title element)
 * @param {React.ReactNode} [children] - Modal body content
 * @param {React.ReactNode} [footer] - Footer content (e.g. Save button)
 */
export function Modal({ open, onClose, title, titleId, children, footer }) {
  if (!open) return null

  const id = titleId ?? "modal-title"

  return (
    <div
      className="modal-overlay"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-labelledby={id}
    >
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h3 id={id} className="modal-title">
            {title}
          </h3>
          <Button variant="close" onClick={onClose} aria-label="Close">
            &times;
          </Button>
        </div>
        {children != null && <div className="modal-body">{children}</div>}
        {footer != null && <div className="modal-footer">{footer}</div>}
      </div>
    </div>
  )
}

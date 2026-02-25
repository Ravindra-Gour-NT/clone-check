import React, { useEffect } from "react"
import "./toast.css"

/**
 * Single success toast. Auto-dismisses after delay.
 *
 * @param {boolean} visible
 * @param {string} message
 * @param {() => void} onClose
 * @param {number} [duration=3000]
 */
export function Toast({ visible, message, onClose, duration = 3000 }) {
  useEffect(() => {
    if (!visible || !onClose || duration <= 0) return
    const t = setTimeout(onClose, duration)
    return () => clearTimeout(t)
  }, [visible, onClose, duration])

  if (!visible || !message) return null

  return (
    <div className="toast-container">
      <div className="toast toast--success" role="status" aria-live="polite">
        {message}
      </div>
    </div>
  )
}

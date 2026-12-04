import React, { useEffect, useState } from "react"
import { Modal } from "../modal/Modal.jsx"
import { Button } from "../button/Button.jsx"
import "./control-workflow.css"

/**
 * Asks for a comment/reason before a workflow action (reject, gap, disable, accept note).
 *
 * @param {boolean} open
 * @param {string} title
 * @param {string} [description] - Shown above the text box
 * @param {string} confirmLabel
 * @param {number} [minLength=0] - 0 = optional; >0 = required with this minimum length
 * @param {number} [maxLength=2000]
 * @param {"primary"|"danger"} [confirmVariant="primary"]
 * @param {(comment: string) => Promise<void>} onConfirm - Throw to keep the dialog open
 * @param {() => void} onClose
 */
export function CommentModal({
  open,
  title,
  description,
  confirmLabel,
  minLength = 0,
  maxLength = 2000,
  confirmVariant = "primary",
  onConfirm,
  onClose,
}) {
  const [comment, setComment] = useState("")
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) setComment("")
  }, [open])

  const trimmed = comment.trim()
  const tooShort = minLength > 0 && trimmed.length < minLength
  const label = minLength > 0 ? `Comment (required, at least ${minLength} characters)` : "Comment (optional)"

  const submit = async () => {
    if (tooShort || busy) return
    setBusy(true)
    try {
      await onConfirm(trimmed)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={busy ? () => {} : onClose}
      title={title}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button variant={confirmVariant} onClick={submit} disabled={tooShort || busy}>
            {busy ? "Saving..." : confirmLabel}
          </Button>
        </>
      }
    >
      {description && <p className="cw-modal-description">{description}</p>}
      <label className="cw-field">
        <span>{label}</span>
        <textarea
          rows={4}
          maxLength={maxLength}
          value={comment}
          onChange={(e) => setComment(e.target.value)}
          aria-invalid={tooShort && comment.length > 0}
        />
        <small className="cw-hint">
          {trimmed.length}/{maxLength}
        </small>
      </label>
    </Modal>
  )
}

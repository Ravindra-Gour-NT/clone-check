import React from "react"
import { Button } from "../button/Button.jsx"
import { Modal } from "../modal/Modal.jsx"
import "./delete-confirmation-modal.css"

export function DeleteConfirmationModal({
  open,
  onClose,
  title,
  description,
  reason,
  onReasonChange,
  reasonError,
  reasonInputId,
  onConfirm,
  confirmDisabled,
}) {
  const titleId = `${reasonInputId}-title`
  const descriptionId = `${reasonInputId}-description`

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title}
      titleId={titleId}
      descriptionId={descriptionId}
      className="delete-confirmation-modal"
      footer={
        <div className="delete-confirmation-modal__actions">
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button
            variant="danger"
            onClick={onConfirm}
            disabled={confirmDisabled}
            loadingLabel="Deleting..."
          >
            Delete
          </Button>
        </div>
      }
    >
      <p
        id={descriptionId}
        className="delete-confirmation-modal__description"
        role="alert"
      >
        {description}
      </p>
      <div className="modal-col">
        <label className="modal-label" htmlFor={reasonInputId}>
          Reason for deletion <span className="modal-required">*</span>
        </label>
        <textarea
          id={reasonInputId}
          className={`modal-input modal-textarea ${reasonError ? "modal-input--error" : ""}`}
          value={reason}
          onChange={(event) => onReasonChange(event.target.value)}
          rows={3}
          required
          aria-invalid={Boolean(reasonError)}
          aria-describedby={reasonError ? `${reasonInputId}-error` : undefined}
        />
        {reasonError && (
          <span id={`${reasonInputId}-error`} className="modal-error" role="alert">
            {reasonError}
          </span>
        )}
      </div>
    </Modal>
  )
}

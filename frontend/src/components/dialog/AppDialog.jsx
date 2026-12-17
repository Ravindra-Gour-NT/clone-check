import React, { useEffect, useState } from "react"
import { Button } from "../button/Button.jsx"
import { Modal } from "../modal/Modal.jsx"

export function AppDialog({ dialog, onResolve }) {
  const [value, setValue] = useState("")

  useEffect(() => {
    setValue(dialog?.initialValue ?? "")
  }, [dialog?.id, dialog?.initialValue])

  useEffect(() => {
    if (!dialog) return undefined

    const handleKeyDown = (event) => {
      if (event.key === "Escape") {
        event.preventDefault()
        onResolve(dialog.type === "confirm" ? false : dialog.type === "prompt" ? null : undefined)
      }
    }

    window.addEventListener("keydown", handleKeyDown)
    return () => window.removeEventListener("keydown", handleKeyDown)
  }, [dialog, onResolve])

  if (!dialog) return null

  const cancel = () => {
    onResolve(dialog.type === "confirm" ? false : dialog.type === "prompt" ? null : undefined)
  }

  const submit = () => {
    onResolve(dialog.type === "prompt" ? value : true)
  }

  const titleId = `app-dialog-title-${dialog.id}`
  const messageId = `app-dialog-message-${dialog.id}`
  const isPrompt = dialog.type === "prompt"
  const actionLabel =
    dialog.actionLabel ??
    (dialog.type === "alert" ? "OK" : dialog.type === "confirm" ? "Confirm" : "Submit")

  return (
    <Modal
      open
      onClose={cancel}
      title={dialog.title}
      titleId={titleId}
      descriptionId={messageId}
      className="app-dialog"
      footer={
        <div className="app-dialog-actions">
          {dialog.type !== "alert" && (
            <Button variant="secondary" onClick={cancel}>
              {dialog.cancelLabel ?? "Cancel"}
            </Button>
          )}
          <Button variant="primary" onClick={submit}>
            {actionLabel}
          </Button>
        </div>
      }
    >
      <p id={messageId} className="app-dialog-message">
        {dialog.message}
      </p>
      {isPrompt && (
        <label className="app-dialog-prompt">
          <span>{dialog.inputLabel ?? "Value"}</span>
          <input
            autoFocus
            className="modal-input"
            type="text"
            value={value}
            placeholder={dialog.placeholder ?? ""}
            onChange={(event) => setValue(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") {
                event.preventDefault()
                submit()
              }
            }}
          />
        </label>
      )}
    </Modal>
  )
}

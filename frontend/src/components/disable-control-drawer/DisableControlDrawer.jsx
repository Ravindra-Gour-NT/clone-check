import React, { useEffect, useState } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"

/**
 * Reusable Drawer enforcing a mandatory >= 10 character audit justification
 * when disabling a control during Project Scoping.
 */
export function DisableControlDrawer({ open, control, onClose, onConfirm, submitting = false }) {
  const [reason, setReason] = useState("")
  const [error, setError] = useState("")

  useEffect(() => {
    if (open) {
      setReason("")
      setError("")
    }
  }, [open, control])

  const trimmedLength = reason.trim().length
  const isValid = trimmedLength >= 10 && trimmedLength <= 1000

  const handleConfirm = () => {
    if (trimmedLength < 10) {
      setError("Audit justification must be at least 10 characters.")
      return
    }
    setError("")
    onConfirm?.(reason.trim())
  }

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title="Disable Control — Audit Justification Required"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleConfirm} disabled={!isValid || submitting}>
            {submitting ? "Disabling..." : "Confirm Disable"}
          </Button>
        </>
      }
    >
      <div style={{ display: "flex", flexDirection: "column", gap: "14px" }}>
        {control && (
          <div style={{ padding: "10px 12px", background: "#f8fafc", borderRadius: "8px", border: "1px solid #e2e8f0" }}>
            <div style={{ fontWeight: 600, fontSize: "0.9rem" }}>
              {control.controlCode || "Control"} — {control.controlName || control.title}
            </div>
          </div>
        )}

        <div
          role="note"
          style={{
            padding: "10px 12px",
            background: "#fffbeb",
            border: "1px solid #fde68a",
            borderRadius: "8px",
            color: "#92400e",
            fontSize: "0.85rem",
          }}
        >
          Disabling a control requires a documented justification for external auditors.
        </div>

        <label style={{ display: "flex", flexDirection: "column", gap: "6px", fontSize: "0.875rem", fontWeight: 500 }}>
          <span>Reason for Exclusion *</span>
          <textarea
            rows={4}
            value={reason}
            onChange={(e) => {
              setReason(e.target.value)
              if (error) setError("")
            }}
            placeholder="Explain why this control is not applicable (minimum 10 characters)..."
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1", resize: "vertical" }}
          />
          <div style={{ display: "flex", justifyContent: "space-between", fontSize: "0.78rem", color: trimmedLength >= 10 ? "#16a34a" : "#64748b" }}>
            <span>Min 10 characters</span>
            <span>{trimmedLength} / 1000</span>
          </div>
        </label>

        {error && (
          <div role="alert" style={{ color: "#dc2626", fontSize: "0.85rem" }}>
            {error}
          </div>
        )}
      </div>
    </Drawer>
  )
}

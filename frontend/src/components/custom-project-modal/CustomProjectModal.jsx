import React, { useEffect, useState } from "react"
import { Modal } from "../modal/Modal.jsx"
import { Button } from "../button/Button.jsx"
import { projectApi } from "../../service/projectApi.js"

/**
 * Org Admin modal to create a custom (template-free) project.
 */
export function CustomProjectModal({ open, organizationId, onClose, onSuccess }) {
  const [name, setName] = useState("")
  const [targetFramework, setTargetFramework] = useState("ISO27001")
  const [description, setDescription] = useState("")
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState("")

  useEffect(() => {
    if (!open) return
    setName("")
    setTargetFramework("ISO27001")
    setDescription("")
    setError("")
  }, [open])

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!name.trim() || name.trim().length < 2) {
      setError("Project name must be at least 2 characters")
      return
    }
    if (!targetFramework.trim()) {
      setError("Target framework is required")
      return
    }

    setSubmitting(true)
    setError("")
    try {
      const created = await projectApi.createCustomProject(organizationId, {
        name: name.trim(),
        targetFramework: targetFramework.trim(),
        description: description.trim() || null,
      })
      onSuccess?.(created)
      onClose()
    } catch (err) {
      setError(
        err.response?.data?.error?.message ||
          err.response?.data?.message ||
          "Failed to create custom project"
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="New Custom Project"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleSubmit} disabled={submitting}>
            {submitting ? "Creating..." : "Create Custom Project"}
          </Button>
        </>
      }
    >
      <form onSubmit={handleSubmit} style={{ display: "flex", flexDirection: "column", gap: "14px" }}>
        <label style={{ display: "flex", flexDirection: "column", gap: "6px", fontSize: "0.875rem", fontWeight: 500 }}>
          <span>Project Name *</span>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="e.g. Custom GDPR Compliance 2026"
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
          />
        </label>

        <label style={{ display: "flex", flexDirection: "column", gap: "6px", fontSize: "0.875rem", fontWeight: 500 }}>
          <span>Target Framework *</span>
          <select
            value={targetFramework}
            onChange={(e) => setTargetFramework(e.target.value)}
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
          >
            <option value="ISO27001">ISO 27001</option>
            <option value="SOC2">SOC 2</option>
            <option value="GDPR">GDPR</option>
            <option value="HIPAA">HIPAA</option>
            <option value="NIST">NIST</option>
            <option value="CUSTOM">Custom / Internal</option>
          </select>
        </label>

        <label style={{ display: "flex", flexDirection: "column", gap: "6px", fontSize: "0.875rem", fontWeight: 500 }}>
          <span>Description (optional)</span>
          <textarea
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Scope and compliance goals..."
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
          />
        </label>

        {error && (
          <div role="alert" style={{ color: "#dc2626", fontSize: "0.85rem" }}>
            {error}
          </div>
        )}
      </form>
    </Modal>
  )
}

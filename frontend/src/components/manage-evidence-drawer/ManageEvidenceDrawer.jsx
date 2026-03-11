import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { DateDisplay } from "../date-display/DateDisplay.jsx"
import { getControlById, attachEvidenceFile, clearEvidenceAttachment, getEvidenceFileBlobUrl } from "../../service/controlApi.js"
import iconDocument from "../../assets/icons/document.svg"
import iconTrash from "../../assets/icons/trash.svg"
import "./manage-evidence-drawer.css"

/**
 * For Requirement Point column: show only the name (text before the first " : " or ":").
 * @param {string} description - Full evidence description
 * @returns {string} Name part only, or full description if no colon
 */
function getRequirementPointName(description) {
  if (!description || typeof description !== "string") return "—"
  const idx = description.indexOf(":")
  if (idx === -1) return description.trim()
  return description.slice(0, idx).trim() || description.trim()
}

/**
 * Extract display filename from attachment key (e.g. "uploads/evidence/uuid_name.pdf" -> "name.pdf" or full name).
 */
function getFileName(key) {
  if (!key || typeof key !== "string") return null
  const parts = key.replace(/\\/g, "/").split("/")
  const full = parts[parts.length - 1] || ""
  const underscoreIndex = full.indexOf("_")
  if (underscoreIndex > 0) return full.slice(underscoreIndex + 1)
  return full || null
}

export function ManageEvidenceDrawer({ open, onClose, controlId, controlCode, onEvidenceUpdated }) {
  const [control, setControl] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [actionLoading, setActionLoading] = useState(null) // evidenceId or "upload-{evidenceId}"
  const fileInputRefs = useRef({})

  useEffect(() => {
    if (!open || !controlId) {
      setControl(null)
      setError(null)
      return
    }
    setLoading(true)
    setError(null)
    getControlById(controlId)
      .then((data) => setControl(data))
      .catch(() => setError("Failed to load control evidence"))
      .finally(() => setLoading(false))
  }, [open, controlId])

  const evidencePoints = control?.evidencePoints ?? []
  const primary = evidencePoints.filter((e) => (e.type || "").toUpperCase() !== "SUPPLEMENTARY")
  const supplementary = evidencePoints.filter((e) => (e.type || "").toUpperCase() === "SUPPLEMENTARY")

  const handleAttachClick = (evidenceId) => {
    const input = fileInputRefs.current[evidenceId]
    if (input) input.click()
  }

  const handleFileChange = async (evidenceId, e) => {
    const file = e.target.files?.[0]
    if (!file || !controlId) return
    e.target.value = ""
    setActionLoading(`upload-${evidenceId}`)
    try {
      const comment = prompt(`Enter comment for ${file.name}`)
      if (!comment || !comment.trim()) {
        alert("Comment is required")
        return
      }
      await attachEvidenceFile(controlId, evidenceId, file,comment)
      const updated = await getControlById(controlId)
      setControl(updated)
      onEvidenceUpdated?.()
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Upload failed")
    } finally {
      setActionLoading(null)
    }
  }

  const handleView = async (evidenceId) => {
    setActionLoading(evidenceId)
    try {
      const url = await getEvidenceFileBlobUrl(controlId, evidenceId)
      window.open(url, "_blank", "noopener,noreferrer")
      setTimeout(() => URL.revokeObjectURL(url), 60000)
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Failed to open file")
    } finally {
      setActionLoading(null)
    }
  }

  const handleRemoveAttachment = async (evidenceId) => {
    setActionLoading(evidenceId)
    try {
      await clearEvidenceAttachment(controlId, evidenceId)
      const updated = await getControlById(controlId)
      setControl(updated)
      onEvidenceUpdated?.()
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Failed to remove attachment")
    } finally {
      setActionLoading(null)
    }
  }

  const title = controlCode ? `Manage Evidence - ${controlCode}` : "Manage Evidence"

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title={title}
      panelClassName="drawer-panel--wide drawer-panel--evidence"
      footer={
        <Button variant="secondary" onClick={onClose}>
          Close
        </Button>
      }
    >
      {loading && (
        <div className="manage-evidence-loading" aria-live="polite">
          Loading evidence…
        </div>
      )}
      {error && (
        <div className="manage-evidence-error" role="alert">
          {error}
        </div>
      )}
      {!loading && control && (
        <div className="manage-evidence-layout">
          <aside className="manage-evidence-guide">
            <h3 className="manage-evidence-guide-title">GUIDE</h3>
            <div className="manage-evidence-guide-box">
              {primary.length > 0 && (
                <section className="manage-evidence-section">
                  <h4 className="manage-evidence-section-title">Primary Evidence</h4>
                  <ul className="manage-evidence-list">
                    {primary.map((e, i) => (
                      <li key={e.id ?? i}>{e.description || "—"}</li>
                    ))}
                  </ul>
                </section>
              )}
              {supplementary.length > 0 && (
                <section className="manage-evidence-section">
                  <h4 className="manage-evidence-section-title">Supplementary Evidence</h4>
                  <ul className="manage-evidence-list">
                    {supplementary.map((e, i) => (
                      <li key={e.id ?? i}>{e.description || "—"}</li>
                    ))}
                  </ul>
                </section>
              )}
              {evidencePoints.length === 0 && (
                <p className="manage-evidence-empty">No evidence points defined for this control.</p>
              )}
            </div>
          </aside>
          <div className="manage-evidence-uploads">
            <h3 className="manage-evidence-uploads-title">UPLOADS</h3>
            <div className="manage-evidence-table-wrap">
              <table className="manage-evidence-table">
                <thead>
                  <tr>
                    <th>Requirement Point</th>
                    <th>Attached File(s)</th>
                    <th>Comment</th>
                    <th>Upload Date</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {evidencePoints.map((e, i) => {
                    const hasFile = e.attachmentFileKey != null && String(e.attachmentFileKey).trim() !== ""
                    const fileName = getFileName(e.attachmentFileKey)
                    const isBusy = actionLoading === e.id || actionLoading === `upload-${e.id}`
                    const pointName = getRequirementPointName(e.description)
                    return (
                      <tr key={e.id ?? i}>
                        <td className="manage-evidence-cell-point" title={e.description}>
                          {pointName}
                        </td>
                        <td className="manage-evidence-cell-file">
                          {hasFile ? (
                            <span className="manage-evidence-file-name">
                              <img src={iconDocument} alt="" className="manage-evidence-file-icon" aria-hidden="true" />
                              {fileName || "File attached"}
                            </span>
                          ) : (
                            <span className="manage-evidence-no-file">No file attached</span>
                          )}
                        </td>
                        <td className="manage-evidence-cell-comment">
                          {e.comment || "—"}
                        </td>
                        <td className="manage-evidence-cell-date">
                          <DateDisplay value={null} emptyLabel="—" />
                        </td>
                        <td className="manage-evidence-cell-status">
                          <span className={`manage-evidence-status-badge ${hasFile ? "manage-evidence-status-badge--uploaded" : "manage-evidence-status-badge--pending"}`}>
                            {hasFile ? "Uploaded" : "Pending"}
                          </span>
                        </td>
                        <td className="manage-evidence-cell-actions">
                          {hasFile ? (
                            <>
                              <Button
                                variant="secondary"
                                className="manage-evidence-btn-view"
                                onClick={() => handleView(e.id)}
                                disabled={isBusy}
                              >
                                View
                              </Button>
                              <Button
                                variant="icon"
                                icon={iconTrash}
                                aria-label="Delete attachment"
                                onClick={() => handleRemoveAttachment(e.id)}
                                disabled={isBusy}
                                title="Remove attachment"
                              />
                            </>
                          ) : (
                            <>
                              <input
                                type="file"
                                ref={(el) => (fileInputRefs.current[e.id] = el)}
                                accept=".pdf,.docx,.png,.jpg,.jpeg"
                                className="manage-evidence-file-input"
                                aria-hidden="true"
                                onChange={(ev) => handleFileChange(e.id, ev)}
                              />
                              <Button
                                variant="danger"
                                onClick={() => handleAttachClick(e.id)}
                                disabled={isBusy}
                              >
                                {actionLoading === `upload-${e.id}` ? "Uploading…" : "Attach File"}
                              </Button>
                            </>
                          )}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
            {evidencePoints.length === 0 && (
              <p className="manage-evidence-empty">No evidence points to show.</p>
            )}
          </div>
        </div>
      )}
    </Drawer>
  )
}

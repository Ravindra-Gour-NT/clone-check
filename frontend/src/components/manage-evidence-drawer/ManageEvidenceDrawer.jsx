import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { DateDisplay } from "../date-display/DateDisplay.jsx"
import { getControlById, attachEvidenceFile, getEvidenceFileBlobUrl, deleteEvidenceFile } from "../../service/controlApi.js"
import { validateComment } from "../../utils/validations.js"
import iconDocument from "../../assets/icons/document.svg"
import iconEye from "../../assets/icons/eye.svg"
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

/** Display name for an attachment (fileName from API or derived from storageKey). */
function getFileDisplayName(att) {
  if (att?.fileName && String(att.fileName).trim()) return att.fileName.trim()
  if (!att?.storageKey || typeof att.storageKey !== "string") return "File"
  const parts = att.storageKey.replace(/\\/g, "/").split("/")
  const full = parts[parts.length - 1] || ""
  const underscoreIndex = full.indexOf("_")
  if (underscoreIndex > 0) return full.slice(underscoreIndex + 1)
  return full || "File"
}

export function ManageEvidenceDrawer({ open, onClose, controlId, controlCode, onEvidenceUpdated }) {
  const [control, setControl] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [actionLoading, setActionLoading] = useState(null) // "upload-{evidenceId}" | "view-{fileId}" | "delete-{fileId}"
  const fileInputRefs = useRef({})
  const [comments, setComments] = useState({})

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
    const comment = prompt("Enter comment for this evidence")
    if (comment === null) {
      return
    }

    if (!comment || !comment.trim()) {
      alert("Comment is required")
      return
    }
    const error = validateComment(comment)
    if (error) {
      alert(error)
      return
    }
    setComments((prev) => ({ ...prev, [evidenceId]: comment }))

    const input = fileInputRefs.current[evidenceId]
    if (input) input.click()
  }

  const handleFileChange = async (evidenceId, e) => {
    const file = e.target.files?.[0]
    if (!file || !controlId) return
    e.target.value = ""
    setActionLoading(`upload-${evidenceId}`)
    try {
      const comment = comments[evidenceId]

      const error = validateComment(comment)
      if (error) {
        setError(error)
        return
      }
      await attachEvidenceFile(controlId, evidenceId, file,comment)
      setComments((prev) => {
        const copy = { ...prev }
        delete copy[evidenceId]
        return copy
      })

      const updated = await getControlById(controlId)
      setControl(updated)
      onEvidenceUpdated?.()
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Upload failed")
    } finally {
      setActionLoading(null)
    }
  }

  const handleView = async (evidenceId, fileId) => {
    const key = fileId != null ? `view-${fileId}` : evidenceId
    setActionLoading(key)
    try {
      const url = await getEvidenceFileBlobUrl(controlId, evidenceId, fileId)
      window.open(url, "_blank", "noopener,noreferrer")
      setTimeout(() => URL.revokeObjectURL(url), 60000)
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Failed to open file")
    } finally {
      setActionLoading(null)
    }
  }

  const handleDeleteFile = async (evidenceId, fileId) => {
    setActionLoading(`delete-${fileId}`)
    try {
      await deleteEvidenceFile(controlId, evidenceId, fileId)

      const updated = await getControlById(controlId)
      setControl(updated)
      onEvidenceUpdated?.()
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Failed to remove file")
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
                      <th>Status</th>
                      <th>Comment</th>
                      <th>Uploaded At</th>
                      <th>Attached File(s)</th>
                    </tr>
                    </thead>
                    <tbody>
                    {evidencePoints.map((e, i) => {
                      const attachments = Array.isArray(e.attachments)
                          ? [...e.attachments].sort((a,b)=>new Date(b.createdAt)-new Date(a.createdAt))
                          : []
                      const hasFiles = attachments.length > 0
                      const isUploading = actionLoading === `upload-${e.id}`
                      const pointName = getRequirementPointName(e.description)
                      const latestDate = attachments.length > 0 ? attachments[0].createdAt : null
                      return (
                          <tr key={e.id ?? i}>
                            <td className="manage-evidence-cell-point" title={e.description}>
                              {pointName}
                            </td>
                            <td className="manage-evidence-cell-status">
                            <span className={`manage-evidence-status-badge ${hasFiles ? "manage-evidence-status-badge--uploaded" : "manage-evidence-status-badge--pending"}`}>
                              {hasFiles ? "Uploaded" : "Pending"}
                            </span>
                            </td>
                            <td className="manage-evidence-cell-comment">
                              {attachments.length > 0
                                  ? attachments[0].comment || "—"
                                  : "—"}
                            </td>

                            <td className="manage-evidence-cell-date">
                              <DateDisplay value={latestDate} emptyLabel="—" />
                            </td>
                            <td className="manage-evidence-cell-file">
                              <div className="manage-evidence-files-list">
                                {attachments.map((att) => {
                                  const isViewing = actionLoading === `view-${att.id}`
                                  const isDeleting = actionLoading === `delete-${att.id}`
                                  const isBusy = isViewing || isDeleting
                                  return (
                                      <div key={att.id} className="manage-evidence-file-row">
                                        <img src={iconDocument} alt="" className="manage-evidence-file-icon" aria-hidden="true" />
                                        <div className="manage-evidence-file-info">
                                          <span className="manage-evidence-file-name-text">
                                            {getFileDisplayName(att)}
                                          </span>
                                        </div>
                                        <DateDisplay value={att.createdAt} emptyLabel="—" className="manage-evidence-file-date" />
                                        <div className="manage-evidence-file-actions">
                                          <Button
                                              variant="icon"
                                              icon={iconEye}
                                              aria-label="View"
                                              title="View"
                                              onClick={() => handleView(e.id, att.id)}
                                              disabled={isBusy}
                                              className="manage-evidence-btn-view"
                                          />
                                          <Button
                                              variant="icon"
                                              icon={iconTrash}
                                              aria-label="Delete"
                                              title="Remove"
                                              onClick={() => handleDeleteFile(e.id, att.id)}
                                              disabled={isBusy}
                                          />
                                        </div>
                                      </div>
                                  )
                                })}
                                <div className="manage-evidence-attach-row">
                                  <input
                                      type="file"
                                      ref={(el) => (fileInputRefs.current[e.id] = el)}
                                      accept=".pdf,.doc,.docx,.xls,.xlsx,.png,.jpg,.jpeg"
                                      className="manage-evidence-file-input"
                                      aria-hidden="true"
                                      onChange={(ev) => handleFileChange(e.id, ev)}
                                  />
                                  <Button
                                      variant="secondary"
                                      onClick={() => handleAttachClick(e.id)}
                                      disabled={isUploading}
                                  >
                                    {isUploading ? "Uploading…" : "Attach File"}
                                  </Button>
                                </div>
                              </div>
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
import React, { useState, useEffect, useRef } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import { Modal } from "../modal/Modal.jsx"
import { DateDisplay } from "../date-display/DateDisplay.jsx"
import { ControlHistoryDrawer } from "../control-workflow/ControlHistoryDrawer.jsx"
import { FileViewerModal } from "../file-viewer/FileViewerModal.jsx"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"
import { getControlById, attachEvidenceFile, getEvidenceFileBlobUrl, deleteEvidenceFile } from "../../service/controlApi.js"
import { workflowApi } from "../../service/workflowApi.js"
import {
  getEvidenceProjectsForControl,
  getProjectControlEvidencePoints,
  attachProjectControlEvidenceFile,
  getProjectControlEvidenceFileBlobUrl,
  deleteProjectControlEvidenceFile,
} from "../../service/projectControlEvidenceApi.js"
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

function ControlManageEvidenceDrawer({
  open,
  onClose,
  controlId,
  controlCode,
  onEvidenceUpdated,
  projectScoped = false,
}) {
  const [control, setControl] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [projects, setProjects] = useState([])
  const [selectedProjectId, setSelectedProjectId] = useState("")
  const [projectEvidencePoints, setProjectEvidencePoints] = useState([])
  const [actionLoading, setActionLoading] = useState(null) // "upload-{evidenceId}" | "view-{fileId}" | "delete-{fileId}"
  const fileInputRefs = useRef({})
  const [comments, setComments] = useState({})
  const [commentModalOpen, setCommentModalOpen] = useState(false)
  const [commentModalEvidenceId, setCommentModalEvidenceId] = useState(null)
  const [commentDraft, setCommentDraft] = useState("")
  const [historyOpen, setHistoryOpen] = useState(false)
  const [highlightedPointId, setHighlightedPointId] = useState(null)
  const [viewerState, setViewerState] = useState({
    open: false,
    fileName: "",
    contentType: "",
    subtitle: "",
    blobUrl: null,
    loading: false,
    error: "",
  })
  const rowRefs = useRef({})

  useEffect(() => {
    if (!open || !controlId) {
      setControl(null)
      setError(null)
      setProjects([])
      setSelectedProjectId("")
      setProjectEvidencePoints([])
      return
    }
    setLoading(true)
    setError(null)
    let cancelled = false
    const loadEvidence = async () => {
      try {
        if (projectScoped) {
          const options = await getEvidenceProjectsForControl(controlId)
          if (cancelled) return
          setProjects(options)
          setControl(null)
          if (options.length === 1) {
            const option = options[0]
            setSelectedProjectId(String(option.projectId))
            const points = await getProjectControlEvidencePoints(
              option.projectId,
              option.projectControlId
            )
            if (!cancelled) setProjectEvidencePoints(points)
          } else {
            setSelectedProjectId("")
            setProjectEvidencePoints([])
          }
        } else {
          const data = await getControlById(controlId)
          if (!cancelled) setControl(data)
        }
      } catch (loadError) {
        if (!cancelled) {
          setError(loadError.response?.data?.message || loadError.message || "Failed to load control evidence")
        }
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    loadEvidence()
    return () => { cancelled = true }
  }, [open, controlId, projectScoped])

  const claims = getAuthClaims()
  const isOrgAdmin = hasAnyRole(claims, "ORG_ADMIN")
  const selectedProject = projects.find(
    (project) => String(project.projectId) === selectedProjectId
  )
  const isLocked = Boolean(projectScoped && selectedProject?.locked)
  const canEditProjectEvidence = !projectScoped || (isOrgAdmin && !isLocked)
  const evidencePoints = projectScoped
    ? projectEvidencePoints
    : control?.evidencePoints ?? []
  const primary = evidencePoints.filter((e) => (e.type || "").toUpperCase() !== "SUPPLEMENTARY")
  const supplementary = evidencePoints.filter((e) => (e.type || "").toUpperCase() === "SUPPLEMENTARY")
  const isUploadingAny = actionLoading != null && String(actionLoading).startsWith("upload-")
  const isDeletingAny = actionLoading != null && String(actionLoading).startsWith("delete-")
  const isBusyOverlay = isUploadingAny || isDeletingAny

  const handleProjectChange = async (event) => {
    const projectId = event.target.value
    setSelectedProjectId(projectId)
    setProjectEvidencePoints([])
    const project = projects.find((item) => String(item.projectId) === projectId)
    if (!project) return
    setLoading(true)
    setError(null)
    try {
      const points = await getProjectControlEvidencePoints(
        project.projectId,
        project.projectControlId
      )
      setProjectEvidencePoints(points)
    } catch (loadError) {
      setError(loadError.response?.data?.message || loadError.message || "Failed to load project evidence")
    } finally {
      setLoading(false)
    }
  }

  const handleAttachClick = (evidenceId) => {
    setError(null)
    setCommentModalEvidenceId(evidenceId)
    setCommentDraft(comments[evidenceId] || "")
    setCommentModalOpen(true)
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
      if (projectScoped && selectedProject) {
        await attachProjectControlEvidenceFile(
          selectedProject.projectId,
          selectedProject.projectControlId,
          evidenceId,
          file,
          comment
        )
      } else {
        await attachEvidenceFile(controlId, evidenceId, file, comment)
      }
      setComments((prev) => {
        const copy = { ...prev }
        delete copy[evidenceId]
        return copy
      })

      if (projectScoped && selectedProject) {
        const points = await getProjectControlEvidencePoints(
          selectedProject.projectId,
          selectedProject.projectControlId
        )
        setProjectEvidencePoints(points)
      } else {
        const updated = await getControlById(controlId)
        setControl(updated)
      }
      onEvidenceUpdated?.()
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Upload failed")
    } finally {
      setActionLoading(null)
    }
  }

  const jumpToPoint = (pointId) => {
    const row = rowRefs.current[pointId]
    if (!row) return
    row.scrollIntoView({ behavior: "smooth", block: "center" })
    setHighlightedPointId(pointId)
    setTimeout(() => {
      setHighlightedPointId((current) => (current === pointId ? null : current))
    }, 1500)
  }

  const closeViewer = () => {
    setViewerState((prev) => {
      if (prev.blobUrl) URL.revokeObjectURL(prev.blobUrl)
      return { open: false, fileName: "", contentType: "", subtitle: "", blobUrl: null, loading: false, error: "" }
    })
  }

  const handleView = async (evidencePoint, att) => {
    const evidenceId = evidencePoint?.id
    const fileId = att?.id
    const displayName = getFileDisplayName(att)
    const key = fileId != null ? `view-${att?.source ?? "ADMIN"}-${fileId}` : evidenceId
    setActionLoading(key)
    setViewerState({
      open: true,
      fileName: displayName,
      contentType: att?.contentType || "",
      subtitle: `${(evidencePoint?.type || "").toUpperCase() === "SUPPLEMENTARY" ? "Supplementary" : "Primary"} Evidence · ${controlCode || ""}`,
      blobUrl: null,
      loading: true,
      error: "",
    })
    try {
      let url
      let resolvedType = att?.contentType || ""
      if (projectScoped && selectedProject && att?.source === "WORKFLOW") {
        const blob = await workflowApi.getEvidenceFileBlob(
          selectedProject.projectId,
          selectedProject.projectControlId,
          fileId
        )
        resolvedType = resolvedType || blob.type || ""
        url = URL.createObjectURL(blob)
      } else if (projectScoped && selectedProject) {
        url = await getProjectControlEvidenceFileBlobUrl(
          selectedProject.projectId,
          selectedProject.projectControlId,
          evidenceId,
          fileId
        )
      } else {
        url = await getEvidenceFileBlobUrl(controlId, evidenceId, fileId)
      }
      setViewerState((prev) => ({
        ...prev,
        blobUrl: url,
        contentType: resolvedType,
        loading: false,
      }))
    } catch (err) {
      setViewerState((prev) => ({
        ...prev,
        loading: false,
        error: err.response?.data?.message || err.message || "Failed to open file",
      }))
    } finally {
      setActionLoading(null)
    }
  }

  const handleDeleteFile = async (evidenceId, fileId) => {
    setActionLoading(`delete-${fileId}`)
    try {
      if (projectScoped && selectedProject) {
        await deleteProjectControlEvidenceFile(
          selectedProject.projectId,
          selectedProject.projectControlId,
          evidenceId,
          fileId
        )
        const points = await getProjectControlEvidencePoints(
          selectedProject.projectId,
          selectedProject.projectControlId
        )
        setProjectEvidencePoints(points)
      } else {
        await deleteEvidenceFile(controlId, evidenceId, fileId)
        const updated = await getControlById(controlId)
        setControl(updated)
      }
      onEvidenceUpdated?.()
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Failed to remove file")
    } finally {
      setActionLoading(null)
    }
  }

  const handleCommentModalClose = () => {
    setCommentModalOpen(false)
    setCommentModalEvidenceId(null)
    setCommentDraft("")
  }

  const handleCommentModalSave = () => {
    if (!commentModalEvidenceId) return
    const trimmed = (commentDraft || "").trim()
    if (!trimmed) {
      setError("Comment is required")
      return
    }
    const validationError = validateComment(trimmed)
    if (validationError) {
      setError(validationError)
      return
    }
    const evidenceId = commentModalEvidenceId
    setComments((prev) => ({ ...prev, [evidenceId]: trimmed }))
    setCommentModalOpen(false)
    setCommentModalEvidenceId(null)
    setCommentDraft("")

    const input = fileInputRefs.current[evidenceId]
    if (input) input.click()
  }

  const title = controlCode ? `Manage Evidence - ${controlCode}` : "Manage Evidence"

  return (
      <>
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
            <div className="manage-evidence-loading">
              <LoadingSpinner label="Loading evidence..." size="large" />
            </div>
        )}
        {error && (
            <div className="manage-evidence-error" role="alert">
              {error}
            </div>
        )}
        {!loading && (projectScoped || control) && (
            <>
            {projectScoped && projects.length > 0 && (
              <div className="manage-evidence-project-select" style={{ display: "flex", alignItems: "center", gap: "0.75rem", flexWrap: "wrap" }}>
                <label htmlFor="manage-evidence-project">Project</label>
                <select
                  id="manage-evidence-project"
                  value={selectedProjectId}
                  onChange={handleProjectChange}
                  aria-label="Select project for evidence"
                >
                  <option value="">Select a project</option>
                  {projects.map((project) => (
                    <option key={project.projectControlId} value={project.projectId}>
                      {project.projectName}{project.locked ? " (Finalized)" : ""}
                    </option>
                  ))}
                </select>
                {selectedProject && (
                  <Button
                    variant="secondary"
                    onClick={() => setHistoryOpen(true)}
                  >
                    View Full Timeline
                  </Button>
                )}
              </div>
            )}
            {isLocked && (
              <div
                role="status"
                style={{
                  marginBottom: "1rem",
                  padding: "0.75rem 1rem",
                  borderRadius: "8px",
                  background: "#eef8f1",
                  border: "1px solid #b7dfc2",
                  color: "#1f5f34",
                  fontSize: "0.9rem",
                  fontWeight: 500,
                }}
              >
                This control is finalized and locked after external audit acceptance. Evidence and timeline are read-only.
              </div>
            )}
            {projectScoped && projects.length === 0 ? (
              <p className="manage-evidence-project-empty">
                This control is not assigned to a project available to your organization.
              </p>
            ) : (!projectScoped || selectedProject) && (
            <div className="manage-evidence-layout">
              {isBusyOverlay && (
                <div className="manage-evidence-upload-overlay" aria-busy="true">
                  <div className="manage-evidence-upload-loader">
                    <LoadingSpinner
                      label={isUploadingAny ? "Uploading file..." : "Deleting file..."}
                      size="large"
                    />
                  </div>
                </div>
                )}
              <aside className="manage-evidence-guide">
                <h3 className="manage-evidence-guide-title">GUIDE</h3>
                <div className="manage-evidence-guide-box">
                  {primary.length > 0 && (
                      <section className="manage-evidence-section">
                        <h4 className="manage-evidence-section-title">Primary Evidence</h4>
                        <ul className="med-guide-list">
                          {primary.map((e, i) => {
                            const count = Array.isArray(e.attachments) ? e.attachments.length : 0
                            return (
                              <li key={e.id ?? i}>
                                <button
                                  type="button"
                                  className="med-guide-link"
                                  onClick={() => jumpToPoint(e.id)}
                                >
                                  <span className="med-guide-text">{e.description || "—"}</span>
                                  <span className={`med-guide-count ${count > 0 ? "med-guide-count--done" : ""}`}>
                                    {count}
                                  </span>
                                </button>
                              </li>
                            )
                          })}
                        </ul>
                      </section>
                  )}
                  {supplementary.length > 0 && (
                      <section className="manage-evidence-section">
                        <h4 className="manage-evidence-section-title">Supplementary Evidence</h4>
                        <ul className="med-guide-list">
                          {supplementary.map((e, i) => {
                            const count = Array.isArray(e.attachments) ? e.attachments.length : 0
                            return (
                              <li key={e.id ?? i}>
                                <button
                                  type="button"
                                  className="med-guide-link"
                                  onClick={() => jumpToPoint(e.id)}
                                >
                                  <span className="med-guide-text">{e.description || "—"}</span>
                                  <span className={`med-guide-count ${count > 0 ? "med-guide-count--done" : ""}`}>
                                    {count}
                                  </span>
                                </button>
                              </li>
                            )
                          })}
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
                      {canEditProjectEvidence && <th></th>}
                      <th>Attached File</th>
                      <th>Comment</th>
                      <th>Uploaded At</th>
                      <th>Actions</th>
                    </tr>
                    </thead>
                    <tbody>
                    {evidencePoints.map((e, i) => {
                      const attachments = Array.isArray(e.attachments)
                          ? [...e.attachments].sort((a,b)=>new Date(b.createdAt)-new Date(a.createdAt))
                          : []
                      const hasFiles = attachments.length > 0
                      const isPrimary = (e.type || "").toUpperCase() !== "SUPPLEMENTARY"
                      const isHighlighted = highlightedPointId === e.id
                      const isUploading = actionLoading === `upload-${e.id}`
                      const pointName = getRequirementPointName(e.description)
                      return (
                          <tr
                            key={e.id ?? i}
                            ref={(el) => { rowRefs.current[e.id] = el }}
                            style={isHighlighted ? { background: "#fef2f2", transition: "background 250ms ease" } : { transition: "background 250ms ease" }}
                          >
                            <td className="manage-evidence-cell-point">
                              <div className="med-point-badge-row">
                                <span
                                  className={`med-type-pill ${
                                    isPrimary ? "med-type-pill--primary" : "med-type-pill--supplementary"
                                  }`}
                                >
                                  {isPrimary ? "Primary" : "Supplementary"} ({attachments.length})
                                </span>
                              </div>
                              <div className="manage-evidence-point-name">{pointName}</div>
                            </td>
                            {canEditProjectEvidence && (
                              <td className="manage-evidence-cell-add">
                                <Button
                                  variant="secondary"
                                  onClick={() => handleAttachClick(e.id)}
                                  disabled={isUploading}
                                  loading={isUploading}
                                  className="manage-evidence-btn-add"
                                  aria-label="Attach evidence"
                                  title="Attach evidence"
                                >
                                  {!isUploading && "+"}
                                </Button>
                              </td>
                            )}
                            <td className="manage-evidence-cell-file">
                              {attachments.length === 0 ? (
                                <span className="manage-evidence-no-file">—</span>
                              ) : (
                                <div className="manage-evidence-nested-col">
                                  {attachments.map((att) => (
                                    <div key={`${att?.source ?? "ADMIN"}-${att.id}`} className="manage-evidence-nested-row">
                                      <img
                                        src={iconDocument}
                                        alt=""
                                        className="manage-evidence-file-icon"
                                        aria-hidden="true"
                                      />
                                      <button
                                        type="button"
                                        className="manage-evidence-file-name-text"
                                        onClick={() => handleView(e, att)}
                                        style={{
                                          border: 0,
                                          background: "transparent",
                                          padding: 0,
                                          color: "#1d4ed8",
                                          cursor: "pointer",
                                          textAlign: "left",
                                          font: "inherit",
                                        }}
                                      >
                                        {getFileDisplayName(att)}
                                      </button>
                                    </div>
                                  ))}
                                </div>
                              )}
                            </td>
                            <td className="manage-evidence-cell-comment">
                              {attachments.length === 0 ? (
                                "—"
                              ) : (
                                <div className="manage-evidence-nested-col">
                                  {attachments.map((att) => (
                                    <div key={`${att?.source ?? "ADMIN"}-${att.id}`} className="manage-evidence-nested-row">
                                      {att.comment || "—"}
                                    </div>
                                  ))}
                                </div>
                              )}
                            </td>
                            <td className="manage-evidence-cell-date">
                              {attachments.length === 0 ? (
                                <DateDisplay value={null} emptyLabel="—" />
                              ) : (
                                <div className="manage-evidence-nested-col">
                                  {attachments.map((att) => (
                                    <div key={`${att?.source ?? "ADMIN"}-${att.id}`} className="manage-evidence-nested-row">
                                      <DateDisplay value={att.createdAt} emptyLabel="—" />
                                    </div>
                                  ))}
                                </div>
                              )}
                            </td>
                            <td className="manage-evidence-cell-actions">
                              {attachments.length === 0 ? (
                                "—"
                              ) : (
                                <div className="manage-evidence-nested-col">
                                  {attachments.map((att) => {
                                    const isWorkflowFile = att?.source === "WORKFLOW"
                                    const isViewing = actionLoading === `view-${att?.source ?? "ADMIN"}-${att.id}`
                                    const isDeleting = actionLoading === `delete-${att.id}`
                                    const isBusy = isViewing || isDeleting
                                    return (
                                      <div key={`${att?.source ?? "ADMIN"}-${att.id}`} className="manage-evidence-nested-row manage-evidence-file-actions-row">
                                        <Button
                                          variant="icon"
                                          icon={iconEye}
                                          loading={isViewing}
                                          aria-label="View"
                                          title="View"
                                          onClick={() => handleView(e, att)}
                                          disabled={isBusy}
                                          className="manage-evidence-btn-view"
                                        />
                                        {canEditProjectEvidence && !isWorkflowFile && (
                                          <Button
                                            variant="icon"
                                            icon={iconTrash}
                                            loading={isDeleting}
                                            aria-label="Delete"
                                            title="Remove"
                                            onClick={() => handleDeleteFile(e.id, att.id)}
                                            disabled={isBusy}
                                          />
                                        )}
                                      </div>
                                    )
                                  })}
                                </div>
                              )}
                              <div className="manage-evidence-attach-row">
                                <input
                                  type="file"
                                  ref={(el) => (fileInputRefs.current[e.id] = el)}
                                  accept=".pdf,.doc,.docx,.xls,.xlsx,.png,.jpg,.jpeg"
                                  className="manage-evidence-file-input"
                                  aria-hidden="true"
                                  onChange={(ev) => handleFileChange(e.id, ev)}
                                />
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
            </>
        )}
      </Drawer>

      <ControlHistoryDrawer
        control={historyOpen && selectedProject ? {
          id: selectedProject.projectControlId,
          projectId: selectedProject.projectId,
          projectName: selectedProject.projectName,
          controlCode,
          currentStatus: selectedProject.currentStatus,
        } : null}
        onClose={() => setHistoryOpen(false)}
      />

      <FileViewerModal
        open={viewerState.open}
        onClose={closeViewer}
        fileName={viewerState.fileName}
        contentType={viewerState.contentType}
        subtitle={viewerState.subtitle}
        blobUrl={viewerState.blobUrl}
        loading={viewerState.loading}
        error={viewerState.error}
      />

      <Modal
        open={commentModalOpen}
        onClose={handleCommentModalClose}
        title="Add comment before attaching"
        titleId="manage-evidence-comment-modal-title"
      >
        <div className="manage-evidence-comment-modal-body">
          <textarea
            className="manage-evidence-comment-textarea"
            placeholder="Describe what this evidence proves or any reviewer notes…"
            value={commentDraft}
            onChange={(e) => setCommentDraft(e.target.value)}
            rows={4}
          />
        </div>
        <div className="manage-evidence-comment-modal-footer">
          <Button variant="secondary" onClick={handleCommentModalClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={handleCommentModalSave}>
            Attach file
          </Button>
        </div>
      </Modal>
      </>
  )
}

export function ManageEvidenceDrawer({
  open,
  onClose,
  controlId,
  controlCode,
  onEvidenceUpdated,
  projectScoped = false,
  workflowControl,
  onSubmitted,
  reviewActions = [],
  onReviewAction,
}) {
  if (workflowControl) {
    return (
      <WorkflowManageEvidenceDrawer
        open={open}
        onClose={onClose}
        control={workflowControl}
        onSubmitted={onSubmitted}
        reviewActions={reviewActions}
        onReviewAction={onReviewAction}
      />
    )
  }
  return (
    <ControlManageEvidenceDrawer
      open={open}
      onClose={onClose}
      controlId={controlId}
      controlCode={controlCode}
      onEvidenceUpdated={onEvidenceUpdated}
      projectScoped={projectScoped}
    />
  )
}

function WorkflowManageEvidenceDrawer({ open, onClose, control, onSubmitted, reviewActions, onReviewAction }) {
  const [points, setPoints] = useState([])
  const [loading, setLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [evidenceReviewed, setEvidenceReviewed] = useState(false)
  const [submitComment, setSubmitComment] = useState("")
  const [highlightedPointId, setHighlightedPointId] = useState(null)
  const [blobUrls, setBlobUrls] = useState({}) // { [fileId]: { url, contentType, loading, error } }
  const [viewerFile, setViewerFile] = useState(null)
  const [error, setError] = useState("")
  const cardRefs = useRef({})
  const blobUrlsRef = useRef({})

  useEffect(() => {
    if (!open || !control) return undefined
    let active = true
    setLoading(true)
    setError("")
    setBlobUrls({})
    setViewerFile(null)
    setSubmitComment("")
    setEvidenceReviewed(false)
    workflowApi.getEvidencePoints(control.projectId, control.id)
      .then((loadedPoints) => {
        if (active) setPoints(loadedPoints)
      })
      .catch((err) => {
        if (active) setError(err.response?.data?.message || err.message || "Failed to load submitted evidence")
      })
      .finally(() => active && setLoading(false))
    return () => {
      active = false
      Object.values(blobUrlsRef.current).forEach((entry) => {
        if (entry?.url) URL.revokeObjectURL(entry.url)
      })
      blobUrlsRef.current = {}
    }
  }, [open, control])

  const ensureFileBlob = async (file) => {
    const existing = blobUrlsRef.current[file.id]
    if (existing?.url) return existing
    setBlobUrls((prev) => ({
      ...prev,
      [file.id]: { url: null, contentType: file.contentType || "", loading: true, error: "" },
    }))
    try {
      const blob = await workflowApi.getEvidenceFileBlob(control.projectId, control.id, file.id)
      const url = URL.createObjectURL(blob)
      const entry = { url, contentType: blob.type || file.contentType || "", loading: false, error: "" }
      blobUrlsRef.current[file.id] = entry
      setBlobUrls((prev) => ({ ...prev, [file.id]: entry }))
      return entry
    } catch (err) {
      const message = err.response?.data?.message || err.message || "Could not load file preview"
      const entry = { url: null, contentType: file.contentType || "", loading: false, error: message }
      setBlobUrls((prev) => ({ ...prev, [file.id]: entry }))
      return entry
    }
  }

  const openViewer = async (file, point) => {
    setViewerFile({ file, point })
    await ensureFileBlob(file)
  }

  const jumpToPoint = (pointId) => {
    const el = cardRefs.current[pointId]
    if (!el) return
    el.scrollIntoView({ behavior: "smooth", block: "start" })
    setHighlightedPointId(pointId)
    setTimeout(() => {
      setHighlightedPointId((current) => (current === pointId ? null : current))
    }, 1500)
  }

  const submit = async () => {
    if (!evidenceReviewed) {
      setError("Please check the box confirming that you have carefully reviewed all evidence before submitting.")
      return
    }
    setSubmitting(true)
    setError("")
    try {
      const updated = await workflowApi.submitEvidence(control.projectId, control.id, {
        comment: submitComment.trim() || undefined,
      })
      onSubmitted?.(updated)
    } catch (err) {
      setError(err.response?.data?.message || err.message || "Could not submit evidence")
    } finally {
      setSubmitting(false)
    }
  }

  const isCollectorReview = Boolean(onSubmitted)
  const primary = points.filter((point) => point.type === "PRIMARY")
  const supplementary = points.filter((point) => point.type === "SUPPLEMENTARY")
  const activeViewerEntry = viewerFile ? blobUrls[viewerFile.file.id] : null

  return (
    <>
      <Drawer
        open={open}
        onClose={submitting ? () => {} : onClose}
        title={`${isCollectorReview ? "Self Review" : "Manage Evidence"} — ${control?.controlCode ?? ""}`}
        panelClassName="drawer-panel--wide drawer-panel--evidence"
        footer={
          <>
            <Button variant="secondary" onClick={onClose} disabled={submitting}>Close</Button>
            {reviewActions.map((action) => (
              <Button
                key={action.key}
                variant={action.variant}
                onClick={() => onReviewAction?.(action.key)}
                disabled={loading || submitting}
              >
                {action.label}
              </Button>
            ))}
            {isCollectorReview && (
              <Button
                variant="primary"
                onClick={submit}
                disabled={loading || submitting || points.every((point) => !point.files?.length)}
                loading={submitting}
              >
                Upload &amp; Submit
              </Button>
            )}
          </>
        }
      >
        {error && <div className="manage-evidence-error" role="alert">{error}</div>}
        {loading ? (
          <div className="manage-evidence-loading">
            <LoadingSpinner label="Loading evidence..." size="large" />
          </div>
        ) : points.length === 0 ? (
          <p className="manage-evidence-empty">No Primary or Supplementary evidence points are configured for this control.</p>
        ) : (
          <div className="manage-evidence-layout manage-evidence-layout--readonly">
            <aside className="manage-evidence-guide">
              <h3 className="manage-evidence-guide-title">GUIDE</h3>
              <div className="manage-evidence-guide-box">
                {[[primary, "Primary Evidence"], [supplementary, "Supplementary Evidence"]].map(([group, label]) => (
                  group.length > 0 && (
                    <section className="manage-evidence-section" key={label}>
                      <h4 className="manage-evidence-section-title">{label}</h4>
                      <ul className="manage-evidence-list" style={{ listStyle: "none", paddingLeft: 0 }}>
                        {group.map((point) => {
                          const count = point.files?.length ?? 0
                          return (
                            <li key={point.id}>
                              <button
                                type="button"
                                className="med-guide-link"
                                onClick={() => jumpToPoint(point.id)}
                              >
                                <span className="med-guide-text">{point.description}</span>
                                <span className={`med-guide-count ${count > 0 ? "med-guide-count--done" : ""}`}>
                                  {count}
                                </span>
                              </button>
                            </li>
                          )
                        })}
                      </ul>
                    </section>
                  )
                ))}
              </div>
            </aside>
            <div className="manage-evidence-uploads">
              <h3 className="manage-evidence-uploads-title">UPLOADED DOCUMENTS</h3>
              <div style={{ display: "flex", flexDirection: "column", gap: "14px" }}>
                {points.map((point) => {
                  const isHighlighted = highlightedPointId === point.id
                  const isPrimary = point.type !== "SUPPLEMENTARY"
                  const fileCount = point.files?.length ?? 0
                  return (
                    <section
                      key={point.id}
                      ref={(el) => { cardRefs.current[point.id] = el }}
                      className="manage-evidence-review-point"
                      style={{
                        border: isHighlighted ? "1.5px solid #991b1b" : "1px solid #e2e8f0",
                        borderRadius: "12px",
                        padding: "14px 16px",
                        background: "#fff",
                        boxShadow: isHighlighted ? "0 0 0 3px rgb(153 27 27 / 12%)" : "none",
                        transition: "border-color 200ms ease, box-shadow 200ms ease",
                      }}
                    >
                      <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: "12px", marginBottom: "8px" }}>
                        <div>
                          <span
                            style={{
                              display: "inline-flex",
                              padding: "2px 9px",
                              borderRadius: "999px",
                              fontSize: "11px",
                              fontWeight: 700,
                              textTransform: "uppercase",
                              letterSpacing: "0.03em",
                              background: isPrimary ? "#fee2e2" : "#f1f5f9",
                              color: isPrimary ? "#991b1b" : "#475569",
                              marginBottom: "4px",
                            }}
                          >
                            {isPrimary ? "Primary" : "Supplementary"}
                          </span>
                          <p style={{ margin: 0, color: "#334155", fontSize: "14px" }}>{point.description}</p>
                        </div>
                        <span
                          style={{
                            fontSize: "12px",
                            fontWeight: 600,
                            padding: "2px 10px",
                            borderRadius: "999px",
                            background: fileCount > 0 ? "#dcfce7" : "#f1f5f9",
                            color: fileCount > 0 ? "#166534" : "#64748b",
                            whiteSpace: "nowrap",
                          }}
                        >
                          {fileCount > 0 ? `${fileCount} file(s)` : "No files"}
                        </span>
                      </div>

                      {fileCount === 0 ? (
                        <p className="manage-evidence-no-file" style={{ margin: 0 }}>No files attached to this point.</p>
                      ) : (
                        <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
                          {point.files.map((file) => (
                            <article
                              key={file.id}
                              style={{
                                border: "1px solid #e2e8f0",
                                borderRadius: "8px",
                                background: "#f8fafc",
                                padding: "10px 12px",
                              }}
                            >
                              <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: "12px", flexWrap: "wrap" }}>
                                <div style={{ minWidth: 0, flex: 1 }}>
                                  <div style={{ fontWeight: 600, fontSize: "13px", color: "#0f172a", wordBreak: "break-word" }}>
                                    {file.fileName || "Evidence file"}
                                  </div>
                                  {file.description && (
                                    <p style={{ margin: "3px 0 0", fontSize: "12px", color: "#475569" }}>{file.description}</p>
                                  )}
                                  {file.uploadedAt && (
                                    <span style={{ display: "block", marginTop: "2px", fontSize: "11px", color: "#94a3b8" }}>
                                      {new Date(file.uploadedAt).toLocaleString()}
                                    </span>
                                  )}
                                </div>
                                <div style={{ display: "flex", alignItems: "center", gap: "6px", flexShrink: 0 }}>
                                  <Button variant="secondary" onClick={() => openViewer(file, point)}>
                                    View
                                  </Button>
                                </div>
                              </div>
                            </article>
                          ))}
                        </div>
                      )}
                    </section>
                  )
                })}
              </div>
            </div>
          </div>
        )}

        {isCollectorReview && !loading && points.some((point) => point.files?.length) && (
          <div style={{ marginTop: "16px", display: "flex", flexDirection: "column", gap: "10px" }}>
            <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "13px", fontWeight: 600, color: "#1e293b" }}>
              <span>Submission comment (optional)</span>
              <textarea
                rows={2}
                maxLength={1000}
                value={submitComment}
                onChange={(event) => setSubmitComment(event.target.value)}
                disabled={submitting}
                placeholder="Add any context or notes for the reviewer..."
                style={{
                  width: "100%",
                  boxSizing: "border-box",
                  border: "1px solid #cbd5e1",
                  borderRadius: "8px",
                  padding: "8px 10px",
                  fontFamily: "inherit",
                  fontSize: "13px",
                  resize: "vertical",
                }}
              />
            </label>
            <label className="manage-evidence-review-acknowledgement" style={{ marginTop: 0 }}>
              <input
                type="checkbox"
                checked={evidenceReviewed}
                onChange={(event) => {
                  setEvidenceReviewed(event.target.checked)
                  setError("")
                }}
                disabled={submitting}
              />
              <span>I have carefully read and reviewed all the evidence above before submitting it.</span>
            </label>
          </div>
        )}
      </Drawer>

      <FileViewerModal
        open={Boolean(viewerFile)}
        onClose={() => setViewerFile(null)}
        fileName={viewerFile?.file?.fileName || "Evidence file"}
        contentType={activeViewerEntry?.contentType || viewerFile?.file?.contentType || ""}
        subtitle={viewerFile ? `${viewerFile.point.type === "SUPPLEMENTARY" ? "Supplementary" : "Primary"} Evidence · ${control?.controlCode ?? ""}` : ""}
        blobUrl={activeViewerEntry?.url || null}
        loading={Boolean(activeViewerEntry?.loading)}
        error={activeViewerEntry?.error || ""}
      />
    </>
  )
}
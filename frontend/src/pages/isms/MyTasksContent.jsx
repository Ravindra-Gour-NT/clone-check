import React, { useCallback, useEffect, useRef, useState } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./my-tasks-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { StatusPill } from "../../components/control-workflow/StatusPill.jsx"
import { ControlHistoryDrawer } from "../../components/control-workflow/ControlHistoryDrawer.jsx"
import { ControlDetailsDrawer } from "../../components/control-details-drawer/ControlDetailsDrawer.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { FileViewerModal } from "../../components/file-viewer/FileViewerModal.jsx"
import { GoogleDrivePickerButton } from "../../components/google-drive/GoogleDrivePickerButton.jsx"
import { Modal } from "../../components/modal/Modal.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { workflowApi } from "../../service/workflowApi.js"
import { getApiErrorMessage } from "../../utils/apiError.js"

const MAX_FILE_BYTES = 5 * 1024 * 1024
const ACCEPTED_EVIDENCE_EXTENSIONS = new Set(["pdf", "jpg", "jpeg", "png"])
const SUBMITTED_STATUSES = new Set([
  "SUBMITTED",
  "DEPT_REVIEW",
  "DEPT_ACCEPTED",
  "ORG_REVIEW",
  "INTERNAL_ACCEPTED",
  "EXTERNAL_REVIEW",
  "EXTERNAL_ACCEPTED",
  "FINALIZED",
])

/** Collector task flow: assigned → save evidence draft → self-review → submit all files. */
export function MyTasksContent() {
  const [tasks, setTasks] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [toast, setToast] = useState("")
  const [statusFilter, setStatusFilter] = useState("all")
  const [uploadTarget, setUploadTarget] = useState(null)
  const [reviewTarget, setReviewTarget] = useState(null)
  const [historyTarget, setHistoryTarget] = useState(null)
  const [detailsTarget, setDetailsTarget] = useState(null)
  const [busyId, setBusyId] = useState(null)
  const [openMenuTaskId, setOpenMenuTaskId] = useState(null)
  const actionsMenuRef = useRef(null)

  const loadTasks = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      setTasks(await workflowApi.getMyTasks())
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not load your tasks"))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    loadTasks()
  }, [loadTasks])

  useEffect(() => {
    if (openMenuTaskId == null) return undefined

    const closeMenu = (event) => {
      if (event.type === "keydown" && event.key === "Escape") {
        setOpenMenuTaskId(null)
      } else if (event.type === "pointerdown" && !actionsMenuRef.current?.contains(event.target)) {
        setOpenMenuTaskId(null)
      }
    }

    document.addEventListener("pointerdown", closeMenu)
    document.addEventListener("keydown", closeMenu)
    return () => {
      document.removeEventListener("pointerdown", closeMenu)
      document.removeEventListener("keydown", closeMenu)
    }
  }, [openMenuTaskId])

  const replaceTask = (updated) => setTasks((list) => list.map((task) => (task.id === updated.id ? updated : task)))

  const startSelfReview = async (task) => {
    if (!task.draftEvidenceCount && !task.draftEvidenceId) return
    setBusyId(task.id)
    setError("")
    try {
      const updated = task.currentStatus === "IN_PROGRESS"
        ? await workflowApi.selfReview(task.projectId, task.id)
        : task
      replaceTask(updated)
      setReviewTarget(updated)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not start self-review"))
    } finally {
      setBusyId(null)
    }
  }

  const visible = tasks.filter((task) => {
    if (statusFilter === "all") return true
    const isSubmitted = SUBMITTED_STATUSES.has(task.currentStatus)
    return statusFilter === "submitted" ? isSubmitted : !isSubmitted
  })
  const openCount = tasks.filter((task) => !SUBMITTED_STATUSES.has(task.currentStatus)).length

  return (
    <div className="tsc-content my-tasks-content">
      <div className="tsc-header-row my-tasks-header-row">
        <div>
          <h2 className="tsc-title">My Tasks</h2>
          <p className="tsc-subtitle">
            {openCount} collector-assigned task(s). Submitted controls remain visible while they move through review.
          </p>
        </div>
        <div className="tsc-header-actions">
          <label className="cw-field my-tasks-status-filter">
            <span>Task status</span>
            <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
              <option value="all">All</option>
              <option value="assigned">Collector assigned</option>
              <option value="submitted">Submitted</option>
            </select>
          </label>
          <Button variant="ghost" onClick={loadTasks}>Refresh</Button>
        </div>
      </div>

      {error && <div className="cw-error" role="alert">{error}</div>}

      {loading ? (
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading your tasks..." size="large" />
        </div>
      ) : visible.length === 0 ? (
        <div className="cw-empty">No tasks assigned to you right now.</div>
      ) : (
        <div className="cw-table-wrapper my-tasks-table-wrapper">
          <table className="controls-table my-tasks-table">
            <thead>
              <tr>
                <th>Control</th>
                <th>Project</th>
                <th>Department</th>
                <th>Status</th>
                <th>Due</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {visible.map((task) => {
                const busy = busyId === task.id
                const hasDraft = Boolean(task.draftEvidenceCount || task.draftEvidenceId)
                return (
                  <tr key={task.id}>
                    <td className="my-tasks-control-cell">
                      <button
                        type="button"
                        className="control-code-link"
                        onClick={() => setDetailsTarget(task)}
                        aria-label={`View details for ${task.controlCode}`}
                      >
                        {task.controlCode}
                      </button>
                      <div className="cw-control-name my-tasks-control-name">{task.controlName}</div>
                    </td>
                    <td>{task.projectName}</td>
                    <td>{task.assignedDeptName || "—"}</td>
                    <td><StatusPill status={task.currentStatus} /></td>
                    <td className="my-tasks-due-cell">{task.dueDate || "—"}</td>
                    <td className="my-tasks-actions-cell">
                      <div
                        className="my-tasks-actions"
                        ref={openMenuTaskId === task.id ? actionsMenuRef : null}
                      >
                        <button
                          type="button"
                          className="my-tasks-menu-trigger"
                          aria-label={`Actions for ${task.controlCode}`}
                          aria-haspopup="menu"
                          aria-expanded={openMenuTaskId === task.id}
                          disabled={busy}
                          onClick={() => setOpenMenuTaskId((current) => current === task.id ? null : task.id)}
                        >
                          <svg viewBox="0 0 24 24" aria-hidden="true">
                            <circle cx="5" cy="12" r="1.8" />
                            <circle cx="12" cy="12" r="1.8" />
                            <circle cx="19" cy="12" r="1.8" />
                          </svg>
                        </button>
                        {openMenuTaskId === task.id && (
                          <div className="my-tasks-actions-menu" role="menu" aria-label={`${task.controlCode} actions`}>
                            {["IN_PROGRESS", "SELF_REVIEW"].includes(task.currentStatus) && hasDraft && (
                              <button type="button" role="menuitem" onClick={() => {
                                setOpenMenuTaskId(null)
                                startSelfReview(task)
                              }}>
                                Self Review
                              </button>
                            )}
                            {["ALLOCATED_COLLECTOR", "INTERNAL_REJECTED", "IN_PROGRESS", "SELF_REVIEW"].includes(task.currentStatus) && (
                              <button type="button" role="menuitem" onClick={() => {
                                setOpenMenuTaskId(null)
                                setUploadTarget(task)
                              }}>
                                Upload Evidence
                              </button>
                            )}
                            <button type="button" role="menuitem" onClick={() => {
                              setOpenMenuTaskId(null)
                              setHistoryTarget(task)
                            }}>
                              History
                            </button>
                          </div>
                        )}
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      {uploadTarget && (
        <CollectorEvidenceDrawer
          task={uploadTarget}
          onClose={() => setUploadTarget(null)}
          onSaved={(updated) => {
            replaceTask(updated)
            setUploadTarget(null)
            setToast(`Evidence draft saved for ${updated.controlCode}. Self Review is now available.`)
          }}
        />
      )}

      {reviewTarget && (
        <ManageEvidenceDrawer
          open
          workflowControl={reviewTarget}
          onClose={() => setReviewTarget(null)}
          onSubmitted={(updated) => {
            replaceTask(updated)
            setReviewTarget(null)
            setToast(`Evidence submitted for ${updated.controlCode}`)
          }}
        />
      )}

      <ControlHistoryDrawer control={historyTarget} onClose={() => setHistoryTarget(null)} />
      <ControlDetailsDrawer control={detailsTarget} onClose={() => setDetailsTarget(null)} />
      <Toast visible={Boolean(toast)} message={toast} onClose={() => setToast("")} />
    </div>
  )
}

function formatFileSize(bytes) {
  if (!bytes || bytes < 1024) return `${bytes || 0} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

function toFriendlyUploadError(err) {
  const raw = getApiErrorMessage(err, "Upload failed. Please try again.")
  if (!raw || typeof raw !== "string") return "Upload failed. Please try again."
  if (raw.includes("InvalidKey") || raw.includes("Invalid key")) {
    return "This file name contains unsupported characters. Please rename the file and retry."
  }
  if (raw.includes("Supabase upload failed") || raw.trim().startsWith("{") || raw.includes("statusCode")) {
    return "Could not upload this file to storage. Please try again."
  }
  return raw
}

function CollectorEvidenceDrawer({ task, onClose, onSaved }) {
  const [points, setPoints] = useState([])
  const [comments, setComments] = useState({})
  const [selectedFiles, setSelectedFiles] = useState({}) // { [pointId]: Array<{ id, file, status, progress, error }> }
  const [cardErrors, setCardErrors] = useState({}) // { [pointId]: string[] }
  const [highlightedPointId, setHighlightedPointId] = useState(null)
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [loading, setLoading] = useState(true)
  const [busyPointId, setBusyPointId] = useState(null)
  const [deletingFileId, setDeletingFileId] = useState(null)
  const [savingDraft, setSavingDraft] = useState(false)
  const [error, setError] = useState("")
  const [successMsg, setSuccessMsg] = useState("")
  const [viewerState, setViewerState] = useState({
    open: false,
    fileName: "",
    contentType: "",
    subtitle: "",
    blobUrl: null,
    loading: false,
    error: "",
  })
  const fileInputRefs = useRef({})
  const cardRefs = useRef({})

  const loadPoints = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      setPoints(await workflowApi.getEvidencePoints(task.projectId, task.id))
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not load evidence points"))
    } finally {
      setLoading(false)
    }
  }, [task.projectId, task.id])

  useEffect(() => {
    loadPoints()
  }, [loadPoints])

  const jumpToPoint = (pointId) => {
    const el = cardRefs.current[pointId]
    if (!el) return
    el.scrollIntoView({ behavior: "smooth", block: "start" })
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

  const handleViewFile = async (file, point) => {
    setViewerState({
      open: true,
      fileName: file.fileName || "Evidence file",
      contentType: file.contentType || "",
      subtitle: `${point.type === "SUPPLEMENTARY" ? "Supplementary" : "Primary"} Evidence · ${task.controlCode}`,
      blobUrl: null,
      loading: true,
      error: "",
    })
    try {
      const blob = await workflowApi.getEvidenceFileBlob(task.projectId, task.id, file.id)
      const blobUrl = URL.createObjectURL(blob)
      setViewerState((prev) => ({
        ...prev,
        blobUrl,
        contentType: prev.contentType || blob.type || "",
        loading: false,
      }))
    } catch (err) {
      setViewerState((prev) => ({
        ...prev,
        loading: false,
        error: getApiErrorMessage(err, "Could not open file preview"),
      }))
    }
  }

  const handleSelectFiles = (point, fileInput) => {
    const incoming = Array.from(fileInput.files ?? [])
    fileInput.value = ""
    if (incoming.length === 0) return
    setError("")
    setSuccessMsg("")

    const validationErrors = []
    const validEntries = []
    incoming.forEach((file) => {
      const extension = file.name.split(".").pop()?.toLowerCase()
      if (!ACCEPTED_EVIDENCE_EXTENSIONS.has(extension)) {
        validationErrors.push(`"${file.name}": only PDF, JPG, and PNG files are allowed.`)
      } else if (file.size > MAX_FILE_BYTES) {
        validationErrors.push(`"${file.name}": exceeds the 5 MB limit (${formatFileSize(file.size)}).`)
      } else {
        validEntries.push({
          id: `${file.name}-${file.size}-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
          source: "COMPUTER",
          file,
          name: file.name,
          size: file.size,
          status: "pending",
          progress: 0,
          error: "",
        })
      }
    })

    if (validEntries.length > 0) {
      setSelectedFiles((prev) => ({
        ...prev,
        [point.id]: [...(prev[point.id] ?? []), ...validEntries],
      }))
    }
    setCardErrors((prev) => ({
      ...prev,
      [point.id]: validationErrors,
    }))
  }

  const handleSelectDriveFiles = (point, driveDocs, accessToken) => {
    setError("")
    setSuccessMsg("")
    const validationErrors = []
    const validEntries = []
    driveDocs.forEach((doc) => {
      if (doc.sizeBytes > MAX_FILE_BYTES) {
        validationErrors.push(`"${doc.name}": exceeds the 5 MB limit (${formatFileSize(doc.sizeBytes)}).`)
      } else {
        validEntries.push({
          id: `drive-${doc.id}-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
          source: "GOOGLE_DRIVE",
          driveFileId: doc.id,
          accessToken,
          name: doc.name,
          size: doc.sizeBytes || 0,
          status: "pending",
          progress: 0,
          error: "",
        })
      }
    })
    if (validEntries.length > 0) {
      setSelectedFiles((prev) => ({
        ...prev,
        [point.id]: [...(prev[point.id] ?? []), ...validEntries],
      }))
    }
    if (validationErrors.length > 0) {
      setCardErrors((prev) => ({ ...prev, [point.id]: validationErrors }))
    }
  }

  const removeSelectedFile = (pointId, entryId) => {
    setSelectedFiles((prev) => ({
      ...prev,
      [pointId]: (prev[pointId] ?? []).filter((entry) => entry.id !== entryId),
    }))
  }

  const handleUploadAndSave = async (point) => {
    const entries = selectedFiles[point.id] ?? []
    const comment = (comments[point.id] ?? "").trim()
    const missingErrors = []

    if (entries.length === 0) {
      missingErrors.push("Please choose at least one PDF, JPG, or PNG file.")
    }
    if (comment.length === 0) {
      missingErrors.push("Comment is required (5–1000 characters).")
    } else if (comment.length < 5) {
      missingErrors.push(`Comment is too short (${comment.length}/5 minimum characters).`)
    } else if (comment.length > 1000) {
      missingErrors.push("Comment must not exceed 1000 characters.")
    }

    if (missingErrors.length > 0) {
      setCardErrors((prev) => ({ ...prev, [point.id]: missingErrors }))
      setError(`Please fix the highlighted issue(s) under "${point.type === "SUPPLEMENTARY" ? "Supplementary" : "Primary"}" evidence.`)
      return
    }

    setBusyPointId(point.id)
    setCardErrors((prev) => ({ ...prev, [point.id]: [] }))
    setError("")
    setSuccessMsg("")

    const failedMessages = []
    let uploadedCount = 0

    for (const entry of entries) {
      setSelectedFiles((prev) => ({
        ...prev,
        [point.id]: (prev[point.id] ?? []).map((item) =>
          item.id === entry.id ? { ...item, status: "uploading", progress: 0, error: "" } : item
        ),
      }))
      try {
        if (entry.source === "GOOGLE_DRIVE") {
          setSelectedFiles((prev) => ({
            ...prev,
            [point.id]: (prev[point.id] ?? []).map((item) =>
              item.id === entry.id ? { ...item, progress: 50 } : item
            ),
          }))
          await workflowApi.importDriveEvidence(task.projectId, task.id, {
            evidencePointId: point.id,
            fileId: entry.driveFileId,
            accessToken: entry.accessToken,
            comment,
          })
        } else {
          await workflowApi.uploadEvidence(
            task.projectId,
            task.id,
            point.id,
            entry.file,
            comment,
            (progressEvent) => {
              const total = progressEvent.total || entry.file.size || 1
              const percent = Math.min(100, Math.round((progressEvent.loaded * 100) / total))
              setSelectedFiles((prev) => ({
                ...prev,
                [point.id]: (prev[point.id] ?? []).map((item) =>
                  item.id === entry.id ? { ...item, progress: percent } : item
                ),
              }))
            }
          )
        }
        uploadedCount += 1
        setSelectedFiles((prev) => ({
          ...prev,
          [point.id]: (prev[point.id] ?? []).map((item) =>
            item.id === entry.id ? { ...item, status: "done", progress: 100 } : item
          ),
        }))
      } catch (err) {
        const message = toFriendlyUploadError(err)
        failedMessages.push(`"${entry.name}": ${message}`)
        setSelectedFiles((prev) => ({
          ...prev,
          [point.id]: (prev[point.id] ?? []).map((item) =>
            item.id === entry.id ? { ...item, status: "error", error: message } : item
          ),
        }))
      }
    }

    await loadPoints()

    if (failedMessages.length === 0) {
      setSelectedFiles((prev) => ({ ...prev, [point.id]: [] }))
      setComments((prev) => ({ ...prev, [point.id]: "" }))
      setSuccessMsg(`${uploadedCount} file(s) uploaded successfully.`)
    } else {
      // Keep only failed entries so user can retry without re-uploading succeeded ones
      setSelectedFiles((prev) => ({
        ...prev,
        [point.id]: (prev[point.id] ?? []).filter((item) => item.status !== "done"),
      }))
      setCardErrors((prev) => ({ ...prev, [point.id]: failedMessages }))
      setError(
        uploadedCount > 0
          ? `${uploadedCount} file(s) uploaded, ${failedMessages.length} failed. See errors on the card.`
          : `${failedMessages.length} file(s) failed to upload. See errors on the card.`
      )
    }

    setBusyPointId(null)
  }

  const handleRetrySingleFile = async (point, entry) => {
    const comment = (comments[point.id] ?? "").trim()
    if (comment.length < 5 || comment.length > 1000) {
      setCardErrors((prev) => ({
        ...prev,
        [point.id]: ["Comment is required (5–1000 characters) to retry this upload."],
      }))
      return
    }
    setBusyPointId(point.id)
    setError("")
    setSuccessMsg("")
    setSelectedFiles((prev) => ({
      ...prev,
      [point.id]: (prev[point.id] ?? []).map((item) =>
        item.id === entry.id ? { ...item, status: "uploading", progress: 0, error: "" } : item
      ),
    }))
    try {
      if (entry.source === "GOOGLE_DRIVE") {
        setSelectedFiles((prev) => ({
          ...prev,
          [point.id]: (prev[point.id] ?? []).map((item) =>
            item.id === entry.id ? { ...item, progress: 50 } : item
          ),
        }))
        await workflowApi.importDriveEvidence(task.projectId, task.id, {
          evidencePointId: point.id,
          fileId: entry.driveFileId,
          accessToken: entry.accessToken,
          comment,
        })
      } else {
        await workflowApi.uploadEvidence(
          task.projectId,
          task.id,
          point.id,
          entry.file,
          comment,
          (progressEvent) => {
            const total = progressEvent.total || entry.file.size || 1
            const percent = Math.min(100, Math.round((progressEvent.loaded * 100) / total))
            setSelectedFiles((prev) => ({
              ...prev,
              [point.id]: (prev[point.id] ?? []).map((item) =>
                item.id === entry.id ? { ...item, progress: percent } : item
              ),
            }))
          }
        )
      }
      await loadPoints()
      setSelectedFiles((prev) => {
        const remaining = (prev[point.id] ?? []).filter((item) => item.id !== entry.id)
        if (remaining.length === 0) {
          setComments((c) => ({ ...c, [point.id]: "" }))
        }
        return { ...prev, [point.id]: remaining }
      })
      setCardErrors((prev) => ({
        ...prev,
        [point.id]: (prev[point.id] ?? []).filter((msg) => !msg.includes(entry.name)),
      }))
      setSuccessMsg(`"${entry.name}" uploaded successfully.`)
    } catch (err) {
      const message = toFriendlyUploadError(err)
      setSelectedFiles((prev) => ({
        ...prev,
        [point.id]: (prev[point.id] ?? []).map((item) =>
          item.id === entry.id ? { ...item, status: "error", error: message } : item
        ),
      }))
      setError(`Retry failed for "${entry.name}". ${message}`)
    } finally {
      setBusyPointId(null)
    }
  }

  const confirmDeleteFile = async () => {
    if (!deleteTarget) return
    const file = deleteTarget
    setDeletingFileId(file.id)
    setError("")
    setSuccessMsg("")
    try {
      await workflowApi.deleteEvidence(task.projectId, task.id, file.id)
      setDeleteTarget(null)
      await loadPoints()
      setSuccessMsg(`"${file.fileName}" deleted.`)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not delete evidence file"))
      setDeleteTarget(null)
    } finally {
      setDeletingFileId(null)
    }
  }

  const saveDraft = async () => {
    const draftCount = points.reduce((count, point) => count + (point.files?.length ?? 0), 0)
    if (draftCount === 0) {
      setError("Upload at least one evidence file before saving your draft.")
      return
    }
    if (!points.some((point) => point.type === "PRIMARY" && point.files?.length > 0)) {
      setError("Primary evidence is required")
      return
    }
    setSavingDraft(true)
    setError("")
    try {
      const updated = ["ALLOCATED_COLLECTOR", "INTERNAL_REJECTED"].includes(task.currentStatus)
        ? await workflowApi.startProgress(task.projectId, task.id)
        : (await workflowApi.getMyTasks()).find((item) => item.id === task.id) ?? task
      onSaved(updated)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not save evidence draft"))
    } finally {
      setSavingDraft(false)
    }
  }

  const primary = points.filter((point) => point.type === "PRIMARY")
  const supplementary = points.filter((point) => point.type === "SUPPLEMENTARY")
  const hasPrimaryEvidence = primary.some((point) => point.files?.length > 0)
  const isBusy = Boolean(busyPointId) || Boolean(deletingFileId) || savingDraft

  return (
    <>
      <Drawer
        open
        onClose={isBusy ? () => {} : onClose}
        title={`Manage Evidence — ${task.controlCode}`}
        panelClassName="drawer-panel--wide drawer-panel--evidence"
        footer={
          <>
            <Button variant="ghost" onClick={onClose} disabled={isBusy}>Cancel</Button>
            <Button
              variant="primary"
              onClick={saveDraft}
              disabled={loading || isBusy || !hasPrimaryEvidence}
              loading={savingDraft}
            >
              Save as Draft
            </Button>
          </>
        }
      >
        {error && <div className="manage-evidence-error" role="alert">{error}</div>}
        {successMsg && (
          <div
            role="status"
            style={{
              marginBottom: "12px",
              padding: "10px 14px",
              borderRadius: "8px",
              background: "#f0fdf4",
              border: "1px solid #bbf7d0",
              color: "#166534",
              fontSize: "13px",
              fontWeight: 500,
            }}
          >
            {successMsg}
          </div>
        )}
        {!loading && points.length > 0 && !hasPrimaryEvidence && (
          <div className="manage-evidence-error" role="alert">
            At least one Primary evidence file is required before saving as draft.
          </div>
        )}
        {loading ? (
          <div className="manage-evidence-loading">
            <LoadingSpinner label="Loading evidence points..." size="large" />
          </div>
        ) : points.length === 0 ? (
          <p className="manage-evidence-empty">No Primary or Supplementary evidence points are configured for this control.</p>
        ) : (
          <div className="manage-evidence-layout">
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
                                className="ce-guide-link"
                                onClick={() => jumpToPoint(point.id)}
                                title={`Jump to ${point.description}`}
                              >
                                <span>{point.description}</span>
                                <span className={`ce-guide-count ${count > 0 ? "ce-guide-count--done" : ""}`}>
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
              <h3 className="manage-evidence-uploads-title">UPLOADS</h3>
              <div className="ce-points-list">
                {points.map((point) => {
                  const isPrimary = point.type !== "SUPPLEMENTARY"
                  const fileCount = point.files?.length ?? 0
                  const commentText = comments[point.id] ?? ""
                  const trimmedLength = commentText.trim().length
                  const commentInvalid = trimmedLength > 0 && trimmedLength < 5
                  const entries = selectedFiles[point.id] ?? []
                  const errorsForCard = cardErrors[point.id] ?? []
                  const isUploadingThis = busyPointId === point.id

                  return (
                    <section
                      className={`ce-point-card ${highlightedPointId === point.id ? "ce-point-card--highlight" : ""}`}
                      key={point.id}
                      ref={(el) => { cardRefs.current[point.id] = el }}
                    >
                      <div className="ce-point-header">
                        <div>
                          <div className="ce-point-title-row">
                            <span className={`ce-point-badge ${isPrimary ? "ce-point-badge--primary" : "ce-point-badge--supplementary"}`}>
                              {isPrimary ? "Primary" : "Supplementary"}
                            </span>
                          </div>
                          <p className="ce-point-desc">{point.description}</p>
                        </div>
                        <span
                          className={`ce-point-status ${
                            fileCount > 0
                              ? "ce-point-status--done"
                              : isPrimary
                                ? "ce-point-status--required"
                                : "ce-point-status--optional"
                          }`}
                        >
                          {fileCount > 0 ? `Uploaded (${fileCount})` : isPrimary ? "Required" : "Optional"}
                        </span>
                      </div>

                      <div className="ce-files-list">
                        {fileCount === 0 ? (
                          <span className="ce-empty-files">No files uploaded yet.</span>
                        ) : (
                          point.files.map((file) => (
                            <div className="ce-file-item" key={file.id}>
                              <div className="ce-file-meta">
                                <div className="ce-file-name">{file.fileName}</div>
                                {file.description && <p className="ce-file-comment">{file.description}</p>}
                                {file.uploadedAt && (
                                  <span className="ce-file-date">
                                    {new Date(file.uploadedAt).toLocaleString()}
                                  </span>
                                )}
                              </div>
                              <div className="ce-file-actions">
                                <Button
                                  variant="ghost"
                                  onClick={() => handleViewFile(file, point)}
                                  disabled={isBusy}
                                >
                                  View
                                </Button>
                                <Button
                                  variant="danger"
                                  onClick={() => setDeleteTarget(file)}
                                  disabled={isBusy}
                                  loading={deletingFileId === file.id}
                                >
                                  Delete
                                </Button>
                              </div>
                            </div>
                          ))
                        )}
                      </div>

                      <div className="ce-upload-box">
                        <span className="ce-step-label">
                          1. Choose file(s) <span className="ce-required-star">*</span>
                        </span>
                        <input
                          ref={(el) => { fileInputRefs.current[point.id] = el }}
                          type="file"
                          multiple
                          accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                          style={{ display: "none" }}
                          onChange={(event) => handleSelectFiles(point, event.target)}
                        />
                        <div style={{ display: "flex", alignItems: "center", gap: "10px", flexWrap: "wrap" }}>
                          <Button
                            variant="secondary"
                            disabled={isBusy}
                            onClick={() => fileInputRefs.current[point.id]?.click()}
                          >
                            {entries.length > 0 ? "Add More Files" : "From Computer"}
                          </Button>
                          <GoogleDrivePickerButton
                            multiple
                            disabled={isBusy}
                            onFilesSelected={(docs, accessToken) => handleSelectDriveFiles(point, docs, accessToken)}
                            onError={(message) =>
                              setCardErrors((prev) => ({ ...prev, [point.id]: [message] }))
                            }
                          />
                          <span className="ce-field-hint">PDF, JPG, PNG, or Google Docs (max 5 MB each)</span>
                        </div>

                        {entries.length > 0 && (
                          <div className="ce-selected-files-list">
                            {entries.map((entry) => (
                              <div
                                key={entry.id}
                                className={`ce-selected-file-row ${
                                  entry.status === "error"
                                    ? "ce-selected-file-row--error"
                                    : entry.status === "done"
                                      ? "ce-selected-file-row--done"
                                      : ""
                                }`}
                              >
                                <div className="ce-selected-file-info">
                                  <span>
                                    <strong>{entry.name}</strong>
                                    {entry.size > 0 ? ` (${formatFileSize(entry.size)})` : ""}
                                    {entry.source === "GOOGLE_DRIVE" && (
                                      <span
                                        style={{
                                          marginLeft: "6px",
                                          fontSize: "10px",
                                          fontWeight: 700,
                                          padding: "1px 6px",
                                          borderRadius: "999px",
                                          background: "#e0f2fe",
                                          color: "#0369a1",
                                          textTransform: "uppercase",
                                        }}
                                      >
                                        Google Drive
                                      </span>
                                    )}
                                    {entry.status === "done" && " — Uploaded"}
                                    {entry.status === "error" && ` — ${entry.error}`}
                                  </span>
                                  {entry.status === "uploading" && (
                                    <div className="ce-progress-wrap">
                                      <div className="ce-progress-label">
                                        <span>Uploading...</span>
                                        <span>{entry.progress}%</span>
                                      </div>
                                      <div className="ce-progress-track">
                                        <div className="ce-progress-fill" style={{ width: `${entry.progress}%` }} />
                                      </div>
                                    </div>
                                  )}
                                </div>
                                {!isUploadingThis && (
                                  <div style={{ display: "flex", alignItems: "center", gap: "6px", flexShrink: 0 }}>
                                    {entry.status === "error" && (
                                      <Button
                                        variant="secondary"
                                        onClick={() => handleRetrySingleFile(point, entry)}
                                        disabled={isBusy}
                                      >
                                        Retry
                                      </Button>
                                    )}
                                    <button
                                      type="button"
                                      className="ce-selected-file-remove"
                                      aria-label={`Remove ${entry.name}`}
                                      onClick={() => removeSelectedFile(point.id, entry.id)}
                                    >
                                      ×
                                    </button>
                                  </div>
                                )}
                              </div>
                            ))}
                          </div>
                        )}

                        <div className="ce-label-row">
                          <label htmlFor={`comment-${point.id}`}>
                            2. Add comment <span className="ce-required-star">*</span>
                          </label>
                          <span className={`ce-char-count ${commentInvalid ? "ce-char-count--invalid" : ""}`}>
                            {trimmedLength} / 1000
                          </span>
                        </div>
                        <textarea
                          id={`comment-${point.id}`}
                          className={`ce-comment-input ${commentInvalid ? "ce-comment-input--error" : ""}`}
                          rows={2}
                          maxLength={1000}
                          disabled={isUploadingThis || savingDraft}
                          placeholder="Explain what these file(s) demonstrate (required, 5–1000 characters)..."
                          value={commentText}
                          onChange={(event) => {
                            setComments((prev) => ({ ...prev, [point.id]: event.target.value }))
                            if (cardErrors[point.id]?.length) {
                              setCardErrors((prev) => ({ ...prev, [point.id]: [] }))
                            }
                          }}
                        />

                        {errorsForCard.length > 0 && (
                          <ul className="ce-card-errors" role="alert">
                            {errorsForCard.map((msg, idx) => (
                              <li key={idx}>{msg}</li>
                            ))}
                          </ul>
                        )}

                        <div className="ce-upload-controls" style={{ justifyContent: "flex-end" }}>
                          <Button
                            variant="primary"
                            onClick={() => handleUploadAndSave(point)}
                            disabled={isBusy}
                            loading={isUploadingThis}
                          >
                            Upload &amp; Save
                          </Button>
                        </div>
                      </div>
                    </section>
                  )
                })}
              </div>
            </div>
          </div>
        )}
      </Drawer>

      <Modal
        open={Boolean(deleteTarget)}
        onClose={deletingFileId ? () => {} : () => setDeleteTarget(null)}
        title="Delete draft evidence?"
        footer={
          <>
            <Button variant="ghost" onClick={() => setDeleteTarget(null)} disabled={Boolean(deletingFileId)}>
              Cancel
            </Button>
            <Button variant="danger" onClick={confirmDeleteFile} loading={Boolean(deletingFileId)}>
              Delete
            </Button>
          </>
        }
      >
        <p style={{ margin: 0, color: "#334155", fontSize: "14px", lineHeight: 1.55 }}>
          Are you sure you want to delete <strong>{deleteTarget?.fileName}</strong>? This action cannot be undone.
        </p>
      </Modal>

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
    </>
  )
}

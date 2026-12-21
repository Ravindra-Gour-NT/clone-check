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

function CollectorEvidenceDrawer({ task, onClose, onSaved }) {
  const [points, setPoints] = useState([])
  const [comments, setComments] = useState({})
  const [loading, setLoading] = useState(true)
  const [busyPointId, setBusyPointId] = useState(null)
  const [savingDraft, setSavingDraft] = useState(false)
  const [error, setError] = useState("")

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

  const handleFile = async (point, fileInput) => {
    const file = fileInput.files?.[0]
    fileInput.value = ""
    if (!file) return
    const extension = file.name.split(".").pop()?.toLowerCase()
    if (!ACCEPTED_EVIDENCE_EXTENSIONS.has(extension)) {
      setError("Only PDF, JPG, and PNG files are accepted")
      return
    }
    if (file.size > MAX_FILE_BYTES) {
      setError("File size exceeds the 5MB limit")
      return
    }
    const comment = (comments[point.id] ?? "").trim()
    if (comment.length < 5 || comment.length > 1000) {
      setError("Add a comment of 5–1000 characters before attaching a file")
      return
    }
    setBusyPointId(point.id)
    setError("")
    try {
      await workflowApi.uploadEvidence(task.projectId, task.id, point.id, file, comment)
      setComments((previous) => ({ ...previous, [point.id]: "" }))
      await loadPoints()
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not upload evidence file"))
    } finally {
      setBusyPointId(null)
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

  return (
    <Drawer
      open
      onClose={busyPointId || savingDraft ? () => {} : onClose}
      title={`Manage Evidence — ${task.controlCode}`}
      panelClassName="drawer-panel--wide drawer-panel--evidence"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={Boolean(busyPointId) || savingDraft}>Cancel</Button>
          <Button variant="primary" onClick={saveDraft}
            disabled={loading || Boolean(busyPointId) || savingDraft || !hasPrimaryEvidence}
            loading={savingDraft}>
            Save as Draft
          </Button>
        </>
      }
    >
      {error && <div className="manage-evidence-error" role="alert">{error}</div>}
      {!loading && points.length > 0 && !hasPrimaryEvidence && (
        <div className="manage-evidence-error" role="alert">Primary evidence is required</div>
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
                    <ul className="manage-evidence-list">
                      {group.map((point) => <li key={point.id}>{point.description}</li>)}
                    </ul>
                  </section>
                )
              ))}
            </div>
          </aside>
          <div className="manage-evidence-uploads">
            <h3 className="manage-evidence-uploads-title">UPLOADS</h3>
            <div className="manage-evidence-table-wrap">
              <table className="manage-evidence-table">
                <thead>
                  <tr><th>Requirement Point</th><th>Attached Files</th><th>Comment &amp; Upload</th></tr>
                </thead>
                <tbody>
                  {points.map((point) => (
                    <tr key={point.id}>
                      <td className="manage-evidence-cell-point">
                        <strong>{point.type === "SUPPLEMENTARY" ? "Supplementary" : "Primary"}</strong>
                        <div className="manage-evidence-point-name">{point.description}</div>
                      </td>
                      <td className="manage-evidence-cell-file">
                        {point.files?.length ? point.files.map((file) => (
                          <div key={file.id} className="manage-evidence-file-name-text">{file.fileName}</div>
                        )) : <span className="manage-evidence-no-file">No files yet</span>}
                      </td>
                      <td>
                        <div className="cw-form">
                          <textarea rows={2} maxLength={1000} placeholder="What does this file demonstrate? (5–1000 characters)"
                            value={comments[point.id] ?? ""}
                            onChange={(event) => setComments((previous) => ({ ...previous, [point.id]: event.target.value }))} />
                          <label className="cw-field">
                            <span>Attach PDF, JPG, or PNG (max 5 MB)</span>
                            <input type="file" accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                              disabled={busyPointId === point.id || savingDraft}
                              onChange={(event) => handleFile(point, event.target)} />
                          </label>
                          {busyPointId === point.id && <LoadingSpinner size="small" label="Uploading..." />}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </Drawer>
  )
}

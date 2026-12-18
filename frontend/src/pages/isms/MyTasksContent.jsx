import React, { useCallback, useEffect, useState } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import { Button } from "../../components/button/Button.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { StatusPill } from "../../components/control-workflow/StatusPill.jsx"
import { ControlHistoryDrawer } from "../../components/control-workflow/ControlHistoryDrawer.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { workflowApi } from "../../service/workflowApi.js"
import { getApiErrorMessage } from "../../utils/apiError.js"

const MAX_PDF_BYTES = 5 * 1024 * 1024
const CAN_SUBMIT = new Set(["IN_PROGRESS", "SELF_REVIEW"])
const DONE = new Set(["SUBMITTED", "DEPT_REVIEW", "ORG_REVIEW", "INTERNAL_ACCEPTED", "EXTERNAL_REVIEW", "EXTERNAL_ACCEPTED", "FINALIZED"])

/**
 * My Tasks (Evidence Collector): controls assigned to me.
 * ALLOCATED_COLLECTOR → Start work → IN_PROGRESS → (optional) Self review → Upload PDF + Submit → SUBMITTED.
 * Rejected controls stay INTERNAL_REJECTED until the collector explicitly starts rework.
 */
export function MyTasksContent() {
  const [tasks, setTasks] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [toast, setToast] = useState("")
  const [showCompleted, setShowCompleted] = useState(false)
  const [submitTarget, setSubmitTarget] = useState(null)
  const [historyTarget, setHistoryTarget] = useState(null)
  const [busyId, setBusyId] = useState(null)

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

  const replaceTask = (updated) => setTasks((list) => list.map((t) => (t.id === updated.id ? updated : t)))

  const runAction = async (task, action, successMessage) => {
    setBusyId(task.id)
    setError("")
    try {
      replaceTask(await action(task.projectId, task.id))
      setToast(successMessage)
    } catch (err) {
      setError(getApiErrorMessage(err, "Action failed"))
    } finally {
      setBusyId(null)
    }
  }

  const visible = tasks.filter((t) => showCompleted || !DONE.has(t.currentStatus))
  const openCount = tasks.filter((t) => !DONE.has(t.currentStatus)).length

  return (
    <div className="tsc-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">My Tasks</h2>
          <p className="tsc-subtitle">
            {openCount} open task(s). Start work, collect evidence, then upload a PDF and submit it for review.
          </p>
        </div>
        <div className="tsc-header-actions">
          <label className="cw-field" style={{ flexDirection: "row", alignItems: "center" }}>
            <input type="checkbox" checked={showCompleted} onChange={(e) => setShowCompleted(e.target.checked)} />
            <span>Show submitted / completed</span>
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
        <div className="cw-table-wrapper">
          <table className="cw-data-table cw-tasks-table">
            <thead>
              <tr>
                <th scope="col">Control</th>
                <th scope="col">Project</th>
                <th scope="col">Department</th>
                <th scope="col">Status</th>
                <th scope="col">Due</th>
                <th scope="col">Actions</th>
              </tr>
            </thead>
            <tbody>
              {visible.map((task) => {
                const busy = busyId === task.id
                return (
                  <tr key={task.id}>
                    <td>
                      <strong>{task.controlCode}</strong>
                      <div className="cw-control-name">{task.controlName}</div>
                    </td>
                    <td>{task.projectName}</td>
                    <td>{task.assignedDeptName || "—"}</td>
                    <td><StatusPill status={task.currentStatus} /></td>
                    <td>{task.dueDate || "—"}</td>
                    <td>
                      <div className="cw-actions">
                        {task.currentStatus === "ALLOCATED_COLLECTOR" && (
                          <Button variant="primary" disabled={busy}
                            onClick={() => runAction(task, workflowApi.startProgress, `Started ${task.controlCode}`)}>
                            Start Work
                          </Button>
                        )}
                        {task.currentStatus === "INTERNAL_REJECTED" && (
                          <Button variant="primary" disabled={busy}
                            onClick={() => runAction(task, workflowApi.startProgress, `Started rework for ${task.controlCode}`)}>
                            Start Rework
                          </Button>
                        )}
                        {task.currentStatus === "IN_PROGRESS" && (
                          <Button variant="secondary" disabled={busy}
                            onClick={() => runAction(task, workflowApi.selfReview, `${task.controlCode} moved to self review`)}>
                            Self Review
                          </Button>
                        )}
                        {CAN_SUBMIT.has(task.currentStatus) && (
                          <Button variant="primary" disabled={busy} onClick={() => setSubmitTarget(task)}>
                            Upload &amp; Submit
                          </Button>
                        )}
                        <Button variant="ghost" onClick={() => setHistoryTarget(task)}>History</Button>
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      {submitTarget && (
        <SubmitEvidenceDrawer
          task={submitTarget}
          onClose={() => setSubmitTarget(null)}
          onSubmitted={(updated) => {
            replaceTask(updated)
            setSubmitTarget(null)
            setToast(`Evidence submitted for ${updated.controlCode}`)
          }}
        />
      )}

      <ControlHistoryDrawer control={historyTarget} onClose={() => setHistoryTarget(null)} />
      <Toast visible={Boolean(toast)} message={toast} onClose={() => setToast("")} />
    </div>
  )
}

/** Upload one PDF (≤ 5 MB) and submit it with a description. */
function SubmitEvidenceDrawer({ task, onClose, onSubmitted }) {
  const [file, setFile] = useState(null)
  const [description, setDescription] = useState("")
  const [comment, setComment] = useState("")
  const [error, setError] = useState("")
  const [busy, setBusy] = useState(false)

  const pickFile = (picked) => {
    setError("")
    if (!picked) return setFile(null)
    if (!picked.name.toLowerCase().endsWith(".pdf")) {
      setFile(null)
      return setError("Only PDF files are accepted")
    }
    if (picked.size > MAX_PDF_BYTES) {
      setFile(null)
      return setError("File size exceeds 5MB limit")
    }
    setFile(picked)
  }

  const descriptionOk = description.trim().length >= 5
  const canSubmit = Boolean(file) && descriptionOk && !busy

  const submit = async () => {
    if (!canSubmit) return
    setBusy(true)
    setError("")
    try {
      const uploaded = await workflowApi.uploadEvidence(task.projectId, task.id, file)
      const updated = await workflowApi.submitEvidence(task.projectId, task.id, {
        fileUrl: uploaded.fileUrl,
        fileName: uploaded.fileName,
        description: description.trim(),
        comment: comment.trim(),
      })
      onSubmitted(updated)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not submit evidence"))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Drawer
      open
      onClose={busy ? () => {} : onClose}
      title={`Submit Evidence — ${task.controlCode}`}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button variant="primary" onClick={submit} disabled={!canSubmit} loading={busy}>
            Upload & Submit
          </Button>
        </>
      }
    >
      <div className="cw-form">
        <p className="cw-muted">{task.controlName}</p>
        {error && <div className="cw-error" role="alert">{error}</div>}
        <label className="cw-field">
          <span>Evidence file (PDF, max 5 MB) *</span>
          <input type="file" accept="application/pdf,.pdf" onChange={(e) => pickFile(e.target.files?.[0])} />
          {file && <small className="cw-hint">{file.name} · {(file.size / 1024).toFixed(0)} KB</small>}
        </label>
        <label className="cw-field">
          <span>How does this evidence satisfy the control? * (5–2000 characters)</span>
          <textarea rows={5} maxLength={2000} value={description} onChange={(e) => setDescription(e.target.value)} />
        </label>
        <label className="cw-field">
          <span>Comment for the reviewer (optional)</span>
          <textarea rows={2} maxLength={1000} value={comment} onChange={(e) => setComment(e.target.value)} />
        </label>
      </div>
    </Drawer>
  )
}
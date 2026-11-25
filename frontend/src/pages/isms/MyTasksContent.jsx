import React, { useState, useMemo, useEffect } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "../../pages/isms/isms-dashboard.css"
import "./my-tasks-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { DateDisplay } from "../../components/date-display/DateDisplay.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { Modal } from "../../components/modal/Modal.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { getControls } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { workflowApi } from "../../service/workflowApi.js"

const PAGE_SIZE = 10

function normalizeTask(d) {
  const evidenceTotal = d.evidencePointCount ?? 0
  const evidenceWithFile = d.evidencePointsWithFileCount ?? 0
  return {
    id: d.id,
    controlCode: d.controlCode ?? null,
    title: d.controlStatement,
    familyId: d.controlFamilyId,
    isActive: d.isActive !== false,
    evidenceTotal,
    evidenceWithFile,
    updatedDate: d.updatedAt,
    taskStatus:
      evidenceTotal === 0
        ? null
        : evidenceWithFile === 0
        ? "not-started"
        : evidenceWithFile < evidenceTotal
        ? "in-progress"
        : "completed",
  }
}

const STATUS_LABELS = {
  "not-started": "Not Started",
  "in-progress": "In Progress",
  completed: "Completed",
}

function TaskEvidenceBar({ total, withFile }) {
  const totalNum = Number(total) || 0
  const withFileNum = Number(withFile) || 0
  const percent = totalNum === 0 ? 0 : Math.round((withFileNum / totalNum) * 100)
  const isComplete = totalNum > 0 && percent === 100
  return (
    <div className="controls-table-evidence-bar" role="img" aria-label={`Evidence ${percent}%`}>
      <div className="controls-table-evidence-bar-track">
        <div
          className={`controls-table-evidence-bar-fill ${isComplete ? "controls-table-evidence-bar-fill--complete" : ""}`}
          style={{ width: `${percent}%` }}
        />
      </div>
      <span className={`controls-table-evidence-bar-label ${isComplete ? "controls-table-evidence-bar-label--complete" : ""}`}>
        {withFileNum}/{totalNum}
      </span>
    </div>
  )
}

/**
 * Evidence Collector "My Tasks" queue (PRD MVP2 §5.1).
 * Shows active controls with outstanding evidence uploads (Steps 2-5 of the 12-step workflow).
 * Note: the backend has no per-user assignment or dueDate field yet, so this queue is scoped
 * to "all pending evidence work" rather than "work assigned to me" until that lands.
 */
function normalizeMvp2Task(pc) {
  const status = String(pc.currentStatus || "").toUpperCase()
  const taskStatus =
    status === "ALLOCATED_COLLECTOR" || status === "ALLOCATED_DEPT"
      ? "not-started"
      : ["SUBMITTED", "DEPT_REVIEW", "INTERNAL_ACCEPTED", "EXTERNAL_REVIEW", "FINALIZED"].includes(status)
      ? "completed"
      : "in-progress"
  return {
    id: pc.id,
    projectId: pc.projectId,
    projectControlId: pc.id,
    controlId: pc.controlLibraryId,
    controlCode: pc.controlCode ?? null,
    title: pc.controlName ?? pc.controlDescription ?? "Untitled",
    familyId: pc.category ?? pc.framework,
    isActive: !pc.isDisabled,
    evidenceTotal: 1,
    evidenceWithFile: pc.evidenceCount > 0 ? 1 : 0,
    updatedDate: pc.updatedAt,
    dueDate: pc.dueDate ?? null,
    currentStatus: status,
    isMvp2: true,
    taskStatus,
  }
}

export function MyTasksContent() {
  const [tasks, setTasks] = useState([])
  const [familyLookup, setFamilyLookup] = useState({})
  const [loading, setLoading] = useState(true)
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("pending") // "pending" | "not-started" | "in-progress" | "completed" | "all"
  const [page, setPage] = useState(1)
  const [taskForEvidence, setTaskForEvidence] = useState(null)
  const [submitModalTask, setSubmitModalTask] = useState(null)
  const [evidenceForm, setEvidenceForm] = useState({ fileName: "", fileUrl: "", description: "", comment: "" })
  const [submitting, setSubmitting] = useState(false)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  const loadTasks = async () => {
    try {
      const [mvp2Tasks, familiesRes] = await Promise.all([
        workflowApi.getMyTasks().catch(() => []),
        getAllControlFamilies().catch(() => null),
      ])
      if (Array.isArray(familiesRes)) {
        setFamilyLookup(Object.fromEntries(familiesRes.map((f) => [f.controlFamilyId ?? f.id, f.name])))
      }
      if (Array.isArray(mvp2Tasks) && mvp2Tasks.length > 0) {
        setTasks(mvp2Tasks.map(normalizeMvp2Task))
        return
      }
      const controlsRes = await getControls()
      const list = Array.isArray(controlsRes)
        ? controlsRes.map(normalizeTask).filter((t) => t.isActive && t.taskStatus != null)
        : []
      setTasks(list)
    } catch (err) {
      console.error("Failed to load tasks", err)
    } finally {
      setLoading(false)
    }
  }

  const handleStartProgress = async (task) => {
    try {
      await workflowApi.startProgress(task.projectId, task.projectControlId)
      setToastMessage(`Started progress on ${task.controlCode ?? task.id}`)
      setToastVisible(true)
      await loadTasks()
    } catch (err) {
      setToastMessage(err.response?.data?.error?.message ?? "Failed to start progress")
      setToastVisible(true)
    }
  }

  const handleSubmitMvp2Evidence = async (e) => {
    e.preventDefault()
    if (!submitModalTask) return
    setSubmitting(true)
    try {
      await workflowApi.submitEvidence(submitModalTask.projectId, submitModalTask.projectControlId, {
        fileName: evidenceForm.fileName.trim(),
        fileUrl: evidenceForm.fileUrl.trim(),
        description: evidenceForm.description.trim(),
        comment: evidenceForm.comment.trim() || null,
      })
      setToastMessage(`Evidence submitted for ${submitModalTask.controlCode ?? submitModalTask.id}`)
      setToastVisible(true)
      setSubmitModalTask(null)
      setEvidenceForm({ fileName: "", fileUrl: "", description: "", comment: "" })
      await loadTasks()
    } catch (err) {
      setToastMessage(err.response?.data?.error?.message ?? err.response?.data?.message ?? "Failed to submit evidence")
      setToastVisible(true)
    } finally {
      setSubmitting(false)
    }
  }

  useEffect(() => {
    setLoading(true)
    loadTasks()
  }, [])

  const metrics = useMemo(() => {
    const notStarted = tasks.filter((t) => t.taskStatus === "not-started").length
    const inProgress = tasks.filter((t) => t.taskStatus === "in-progress").length
    const completed = tasks.filter((t) => t.taskStatus === "completed").length
    return { notStarted, inProgress, completed }
  }, [tasks])

  const filteredTasks = useMemo(() => {
    let list = tasks
    if (searchQuery.trim()) {
      const q = searchQuery.trim().toLowerCase()
      list = list.filter((t) => (t.title || "").toLowerCase().includes(q) || (t.controlCode || "").toLowerCase().includes(q))
    }
    if (statusFilter === "pending") list = list.filter((t) => t.taskStatus !== "completed")
    else if (statusFilter !== "all") list = list.filter((t) => t.taskStatus === statusFilter)
    return [...list].sort((a, b) => new Date(a.updatedDate ?? 0) - new Date(b.updatedDate ?? 0))
  }, [tasks, searchQuery, statusFilter])

  const totalCount = filteredTasks.length
  const totalPages = Math.max(1, Math.ceil(totalCount / PAGE_SIZE))
  const safePage = Math.min(Math.max(1, page), totalPages)

  useEffect(() => {
    if (page !== safePage) setPage(safePage)
  }, [safePage, page])

  const paginatedTasks = useMemo(
    () => filteredTasks.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE),
    [filteredTasks, safePage]
  )

  return (
    <div className="tsc-content controls-content my-tasks-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">My Tasks</h2>
          <p className="tsc-subtitle">
            Active controls with outstanding evidence uploads. Attach files to move a control toward
            submission.
          </p>
        </div>
        <div className="tsc-header-actions">
          <Searchbar
            placeholder="Search by title or control code"
            value={searchQuery}
            onChange={(value) => {
              setSearchQuery(value)
              setPage(1)
            }}
            ariaLabel="Search My Tasks"
          />
          <select
            className="controls-status-filter"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            aria-label="Filter by Task Status"
          >
            <option value="pending">Pending (default)</option>
            <option value="not-started">Not Started</option>
            <option value="in-progress">In Progress</option>
            <option value="completed">Completed</option>
            <option value="all">All</option>
          </select>
        </div>
      </div>

      <div className="my-tasks-metrics">
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Not Started</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.notStarted}</span>
          </div>
        </div>
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">In Progress</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.inProgress}</span>
          </div>
        </div>
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Completed</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.completed}</span>
          </div>
        </div>
      </div>

      {loading ? (
        <div className="isms-content-placeholder">Loading tasks...</div>
      ) : paginatedTasks.length === 0 ? (
        <div className="isms-content-placeholder">
          {searchQuery ? "No tasks match your search." : "No pending evidence tasks. You're all caught up."}
        </div>
      ) : (
        <>
          <div className="controls-table-wrap">
            <table className="controls-table my-tasks-table">
              <thead>
                <tr>
                  <th className="controls-table-th-id">Control Code</th>
                  <th className="controls-table-th-title">Title</th>
                  <th className="controls-table-th-family">Control Family</th>
                  <th className="controls-table-th-evidence">Evidence</th>
                  <th className="controls-table-th-status">Task Status</th>
                  <th className="controls-table-th-date">Last Updated</th>
                  <th className="controls-table-th-date" title="Requires a backend dueDate field (not yet available)">
                    Due Date
                  </th>
                  <th className="controls-table-th-actions">Actions</th>
                </tr>
              </thead>
              <tbody>
                {paginatedTasks.map((task) => {
                  const familyLabel = (familyLookup[task.familyId] ?? task.familyId) || "—"
                  return (
                    <tr key={task.id}>
                      <td className="controls-table-td-id">{task.controlCode ?? task.id}</td>
                      <td className="controls-table-td-title">{task.title}</td>
                      <td className="controls-table-td-family">
                        <span className="controls-table-badge controls-table-badge--family" title={familyLabel}>
                          {familyLabel}
                        </span>
                      </td>
                      <td className="controls-table-td-evidence">
                        <TaskEvidenceBar total={task.evidenceTotal} withFile={task.evidenceWithFile} />
                      </td>
                      <td className="controls-table-td-status">
                        <span
                          className={`controls-table-status-label controls-table-status-label--${
                            task.taskStatus === "completed" ? "active" : "inactive"
                          }`}
                        >
                          {STATUS_LABELS[task.taskStatus]}
                        </span>
                      </td>
                      <td className="controls-table-td-date">
                        <DateDisplay value={task.updatedDate} />
                      </td>
                      <td className="controls-table-td-date my-tasks-note">
                        {task.dueDate ? <DateDisplay value={task.dueDate} /> : "Not set"}
                      </td>
                      <td className="controls-table-td-actions">
                        <div style={{ display: "flex", gap: "6px", flexWrap: "wrap" }}>
                          {task.isMvp2 && task.currentStatus === "ALLOCATED_COLLECTOR" && (
                            <Button variant="primary" size="sm" onClick={() => handleStartProgress(task)}>
                              Start Progress
                            </Button>
                          )}
                          {task.isMvp2 && ["IN_PROGRESS", "SELF_REVIEW", "INTERNAL_REJECTED"].includes(task.currentStatus) && (
                            <Button variant="primary" size="sm" onClick={() => setSubmitModalTask(task)}>
                              Submit Evidence
                            </Button>
                          )}
                          <Button variant="secondary" size="sm" onClick={() => setTaskForEvidence(task)}>
                            {task.isMvp2 ? "Audit & Files" : "Upload Evidence"}
                          </Button>
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          <Pagination
            totalLabel="Tasks"
            totalCount={totalCount}
            page={safePage}
            totalPages={totalPages}
            onPageChange={setPage}
          />
        </>
      )}

      <ManageEvidenceDrawer
        open={!!taskForEvidence}
        onClose={() => setTaskForEvidence(null)}
        controlId={taskForEvidence?.controlId ?? taskForEvidence?.id}
        controlCode={taskForEvidence?.controlCode}
        projectId={taskForEvidence?.projectId ?? null}
        projectControlId={taskForEvidence?.projectControlId ?? null}
        onEvidenceUpdated={loadTasks}
      />

      <Modal
        open={!!submitModalTask}
        onClose={() => setSubmitModalTask(null)}
        title={`Submit Evidence — ${submitModalTask?.controlCode ?? ""}`}
        footer={
          <>
            <Button variant="ghost" onClick={() => setSubmitModalTask(null)} disabled={submitting}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleSubmitMvp2Evidence} disabled={submitting}>
              {submitting ? "Submitting..." : "Submit Evidence"}
            </Button>
          </>
        }
      >
        <form onSubmit={handleSubmitMvp2Evidence} style={{ display: "flex", flexDirection: "column", gap: "12px" }}>
          <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "0.875rem" }}>
            <span>File Name *</span>
            <input
              type="text"
              required
              value={evidenceForm.fileName}
              onChange={(e) => setEvidenceForm((p) => ({ ...p, fileName: e.target.value }))}
              placeholder="e.g. iam-policy-2026.pdf"
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            />
          </label>
          <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "0.875rem" }}>
            <span>File URL *</span>
            <input
              type="url"
              required
              value={evidenceForm.fileUrl}
              onChange={(e) => setEvidenceForm((p) => ({ ...p, fileUrl: e.target.value }))}
              placeholder="https://storage.example.com/evidence/iam-policy-2026.pdf"
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            />
          </label>
          <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "0.875rem" }}>
            <span>Description * (min 5 chars)</span>
            <textarea
              required
              rows={3}
              value={evidenceForm.description}
              onChange={(e) => setEvidenceForm((p) => ({ ...p, description: e.target.value }))}
              placeholder="Describe what this evidence demonstrates..."
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            />
          </label>
          <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "0.875rem" }}>
            <span>Reviewer Note (optional)</span>
            <input
              type="text"
              value={evidenceForm.comment}
              onChange={(e) => setEvidenceForm((p) => ({ ...p, comment: e.target.value }))}
              placeholder="Optional note for reviewer"
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            />
          </label>
        </form>
      </Modal>

      <Toast visible={toastVisible} message={toastMessage} onClose={() => setToastVisible(false)} />
    </div>
  )
}

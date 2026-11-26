import React, { useState, useMemo, useEffect } from "react"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "../../pages/isms/isms-dashboard.css"
import "./my-tasks-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { DateDisplay } from "../../components/date-display/DateDisplay.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { getControls } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"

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
export function MyTasksContent() {
  const [tasks, setTasks] = useState([])
  const [familyLookup, setFamilyLookup] = useState({})
  const [loading, setLoading] = useState(true)
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("pending") // "pending" | "not-started" | "in-progress" | "completed" | "all"
  const [page, setPage] = useState(1)
  const [taskForEvidence, setTaskForEvidence] = useState(null)

  const loadTasks = async () => {
    try {
      const [controlsRes, familiesRes] = await Promise.all([
        getControls(),
        getAllControlFamilies().catch(() => null),
      ])
      const list = Array.isArray(controlsRes)
        ? controlsRes.map(normalizeTask).filter((t) => t.isActive && t.taskStatus != null)
        : []
      setTasks(list)
      if (Array.isArray(familiesRes)) {
        setFamilyLookup(Object.fromEntries(familiesRes.map((f) => [f.controlFamilyId ?? f.id, f.name])))
      }
    } catch (err) {
      console.error("Failed to load tasks", err)
    } finally {
      setLoading(false)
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
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading tasks..." size="large" />
        </div>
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
                      <td className="controls-table-td-date my-tasks-note">Not set</td>
                      <td className="controls-table-td-actions">
                        <Button variant="secondary" onClick={() => setTaskForEvidence(task)}>
                          Upload Evidence
                        </Button>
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
        controlId={taskForEvidence?.id}
        controlCode={taskForEvidence?.controlCode}
        onEvidenceUpdated={loadTasks}
      />
    </div>
  )
}

import React, { useCallback, useEffect, useMemo, useRef, useState } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "./review-queue-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Modal } from "../../components/modal/Modal.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { StatusPill } from "../../components/control-workflow/StatusPill.jsx"
import { CommentModal } from "../../components/control-workflow/CommentModal.jsx"
import { ControlHistoryDrawer } from "../../components/control-workflow/ControlHistoryDrawer.jsx"
import { ControlDetailsDrawer } from "../../components/control-details-drawer/ControlDetailsDrawer.jsx"
import { useWorkflowOrganization } from "../../components/control-workflow/useWorkflowOrganization.js"
import { workflowApi } from "../../service/workflowApi.js"
import { getUsersByDepartment } from "../../service/usersApi.js"
import { getApiErrorMessage } from "../../utils/apiError.js"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { hasAnyRole } from "../../utils/authClaims.js"
import { normalizeRoleName } from "../users/utils/usersHelpers.js"
import iconEye from "../../assets/icons/eye.svg"

/**
 * One tab per workflow queue (backend GET /api/v1/workflow/queue?stage=...).
 * `viewRoles` may open the queue; `actRoles` may run its actions (mirrors backend @PreAuthorize).
 */
const STAGES = [
  {
    key: "ASSIGNMENT",
    label: "Assign Collector",
    help: "Controls assigned to your department that need an evidence collector.",
    viewRoles: ["DEPT_HEAD", "ORG_ADMIN", "PORTAL_ADMIN"],
    actRoles: ["DEPT_HEAD", "ORG_ADMIN", "PORTAL_ADMIN"],
  },
  {
    key: "DEPT_REVIEW",
    label: "Department Review",
    help: "Submitted evidence waiting for department review. Accepted controls move straight to Org Review; rejected controls return to the collector.",
    viewRoles: ["DEPT_HEAD", "DEPT_INTERNAL_AUDITOR", "ORG_ADMIN", "PORTAL_ADMIN"],
    actRoles: ["DEPT_HEAD", "DEPT_INTERNAL_AUDITOR", "ORG_ADMIN", "PORTAL_ADMIN"],
  },
  {
    key: "ORG_REVIEW",
    label: "Org Review",
    help: "Department-accepted controls waiting for org-level internal review. Accepted controls move to External Audit; rejected controls return to the collector.",
    viewRoles: ["ORG_INTERNAL_AUDITOR", "ORG_ADMIN", "PORTAL_ADMIN"],
    actRoles: ["ORG_INTERNAL_AUDITOR", "ORG_ADMIN", "PORTAL_ADMIN"],
  },
  {
    key: "EXTERNAL_REVIEW",
    label: "External Audit",
    help: "Internally accepted controls. Start the external review, then accept (finalizes and locks) or log a gap (back to department review).",
    viewRoles: ["EXTERNAL_AUDITOR", "ORG_ADMIN", "PORTAL_ADMIN"],
    actRoles: ["EXTERNAL_AUDITOR", "PORTAL_ADMIN"],
  },
  {
    key: "COMPLETED",
    label: "Completed",
    help: "Finalized and locked controls. View all submitted evidence and the complete approval timeline (read-only).",
    viewRoles: ["DEPT_HEAD", "DEPT_INTERNAL_AUDITOR", "ORG_INTERNAL_AUDITOR", "EXTERNAL_AUDITOR", "ORG_ADMIN", "PORTAL_ADMIN"],
    actRoles: [],
  },
]

/**
 * Comment rules per action: required actions need at least 5 characters.
 * call(projectId, controlId, comment) -> updated control
 */
const ACTIONS = {
  deptAccept: { label: "Accept", title: "Accept evidence (department)", minLength: 0, call: workflowApi.deptAccept, variant: "primary" },
  deptReject: { label: "Reject", title: "Reject evidence (back to collector)", minLength: 5, call: workflowApi.deptReject, variant: "danger" },
  orgAccept: { label: "Accept", title: "Accept evidence (org review)", minLength: 0, call: workflowApi.orgAccept, variant: "primary" },
  orgReject: { label: "Reject", title: "Reject evidence (back to collector)", minLength: 5, call: workflowApi.orgReject, variant: "danger" },
  externalStart: { label: "Start Review", title: "Start external review", minLength: 0, call: workflowApi.externalStart, variant: "secondary" },
  externalAccept: { label: "Accept & Finalize", title: "Accept and finalize (control is locked)", minLength: 0, call: workflowApi.externalAccept, variant: "primary" },
  externalGap: { label: "Log Gap", title: "Log a gap (back to department review)", minLength: 5, call: workflowApi.externalGap, variant: "danger" },
}

function actionsFor(control) {
  switch (control.currentStatus) {
    case "SUBMITTED":
    case "DEPT_REVIEW":
      return ["deptAccept", "deptReject"]
    case "DEPT_ACCEPTED":
    case "ORG_REVIEW":
      return ["orgAccept", "orgReject"]
    case "INTERNAL_ACCEPTED":
      return ["externalStart"]
    case "EXTERNAL_REVIEW":
      return ["externalAccept", "externalGap"]
    default:
      return []
  }
}

export function ReviewQueueContent() {
  const { claims, orgId, setOrgId, organizations, needsPicker } = useWorkflowOrganization()
  const stages = useMemo(() => STAGES.filter((s) => hasAnyRole(claims, ...s.viewRoles)), [claims])

  const [stageKey, setStageKey] = useState(stages[0]?.key ?? null)
  const [queue, setQueue] = useState([])
  const [queueCounts, setQueueCounts] = useState({})
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState("")
  const [toast, setToast] = useState("")
  const [pending, setPending] = useState(null) // { control, actionKey }
  const [assignTarget, setAssignTarget] = useState(null)
  const [historyTarget, setHistoryTarget] = useState(null)
  const [detailsTarget, setDetailsTarget] = useState(null)
  const [openMenuControlId, setOpenMenuControlId] = useState(null)
  const actionsMenuRef = useRef(null)

  const stage = stages.find((s) => s.key === stageKey)
  const canAct = stage ? hasAnyRole(claims, ...stage.actRoles) : false

  const loadCounts = useCallback(async () => {
    if (!orgId) return
    try {
      const counts = await workflowApi.getQueueCounts(needsPicker ? orgId : undefined)
      setQueueCounts(counts ?? {})
    } catch {
      // keep existing counts if the summary refresh fails
    }
  }, [orgId, needsPicker])

  const loadQueue = useCallback(async () => {
    if (!stageKey || !orgId) return
    setLoading(true)
    setError("")
    try {
      const [items] = await Promise.all([
        workflowApi.getQueue(stageKey, needsPicker ? orgId : undefined),
        loadCounts(),
      ])
      setQueue(items)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not load the queue"))
      setQueue([])
    } finally {
      setLoading(false)
    }
  }, [stageKey, orgId, needsPicker, loadCounts])

  useEffect(() => {
    loadQueue()
  }, [loadQueue])

  useEffect(() => {
    if (openMenuControlId == null) return undefined

    const closeMenu = (event) => {
      if (event.type === "keydown" && event.key === "Escape") {
        setOpenMenuControlId(null)
      } else if (event.type === "pointerdown" && !actionsMenuRef.current?.contains(event.target)) {
        setOpenMenuControlId(null)
      }
    }

    document.addEventListener("pointerdown", closeMenu)
    document.addEventListener("keydown", closeMenu)
    return () => {
      document.removeEventListener("pointerdown", closeMenu)
      document.removeEventListener("keydown", closeMenu)
    }
  }, [openMenuControlId])

  const runAction = async (comment) => {
    const { control, actionKey } = pending
    try {
      const updated = await ACTIONS[actionKey].call(control.projectId, control.id, comment)
      // keep the row only while the control is still waiting in this queue (e.g. external start → external review)
      setQueue((list) =>
        stageMatches(stageKey, updated)
          ? list.map((c) => (c.id === updated.id ? updated : c))
          : list.filter((c) => c.id !== updated.id)
      )
      setToast(`${control.controlCode}: ${updated.currentStatus.replaceAll("_", " ").toLowerCase()}`)
      setPending(null)
      loadCounts()
    } catch (err) {
      setError(getApiErrorMessage(err, "Action failed"))
      throw err
    }
  }

  if (stages.length === 0) {
    return (
      <div className="tsc-content review-queue-content">
        <h2 className="tsc-title">Review Queue</h2>
        <div className="cw-empty">Your role has no review or assignment queue.</div>
      </div>
    )
  }

  const action = pending ? ACTIONS[pending.actionKey] : null

  return (
    <div className="tsc-content review-queue-content">
      <div className="tsc-header-row cw-review-header-row">
        <div className="cw-review-heading">
          <h2 className="tsc-title">Review Queue</h2>
          <p className="tsc-subtitle">{stage?.help}</p>
        </div>
        <div className="tsc-header-actions cw-review-header-actions">
          {needsPicker && (
            <label className="cw-field">
              <span>Organization</span>
              <select value={orgId ?? ""} onChange={(e) => setOrgId(Number(e.target.value))}>
                {organizations.map((o) => (
                  <option key={o.id} value={o.id}>{o.name}</option>
                ))}
              </select>
            </label>
          )}
          <Button
            variant="secondary"
            className="cw-review-refresh"
            onClick={loadQueue}
            aria-label="Refresh queue"
            title="Refresh"
          >
            <svg
              width="16"
              height="16"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M21 12a9 9 0 1 1-2.64-6.36" />
              <polyline points="21 3 21 9 15 9" />
            </svg>
          </Button>
        </div>
      </div>

      <div className="cw-tabs" role="tablist">
        {stages.map((s) => (
          <button
            key={s.key}
            type="button"
            role="tab"
            aria-selected={s.key === stageKey}
            className={`cw-tab ${s.key === stageKey ? "is-active" : ""}`}
            onClick={() => {
              setStageKey(s.key)
              setOpenMenuControlId(null)
            }}
          >
            {s.label}
            {typeof (s.key === stageKey && !loading ? queue.length : queueCounts[s.key]) === "number" && (
              <span className="cw-tab-count">
                {s.key === stageKey && !loading ? queue.length : queueCounts[s.key]}
              </span>
            )}
          </button>
        ))}
      </div>

      {error && <div className="cw-error" role="alert">{error}</div>}

      {loading ? (
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading queue..." size="large" />
        </div>
      ) : queue.length === 0 ? (
        <div className="cw-empty">Nothing is waiting in this queue.</div>
      ) : (
        <div className="cw-table-wrapper cw-review-table-wrapper">
          <table className="cw-review-table">
            <colgroup>
              <col className="cw-review-col-control" />
              <col className="cw-review-col-project" />
              <col className="cw-review-col-department" />
              <col className="cw-review-col-collector" />
              <col className="cw-review-col-status" />
              <col className="cw-review-col-actions" />
            </colgroup>
            <thead>
              <tr>
                <th scope="col">Control</th>
                <th scope="col">Project</th>
                <th scope="col">Department</th>
                <th scope="col">Collector</th>
                <th scope="col">Status</th>
                <th scope="col">Actions</th>
              </tr>
            </thead>
            <tbody>
              {queue.map((control) => (
                <tr key={control.id}>
                  <td className="review-queue-control-cell">
                    <button
                      type="button"
                      className="control-code-link"
                      onClick={() => setDetailsTarget(control)}
                      aria-label={`View details for ${control.controlCode}`}
                    >
                      {control.controlCode}
                    </button>
                    <div className="cw-control-name review-queue-control-name">{control.controlName}</div>
                  </td>
                  <td>{control.projectName}</td>
                  <td>{control.assignedDeptName || "—"}</td>
                  <td>{control.assignedUserName || <span className="cw-muted">Not assigned</span>}</td>
                  <td className="cw-review-status-cell">
                    <StatusPill status={control.currentStatus} />
                  </td>
                  <td className="cw-review-actions-cell">
                    {stageKey === "ASSIGNMENT" ? (
                      <div
                        className="review-queue-more-actions"
                        ref={openMenuControlId === control.id ? actionsMenuRef : null}
                      >
                        <button
                          type="button"
                          className="review-queue-menu-trigger"
                          aria-label={`Actions for ${control.controlCode}`}
                          aria-haspopup="menu"
                          aria-expanded={openMenuControlId === control.id}
                          onClick={() => setOpenMenuControlId((current) =>
                            current === control.id ? null : control.id
                          )}
                        >
                          <svg viewBox="0 0 24 24" aria-hidden="true">
                            <circle cx="5" cy="12" r="1.8" />
                            <circle cx="12" cy="12" r="1.8" />
                            <circle cx="19" cy="12" r="1.8" />
                          </svg>
                        </button>
                        {openMenuControlId === control.id && (
                          <div className="review-queue-actions-menu" role="menu">
                            <button
                              type="button"
                              role="menuitem"
                              onClick={() => {
                                setOpenMenuControlId(null)
                                setHistoryTarget(control)
                              }}
                            >
                              History
                            </button>
                            {canAct && (
                              <button
                                type="button"
                                role="menuitem"
                                onClick={() => {
                                  setOpenMenuControlId(null)
                                  setAssignTarget(control)
                                }}
                              >
                                {control.assignedUserId ? "Reassign Collector" : "Assign Collector"}
                              </button>
                            )}
                          </div>
                        )}
                      </div>
                    ) : (
                      <div className="cw-actions cw-review-actions">
                        <div className="cw-review-action-details">
                          <Button
                            variant="icon"
                            icon={iconEye}
                            aria-label={`View evidence and history for ${control.controlCode}`}
                            title="Evidence & History"
                            onClick={() => setHistoryTarget(control)}
                          />
                        </div>
                        <div className="cw-review-action-decisions">
                          {canAct && actionsFor(control).map((key) => (
                            <Button key={key} variant={ACTIONS[key].variant} onClick={() => setPending({ control, actionKey: key })}>
                              {ACTIONS[key].label}
                            </Button>
                          ))}
                        </div>
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <CommentModal
        open={Boolean(pending)}
        title={action ? `${action.title} — ${pending.control.controlCode}` : ""}
        confirmLabel={action?.label ?? "Confirm"}
        confirmVariant={action?.variant === "danger" ? "danger" : "primary"}
        minLength={action?.minLength ?? 0}
        onConfirm={runAction}
        onClose={() => setPending(null)}
      />

      {assignTarget && (
        <AssignCollectorModal
          control={assignTarget}
          orgId={orgId}
          onClose={() => setAssignTarget(null)}
          onAssigned={(updated) => {
            setQueue((list) => list.map((c) => (c.id === updated.id ? updated : c)))
            setAssignTarget(null)
            setToast(`${updated.controlCode} assigned to ${updated.assignedUserName}`)
            loadCounts()
          }}
        />
      )}

      <ControlHistoryDrawer control={historyTarget} onClose={() => setHistoryTarget(null)} />
      <ControlDetailsDrawer control={detailsTarget} onClose={() => setDetailsTarget(null)} />
      <Toast visible={Boolean(toast)} message={toast} onClose={() => setToast("")} />
    </div>
  )
}

/** Whether a control in `status` still belongs to the queue `stageKey` (mirrors WorkflowQueueStage). */
function stageMatches(stageKey, control) {
  const byStage = {
    ASSIGNMENT: ["ALLOCATED_DEPT", "ALLOCATED_COLLECTOR"],
    DEPT_REVIEW: ["SUBMITTED", "DEPT_REVIEW"],
    ORG_REVIEW: ["DEPT_ACCEPTED", "ORG_REVIEW"],
    EXTERNAL_REVIEW: ["INTERNAL_ACCEPTED", "EXTERNAL_REVIEW"],
    COMPLETED: ["FINALIZED"],
  }
  return (byStage[stageKey] ?? []).includes(control.currentStatus)
}

/** Lists active users who hold EVIDENCE_COLLECTOR in the control's department (backend rule #31/#32). */
function AssignCollectorModal({ control, orgId, onClose, onAssigned }) {
  const [collectors, setCollectors] = useState([])
  const [collectorUserId, setCollectorUserId] = useState(control.assignedUserId ? String(control.assignedUserId) : "")
  const [dueDate, setDueDate] = useState(control.dueDate || "")
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    getUsersByDepartment(orgId, control.assignedDeptId, { size: 200 })
      .then((page) => {
        const users = (page?.content ?? []).filter(
          (u) =>
            (u.isActive === true || u.status === "ACTIVE") &&
            (u.roleAssignments ?? []).some(
              (ra) =>
                normalizeRoleName(ra.roleName) === "EVIDENCE_COLLECTOR" &&
                (ra.departments ?? []).some((d) => Number(d.id) === Number(control.assignedDeptId))
            )
        )
        setCollectors(users)
      })
      .catch((err) => setError(getApiErrorMessage(err, "Could not load department users")))
      .finally(() => setLoading(false))
  }, [orgId, control.assignedDeptId])

  const submit = async () => {
    if (!collectorUserId) return
    setBusy(true)
    setError("")
    try {
      onAssigned(await workflowApi.assignCollector(control.projectId, control.id, {
        collectorUserId: Number(collectorUserId),
        dueDate,
      }))
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not assign collector"))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open
      onClose={onClose}
      title={`Assign Collector — ${control.controlCode}`}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button variant="primary" onClick={submit} disabled={!collectorUserId} loading={busy}>
            Assign
          </Button>
        </>
      }
    >
      <div className="cw-form">
        <p className="cw-muted">{control.controlName} · {control.assignedDeptName}</p>
        {error && <div className="cw-error" role="alert">{error}</div>}
        <label className="cw-field">
          <span>Evidence collector *</span>
          {loading ? (
            <LoadingSpinner size="small" label="Loading collectors..." />
          ) : collectors.length === 0 ? (
            <span className="cw-muted">
              No active Evidence Collector in {control.assignedDeptName}. Onboard one on the Users page first.
            </span>
          ) : (
            <select value={collectorUserId} onChange={(e) => setCollectorUserId(e.target.value)}>
              <option value="">Select collector…</option>
              {collectors.map((u) => (
                <option key={u.userId} value={u.userId}>
                  {[u.firstName, u.lastName].filter(Boolean).join(" ")} ({u.email})
                </option>
              ))}
            </select>
          )}
        </label>
        <label className="cw-field">
          <span>Due date (optional)</span>
          <input type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
        </label>
      </div>
    </Modal>
  )
}

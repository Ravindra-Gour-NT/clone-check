import React, { useEffect, useState } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { workflowApi } from "../../service/workflowApi.js"
import { getApiErrorMessage } from "../../utils/apiError.js"
import { StatusPill } from "./StatusPill.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import "./control-workflow.css"

const formatDate = (value) => (value ? new Date(value).toLocaleString() : "—")

/**
 * Read-only audit view of one project control: submitted evidence (with PDF download)
 * and the full status timeline (who moved it, when, and why).
 *
 * @param {object|null} control - ProjectControlDto; drawer is open when set
 * @param {() => void} onClose
 */
export function ControlHistoryDrawer({ control, onClose }) {
  const [timeline, setTimeline] = useState([])
  const [evidence, setEvidence] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState("")

  useEffect(() => {
    if (!control) return
    let cancelled = false
    setLoading(true)
    setError("")
    Promise.all([
      workflowApi.getTimeline(control.projectId, control.id),
      workflowApi.getEvidence(control.projectId, control.id),
    ])
      .then(([history, files]) => {
        if (cancelled) return
        setTimeline(history)
        setEvidence(files)
      })
      .catch((err) => !cancelled && setError(getApiErrorMessage(err, "Could not load control history")))
      .finally(() => !cancelled && setLoading(false))
    return () => {
      cancelled = true
    }
  }, [control])

  const openFile = async (item) => {
    try {
      await workflowApi.openEvidenceFile(control.projectId, control.id, item.id)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not open the evidence file"))
    }
  }

  return (
    <Drawer
      open={Boolean(control)}
      onClose={onClose}
      title="Control history"
      panelClassName="drawer-panel--wide"
      footer={<Button variant="ghost" onClick={onClose}>Close</Button>}
    >
      {control && (
        <div className="cw-history">
          <section className="cw-history-overview" aria-label="Control summary">
            <div className="cw-history-heading">
              <div>
                <span className="cw-history-eyebrow">{control.controlCode}</span>
                <h2 className="cw-history-name">{control.controlName}</h2>
              </div>
              <StatusPill status={control.currentStatus} />
            </div>
            <div className="cw-history-context">
              <span>{control.projectName}</span>
              <span>{control.assignedDeptName || "No department assigned"}</span>
              <span>{control.assignedUserName || "No collector assigned"}</span>
            </div>
            {control.disableReason && (
              <p className="cw-history-reason">
                <strong>Disabled reason</strong>
                <span>{control.disableReason}</span>
              </p>
            )}
          </section>

          {error && <div className="cw-error" role="alert">{error}</div>}
          {loading ? (
            <LoadingSpinner label="Loading history..." size="large" />
          ) : (
            <>
              <section className="cw-history-section" aria-labelledby="cw-evidence-title">
                <div className="cw-history-section-heading">
                  <div>
                    <span className="cw-history-eyebrow">Supporting documents</span>
                    <h3 id="cw-evidence-title" className="cw-section-title">Evidence</h3>
                  </div>
                  <span className="cw-history-count">{evidence.length}</span>
                </div>
                {evidence.length === 0 ? (
                  <p className="cw-history-empty">No evidence submitted yet.</p>
                ) : (
                  <ul className="cw-evidence-list">
                    {evidence.map((item) => (
                      <li className="cw-evidence-card" key={item.id}>
                        <span className="cw-evidence-icon" aria-hidden="true">PDF</span>
                        <div className="cw-evidence-details">
                          <button type="button" className="cw-link" onClick={() => openFile(item)}>
                            {item.fileName || "Evidence file"}
                          </button>
                          {item.description && <p>{item.description}</p>}
                          <small className="cw-muted">
                            {item.uploadedByUserName || "Unknown user"} · {formatDate(item.uploadedAt)}
                          </small>
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
              </section>

              <section className="cw-history-section" aria-labelledby="cw-timeline-title">
                <div className="cw-history-section-heading">
                  <div>
                    <span className="cw-history-eyebrow">Activity log</span>
                    <h3 id="cw-timeline-title" className="cw-section-title">Timeline</h3>
                  </div>
                  <span className="cw-history-count">{timeline.length}</span>
                </div>
                {timeline.length === 0 ? (
                  <p className="cw-history-empty">No transitions have been recorded yet.</p>
                ) : (
                  <ol className="cw-timeline">
                    {timeline.map((entry) => (
                      <li className="cw-timeline-item" key={entry.id}>
                        <span className="cw-timeline-marker" aria-hidden="true" />
                        <article className="cw-timeline-card">
                          <div className="cw-timeline-transition">
                            <StatusPill status={entry.fromStatus} />
                            <span className="cw-timeline-arrow" aria-hidden="true">→</span>
                            <StatusPill status={entry.toStatus} />
                          </div>
                          {entry.comment && <p className="cw-timeline-comment">{entry.comment}</p>}
                          <div className="cw-timeline-meta">
                            <span>{entry.changedByUserName || "Unknown user"}</span>
                            <time dateTime={entry.changedAt || undefined}>{formatDate(entry.changedAt)}</time>
                          </div>
                        </article>
                      </li>
                    ))}
                  </ol>
                )}
              </section>
            </>
          )}
        </div>
      )}
    </Drawer>
  )
}

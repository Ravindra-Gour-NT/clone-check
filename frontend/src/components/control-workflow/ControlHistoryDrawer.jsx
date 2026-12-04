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
      title={control ? `${control.controlCode} — History` : "History"}
      panelClassName="drawer-panel--wide"
      footer={<Button variant="ghost" onClick={onClose}>Close</Button>}
    >
      {control && (
        <div className="cw-history">
          <p className="cw-history-name">{control.controlName}</p>
          <p>
            <StatusPill status={control.currentStatus} />{" "}
            <span className="cw-muted">
              {control.projectName} · {control.assignedDeptName || "No department"} ·{" "}
              {control.assignedUserName || "No collector"}
            </span>
          </p>
          {control.disableReason && (
            <p className="cw-muted">Disabled because: {control.disableReason}</p>
          )}

          {error && <div className="cw-error" role="alert">{error}</div>}
          {loading ? (
            <LoadingSpinner label="Loading history..." size="large" />
          ) : (
            <>
              <h3 className="cw-section-title">Evidence ({evidence.length})</h3>
              {evidence.length === 0 ? (
                <p className="cw-muted">No evidence submitted yet.</p>
              ) : (
                <ul className="cw-list">
                  {evidence.map((item) => (
                    <li key={item.id}>
                      <button type="button" className="cw-link" onClick={() => openFile(item)}>
                        {item.fileName || "evidence.pdf"}
                      </button>
                      <div>{item.description}</div>
                      <small className="cw-muted">
                        {item.uploadedByUserName} · {formatDate(item.uploadedAt)}
                      </small>
                    </li>
                  ))}
                </ul>
              )}

              <h3 className="cw-section-title">Timeline</h3>
              {timeline.length === 0 ? (
                <p className="cw-muted">No transitions recorded yet.</p>
              ) : (
                <ol className="cw-timeline">
                  {timeline.map((entry) => (
                    <li key={entry.id}>
                      <div>
                        <StatusPill status={entry.fromStatus} /> → <StatusPill status={entry.toStatus} />
                      </div>
                      {entry.comment && <div>{entry.comment}</div>}
                      <small className="cw-muted">
                        {entry.changedByUserName} · {formatDate(entry.changedAt)}
                      </small>
                    </li>
                  ))}
                </ol>
              )}
            </>
          )}
        </div>
      )}
    </Drawer>
  )
}

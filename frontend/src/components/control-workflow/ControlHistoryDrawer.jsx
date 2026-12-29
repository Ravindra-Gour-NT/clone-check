import React, { useEffect, useState } from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import { Button } from "../button/Button.jsx"
import { FileViewerModal } from "../file-viewer/FileViewerModal.jsx"
import { workflowApi } from "../../service/workflowApi.js"
import { getApiErrorMessage } from "../../utils/apiError.js"
import { StatusPill } from "./StatusPill.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import iconEye from "../../assets/icons/eye.svg"
import "./control-workflow.css"

const formatDate = (value) => (value ? new Date(value).toLocaleString() : "—")

function fileBadgeInfo(fileName = "", contentType = "") {
  const lowerName = String(fileName).toLowerCase()
  const lowerType = String(contentType).toLowerCase()
  if (lowerType.includes("pdf") || lowerName.endsWith(".pdf")) {
    return { label: "PDF", modifier: "" }
  }
  if (lowerType.startsWith("image/") || /\.(png|jpe?g|gif|webp)$/.test(lowerName)) {
    const ext = lowerName.match(/\.(png|jpe?g|gif|webp)$/)?.[1]?.toUpperCase() || "IMG"
    return { label: ext === "JPEG" ? "JPG" : ext, modifier: "cw-evidence-icon--image" }
  }
  return { label: "FILE", modifier: "cw-evidence-icon--file" }
}

function timelineTone(toStatus = "") {
  if (["FINALIZED", "EXTERNAL_ACCEPTED", "INTERNAL_ACCEPTED", "DEPT_ACCEPTED"].includes(toStatus)) {
    return "good"
  }
  if (["INTERNAL_REJECTED", "EXTERNAL_REJECTED"].includes(toStatus)) {
    return "danger"
  }
  if (["SUBMITTED", "DEPT_REVIEW", "ORG_REVIEW", "EXTERNAL_REVIEW"].includes(toStatus)) {
    return "warn"
  }
  return "info"
}

/**
 * Read-only audit view of one project control: submitted evidence (with reusable
 * on-screen FileViewerModal) and the full status timeline (who moved it, when, and why).
 *
 * @param {object|null} control - ProjectControlDto; drawer is open when set
 * @param {() => void} onClose
 */
export function ControlHistoryDrawer({ control, onClose }) {
  const [timeline, setTimeline] = useState([])
  const [evidence, setEvidence] = useState([])
  const [activeTab, setActiveTab] = useState("all") // "all" | "evidence" | "timeline"
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState("")
  const [viewerState, setViewerState] = useState({
    open: false,
    fileName: "",
    contentType: "",
    subtitle: "",
    blobUrl: null,
    loading: false,
    error: "",
  })

  useEffect(() => {
    if (!control) return
    let cancelled = false
    setLoading(true)
    setError("")
    setActiveTab("all")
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

  const closeViewer = () => {
    setViewerState((prev) => {
      if (prev.blobUrl) URL.revokeObjectURL(prev.blobUrl)
      return { open: false, fileName: "", contentType: "", subtitle: "", blobUrl: null, loading: false, error: "" }
    })
  }

  const openFile = async (item) => {
    const typeLabel = item.evidenceType === "SUPPLEMENTARY"
      ? "Supplementary Evidence"
      : item.evidenceType === "PRIMARY"
        ? "Primary Evidence"
        : "Submitted Evidence"
    setViewerState({
      open: true,
      fileName: item.fileName || "Evidence file",
      contentType: item.contentType || "",
      subtitle: `${typeLabel} · ${control?.controlCode ?? ""}`,
      blobUrl: null,
      loading: true,
      error: "",
    })
    try {
      const blob = await workflowApi.getEvidenceFileBlob(control.projectId, control.id, item.id)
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
        error: getApiErrorMessage(err, "Could not open the evidence file"),
      }))
    }
  }

  const isFinalized = control?.currentStatus === "FINALIZED"
  const showEvidence = activeTab === "all" || activeTab === "evidence"
  const showTimeline = activeTab === "all" || activeTab === "timeline"
  const primaryEvidence = evidence.filter((item) => item.evidenceType === "PRIMARY")
  const supplementaryEvidence = evidence.filter((item) => item.evidenceType === "SUPPLEMENTARY")
  const otherEvidence = evidence.filter(
    (item) => item.evidenceType !== "PRIMARY" && item.evidenceType !== "SUPPLEMENTARY"
  )
  const evidenceGroups = [
    { key: "PRIMARY", title: "Primary Evidence", items: primaryEvidence },
    { key: "SUPPLEMENTARY", title: "Supplementary Evidence", items: supplementaryEvidence },
    { key: "OTHER", title: "Other Supporting Files", items: otherEvidence },
  ].filter((group) => group.items.length > 0)
  const hasRejectionInHistory = timeline.some((entry) =>
    ["INTERNAL_REJECTED", "EXTERNAL_REJECTED"].includes(entry.toStatus)
  )

  return (
    <>
      <Drawer
        open={Boolean(control)}
        onClose={onClose}
        title="Control history"
        panelClassName="drawer-panel--wide"
        footer={<Button variant="secondary" onClick={onClose}>Close</Button>}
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

            {isFinalized && (
              <div className="cw-history-locked-banner" role="status">
                This control is finalized and locked after external audit acceptance. Evidence and activity history are read-only.
              </div>
            )}

            {error && <div className="cw-error" role="alert">{error}</div>}

            {loading ? (
              <LoadingSpinner label="Loading history..." size="large" />
            ) : (
              <>
                <div className="cw-history-tabs" role="tablist" aria-label="Control history sections">
                  {[
                    { key: "all", label: "All" },
                    { key: "evidence", label: "Evidence", count: evidence.length },
                    { key: "timeline", label: "Timeline", count: timeline.length },
                  ].map((tab) => (
                    <button
                      key={tab.key}
                      type="button"
                      role="tab"
                      aria-selected={activeTab === tab.key}
                      className={`cw-history-tab ${activeTab === tab.key ? "is-active" : ""}`}
                      onClick={() => setActiveTab(tab.key)}
                    >
                      <span>{tab.label}</span>
                      {typeof tab.count === "number" && (
                        <span className="cw-tab-count">{tab.count}</span>
                      )}
                    </button>
                  ))}
                </div>

                {showEvidence && (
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
                      <>
                        {hasRejectionInHistory && evidence.length > 1 && (
                          <p className="cw-evidence-reupload-note">
                            Includes all submitted evidence versions, including files uploaded after rejection (newest first).
                          </p>
                        )}
                        <div className="cw-evidence-groups">
                          {evidenceGroups.map((group) => (
                            <div className="cw-evidence-group" key={group.key}>
                              <div className="cw-evidence-group-header">
                                <h4 className="cw-evidence-group-title">{group.title}</h4>
                                <span className="cw-history-count">{group.items.length}</span>
                              </div>
                              <ul className="cw-evidence-list">
                                {group.items.map((item, idx) => {
                                  const badge = fileBadgeInfo(item.fileName, item.contentType)
                                  const isPrimary = group.key === "PRIMARY"
                                  const isSupplementary = group.key === "SUPPLEMENTARY"
                                  return (
                                    <li className="cw-evidence-card" key={item.id}>
                                      <span className={`cw-evidence-icon ${badge.modifier}`} aria-hidden="true">
                                        {badge.label}
                                      </span>
                                      <div className="cw-evidence-card-row">
                                        <div className="cw-evidence-details">
                                          <div className="cw-evidence-title-row">
                                            <button type="button" className="cw-link" onClick={() => openFile(item)}>
                                              {item.fileName || "Evidence file"}
                                            </button>
                                            {idx === 0 && (
                                              <span className="cw-evidence-latest-pill">Latest</span>
                                            )}
                                            {(isPrimary || isSupplementary) && (
                                              <span
                                                className={`cw-evidence-type-pill ${
                                                  isPrimary
                                                    ? "cw-evidence-type-pill--primary"
                                                    : "cw-evidence-type-pill--supplementary"
                                                }`}
                                              >
                                                {isPrimary ? "Primary" : "Supplementary"}
                                              </span>
                                            )}
                                          </div>
                                          {item.description && <p>{item.description}</p>}
                                          <small className="cw-muted">
                                            {item.uploadedByUserName || "Unknown user"} · {formatDate(item.uploadedAt)}
                                          </small>
                                        </div>
                                        <Button
                                          variant="icon"
                                          icon={iconEye}
                                          aria-label={`View ${item.fileName || "evidence file"}`}
                                          title="View"
                                          onClick={() => openFile(item)}
                                        />
                                      </div>
                                    </li>
                                  )
                                })}
                              </ul>
                            </div>
                          ))}
                        </div>
                      </>
                    )}
                  </section>
                )}

                {showTimeline && (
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
                        {timeline.map((entry) => {
                          const tone = timelineTone(entry.toStatus)
                          return (
                            <li className="cw-timeline-item" key={entry.id}>
                              <span
                                className={`cw-timeline-marker cw-timeline-marker--${tone}`}
                                aria-hidden="true"
                              />
                              <article className="cw-timeline-card">
                                <div className="cw-timeline-transition">
                                  {entry.fromStatus && (
                                    <>
                                      <StatusPill status={entry.fromStatus} />
                                      <span className="cw-timeline-arrow" aria-hidden="true">→</span>
                                    </>
                                  )}
                                  <StatusPill status={entry.toStatus} />
                                </div>
                                {entry.comment && (
                                  <p
                                    className={`cw-timeline-comment-box ${
                                      tone === "danger" ? "cw-timeline-comment-box--danger" : ""
                                    }`}
                                  >
                                    {entry.comment}
                                  </p>
                                )}
                                <div className="cw-timeline-meta">
                                  <span>{entry.changedByUserName || "Unknown user"}</span>
                                  <time dateTime={entry.changedAt || undefined}>{formatDate(entry.changedAt)}</time>
                                </div>
                              </article>
                            </li>
                          )
                        })}
                      </ol>
                    )}
                  </section>
                )}
              </>
            )}
          </div>
        )}
      </Drawer>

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

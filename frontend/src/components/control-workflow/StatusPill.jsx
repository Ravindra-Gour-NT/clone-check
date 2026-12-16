import React from "react"
import "./control-workflow.css"

/** Human labels for ProjectControlStatus (backend FSM). */
export const STATUS_LABELS = {
  ALLOCATED_DEPT: "Allocated to dept",
  ALLOCATED_COLLECTOR: "Collector assigned",
  IN_PROGRESS: "In progress",
  SELF_REVIEW: "Self review",
  SUBMITTED: "Submitted",
  DEPT_REVIEW: "Dept review",
  DEPT_ACCEPTED: "Dept accepted - waiting for other departments",
  ORG_REVIEW: "Org review",
  INTERNAL_ACCEPTED: "Internally accepted",
  INTERNAL_REJECTED: "Internally rejected",
  EXTERNAL_REVIEW: "External review",
  EXTERNAL_ACCEPTED: "Externally accepted",
  EXTERNAL_REJECTED: "Externally rejected",
  FINALIZED: "Finalized",
  DISABLED: "Disabled",
}

const TONE = {
  ALLOCATED_DEPT: "neutral",
  ALLOCATED_COLLECTOR: "neutral",
  IN_PROGRESS: "info",
  SELF_REVIEW: "info",
  SUBMITTED: "warn",
  DEPT_REVIEW: "warn",
  DEPT_ACCEPTED: "good",
  ORG_REVIEW: "warn",
  INTERNAL_ACCEPTED: "good",
  EXTERNAL_REVIEW: "warn",
  EXTERNAL_ACCEPTED: "good",
  FINALIZED: "good",
  DISABLED: "muted",
}

export function StatusPill({ status }) {
  return (
    <span className={`cw-pill cw-pill--${TONE[status] ?? "neutral"}`}>
      {STATUS_LABELS[status] ?? status ?? "—"}
    </span>
  )
}

import React from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import "./control-details-drawer.css"

function formatStatus(status) {
  return status ? status.replaceAll("_", " ") : null
}

export function ControlDetailsDrawer({ control, onClose, projectName }) {
  if (!control) return null

  const controlCode = control.controlCode ?? control.controlId ?? "—"
  const title = control.title ?? control.controlName ?? control.controlStatement ?? controlCode
  const description =
    control.controlDescription ||
    control.controlDefinition ||
    "No additional description is available."
  const scopeStatus = control.isDisabled != null
    ? (control.isDisabled ? "Disabled" : "Enabled")
    : control.isActive != null
      ? (control.isActive ? "Enabled" : "Disabled")
      : null
  const details = [
    ["Project", projectName ?? control.projectName],
    ["Framework", control.framework],
    ["Category", control.category],
    ["Policy", control.policyName],
    ["Department", control.assignedDeptName],
    ["Workflow status", formatStatus(control.currentStatus)],
    ["Scope status", scopeStatus],
    ["Priority", control.priority],
    ["Due date", control.dueDate],
  ].filter(([, value]) => value != null && value !== "")

  return (
    <Drawer open onClose={onClose} title="Control Details">
      <div className="control-details">
        <div className="control-details__heading">
          <span className="control-details__code">{controlCode}</span>
          <h3>{title}</h3>
        </div>
        <p className="control-details__description">{description}</p>
        {details.length > 0 && (
          <dl className="control-details__list">
            {details.map(([label, value]) => (
              <div key={label}>
                <dt>{label}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
        )}
      </div>
    </Drawer>
  )
}

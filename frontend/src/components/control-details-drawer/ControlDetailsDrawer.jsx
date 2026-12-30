import React from "react"
import { Drawer } from "../drawer/Drawer.jsx"
import "./control-details-drawer.css"

function formatStatus(status) {
  return status ? status.replaceAll("_", " ") : null
}

export function ControlDetailsDrawer({ control, instances, onClose, projectName }) {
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

  const deptInstances = Array.isArray(instances)
    ? instances.filter((inst) => inst && inst.assignedDeptName)
    : []
  const isMultiDept = deptInstances.length > 1

  const details = [
    ["Project", projectName ?? control.projectName],
    ["Framework", control.framework],
    ["Category", control.category],
    ["Policy", control.policyName],
    ...(!isMultiDept
      ? [
          ["Department", deptInstances[0]?.assignedDeptName ?? control.assignedDeptName],
          ["Workflow status", formatStatus(deptInstances[0]?.currentStatus ?? control.currentStatus)],
        ]
      : []),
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
        {isMultiDept && (
          <div className="control-details__depts">
            <div className="control-details__depts-title">
              Assigned Departments ({deptInstances.length})
            </div>
            <div className="control-details__dept-list">
              {deptInstances.map((inst) => {
                const status = formatStatus(inst.currentStatus) ?? "—"
                const isFinalized = inst.currentStatus === "FINALIZED"
                const isEnabled = inst.isDisabled !== true && inst.isActive !== false
                return (
                  <div key={inst.id ?? inst.assignedDeptName} className="control-details__dept-row">
                    <div className="control-details__dept-name">
                      <span>{inst.assignedDeptName}</span>
                      {!isEnabled && (
                        <span className="control-details__dept-disabled">Disabled</span>
                      )}
                    </div>
                    <span
                      className={`control-details__status-pill ${isFinalized ? "is-finalized" : ""}`}
                    >
                      {status}
                    </span>
                  </div>
                )
              })}
            </div>
          </div>
        )}
      </div>
    </Drawer>
  )
}

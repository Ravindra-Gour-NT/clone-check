import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

/**
 * MVP2 project-control APIs: scoping (Org Admin) and the FSM workflow
 * (Dept Head, Evidence Collector, internal and external reviewers).
 * `controlId` is always the project-control id (ProjectControlDto.id).
 */
const data = (res) => res.data?.data
const invalidateProjectControls = (projectId) =>
  invalidatePrefix(`project-controls_${projectId}_`)

const controlPath = (projectId, controlId) => `/api/v1/projects/${projectId}/controls/${controlId}`

// ── Scoping ────────────────────────────────────────────────────────────────
export const scopingApi = {
  /** Paged list of a project's controls. */
  getProjectControls: async (projectId, {
    includeDisabled = true,
    status,
    deptId,
    page = 0,
    size = 100,
  } = {}) => getCached(
    `project-controls_${projectId}_disabled:${includeDisabled}_status:${status ?? ""}_dept:${deptId ?? ""}_page:${page}_size:${size}`,
    async () => data(await api.get(`/api/v1/projects/${projectId}/controls`, {
      params: { includeDisabled, status: status || undefined, deptId: deptId || undefined, page, size },
    })),
    15_000,
  ),

  /** reason: 10–1000 characters (audit justification). */
  disableControl: async (projectId, controlId, reason) => {
    const result = data(await api.patch(`${controlPath(projectId, controlId)}/disable`, { reason }))
    invalidateProjectControls(projectId)
    return result
  },

  enableControl: async (projectId, controlId, comment) => {
    const result = data(await api.patch(`${controlPath(projectId, controlId)}/enable`, null, {
      params: comment ? { comment } : undefined,
    }))
    invalidateProjectControls(projectId)
    return result
  },

  addSupplementalControl: async (projectId, { controlLibraryId, departmentId, departmentIds, dueDate, priority }) => {
    const result = data(await api.post(`/api/v1/projects/${projectId}/controls/supplemental`, {
      controlLibraryId,
      departmentId: departmentId || null,
      departmentIds: Array.isArray(departmentIds) && departmentIds.length ? departmentIds : null,
      dueDate: dueDate || null,
      priority: priority || undefined,
    }))
    invalidateProjectControls(projectId)
    return result
  },

  syncControlDepartments: async (projectId, controlLibraryId, departmentIds) => {
    const result = data(await api.put(
      `/api/v1/projects/${projectId}/controls/library/${controlLibraryId}/departments`,
      { departmentIds }
    ))
    invalidateProjectControls(projectId)
    return result
  },

  listLibraryControls: async (framework) =>
    data(await api.get("/api/v1/controls-library", {
      params: framework ? { framework } : undefined,
    })) ?? [],

  assignDepartment: async (projectId, { projectControlIds, departmentId, departmentIds, dueDate }) => {
    const result = data(await api.post(`/api/v1/projects/${projectId}/controls/assign-departments`, {
      projectControlIds,
      departmentId: departmentId || null,
      departmentIds: Array.isArray(departmentIds) && departmentIds.length ? departmentIds : null,
      dueDate: dueDate || null,
    }))
    invalidateProjectControls(projectId)
    return result
  },
}

// ── Workflow (FSM) ─────────────────────────────────────────────────────────
const transition = async (projectId, controlId, action, comment) =>
  data(await api.post(`${controlPath(projectId, controlId)}/${action}`, comment ? { comment } : {}))

export const workflowApi = {
  /** stage: ASSIGNMENT | DEPT_REVIEW | ORG_REVIEW | EXTERNAL_REVIEW. organizationId only for Portal Admin. */
  getQueue: async (stage, organizationId) =>
    data(await api.get("/api/v1/workflow/queue", {
      params: { stage, organizationId: organizationId || undefined },
    })) ?? [],

  /** Returns { [stageKey]: count } for every queue stage the caller can access. */
  getQueueCounts: async (organizationId) =>
    data(await api.get("/api/v1/workflow/queue/counts", {
      params: { organizationId: organizationId || undefined },
    })) ?? {},

  getMyTasks: async () => data(await api.get("/api/v1/tasks/my")) ?? [],

  assignCollector: async (projectId, controlId, { collectorUserId, dueDate, comment }) =>
    data(await api.post(`${controlPath(projectId, controlId)}/assign-collector`, {
      collectorUserId,
      dueDate: dueDate || null,
      comment: comment || null,
    })),

  startProgress: (projectId, controlId, comment) => transition(projectId, controlId, "start-progress", comment),
  selfReview: (projectId, controlId, comment) => transition(projectId, controlId, "self-review", comment),

  /** Upload a PDF/JPG/PNG draft (max 5 MB) to a primary or supplementary evidence point. */
  uploadEvidence: async (projectId, controlId, evidencePointId, file, comment, onUploadProgress) => {
    const form = new FormData()
    form.append("file", file)
    form.append("evidencePointId", evidencePointId)
    form.append("comment", comment)
    const result = data(await api.post(`${controlPath(projectId, controlId)}/evidence/upload`, form, {
      headers: { "Content-Type": "multipart/form-data" },
      onUploadProgress,
    }))
    invalidateProjectControls(projectId)
    return result
  },

  /** Import a file selected via Google Drive Picker into the collector's draft evidence. */
  importDriveEvidence: async (projectId, controlId, { evidencePointId, fileId, accessToken, comment }) => {
    const result = data(await api.post(`${controlPath(projectId, controlId)}/evidence/import-drive`, {
      evidencePointId,
      fileId,
      accessToken,
      comment,
    }))
    invalidateProjectControls(projectId)
    return result
  },

  /** Delete a draft evidence file uploaded by the assigned collector before submission. */
  deleteEvidence: async (projectId, controlId, evidenceId) => {
    const result = data(await api.delete(`${controlPath(projectId, controlId)}/evidence/${evidenceId}`))
    invalidateProjectControls(projectId)
    return result
  },

  /** Confirm all reviewed evidence drafts and submit them for review. */
  submitEvidence: async (projectId, controlId, { comment } = {}) => {
    const result = data(await api.post(`${controlPath(projectId, controlId)}/submit-evidence`, {
      comment: comment || null,
    }))
    invalidateProjectControls(projectId)
    return result
  },

  deptAccept: (projectId, controlId, comment) => transition(projectId, controlId, "dept-review/accept", comment),
  /** comment is required */
  deptReject: (projectId, controlId, comment) => transition(projectId, controlId, "dept-review/reject", comment),
  orgAccept: (projectId, controlId, comment) => transition(projectId, controlId, "org-review/accept", comment),
  /** comment is required */
  orgReject: (projectId, controlId, comment) => transition(projectId, controlId, "org-review/reject", comment),
  externalStart: (projectId, controlId, comment) => transition(projectId, controlId, "external-review/start", comment),
  externalAccept: (projectId, controlId, comment) => transition(projectId, controlId, "external-review/accept", comment),
  /** comment is required */
  externalGap: (projectId, controlId, comment) => transition(projectId, controlId, "external-review/gap", comment),

  getTimeline: async (projectId, controlId) => data(await api.get(`${controlPath(projectId, controlId)}/timeline`)) ?? [],
  getEvidence: async (projectId, controlId) => data(await api.get(`${controlPath(projectId, controlId)}/evidence`)) ?? [],
  getEvidencePoints: async (projectId, controlId) =>
    data(await api.get(`${controlPath(projectId, controlId)}/evidence/points`)) ?? [],

  getEvidenceFileBlob: async (projectId, controlId, evidenceId) => {
    const res = await api.get(`${controlPath(projectId, controlId)}/evidence/${evidenceId}/file`, {
      responseType: "blob",
    })
    return res.data
  },

  /** Opens an evidence file in a new tab (fetched with the auth header, so a plain link would not work). */
  openEvidenceFile: async (projectId, controlId, evidenceId) => {
    const blob = await workflowApi.getEvidenceFileBlob(projectId, controlId, evidenceId)
    const url = URL.createObjectURL(blob)
    window.open(url, "_blank", "noopener")
    setTimeout(() => URL.revokeObjectURL(url), 60_000)
  },
}

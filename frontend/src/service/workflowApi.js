import api from "./service.js"

export const workflowApi = {
  assignCollector: async (projectId, controlId, payload) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/assign-collector`,
      payload
    )
    return res.data?.data
  },

  startProgress: async (projectId, controlId, comment) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/start-progress`,
      comment ? { comment } : {}
    )
    return res.data?.data
  },

  moveToSelfReview: async (projectId, controlId, comment) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/self-review`,
      comment ? { comment } : {}
    )
    return res.data?.data
  },

  submitEvidence: async (projectId, controlId, payload) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/submit-evidence`,
      payload
    )
    return res.data?.data
  },

  acceptDeptReview: async (projectId, controlId, comment) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/dept-review/accept`,
      comment ? { comment } : {}
    )
    return res.data?.data
  },

  rejectDeptReview: async (projectId, controlId, comment) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/dept-review/reject`,
      { comment }
    )
    return res.data?.data
  },

  acceptExternalReview: async (projectId, controlId, comment) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/external-review/accept`,
      comment ? { comment } : {}
    )
    return res.data?.data
  },

  gapExternalReview: async (projectId, controlId, comment) => {
    const res = await api.post(
      `/api/v1/projects/${projectId}/controls/${controlId}/external-review/gap`,
      { comment }
    )
    return res.data?.data
  },

  getMyTasks: async () => {
    const res = await api.get("/api/v1/tasks/my")
    return res.data?.data ?? []
  },

  getControlTimeline: async (projectId, controlId) => {
    const res = await api.get(`/api/v1/projects/${projectId}/controls/${controlId}/timeline`)
    return res.data?.data ?? []
  },

  getControlEvidence: async (projectId, controlId) => {
    const res = await api.get(`/api/v1/projects/${projectId}/controls/${controlId}/evidence`)
    return res.data?.data ?? []
  },
}

import api from "./service.js"

export const projectScopingApi = {
  getProjectControls: async (projectId, params = {}) => {
    const res = await api.get(`/api/v1/projects/${projectId}/controls`, { params })
    return res.data?.data
  },

  disableControl: async (projectId, controlId, reason) => {
    const res = await api.patch(`/api/v1/projects/${projectId}/controls/${controlId}/disable`, {
      reason,
    })
    return res.data?.data
  },

  enableControl: async (projectId, controlId, comment) => {
    const res = await api.patch(
      `/api/v1/projects/${projectId}/controls/${controlId}/enable`,
      null,
      { params: comment ? { comment } : undefined }
    )
    return res.data?.data
  },

  addSupplementalControl: async (projectId, payload) => {
    const res = await api.post(`/api/v1/projects/${projectId}/controls/supplemental`, payload)
    return res.data?.data
  },

  bulkAssignDepartments: async (projectId, payload) => {
    const res = await api.post(`/api/v1/projects/${projectId}/controls/assign-departments`, payload)
    return res.data?.data
  },
}

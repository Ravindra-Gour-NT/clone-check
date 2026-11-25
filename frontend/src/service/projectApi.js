import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

export const projectApi = {
  allotProject: async (orgId, payload) => {
    invalidatePrefix(`projects_${orgId}`)
    const res = await api.post(`/api/v1/organizations/${orgId}/projects/allot`, payload)
    return res.data?.data
  },

  createCustomProject: async (orgId, payload) => {
    invalidatePrefix(`projects_${orgId}`)
    const res = await api.post(`/api/v1/organizations/${orgId}/projects/custom`, payload)
    return res.data?.data
  },

  getOrgProjects: async (orgId, { page = 0, size = 20 } = {}) => {
    const key = `projects_${orgId}_p${page}_s${size}`
    return getCached(key, async () => {
      const res = await api.get(`/api/v1/organizations/${orgId}/projects`, {
        params: { page, size },
      })
      return res.data?.data
    })
  },

  getProjectById: async (orgId, projectId) => {
    const res = await api.get(`/api/v1/organizations/${orgId}/projects/${projectId}`)
    return res.data?.data
  },

  updateProject: async (orgId, projectId, payload) => {
    invalidatePrefix(`projects_${orgId}`)
    const res = await api.put(`/api/v1/organizations/${orgId}/projects/${projectId}`, payload)
    return res.data?.data
  },

  archiveProject: async (orgId, projectId) => {
    invalidatePrefix(`projects_${orgId}`)
    const res = await api.delete(`/api/v1/organizations/${orgId}/projects/${projectId}`)
    return res.data
  },
}

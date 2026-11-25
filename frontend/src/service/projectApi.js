import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

// MVP2 Org-scoped Project Allocation & Custom Projects API (BE-1 / FE-1)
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

// Legacy /api/projects CRUD used by ProjectsContent.jsx (PR #31)
export async function getProjects({ page = 0, size = 20, organizationId } = {}) {
  const { data } = await api.get("/api/projects", {
    params: {
      page,
      size,
      ...(organizationId == null ? {} : { organizationId }),
    },
  })
  return data
}

export async function getProject(id) {
  const { data } = await api.get(`/api/projects/${id}`)
  return data
}

export async function createProject(project) {
  const { data } = await api.post("/api/projects", project)
  return data
}

export async function updateProject(id, { name, status }) {
  const { data } = await api.put(`/api/projects/${id}`, { name, status })
  return data
}

export async function deleteProject(id) {
  await api.delete(`/api/projects/${id}`)
}

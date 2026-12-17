import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

// MVP2 Org-scoped Project Allocation & Custom Projects API (BE-1 / FE-1)
export const projectApi = {
  allotProject: async (orgId, payload) => {
    invalidatePrefix("projects")
    const res = await api.post(`/api/v1/organizations/${orgId}/projects/allot`, payload)
    return res.data?.data
  },

  createCustomProject: async (orgId, payload) => {
    invalidatePrefix("projects")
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
    invalidatePrefix("projects")
    const res = await api.put(`/api/v1/organizations/${orgId}/projects/${projectId}`, payload)
    return res.data?.data
  },

  archiveProject: async (orgId, projectId) => {
    invalidatePrefix("projects")
    const res = await api.delete(`/api/v1/organizations/${orgId}/projects/${projectId}`)
    return res.data
  },
}

// Cross-organization project list for the Projects page (read-only).
// Create/update/archive go through projectApi (org-scoped v1) so templates are deep-cloned
// and nothing is hard-deleted.
export async function getProjects({
  page = 0,
  size = 20,
  organizationId,
  search = "",
  status = "ACTIVE",
} = {}) {
  const normalizedSearch = search.trim()
  const key = `projects_all_p${page}_s${size}_o${organizationId ?? "all"}_f${status}_q${encodeURIComponent(normalizedSearch)}`
  return getCached(key, async () => {
    const { data } = await api.get("/api/projects", {
      params: {
        page,
        size,
        status,
        ...(normalizedSearch ? { search: normalizedSearch } : {}),
        ...(organizationId == null ? {} : { organizationId }),
      },
    })
    return data
  })
}

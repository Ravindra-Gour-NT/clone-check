import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_PROJECTS = "projects:org:"

/**
 * Allot a global project template to an organization (Portal Admin).
 * Deep-clones all template controls into project_controls.
 *
 * @param {number|string} organizationId
 * @param {{ templateId: number, title: string, description?: string, targetFramework: string }} payload
 */
export const allotProject = async (organizationId, payload) => {
  const res = await api.post(`/api/v1/organizations/${organizationId}/projects/allot`, payload)
  invalidatePrefix(`${CACHE_KEY_PROJECTS}${organizationId}`)
  return res.data?.data ?? res.data
}

/**
 * Create a custom organization project from scratch (Org Admin / Portal Admin).
 *
 * @param {number|string} organizationId
 * @param {{ title: string, description?: string, targetFramework: string }} payload
 */
export const createCustomProject = async (organizationId, payload) => {
  const res = await api.post(`/api/v1/organizations/${organizationId}/projects/custom`, payload)
  invalidatePrefix(`${CACHE_KEY_PROJECTS}${organizationId}`)
  return res.data?.data ?? res.data
}

/**
 * Fetch all projects for a specific organization.
 *
 * @param {number|string} organizationId
 */
export const getOrganizationProjects = async (organizationId) => {
  const key = `${CACHE_KEY_PROJECTS}${organizationId}`
  return getCached(key, async () => {
    const res = await api.get(`/api/v1/organizations/${organizationId}/projects`)
    return res.data?.data ?? res.data
  })
}

/**
 * Fetch a single project by ID within an organization.
 *
 * @param {number|string} organizationId
 * @param {number|string} projectId
 */
export const getProjectById = async (organizationId, projectId) => {
  const res = await api.get(`/api/v1/organizations/${organizationId}/projects/${projectId}`)
  return res.data?.data ?? res.data
}

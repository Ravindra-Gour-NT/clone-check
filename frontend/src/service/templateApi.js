import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_TEMPLATES = "templates"
const CACHE_KEY_TEMPLATE = "template:item:"

/**
 * Fetch all project templates (cached 2 min).
 * @param {{ framework?: string, activeOnly?: boolean }} params
 */
export const getTemplates = async (params = {}) => {
  const key = `${CACHE_KEY_TEMPLATES}:${JSON.stringify(params)}`
  return getCached(key, async () => {
    const res = await api.get("/api/v1/templates", { params })
    return res.data?.data ?? res.data
  })
}

/**
 * Fetch template detail by ID including controls.
 * @param {number} id
 */
export const getTemplateById = async (id) => {
  return getCached(`${CACHE_KEY_TEMPLATE}${id}`, async () => {
    const res = await api.get(`/api/v1/templates/${id}`)
    return res.data?.data ?? res.data
  })
}

/**
 * Create a new project template.
 * @param {{ name: string, framework: string, version?: string, description?: string, controlLibraryIds?: number[] }} data
 */
export const createTemplate = async (data) => {
  const res = await api.post("/api/v1/templates", data)
  invalidatePrefix(CACHE_KEY_TEMPLATES)
  invalidatePrefix(CACHE_KEY_TEMPLATE)
  return res.data?.data ?? res.data
}

/**
 * Update an existing project template.
 * @param {number} id
 * @param {Object} data
 */
export const updateTemplate = async (id, data) => {
  const res = await api.put(`/api/v1/templates/${id}`, data)
  invalidatePrefix(CACHE_KEY_TEMPLATES)
  invalidatePrefix(CACHE_KEY_TEMPLATE)
  return res.data?.data ?? res.data
}

/**
 * Toggle active status of a template.
 * @param {number} id
 */
export const toggleTemplateStatus = async (id) => {
  const res = await api.patch(`/api/v1/templates/${id}/status`)
  invalidatePrefix(CACHE_KEY_TEMPLATES)
  invalidatePrefix(CACHE_KEY_TEMPLATE)
  return res.data?.data ?? res.data
}

/**
 * Soft delete / deactivate template.
 * @param {number} id
 * @param {string} [reason]
 */
export const deleteTemplate = async (id, reason = "") => {
  const res = await api.delete(`/api/v1/templates/${id}`, { params: { reason } })
  invalidatePrefix(CACHE_KEY_TEMPLATES)
  invalidatePrefix(CACHE_KEY_TEMPLATE)
  return res.data?.data ?? res.data
}

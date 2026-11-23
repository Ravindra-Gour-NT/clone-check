import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_TEMPLATES = "project-templates"
const CACHE_KEY_TEMPLATE = "project-template:"

/** Fetch all project templates (cached 2 min). */
export const getAllProjectTemplates = async () => {
  return getCached(CACHE_KEY_TEMPLATES, async () => {
    const res = await api.get("/api/project-templates")
    return res.data
  })
}

/** Fetch a single project template by ID (cached 2 min). */
export const getProjectTemplateById = async (id) => {
  return getCached(`${CACHE_KEY_TEMPLATE}${id}`, async () => {
    const res = await api.get(`/api/project-templates/${id}`)
    return res.data
  })
}

/** Fetch the controls belonging to a project template. */
export const getProjectTemplateControls = async (id) => {
  const res = await api.get(`/api/project-templates/${id}/controls`)
  return res.data
}

/**
 * Create a new project template.
 * @param {{ name: string, description?: string, framework: string, version?: string, reason?: string, controlIds?: number[] }} data
 */
export const createProjectTemplate = async (data) => {
  const res = await api.post("/api/project-templates", data)
  invalidatePrefix(CACHE_KEY_TEMPLATES)
  invalidatePrefix(CACHE_KEY_TEMPLATE)
  return res.data
}

/**
 * Update an existing project template.
 * @param {number} id
 * @param {{ name: string, description?: string, framework: string, version?: string, reason?: string, controlIds?: number[] }} data
 */
export const updateProjectTemplate = async (id, data) => {
  const res = await api.put(`/api/project-templates/${id}`, data)
  invalidatePrefix(CACHE_KEY_TEMPLATES)
  invalidatePrefix(CACHE_KEY_TEMPLATE)
  return res.data
}

/** Toggle a project template's active status. */
export const toggleProjectTemplateStatus = async (id) => {
  const res = await api.patch(`/api/project-templates/${id}/status`)
  invalidatePrefix(CACHE_KEY_TEMPLATES)
  invalidatePrefix(CACHE_KEY_TEMPLATE)
  return res.data
}

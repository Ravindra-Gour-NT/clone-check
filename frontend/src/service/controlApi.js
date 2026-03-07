import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_CONTROLS = "controls"
const CACHE_KEY_CONTROL = "control:"

/**
 * Fetch all controls with optional filters (cached 2 min).
 * @param {{ policyId?: number, familyId?: number, criteriaId?: number, status?: string, isActive?: boolean }} params
 */
export const getControls = async (params = {}) => {
  const key = `${CACHE_KEY_CONTROLS}:${JSON.stringify(params)}`
  return getCached(key, async () => {
    const res = await api.get("/api/controls", { params })
    return res.data
  })
}

/** Fetch a single control by id (cached 2 min) */
export const getControlById = async (id) => {
  return getCached(`${CACHE_KEY_CONTROL}${id}`, async () => {
    const res = await api.get(`/api/controls/${id}`)
    return res.data
  })
}

/**
 * Create a new control.
 * @param {{
 *   controlCode: string,
 *   controlStatement: string,
 *   controlObjective?: string,
 *   controlDefinition?: string,
 *   controlPurpose?: string,
 *   keyComponents?: string,
 *   implementation?: string,
 *   evidenceExamples?: string,
 *   faq?: string,
 *   relationshipToOtherControls?: string,
 *   checklist?: string,
 *   pitfalls?: string,
 *   policyId?: number | null,
 *   trustServicesCriteriaId?: number | null,
 *   controlFamilyId: number,
 *   isActive?: boolean
 * }} data
 */
export const createControl = async (data) => {
  const res = await api.post("/api/controls", data)
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
  return res.data
}

/**
 * Update an existing control.
 * @param {number} id
 * @param {Object} data - same shape as create (without controlCode if backend doesn't allow change)
 */
export const updateControl = async (id, data) => {
  const res = await api.put(`/api/controls/${id}`, data)
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
  return res.data
}

/** Delete a control */
export const deleteControl = async (id) => {
  await api.delete(`/api/controls/${id}`)
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
}

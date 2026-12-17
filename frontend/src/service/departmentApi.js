
import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const BASE_URL = "/api/v1/departments"
const CACHE_PREFIX = "departments"

/**
 * Unwraps API responses that may be returned directly
 * or inside a common { data: ... } response envelope.
 */
function unwrapResponse(payload) {
  if (
    payload &&
    typeof payload === "object" &&
    "data" in payload
  ) {
    return payload.data
  }

  return payload
}

/**
 * Normalizes list responses.
 * Supports a direct array and common paginated response shapes.
 */
function normalizeList(payload) {
  const value = unwrapResponse(payload)

  if (Array.isArray(value)) {
    return value
  }

  if (Array.isArray(value?.content)) {
    return value.content
  }

  if (Array.isArray(value?.items)) {
    return value.items
  }

  return []
}

// Shared error-message reader (kept exported here for existing imports)
export { getApiErrorMessage } from "../utils/apiError.js"

/**
 * Fetch all departments visible to the authenticated user.
 */
export async function getDepartments() {
  return getCached(`${CACHE_PREFIX}_all`, async () => {
    const { data } = await api.get(BASE_URL)
    return normalizeList(data)
  })
}

/**
 * Fetch active departments headed by the authenticated Department Head.
 */
export async function getManagedDepartments() {
  return getCached(`${CACHE_PREFIX}_managed`, async () => {
    const { data } = await api.get(`${BASE_URL}/managed`)
    return normalizeList(data)
  })
}

/**
 * Fetch one department by ID.
 */
export async function getDepartmentById(id) {
  return getCached(`${CACHE_PREFIX}_id:${id}`, async () => {
    const { data } = await api.get(
      `${BASE_URL}/${encodeURIComponent(id)}`
    )
    return unwrapResponse(data)
  })
}

/**
 * Create a department.
 *
 * Portal Admin:
 * Creates a global department.
 *
 * Org Admin:
 * Creates an organization-specific department.
 *
 * The backend determines the organization from
 * the authenticated user.
 */
export async function createDepartment(payload) {
  invalidatePrefix(CACHE_PREFIX)
  const { data } = await api.post(BASE_URL, {
    name: payload.name.trim(),
  })

  return unwrapResponse(data)
}

/**
 * Rename a department.
 */
export async function renameDepartment(id, payload) {
  invalidatePrefix(CACHE_PREFIX)
  const { data } = await api.patch(
    `${BASE_URL}/${encodeURIComponent(id)}`,
    {
      name: payload.name.trim(),
    }
  )

  return unwrapResponse(data)
}

/**
 * Activate or deactivate an organization department assignment.
 */
export async function updateDepartmentStatus(
  id,
  isActive
) {
  invalidatePrefix(CACHE_PREFIX)
  const { data } = await api.patch(
    `${BASE_URL}/${encodeURIComponent(id)}/status`,
    {
      isActive,
    }
  )

  return unwrapResponse(data)
}

/**
 * DELETE is intentionally not implemented.
 *
 * The supplied DepartmentController does not currently
 * expose a DELETE endpoint.
 *
 * Add this function only after implementing a safe
 * backend deletion contract.
 */
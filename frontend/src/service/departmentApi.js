
import api from "./service.js"

const BASE_URL = "/api/v1/departments"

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

/**
 * Converts backend and network errors into readable messages.
 */
export function getApiErrorMessage(
  error,
  fallback = "Something went wrong. Please try again."
) {
  const body = error?.response?.data

  if (typeof body === "string" && body.trim()) {
    return body
  }

  return (
    body?.message ||
    body?.detail ||
    body?.error ||
    error?.message ||
    fallback
  )
}

/**
 * Fetch all departments visible to the authenticated user.
 */
export async function getDepartments() {
  const { data } = await api.get(BASE_URL)

  return normalizeList(data)
}

/**
 * Fetch one department by ID.
 */
export async function getDepartmentById(id) {
  const { data } = await api.get(
    `${BASE_URL}/${encodeURIComponent(id)}`
  )

  return unwrapResponse(data)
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
  const { data } = await api.post(BASE_URL, {
    name: payload.name.trim(),
  })

  return unwrapResponse(data)
}

/**
 * Rename a department.
 */
export async function renameDepartment(id, payload) {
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
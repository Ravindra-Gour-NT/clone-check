import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_USERS = "org-users"

/**
 * Fetch all users for an organization (paginated, with optional search).
 * @param {number} orgId
 * @param {{ page?: number, size?: number, search?: string }} params
 * @returns {Promise<{ content: Array, totalElements: number, totalPages: number, number: number }>}
 */
export const getOrganizationUsers = async (orgId, params = {}) => {
  const queryParams = { size: 10, ...params }
  const key = `${CACHE_KEY_USERS}:${orgId}:${JSON.stringify(queryParams)}`
  return getCached(key, async () => {
    const res = await api.get(`/api/v1/organizations/${orgId}/users`, { params: queryParams })
    return res.data
  })
}

/**
 * Fetch all departments for an organization.
 * @param {number} orgId
 * @returns {Promise<Array<{ id: number, name: string }>>}
 */
export const getOrganizationDepartments = async (orgId) => {
  const key = `org-departments:${orgId}`
  return getCached(key, async () => {
    const res = await api.get(`/api/v1/organizations/${orgId}/departments`)
    return res.data
  })
}

/**
 * Onboard (create) a new user in the organization.
 * @param {number} orgId
 * @param {{ email: string, firstName: string, lastName: string, roleName: string, departmentId?: number }} data
 */
export const onboardUser = async (orgId, data) => {
  const res = await api.post(`/api/v1/organizations/${orgId}/users`, data)
  invalidatePrefix(CACHE_KEY_USERS)
  return res.data
}

/**
 * Toggle user active/inactive status.
 * @param {number} orgId
 * @param {number} userId
 * @param {"ACTIVE" | "INACTIVE"} status
 */
export const updateUserStatus = async (orgId, userId, status) => {
  const res = await api.patch(`/api/v1/organizations/${orgId}/users/${userId}/status`, { status })
  invalidatePrefix(CACHE_KEY_USERS)
  return res.data
}

/**
 * Assign a role (and optional department) to a user.
 * @param {number} orgId
 * @param {number} userId
 * @param {{ roleName: string, departmentId?: number[] }} data
 */
export const assignUserRole = async (orgId, userId, data) => {
  const res = await api.patch(`/api/v1/organizations/${orgId}/users/${userId}/role`, data)
  invalidatePrefix(CACHE_KEY_USERS)
  return res.data
}

/**
 * Update existing user details (name, email, role, status).
 * @param {number} orgId
 * @param {number} userId
 * @param {{ firstName: string, lastName: string, email: string, roleName?: string, status?: string, departmentId?: number }} data
 */
export const updateUserDetails = async (orgId, userId, data) => {
  const res = await api.put(`/api/v1/organizations/${orgId}/users/${userId}`, data)
  invalidatePrefix(CACHE_KEY_USERS)
  return res.data
}

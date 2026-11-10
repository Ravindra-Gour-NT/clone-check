import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_USERS = "org-users"

/**
 * Fetch a page of users for an organization.
 * @param {number} orgId
 * @param {{ page?: number, size?: number, roleId?: number, departmentId?: number }} params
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

export const getAllOrganizationUsers = async (orgId, filters = {}) => {
  const fetchPage = (page) => {
    const params = { ...filters, page, size: 100 }
    return filters.roleId || filters.departmentId
      ? filterOrganizationUsers(orgId, params)
      : getOrganizationUsers(orgId, params)
  }
  const firstPage = await fetchPage(0)
  if (Array.isArray(firstPage)) return firstPage

  const users = [...(firstPage?.content ?? [])]
  for (let page = 1; page < (firstPage?.totalPages ?? 1); page += 1) {
    const result = await fetchPage(page)
    users.push(...(result?.content ?? []))
  }
  return users
}

export const getOrganizationUser = async (orgId, userId) => {
  const res = await api.get(`/api/v1/organizations/${orgId}/users/${userId}`)
  return res.data
}

export const getOrganizationRoles = async (orgId) => {
  const key = `org-roles:${orgId}`
  return getCached(key, async () => {
    const res = await api.get(`/api/v1/organizations/${orgId}/users/roles`)
    return res.data
  })
}

export const getUsersByRole = async (orgId, roleId, params = {}) => {
  const res = await api.get(
    `/api/v1/organizations/${orgId}/users/by-role/${roleId}`,
    { params }
  )
  return res.data
}

export const getUsersByDepartment = async (orgId, departmentId, params = {}) => {
  const res = await api.get(
    `/api/v1/organizations/${orgId}/users/by-department/${departmentId}`,
    { params }
  )
  return res.data
}

export const filterOrganizationUsers = async (orgId, filters = {}) => {
  const res = await api.get(`/api/v1/organizations/${orgId}/users/filter`, {
    params: filters,
  })
  return res.data
}

/**
 * Fetch all departments for an organization.
 * @param {number} orgId
 * @returns {Promise<Array<{ id: number, name: string }>>}
 */
export const getOrganizationDepartments = async (orgId) => {
  const key = `org-departments:${orgId}`
  return getCached(key, async () => {
    const res = await api.get("/api/v1/departments")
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
 * @param {{ roleName?: string, roleId?: number, departmentId?: number }} data
 */
export const assignUserRole = async (orgId, userId, data) => {
  const res = await api.post(
    `/api/v1/organizations/${orgId}/users/${userId}/assignments`,
    data
  )
  invalidatePrefix(CACHE_KEY_USERS)
  return res.data
}

/**
 * Update existing user profile details.
 * @param {number} orgId
 * @param {number} userId
 * @param {{ firstName: string, middleName?: string, lastName: string, email: string }} data
 */
export const updateUserDetails = async (orgId, userId, data) => {
  const res = await api.patch(`/api/v1/organizations/${orgId}/users/${userId}`, data)
  invalidatePrefix(CACHE_KEY_USERS)
  return res.data
}

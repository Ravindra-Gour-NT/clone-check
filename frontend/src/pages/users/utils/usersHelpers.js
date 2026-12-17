/**
 * usersHelpers.js
 * Pure utility functions for the Users Management page.
 * Re-exports centralized validators from utility/validators/InputValidator.js
 */

export { validateName, validateEmail } from "../../../utility/validators/InputValidator.js"

export function normalizeRoleName(roleName) {
  const normalized = String(roleName ?? "")
    .trim()
    .toUpperCase()
    .replace(/^ROLE_/, "")

  return normalized === "DEPARTMENT_HEAD" ? "DEPT_HEAD" : normalized
}

/**
 * Returns two-letter initials for a user's avatar.
 * @param {string} firstName
 * @param {string} lastName
 * @returns {string}
 */
export function getInitials(firstName = "", lastName = "") {
  return `${(firstName || "").charAt(0)}${(lastName || "").charAt(0)}`.toUpperCase() || "U"
}

/**
 * Extracts all role name strings for a user, handling multiple backend shapes.
 * Supports: user.roles[], user.role.roleName (string or array), user.roleName (string)
 * @param {object} user
 * @returns {string[]}
 */
export function getUserRoles(user) {
  let roles = []

  if (Array.isArray(user?.roles) && user.roles.length > 0) {
    roles = user.roles
  } else if (Array.isArray(user?.role?.roleName)) {
    roles = user.role.roleName
  } else if (typeof user?.role?.roleName === "string" && user.role.roleName) {
    roles = [user.role.roleName]
  } else if (typeof user?.roleName === "string" && user.roleName) {
    roles = [user.roleName]
  }

  return roles.map(normalizeRoleName)
}

/**
 * Extracts all department IDs for a user, handling multiple backend shapes:
 * - user.role.departments: [ { id: 10, name: "IT" } ]
 * - user.departments: [ { id: 10, name: "IT" } ]
 * - user.role.departmentId: [10] or 10
 * - user.departmentId: [10] or 10
 * @param {object} user
 * @returns {number[]}
 */
export function getUserDepartmentIds(user) {
  if (Array.isArray(user?.roleAssignments)) {
    return [...new Set(user.roleAssignments
      .flatMap((assignment) => assignment.departments || [])
      .map((department) =>
        Number(typeof department === "object" && department !== null
          ? department.id
          : department)
      )
      .filter((id) => !isNaN(id) && id > 0))]
  }
  if (Array.isArray(user?.assignments)) {
    return [...new Set(user.assignments
      .map((assignment) => Number(assignment.departmentId))
      .filter((id) => !isNaN(id) && id > 0))]
  }

  // Check departments array with { id, name } objects
  if (Array.isArray(user?.role?.departments)) {
    return user.role.departments
      .map((d) => (typeof d === "object" && d !== null ? Number(d.id) : Number(d)))
      .filter((id) => !isNaN(id) && id > 0)
  }
  if (Array.isArray(user?.departments)) {
    return user.departments
      .map((d) => (typeof d === "object" && d !== null ? Number(d.id) : Number(d)))
      .filter((id) => !isNaN(id) && id > 0)
  }

  // Fallback to legacy ID array/number shapes
  if (Array.isArray(user?.role?.departmentId)) {
    return user.role.departmentId.map(Number)
  }
  if (user?.role?.departmentId != null) {
    return [Number(user.role.departmentId)]
  }
  if (Array.isArray(user?.departmentId)) {
    return user.departmentId.map(Number)
  }
  if (user?.departmentId != null) {
    return [Number(user.departmentId)]
  }
  return []
}

/**
 * Resolves department name(s) for a user to a displayable string.
 * Priority 1: Reads department names directly from user object (dynamic backend response)
 * Priority 2: Looks up department IDs in the fetched departments list
 * Fallback: "Dept {id}"
 * @param {object} user
 * @param {Array<{id: number, name: string}>} departments
 * @returns {string}
 */
export function getDepartmentDisplay(user, departments = []) {
  // 1. Direct resolution if user entity contains department objects with names
  const userDepts = user?.role?.departments || user?.departments
  if (Array.isArray(userDepts) && userDepts.length > 0) {
    const directNames = userDepts
      .map((d) => (typeof d === "object" && d !== null && d.name ? d.name : null))
      .filter(Boolean)
    if (directNames.length > 0) {
      return directNames.join(", ")
    }
  }
  if (Array.isArray(user?.roleAssignments)) {
    const directNames = [...new Set(user.roleAssignments
      .flatMap((assignment) => assignment.departments || [])
      .map((department) =>
        typeof department === "object" && department !== null
          ? department.name
          : null
      )
      .filter(Boolean))]
    if (directNames.length > 0) return directNames.join(", ")
  }

  // 2. Lookup by IDs against fetched departments list
  const deptIds = getUserDepartmentIds(user)
  if (!deptIds.length) return "—"

  const names = deptIds.map((id) => {
    const found = departments.find((d) => Number(d.id) === Number(id))
    return found ? found.name : `Dept ${id}`
  })

  return names.join(", ")
}

/**
 * Breaks down each role and its specifically associated department(s) for a user.
 * Used by UserProfileModal to display multi-role, multi-department associations clearly.
 * @param {object} user
 * @param {Array<{id: number, name: string}>} departments - Full departments list
 * @returns {Array<{ roleName: string, departmentNames: string[] }>}
 */
export function getUserRoleBreakdown(user, departments = []) {
  if (!user) return []

  // 1. If user has explicit roleAssignments, use them
  if (Array.isArray(user.roleAssignments) && user.roleAssignments.length > 0) {
    return user.roleAssignments.map((assignment) => {
      const depts = (assignment.departments || []).map((d) => {
        if (typeof d === "object" && d !== null && d.name) return d.name
        const id = typeof d === "object" && d !== null ? d.id : d
        const found = departments.find((dept) => Number(dept.id) === Number(id))
        return found ? found.name : `Dept ${id}`
      })
      return {
        roleName: assignment.roleName,
        departmentNames: depts.length > 0 ? depts : ["Organization-wide"],
      }
    })
  }

  // 2. Fallback: Parse user's roles and attached departments
  const roles = getUserRoles(user)
  const userDepts = user.role?.departments || user.departments || []
  const userDeptIds = getUserDepartmentIds(user)

  let deptNames = []
  if (Array.isArray(userDepts) && userDepts.length > 0 && typeof userDepts[0] === "object") {
    deptNames = userDepts.map((d) => d.name || `Dept ${d.id}`)
  } else if (userDeptIds.length > 0) {
    deptNames = userDeptIds.map((id) => {
      const found = departments.find((d) => Number(d.id) === Number(id))
      return found ? found.name : `Dept ${id}`
    })
  }

  return roles.map((roleName) => ({
    roleName,
    departmentNames: deptNames.length > 0 ? deptNames : ["Organization-wide"],
  }))
}

/**
 * Resolves the current role string from the Redux user object.
 * @param {object} userObj - Redux userObj
 * @param {object} role    - Redux role object
 * @returns {string|null}
 */
export function resolveCurrentRole(userObj, role) {
  return (
    (typeof role === "string" ? role : null) ??
    role?.roleName ??
    (typeof userObj?.role === "string" ? userObj.role : null) ??
    userObj?.role?.roleName ??
    userObj?.roleName ??
    (typeof userObj?.data?.role === "string" ? userObj.data.role : null) ??
    userObj?.data?.role?.roleName ??
    userObj?.data?.roleName ??
    null
  )
}

/**
 * Resolves the organization ID returned by the authentication API.
 * @param {object} userObj
 * @returns {number|null}
 */
export function resolveOrgId(userObj) {
  return (
    userObj?.organizationId ??
    userObj?.data?.organizationId ??
    userObj?.orgId ??
    userObj?.data?.orgId ??
    null
  )
}

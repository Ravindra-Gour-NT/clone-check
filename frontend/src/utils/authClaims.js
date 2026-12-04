import { normalizeRoleName } from "../pages/users/utils/usersHelpers.js"

const STORAGE_ACCESS = "accessToken"

/**
 * Reads the signed-in user's claims from the JWT (roles, organization, departments).
 * Used only to decide which UI actions to show — the backend enforces every rule.
 *
 * @returns {{ userId: number|null, organizationId: number|null, roles: string[], departmentIds: number[] }}
 */
export function getAuthClaims() {
  const empty = { userId: null, organizationId: null, roles: [], departmentIds: [] }
  try {
    const token = localStorage.getItem(STORAGE_ACCESS)
    if (!token) return empty
    const payload = token.split(".")[1]
    if (!payload) return empty
    const json = JSON.parse(atob(payload.replace(/-/g, "+").replace(/_/g, "/")))
    return {
      userId: json.userId ?? null,
      organizationId: json.organization_id ?? null,
      roles: (json.roles ?? []).map(normalizeRoleName),
      departmentIds: (json.department_ids ?? []).map(Number),
    }
  } catch {
    return empty
  }
}

export function hasAnyRole(claims, ...roles) {
  return roles.some((role) => claims.roles.includes(role))
}

export function getDefaultLandingPath(roles = getAuthClaims().roles) {
  if (roles.some((role) => ["PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD"].includes(role))) {
    return "/isms"
  }
  if (roles.some((role) =>
    ["DEPT_INTERNAL_AUDITOR", "ORG_INTERNAL_AUDITOR", "EXTERNAL_AUDITOR"].includes(role)
  )) {
    return "/isms/review-queue"
  }
  if (roles.includes("EVIDENCE_COLLECTOR")) {
    return "/isms/my-tasks"
  }
  return "/isms"
}

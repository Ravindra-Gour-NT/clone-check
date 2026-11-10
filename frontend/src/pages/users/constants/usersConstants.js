/*
 * usersConstants.js
 * All constants used in the Users Management page.
 * Import these wherever needed — no logic, no imports, pure data.
 */

//  Role permission matrix for onboarding 
// Which roles can each actor create?
export const ROLE_CAN_CREATE = {
  ORG_ADMIN: [
    "DEPARTMENT_HEAD",
    "EVIDENCE_COLLECTOR",
    "ORG_INTERNAL_AUDITOR",
    "DEPT_INTERNAL_AUDITOR",
    "EXTERNAL_AUDITOR",
  ],
  DEPT_HEAD: ["EVIDENCE_COLLECTOR", "DEPT_INTERNAL_AUDITOR"],
}

// Roles allowed to access the Users Management page at all
export const ALLOWED_ROLES = ["ORG_ADMIN", "DEPT_HEAD"]

// Human-readable labels for all roles
export const ROLE_LABELS = {
  PORTAL_ADMIN: "Portal Admin",
  ORG_ADMIN: "Org Admin",
  DEPT_HEAD: "Department Head",
  DEPARTMENT_HEAD: "Department Head",
  EVIDENCE_COLLECTOR: "Evidence Collector",
  ORG_INTERNAL_AUDITOR: "Org Internal Auditor",
  DEPT_INTERNAL_AUDITOR: "Dept Internal Auditor",
  EXTERNAL_AUDITOR: "External Auditor",
}

// Default page size for users list (fixed to 10 rows per page)
export const DEFAULT_PAGE_SIZE = 10

//  Empty / reset states for each form 

/* Onboard New User form */
export const ONBOARD_EMPTY = {
  firstName: "",
  lastName: "",
  email: "",
  roleName: "",
  departmentId: "",
}
export const ONBOARD_ERRORS_EMPTY = {
  firstName: "",
  lastName: "",
  email: "",
  roleName: "",
  departmentId: "",
}

/* Edit User form */
export const EDIT_EMPTY = {
  firstName: "",
  lastName: "",
  email: "",
  roleName: "",
  departmentId: "",
  status: "ACTIVE",
}
export const EDIT_ERRORS_EMPTY = {
  firstName: "",
  lastName: "",
  email: "",
  roleName: "",
  departmentId: "",
}

/* Assign Role form */
export const ASSIGN_EMPTY = {
  targetUserId: "",
  roleName: "",
  departmentId: "",
}
export const ASSIGN_ERRORS_EMPTY = {
  targetUserId: "",
  roleName: "",
  departmentId: "",
}

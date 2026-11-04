/**
 * Dummy departments data — shape matches backend GET /api/v1/organizations/{orgId}/departments
 * Response: Array<{ id: number, name: string }>
 *
 * Switch to real backend: set USE_DUMMY_DATA = false in hooks/useUsersPage.js
 */
export const DUMMY_DEPARTMENTS = [
  { id: 10, name: "IT" },
  { id: 11, name: "Resources (HR)" },
  { id: 12, name: "Finance & Accounts" },
  { id: 13, name: "Sales" },
  { id: 14, name: "Marketing" },
  { id: 15, name: "Operations" },
]

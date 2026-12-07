/**
 * useUsersPage.js
 * Custom React hook — all state, data-fetching, and handler logic for the Users page.
 * UsersContent.jsx imports ONLY this hook and renders the result.
 *
 * User data and actions are loaded from the organization user APIs.
 */
import { useState, useCallback, useMemo, useEffect } from "react"
import { useSelector } from "react-redux"

import {
  getOrganizationUsers,
  getAllOrganizationUsers,
  getOrganizationUser,
  getOrganizationRoles,
  onboardUser,
  updateUserStatus,
  assignUserRole,
} from "../../../service/usersApi.js"
import { getDepartments, getManagedDepartments } from "../../../service/departmentApi.js"

import {
  ALLOWED_ROLES,
  ROLE_CAN_CREATE,
  DEFAULT_PAGE_SIZE,
  ONBOARD_EMPTY,
  ONBOARD_ERRORS_EMPTY,
  ASSIGN_EMPTY,
  ASSIGN_ERRORS_EMPTY,
} from "../constants/usersConstants.js"

import {
  resolveCurrentRole,
  resolveOrgId,
  getUserDepartmentIds,
  getUserRoles,
  normalizeRoleName,
  validateName,
  validateEmail,
} from "../utils/usersHelpers.js"

export function useUsersPage() {
  //  Current user from Redux 
  const { userObj, role: reduxRole } = useSelector((state) => state.user)
  const currentRole = normalizeRoleName(resolveCurrentRole(userObj, reduxRole))
  const orgId = resolveOrgId(userObj)

  const canManageUsers = ALLOWED_ROLES.includes(currentRole)

  //  Users list state 
  const [users, setUsers] = useState([])
  const [roles, setRoles] = useState([])
  const [departments, setDepartments] = useState([])
  const [managedDepartments, setManagedDepartments] = useState([])
  const [loading, setLoading] = useState(false)
  const [totalCount, setTotalCount] = useState(0)
  const [totalPages, setTotalPages] = useState(1)
  const [page, setPage] = useState(1)
  const pageSize = DEFAULT_PAGE_SIZE // Fixed to 10 rows per page

  //  Search state 
  const [searchInput, setSearchInput] = useState("")
  const [searchQuery, setSearchQuery] = useState("")

  // ── Onboard drawer state ──────────────────────────────────────────────────
  const [onboardOpen, setOnboardOpen] = useState(false)
  const [onboardForm, setOnboardForm] = useState(ONBOARD_EMPTY)
  const [onboardErrors, setOnboardErrors] = useState(ONBOARD_ERRORS_EMPTY)
  const [onboardLoading, setOnboardLoading] = useState(false)

  // ── Assign Role drawer state ──────────────────────────────────────────────
  const [assignOpen, setAssignOpen] = useState(false)
  const [assignForm, setAssignForm] = useState(ASSIGN_EMPTY)
  const [assignErrors, setAssignErrors] = useState(ASSIGN_ERRORS_EMPTY)
  const [assignLoading, setAssignLoading] = useState(false)
  const [assignableUsers, setAssignableUsers] = useState([])

  // ── Profile modal state (opened by double-clicking table row) ────────────
  const [profileModalOpen, setProfileModalOpen] = useState(false)
  const [selectedProfileUser, setSelectedProfileUser] = useState(null)

  // ── Toast state ───────────────────────────────────────────────────────────
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  const creatableRoles = useMemo(() => {
    const allowedRoleNames = ROLE_CAN_CREATE[currentRole] ?? []
    const allowedRoleNamesNormalized = allowedRoleNames.map(normalizeRoleName)
    return roles.filter((role) =>
      allowedRoleNamesNormalized.includes(normalizeRoleName(role.name))
    )
  }, [currentRole, roles])

  // ── Internal helper ───────────────────────────────────────────────────────
  function showToast(msg) {
    setToastMessage(msg)
    setToastVisible(true)
  }

  // Only active departments can receive users/roles (backend rejects inactive ones).
  // The full `departments` list is still used to display existing memberships.
  const activeDepartments = useMemo(
    () => departments.filter((d) => d.active !== false),
    [departments]
  )

  // ── Departments available when onboarding (role-scoped) ───────────────────
  // ORG_ADMIN → all departments; DEPT_HEAD → only their own department(s)
  const onboardAvailableDepartments = useMemo(() => {
    if (currentRole === "ORG_ADMIN") return activeDepartments
    if (currentRole === "DEPT_HEAD") return managedDepartments
    return []
  }, [currentRole, activeDepartments, managedDepartments])

  // ── Active Dept Head users available to Org Admins for role assignment ────
  const deptHeadUsers = useMemo(() => {
    return assignableUsers.filter((user) =>
      (user.status === "ACTIVE" || user.isActive === true) &&
      getUserRoles(user).includes("DEPT_HEAD")
    )
  }, [assignableUsers])
  const assignableCollectorUsers = useMemo(() => {
    if (currentRole !== "DEPT_HEAD") return deptHeadUsers
    return assignableUsers.filter((user) =>
      (user.status === "ACTIVE" || user.isActive === true)
      && user.roleAssignmentAllowed === true
    )
  }, [currentRole, assignableUsers, deptHeadUsers])

  //  Currently selected user in the Assign Role drawer
  const selectedAssignUser = useMemo(() => {
    if (!assignForm.targetUserId) return null
    return assignableUsers.find((u) => String(u.userId) === String(assignForm.targetUserId)) || null
  }, [assignForm.targetUserId, assignableUsers])

  // Departments NOT yet assigned to the selected user (for DEPT_HEAD assign) 
  const availableAssignDepartments = useMemo(() => {
    if (!selectedAssignUser) return activeDepartments
    const currentDeptIds = getUserDepartmentIds(selectedAssignUser).map(Number)
    return activeDepartments.filter((d) => !currentDeptIds.includes(Number(d.id)))
  }, [selectedAssignUser, activeDepartments])

  // Departments the selected user ALREADY belongs to (for ORG_INTERNAL_AUDITOR assign)
  const selectedUserCurrentDepartments = useMemo(() => {
    if (!selectedAssignUser) return []
    const currentDeptIds = getUserDepartmentIds(selectedAssignUser).map(Number)
    return activeDepartments.filter((d) => currentDeptIds.includes(Number(d.id)))
  }, [selectedAssignUser, activeDepartments])

  const collectorAssignableDepartments = managedDepartments

  //  Load departments (backend scopes the list to the caller's organization)
  const loadDepartments = useCallback(async () => {
    if (!orgId) return
    try {
      const [organizationDepartments, headDepartments] = await Promise.all([
        getDepartments(),
        currentRole === "DEPT_HEAD" ? getManagedDepartments() : Promise.resolve([]),
      ])
      setDepartments(organizationDepartments)
      setManagedDepartments(headDepartments)
    } catch (err) {
      console.error("Failed to load departments:", err)
      setDepartments([])
      setManagedDepartments([])
      showToast(err?.response?.data?.message ?? "Failed to load departments.")
    }
  }, [orgId, currentRole])

  const loadRoles = useCallback(async () => {
    if (!orgId) return
    try {
      const res = await getOrganizationRoles(orgId)
      setRoles(Array.isArray(res) ? res : [])
    } catch (err) {
      console.error("Failed to load roles:", err)
      setRoles([])
      showToast(err?.response?.data?.message ?? "Failed to load roles.")
    }
  }, [orgId])

  useEffect(() => {
    loadDepartments()
  }, [loadDepartments])

  useEffect(() => {
    loadRoles()
  }, [loadRoles])

  // ── Load users (role-scoped, paginated, searchable) ───────────────────────
  const loadUsers = useCallback(async () => {
    if (!ALLOWED_ROLES.includes(currentRole)) return
    if (!orgId) {
      showToast("Your account is missing an organization ID.")
      return
    }
    setLoading(true)
    try {
      if (searchQuery.trim()) {
        const allUsers = await getAllOrganizationUsers(orgId)
        const query = searchQuery.trim().toLowerCase()
        const filteredUsers = allUsers.filter((user) =>
          [user.firstName, user.middleName, user.lastName, user.email]
            .filter(Boolean)
            .some((value) => value.toLowerCase().includes(query))
        )
        setUsers(filteredUsers.slice((page - 1) * pageSize, page * pageSize))
        setTotalCount(filteredUsers.length)
        setTotalPages(Math.max(1, Math.ceil(filteredUsers.length / pageSize)))
      } else {
        const params = { page: page - 1, size: pageSize }
        const res = await getOrganizationUsers(orgId, params)
        setUsers(res?.content ?? [])
        setTotalCount(res?.totalElements ?? 0)
        setTotalPages(res?.totalPages ?? 1)
      }
    } catch (err) {
      console.error("Failed to load users:", err)
      showToast(err?.response?.data?.message ?? "Failed to load users. Please try again.")
    } finally {
      setLoading(false)
    }
  }, [currentRole, orgId, page, pageSize, searchQuery])

  const canToggleUserStatus = useCallback((user) => {
    if (currentRole === "ORG_ADMIN") return true
    return currentRole === "DEPT_HEAD"
      && user.status === "ACTIVE"
      && user.statusChangeAllowed === true
  }, [currentRole])

  useEffect(() => {
    loadUsers()
  }, [loadUsers])

  // Reset to page 1 when search changes
  useEffect(() => {
    setPage(1)
  }, [searchQuery])

  // Search handlers 
  function handleSearchSubmit(e) {
    e && e.preventDefault()
    setSearchQuery(searchInput)
  }

  // Onboard drawer handlers 
  function openOnboardDrawer() {
    setOnboardForm(ONBOARD_EMPTY)
    setOnboardErrors(ONBOARD_ERRORS_EMPTY)
    setOnboardOpen(true)
  }

  function closeOnboardDrawer() {
    setOnboardOpen(false)
    setOnboardForm(ONBOARD_EMPTY)
    setOnboardErrors(ONBOARD_ERRORS_EMPTY)
  }

  function handleOnboardChange(field, value) {
    setOnboardForm((prev) => ({ ...prev, [field]: value }))
    if (onboardErrors[field]) setOnboardErrors((prev) => ({ ...prev, [field]: "" }))
  }

  function validateOnboardForm() {
    const errors = {
      firstName: validateName(onboardForm.firstName, "First name"),
      lastName: validateName(onboardForm.lastName, "Last name"),
      email: validateEmail(onboardForm.email),
      roleName: onboardForm.roleName ? "" : "Please select a role",
      departmentId: onboardForm.departmentId ? "" : "Please select a department",
    }
    setOnboardErrors(errors)
    return Object.values(errors).every((e) => !e)
  }

  async function handleOnboardSubmit() {
    if (!validateOnboardForm()) return
    setOnboardLoading(true)
    try {
      const payload = {
        email: onboardForm.email.trim(),
        firstName: onboardForm.firstName.trim(),
        lastName: onboardForm.lastName.trim(),
        roleName: onboardForm.roleName,
        departmentId: Number(onboardForm.departmentId),
      }
      const createdUser = await onboardUser(orgId, payload)
      closeOnboardDrawer()
      showToast(
        createdUser?.isActive === false
          ? `User ${onboardForm.firstName} ${onboardForm.lastName} created as inactive. A password setup link is being sent to ${createdUser.email}.`
          : `User ${onboardForm.firstName} ${onboardForm.lastName} onboarded successfully.`
      )
      await loadUsers()
    } catch (err) {
      showToast(err?.response?.data?.message ?? "Failed to onboard user. Please try again.")
    } finally {
      setOnboardLoading(false)
    }
  }

  // ── Status toggle handler ─────────────────────────────────────────────────
  async function handleToggleStatus(user, reactivationReason = "") {
    const isReactivation = user.status !== "ACTIVE"
    const reason = reactivationReason.trim()
    if (isReactivation && reason.length < 5) {
      showToast("Enter a reason of at least 5 characters to reactivate this account.")
      return false
    }
    const newStatus = isReactivation ? "ACTIVE" : "INACTIVE"
    setUsers((prev) =>
      prev.map((u) => (u.userId === user.userId ? { ...u, status: newStatus } : u))
    )
    try {
      await updateUserStatus(orgId, user.userId, newStatus, reason)
      showToast(
        `${user.firstName} ${user.lastName} marked as ${newStatus === "ACTIVE" ? "Active" : "Inactive"}.`
      )
      return true
    } catch (err) {
      setUsers((prev) =>
        prev.map((u) => (u.userId === user.userId ? { ...u, status: user.status } : u))
      )
      showToast("Failed to update status. Please try again.")
      return false
    }
  }

  // ── Profile modal handlers ────────────────────────────────────────────────
  async function openProfileModal(user) {
    setSelectedProfileUser(user)
    setProfileModalOpen(true)
    try {
      const details = await getOrganizationUser(orgId, user.userId)
      setSelectedProfileUser(details)
    } catch (err) {
      showToast(err?.response?.data?.message ?? "Failed to load user details.")
    }
  }

  function closeProfileModal() {
    setProfileModalOpen(false)
    setSelectedProfileUser(null)
  }

  // ── Assign Role drawer handlers (opened from top toolbar) ───────────────────
  async function openTopAssignDrawer() {
    if (!orgId) {
      showToast("Your account is missing an organization ID.")
      return
    }

    setAssignForm(ASSIGN_EMPTY)
    setAssignErrors(ASSIGN_ERRORS_EMPTY)
    setAssignOpen(true)
    try {
      const allUsers = await getAllOrganizationUsers(orgId)
      setAssignableUsers(allUsers)
    } catch (err) {
      setAssignOpen(false)
      showToast(err?.response?.data?.message ?? "Failed to load users for role assignment.")
    }
  }

  function closeAssignDrawer() {
    setAssignOpen(false)
    setAssignForm(ASSIGN_EMPTY)
    setAssignErrors(ASSIGN_ERRORS_EMPTY)
  }

  function handleAssignChange(field, value) {
    setAssignForm((prev) => ({
      ...prev,
      [field]: value,
      ...(field === "targetUserId" || field === "roleName" ? { departmentId: "" } : {}),
    }))
    if (assignErrors[field]) setAssignErrors((prev) => ({ ...prev, [field]: "" }))
  }

  function validateAssignForm() {
    const isDeptHeadRole = assignForm.roleName === "DEPT_HEAD"
    const isAuditorRole = assignForm.roleName === "ORG_INTERNAL_AUDITOR"
    const isCollectorRole = currentRole === "DEPT_HEAD"
    const alreadyCollectorInDepartment =
      isCollectorRole
      && selectedAssignUser?.roleAssignments?.some((assignment) =>
        normalizeRoleName(assignment.roleName) === "EVIDENCE_COLLECTOR"
        && (assignment.departments ?? []).some(
          (department) => Number(department.id) === Number(assignForm.departmentId)
        )
      )
    let departmentError = ""
    if (alreadyCollectorInDepartment) {
      departmentError = "This user is already an Evidence Collector in this department"
    } else if (
      (isDeptHeadRole || isAuditorRole || isCollectorRole)
      && !assignForm.departmentId
    ) {
      departmentError = isDeptHeadRole
        ? "Please select an additional department"
        : isAuditorRole
          ? "Please select an existing department for Internal Auditor"
          : "Please select a department you manage"
    }

    const errors = {
      targetUserId: assignForm.targetUserId
        ? ""
        : currentRole === "ORG_ADMIN"
          ? "Please select a Dept Head user"
          : "Please select a user",
      roleName: assignForm.roleName ? "" : "Please select a role to assign",
      departmentId: departmentError,
    }
    setAssignErrors(errors)
    return Object.values(errors).every((e) => !e)
  }

  async function handleAssignSubmit() {
    if (!validateAssignForm() || !selectedAssignUser) return
    setAssignLoading(true)
    try {
      const selectedRole = roles.find(
        (role) => normalizeRoleName(role.name) === normalizeRoleName(assignForm.roleName)
      )
      if (!selectedRole) {
        showToast("The selected role is unavailable. Refresh roles and try again.")
        return
      }

      const newDeptId = assignForm.departmentId ? Number(assignForm.departmentId) : null
      const payload = {
        roleId: selectedRole.id,
        ...(newDeptId ? { departmentId: newDeptId } : {}),
      }
      await assignUserRole(orgId, selectedAssignUser.userId, payload)
      closeAssignDrawer()
      showToast(
        `Role assigned to ${selectedAssignUser.firstName} ${selectedAssignUser.lastName} successfully.`
      )
      await loadUsers()
    } catch (err) {
      showToast(err?.response?.data?.message ?? "Failed to assign role. Please try again.")
    } finally {
      setAssignLoading(false)
    }
  }

  // ── Return everything UsersContent needs ──────────────────────────────────
  return {
    // identity
    currentRole,
    canManageUsers,
    creatableRoles,

    // list
    users,
    departments,
    loading,
    totalCount,
    totalPages,
    page,
    pageSize,
    setPage,

    // search
    searchInput,
    searchQuery,
    setSearchInput,
    handleSearchSubmit,

    // onboard drawer
    onboardOpen,
    onboardForm,
    onboardErrors,
    onboardLoading,
    onboardAvailableDepartments,
    openOnboardDrawer,
    closeOnboardDrawer,
    handleOnboardChange,
    handleOnboardSubmit,

    // status toggle
    handleToggleStatus,
    canToggleUserStatus,

    // assign role drawer
    assignOpen,
    assignForm,
    assignErrors,
    assignLoading,
    deptHeadUsers,
    assignableCollectorUsers,
    selectedAssignUser,
    availableAssignDepartments,
    selectedUserCurrentDepartments,
    collectorAssignableDepartments,
    openTopAssignDrawer,
    closeAssignDrawer,
    handleAssignChange,
    handleAssignSubmit,

    // profile modal
    profileModalOpen,
    selectedProfileUser,
    openProfileModal,
    closeProfileModal,

    // toast
    toastVisible,
    toastMessage,
    setToastVisible,
  }
}

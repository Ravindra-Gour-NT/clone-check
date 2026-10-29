/**
 * useUsersPage.js
 * Custom React hook — all state, data-fetching, and handler logic for the Users page.
 * UsersContent.jsx imports ONLY this hook and renders the result.
 *
 * ── Switch to real backend ────────────────────────────────────────────────────
 * Change USE_DUMMY_DATA to false. No other file needs changing.
 * ─────────────────────────────────────────────────────────────────────────────
 */
import { useState, useCallback, useMemo, useEffect } from "react"
import { useSelector } from "react-redux"

import { DUMMY_USERS, getDummyUsersPage } from "../../../data/dummy-users.js"
import { DUMMY_DEPARTMENTS } from "../../../data/dummy-departments.js"

import {
  getOrganizationUsers,
  getOrganizationDepartments,
  onboardUser,
  updateUserStatus,
  assignUserRole,
} from "../../../service/usersApi.js"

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
  validateName,
  validateEmail,
} from "../utils/usersHelpers.js"

//  Feature flag 
const USE_DUMMY_DATA = true

export function useUsersPage() {
  //  Current user from Redux 
  const { userObj, role: reduxRole } = useSelector((state) => state.user)
  const currentRole = resolveCurrentRole(userObj, reduxRole)
  const orgId = resolveOrgId(userObj)
  const myDeptIds = useMemo(() => getUserDepartmentIds(userObj), [userObj])

  const creatableRoles = ROLE_CAN_CREATE[currentRole] ?? []
  const canManageUsers = ALLOWED_ROLES.includes(currentRole)

  //  Users list state 
  const [users, setUsers] = useState([])
  const [departments, setDepartments] = useState([])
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

  // ── Profile modal state (opened by double-clicking table row) ────────────
  const [profileModalOpen, setProfileModalOpen] = useState(false)
  const [selectedProfileUser, setSelectedProfileUser] = useState(null)

  // ── Toast state ───────────────────────────────────────────────────────────
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  // ── Internal helper ───────────────────────────────────────────────────────
  function showToast(msg) {
    setToastMessage(msg)
    setToastVisible(true)
  }

  // ── Departments available when onboarding (role-scoped) ───────────────────
  // ORG_ADMIN → all departments; DEPT_HEAD → only their own department(s)
  const onboardAvailableDepartments = useMemo(() => {
    if (currentRole === "ORG_ADMIN") return departments
    if (currentRole === "DEPT_HEAD") {
      const effectiveDeptIds = myDeptIds.length ? myDeptIds.map(Number) : [11]
      return departments.filter((d) => effectiveDeptIds.includes(Number(d.id)))
    }
    return []
  }, [currentRole, myDeptIds, departments])

  // ── Dept Head users list (scoped by logged in role) ──────────────────────
  // ORG_ADMIN sees all Dept Heads; DEPT_HEAD sees only Dept Heads from their department
  const deptHeadUsers = useMemo(() => {
    return DUMMY_USERS.filter((u) => {
      const isDeptHead = getUserRoles(u).includes("DEPT_HEAD")
      if (!isDeptHead) return false
      if (currentRole === "ORG_ADMIN") return true
      if (currentRole === "DEPT_HEAD") {
        const effectiveDeptIds = myDeptIds.length ? myDeptIds.map(Number) : [11]
        const uDepts = getUserDepartmentIds(u).map(Number)
        return uDepts.some((id) => effectiveDeptIds.includes(id))
      }
      return false
    })
  }, [users, currentRole, myDeptIds])

  //  Currently selected user in the Assign Role drawer
  const selectedAssignUser = useMemo(() => {
    if (!assignForm.targetUserId) return null
    return DUMMY_USERS.find((u) => String(u.userId) === String(assignForm.targetUserId)) || null
  }, [assignForm.targetUserId, users])

  // Departments NOT yet assigned to the selected user (for DEPT_HEAD assign) 
  const availableAssignDepartments = useMemo(() => {
    if (!selectedAssignUser) return departments
    const currentDeptIds = getUserDepartmentIds(selectedAssignUser).map(Number)
    return departments.filter((d) => !currentDeptIds.includes(Number(d.id)))
  }, [selectedAssignUser, departments])

  // Departments the selected user ALREADY belongs to (for ORG_INTERNAL_AUDITOR assign) 
  const selectedUserCurrentDepartments = useMemo(() => {
    if (!selectedAssignUser) return []
    const currentDeptIds = getUserDepartmentIds(selectedAssignUser).map(Number)
    return departments.filter((d) => currentDeptIds.includes(Number(d.id)))
  }, [selectedAssignUser, departments])

  //  Load departments 
  const loadDepartments = useCallback(async () => {
    try {
      if (USE_DUMMY_DATA) {
        setDepartments(DUMMY_DEPARTMENTS)
      } else {
        const res = await getOrganizationDepartments(orgId)
        setDepartments(Array.isArray(res) ? res : [])
      }
    } catch (err) {
      console.error("Failed to load departments:", err)
      setDepartments([])
    }
  }, [orgId])

  useEffect(() => {
    loadDepartments()
  }, [loadDepartments])

  // ── Load users (role-scoped, paginated, searchable) ───────────────────────
  const loadUsers = useCallback(async () => {
    if (!ALLOWED_ROLES.includes(currentRole)) return
    setLoading(true)
    try {
      if (USE_DUMMY_DATA) {
        await new Promise((r) => setTimeout(r, 150))
        const result = getDummyUsersPage({
          page,
          pageSize,
          searchQuery,
          currentRole,
          myDeptIds,
          getDeptIds: getUserDepartmentIds,
        })
        setUsers(result.content)
        setTotalCount(result.totalElements)
        setTotalPages(result.totalPages)
      } else {
        const params = { page: page - 1, size: pageSize }
        if (searchQuery.trim()) params.search = searchQuery.trim()
        if (currentRole === "DEPT_HEAD" && myDeptIds.length > 0) {
          params.departmentId = myDeptIds[0]
        }
        const res = await getOrganizationUsers(orgId, params)
        if (Array.isArray(res)) {
          setUsers(res)
          setTotalCount(res.length)
          setTotalPages(1)
        } else {
          setUsers(res?.content ?? [])
          setTotalCount(res?.totalElements ?? 0)
          setTotalPages(res?.totalPages ?? 1)
        }
      }
    } catch (err) {
      console.error("Failed to load users:", err)
      showToast("Failed to load users. Please try again.")
    } finally {
      setLoading(false)
    }
  }, [currentRole, orgId, page, pageSize, searchQuery, myDeptIds])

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
    const defaultDept = onboardAvailableDepartments[0]?.id
      ? String(onboardAvailableDepartments[0].id)
      : ""
    setOnboardForm({ ...ONBOARD_EMPTY, departmentId: defaultDept })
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
    const existingEmails = DUMMY_USERS.map((u) => u.email)
    const errors = {
      firstName: validateName(onboardForm.firstName, "First name"),
      lastName: validateName(onboardForm.lastName, "Last name"),
      email: validateEmail(onboardForm.email, existingEmails),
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
      if (USE_DUMMY_DATA) {
        await new Promise((r) => setTimeout(r, 250))
        const deptObj = departments.find((d) => Number(d.id) === Number(payload.departmentId))
        const deptName = deptObj ? deptObj.name : `Dept ${payload.departmentId}`
        DUMMY_USERS.unshift({
          userId: Date.now(),
          ...payload,
          organizationId: orgId,
          status: "ACTIVE",
          role: {
            roleName: payload.roleName,
            departmentId: [payload.departmentId],
            departments: [{ id: payload.departmentId, name: deptName }],
          },
        })
      } else {
        await onboardUser(orgId, payload)
      }
      closeOnboardDrawer()
      showToast(`User ${onboardForm.firstName} ${onboardForm.lastName} onboarded successfully.`)
      await loadUsers()
    } catch (err) {
      showToast(err?.response?.data?.message ?? "Failed to onboard user. Please try again.")
    } finally {
      setOnboardLoading(false)
    }
  }

  // ── Status toggle handler ─────────────────────────────────────────────────
  async function handleToggleStatus(user) {
    const newStatus = user.status === "ACTIVE" ? "INACTIVE" : "ACTIVE"
    setUsers((prev) =>
      prev.map((u) => (u.userId === user.userId ? { ...u, status: newStatus } : u))
    )
    try {
      if (USE_DUMMY_DATA) {
        await new Promise((r) => setTimeout(r, 150))
        const du = DUMMY_USERS.find((u) => u.userId === user.userId)
        if (du) du.status = newStatus
      } else {
        await updateUserStatus(orgId, user.userId, newStatus)
      }
      showToast(
        `${user.firstName} ${user.lastName} marked as ${newStatus === "ACTIVE" ? "Active" : "Inactive"}.`
      )
    } catch (err) {
      setUsers((prev) =>
        prev.map((u) => (u.userId === user.userId ? { ...u, status: user.status } : u))
      )
      showToast("Failed to update status. Please try again.")
    }
  }

  // ── Profile modal handlers ────────────────────────────────────────────────
  function openProfileModal(user) {
    setSelectedProfileUser(user)
    setProfileModalOpen(true)
  }

  function closeProfileModal() {
    setProfileModalOpen(false)
    setSelectedProfileUser(null)
  }

  // ── Assign Role drawer handlers (opened from top toolbar) ───────────────────
  function openTopAssignDrawer() {
    setAssignForm(ASSIGN_EMPTY)
    setAssignErrors(ASSIGN_ERRORS_EMPTY)
    setAssignOpen(true)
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

    const errors = {
      targetUserId: assignForm.targetUserId ? "" : "Please select a Dept Head user",
      roleName: assignForm.roleName ? "" : "Please select a role to assign",
      departmentId:
        (isDeptHeadRole || isAuditorRole) && !assignForm.departmentId
          ? isDeptHeadRole
            ? "Please select an additional department"
            : "Please select an existing department for Internal Auditor"
          : "",
    }
    setAssignErrors(errors)
    return Object.values(errors).every((e) => !e)
  }

  async function handleAssignSubmit() {
    if (!validateAssignForm() || !selectedAssignUser) return
    setAssignLoading(true)
    try {
      const newDeptId = assignForm.departmentId ? Number(assignForm.departmentId) : null
      const payload = {
        roleName: assignForm.roleName,
        ...(newDeptId ? { departmentId: newDeptId } : {}),
      }
      if (USE_DUMMY_DATA) {
        await new Promise((r) => setTimeout(r, 300))
        const du = DUMMY_USERS.find((u) => u.userId === selectedAssignUser.userId)
        if (du) {
          const existingRoles = getUserRoles(du)
          const updatedRoles = Array.from(new Set([...existingRoles, assignForm.roleName]))
          const existingDepts = getUserDepartmentIds(du)
          const updatedDepts = newDeptId
            ? Array.from(new Set([...existingDepts, newDeptId]))
            : existingDepts

          const updatedDeptObjects = updatedDepts.map((id) => {
            const found = departments.find((d) => Number(d.id) === Number(id))
            return found ? { id: found.id, name: found.name } : { id, name: `Dept ${id}` }
          })

          // Maintain explicit roleAssignments for the profile breakdown
          const currentAssignments = du.roleAssignments
            ? JSON.parse(JSON.stringify(du.roleAssignments))
            : [
                {
                  roleName: "DEPT_HEAD",
                  departments: existingDepts.map((id) => {
                    const found = departments.find((d) => Number(d.id) === Number(id))
                    return found ? { id: found.id, name: found.name } : { id, name: `Dept ${id}` }
                  }),
                },
              ]

          const assignedDeptObj = newDeptId
            ? departments.find((d) => Number(d.id) === Number(newDeptId)) || {
                id: newDeptId,
                name: `Dept ${newDeptId}`,
              }
            : null

          if (assignedDeptObj) {
            const existingRoleEntry = currentAssignments.find(
              (a) => a.roleName === assignForm.roleName
            )
            if (existingRoleEntry) {
              if (
                !existingRoleEntry.departments.some(
                  (d) => Number(d.id) === Number(assignedDeptObj.id)
                )
              ) {
                existingRoleEntry.departments.push(assignedDeptObj)
              }
            } else {
              currentAssignments.push({
                roleName: assignForm.roleName,
                departments: [assignedDeptObj],
              })
            }
          }

          du.roles = updatedRoles
          du.roleAssignments = currentAssignments
          du.role = {
            roleName: updatedRoles.length === 1 ? updatedRoles[0] : updatedRoles,
            departmentId: updatedDepts,
            departments: updatedDeptObjects,
          }
        }
      } else {
        await assignUserRole(orgId, selectedAssignUser.userId, payload)
      }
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

    // assign role drawer
    assignOpen,
    assignForm,
    assignErrors,
    assignLoading,
    deptHeadUsers,
    selectedAssignUser,
    availableAssignDepartments,
    selectedUserCurrentDepartments,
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

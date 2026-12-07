/**
 * UsersContent.jsx
 * Thin orchestrator for the Users Management page.
 *
 * This file ONLY wires together:
 *   - useUsersPage() hook    →  all state, data loading, handlers
 *   - UsersTable             →  the user list (double click triggers profile modal)
 *   - OnboardUserDrawer      →  create a new user
 *   - AssignRoleDrawer       →  assign an additional role to a Dept Head
 *   - UserProfileModal       →  modal displaying user profile & role breakdown
 *   - Pagination
 *   - Toast notification
 */
import React from "react"
import { Button } from "../../components/button/Button.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { UserProfileModal } from "../../components/user-profile-modal/UserProfileModal.jsx"

import { useUsersPage } from "./hooks/useUsersPage.js"
import { ALLOWED_ROLES } from "./constants/usersConstants.js"

import { UsersTable } from "./components/UsersTable.jsx"
import { OnboardUserDrawer } from "./components/OnboardUserDrawer.jsx"
import { AssignRoleDrawer } from "./components/AssignRoleDrawer.jsx"

import "./users.css"

export function UsersContent() {
  const {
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

    // user profile modal (double-click row)
    profileModalOpen,
    selectedProfileUser,
    openProfileModal,
    closeProfileModal,

    // toast
    toastVisible,
    toastMessage,
    setToastVisible,
  } = useUsersPage()

  // Access guard 
  if (!ALLOWED_ROLES.includes(currentRole)) {
    return (
      <div className="users-content">
        <div className="users-access-denied">
          <h2>Access Denied</h2>
          <p>You do not have permission to access the Users Management page.</p>
        </div>
      </div>
    )
  }

  return (
    <div className="users-content">
      {/*  Page header  */}
      <div className="users-header-row">
        <div>
          <h2 className="users-title">Users</h2>
        </div>

        <div className="users-header-actions">
          {/* Search form */}
          <form className="users-search-form" onSubmit={handleSearchSubmit}>
            <Searchbar
              placeholder="Search by name or email"
              value={searchInput}
              onChange={setSearchInput}
              ariaLabel="Search users"
            />
            <Button variant="primary" type="submit" onClick={handleSearchSubmit}>
              Search
            </Button>
          </form>

          {/* Assign Role button */}
          {(currentRole === "ORG_ADMIN" || currentRole === "DEPT_HEAD") && (
            <Button variant="primary" onClick={openTopAssignDrawer}>
              {currentRole === "DEPT_HEAD" ? "Assign Evidence Collector" : "Assign Role"}
            </Button>
          )}

          {/* Onboard new user button */}
          {canManageUsers && (
            <Button variant="primary" onClick={openOnboardDrawer}>
              + Onboard User
            </Button>
          )}
        </div>
      </div>

      {/* Users table (Double click any row to view full profile)  */}
      <UsersTable
        users={users}
        departments={departments}
        loading={loading}
        searchQuery={searchQuery}
        canManageUsers={canManageUsers}
        canToggleUserStatus={canToggleUserStatus}
        page={page}
        pageSize={pageSize}
        onToggleStatus={handleToggleStatus}
        canReactivateUsers={currentRole === "ORG_ADMIN"}
        onRowDoubleClick={openProfileModal}
      />

      {/* Pagination  */}
      {!loading && totalCount > 0 && (
        <Pagination
          totalLabel="Users"
          totalCount={totalCount}
          page={page}
          totalPages={totalPages}
          onPageChange={(p) => setPage(p)}
        />
      )}

      {/* Onboard User Drawer */}
      <OnboardUserDrawer
        open={onboardOpen}
        form={onboardForm}
        errors={onboardErrors}
        loading={onboardLoading}
        creatableRoles={creatableRoles}
        availableDepartments={onboardAvailableDepartments}
        onClose={closeOnboardDrawer}
        onChange={handleOnboardChange}
        onSubmit={handleOnboardSubmit}
      />

      {/* Assign Role Drawer  */}
      <AssignRoleDrawer
        open={assignOpen}
        currentRole={currentRole}
        form={assignForm}
        errors={assignErrors}
        loading={assignLoading}
        deptHeadUsers={currentRole === "DEPT_HEAD" ? assignableCollectorUsers : deptHeadUsers}
        selectedAssignUser={selectedAssignUser}
        availableAssignDepartments={availableAssignDepartments}
        collectorAssignableDepartments={collectorAssignableDepartments}
        selectedUserCurrentDepartments={selectedUserCurrentDepartments}
        departments={departments}
        onClose={closeAssignDrawer}
        onChange={handleAssignChange}
        onSubmit={handleAssignSubmit}
      />

      {/* User Profile Details Modal (Opened on row double-click)  */}
      <UserProfileModal
        open={profileModalOpen}
        user={selectedProfileUser}
        departments={departments}
        onClose={closeProfileModal}
      />

      {/* Toast notification  */}
      <Toast
        visible={toastVisible}
        message={toastMessage}
        onClose={() => setToastVisible(false)}
        duration={3500}
      />
    </div>
  )
}

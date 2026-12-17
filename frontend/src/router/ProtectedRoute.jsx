// import React from "react"
// import { Navigate } from "react-router-dom"
// import { useSelector } from "react-redux"

// function selectIsLoggedIn(state) {
//   const { userObj, role } = state.user || {}
//   if (userObj == null) return false
//   const hasUser =
//     userObj?.data?.employeeId != null ||
//     userObj?.employeeId != null ||
//     (typeof userObj === "object" && Object.keys(userObj).length > 0)
//   const hasRole = role != null || userObj?.role != null
//   return !!(hasUser || (userObj && hasRole))
// }

// export function ProtectedRoute({ children }) {
//   const isLoggedIn = useSelector(selectIsLoggedIn)
//   if (!isLoggedIn) return <Navigate to="/login" replace />
//   return children
// }



import React from "react"
import { Navigate } from "react-router-dom"
import { useSelector } from "react-redux"

function selectIsLoggedIn(state) {
  const { userObj, role } = state.user || {}

  if (userObj == null) return false

  const hasUser =
    userObj?.data?.employeeId != null ||
    userObj?.employeeId != null ||
    (typeof userObj === "object" && Object.keys(userObj).length > 0)

  const hasRole = role != null || userObj?.role != null

  return !!(hasUser || (userObj && hasRole))
}

function normalizeRole(value) {
  if (typeof value === "string") {
    return value.trim().toUpperCase().replace(/^ROLE_/, "")
  }

  if (value && typeof value === "object") {
    return normalizeRole(
      value.roleName ?? value.name ?? value.authority ?? value.role
    )
  }

  return null
}

export function ProtectedRoute({ children, allowedRoles }) {
  const { userObj, role } = useSelector((state) => state.user || {})
  const isLoggedIn = useSelector(selectIsLoggedIn)

  if (!isLoggedIn) {
    return <Navigate to="/login" replace />
  }

  if (Array.isArray(allowedRoles) && allowedRoles.length > 0) {
    const currentRole = normalizeRole(
      role ?? userObj?.role ?? userObj?.data?.role
    )

    const allowed = allowedRoles.map(normalizeRole)

    if (!currentRole || !allowed.includes(currentRole)) {
      return <Navigate to="/isms/dashboard" replace />
    }
  }

  return children
}
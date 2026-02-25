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

export function ProtectedRoute({ children }) {
  const isLoggedIn = useSelector(selectIsLoggedIn)
  if (!isLoggedIn) return <Navigate to="/login" replace />
  return children
}

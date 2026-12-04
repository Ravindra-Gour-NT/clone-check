import React from "react"
import { Navigate } from "react-router-dom"
import { useSelector } from "react-redux"
import { getDefaultLandingPath } from "../utils/authClaims.js"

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

export function DefaultRedirect() {
  const isLoggedIn = useSelector(selectIsLoggedIn)
  return <Navigate to={isLoggedIn ? getDefaultLandingPath() : "/login"} replace />
}

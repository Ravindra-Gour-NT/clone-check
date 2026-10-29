import React from "react"
import Header from "../../components/Header.jsx"
import { UsersContent } from "./UsersContent.jsx"
import "../../assets/css/custom-css/Dashboard.css"
import "./users.css"

/**
 * Users page shell — wraps Header + UsersContent.
 * Accessible to: PORTAL_ADMIN, ORG_ADMIN, DEPT_HEAD.
 */
function Users() {
  return (
    <div className="dashboard-page users-page">
      <Header />
      <div className="users-page-body">
        <UsersContent />
      </div>
    </div>
  )
}

export default Users

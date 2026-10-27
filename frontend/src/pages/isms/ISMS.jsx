// import React from "react"
// import { Button } from "../../components/button/Button.jsx"
// import { useLocation, Link } from "react-router-dom"
// import Header from "../../components/Header.jsx"
// import { TrustServiceCriteriaContent } from "./TrustServiceCriteriaContent.jsx"
// import { ControlFamiliesContent } from "./ControlFamiliesContent.jsx"
// import { ControlDetailView } from "./ControlDetailView.jsx"
// import { ControlsContent } from "./ControlsContent.jsx"
// import { ISMSDashboardContent } from "./ISMSDashboardContent.jsx"
// import { PolicyRepositoryContent } from "./PolicyRepositoryContent.jsx"
// import { ProjectTemplatesContent } from "./ProjectTemplatesContent.jsx"
// import { ProjectScopingContent } from "./ProjectScopingContent.jsx"
// import { MyTasksContent } from "./MyTasksContent.jsx"
// import { ReviewQueueContent } from "./ReviewQueueContent.jsx"
// import "../../assets/css/custom-css/Dashboard.css"
// import "../../assets/css/custom-css/ISMS.css"
// import iconDashboard from "../../assets/icons/dashboard.svg"
// import iconDocument from "../../assets/icons/document.svg"
// import iconTemplate from "../../assets/icons/list.svg"
// import iconTrust from "../../assets/icons/trust.svg"
// import iconFamilies from "../../assets/icons/families.svg"
// import iconBook from "../../assets/icons/book.svg"
// import iconReports from "../../assets/icons/reports.svg"
// import iconScoping from "../../assets/icons/scoping.svg"
// import iconTasks from "../../assets/icons/tasks.svg"
// import iconReviewQueue from "../../assets/icons/review-queue.svg"

// const SIDEBAR_ITEMS = [
//   { key: "isms-dashboard", label: "ISMS Dashboard", path: "/isms", icon: "dashboard" },
//   { key: "project-templates", label: "Project Templates", path: "/isms/project-templates", icon: "template" },
//   { key: "project-scoping", label: "Project Scoping", path: "/isms/project-scoping", icon: "scoping" },
//   { key: "controls", label: "Controls", path: "/isms/controls", icon: "document" },
//   { key: "my-tasks", label: "My Tasks", path: "/isms/my-tasks", icon: "tasks" },
//   { key: "review-queue", label: "Review Queue", path: "/isms/review-queue", icon: "reviewQueue" },
//   { key: "trust-service-criteria", label: "Trust Service Criteria", path: "/isms/trust-service-criteria", icon: "trust" },
//   { key: "control-families", label: "Control Families", path: "/isms/control-families", icon: "families" },
//   { key: "policy-repository", label: "Policy Repository", path: "/isms/policy-repository", icon: "book" },
//   { key: "reports", label: "Reports", path: "/isms/reports", icon: "reports" },
// ]

// const ICON_MAP = {
//   dashboard: iconDashboard,
//   template: iconTemplate,
//   document: iconDocument,
//   trust: iconTrust,
//   families: iconFamilies,
//   book: iconBook,
//   reports: iconReports,
//   scoping: iconScoping,
//   tasks: iconTasks,
//   reviewQueue: iconReviewQueue,
// }

// function ISMS() {
//   const location = useLocation()
//   const pathname = location.pathname.replace(/\/$/, "") || "/isms"
//   const controlDetailMatch = pathname.match(/^\/isms\/controls\/([^/]+)$/)
//   const controlIdFromUrl = controlDetailMatch ? controlDetailMatch[1] : null

//   const activeSidebarKey = (() => {
//     const pathname = location.pathname.replace(/\/$/, "") || "/isms"
//     const matches = SIDEBAR_ITEMS.filter((item) => pathname === item.path || pathname.startsWith(item.path + "/"))
//     const current = matches.sort((a, b) => b.path.length - a.path.length)[0]
//     return current ? current.key : "isms-dashboard"
//   })()

//   return (
//     <div className="dashboard-page isms-page">
//       <Header />
//       <h1 className="isms-page-title">{activeSidebarKey === "reports" ? "ISMS Reports" : "ISMS Dashboard"}</h1>

//       <div className="isms-layout">
//         <aside className="isms-sidebar">
//           <ul className="isms-sidebar-nav">
//             {SIDEBAR_ITEMS.map((item) => {
//               const iconSrc = ICON_MAP[item.icon] || iconDocument
//               return (
//                 <li key={item.key} className={`isms-sidebar-item ${activeSidebarKey === item.key ? "active" : ""}`}>
//                   <Link to={item.path} className="isms-sidebar-link">
//                     <img src={iconSrc} alt="" className="isms-sidebar-icon" aria-hidden="true" />
//                     {item.label}
//                   </Link>
//                 </li>
//               )
//             })}
//           </ul>
//         </aside>

//         <section className="isms-main">
//           {controlIdFromUrl ? (
//             <ControlDetailView controlId={controlIdFromUrl} />
//           ) : activeSidebarKey === "project-templates" ? (
//             <ProjectTemplatesContent />
//           ) : activeSidebarKey === "project-scoping" ? (
//             <ProjectScopingContent />
//           ) : activeSidebarKey === "my-tasks" ? (
//             <MyTasksContent />
//           ) : activeSidebarKey === "review-queue" ? (
//             <ReviewQueueContent />
//           ) : activeSidebarKey === "trust-service-criteria" ? (
//             <TrustServiceCriteriaContent />
//           ) : activeSidebarKey === "control-families" ? (
//             <ControlFamiliesContent />
//           ) : activeSidebarKey === "policy-repository" ? (
//             <PolicyRepositoryContent />
//           ) : activeSidebarKey === "controls" ? (
//             <ControlsContent />
//           ) : activeSidebarKey === "isms-dashboard" ? (
//             <ISMSDashboardContent />
//           ) : activeSidebarKey === "reports" ? (
//             <>
//               <h2 className="isms-main-title">ISMS Reports</h2>
//               <div className="isms-content-placeholder">Reports functionality coming soon...</div>
//             </>
//           ) : (
//             <>
//               <h2 className="isms-main-title">ISMS Dashboard</h2>
//               <div className="isms-content-placeholder">Select a section from the sidebar</div>
//             </>
//           )}
//         </section>
//       </div>
//     </div>
//   )
// }

// export default ISMS



import React from "react"
import { Navigate, useLocation, Link } from "react-router-dom"
import { useSelector } from "react-redux"
import Header from "../../components/Header.jsx"
import { TrustServiceCriteriaContent } from "./TrustServiceCriteriaContent.jsx"
import { ControlFamiliesContent } from "./ControlFamiliesContent.jsx"
import { ControlDetailView } from "./ControlDetailView.jsx"
import { ControlsContent } from "./ControlsContent.jsx"
import { ISMSDashboardContent } from "./ISMSDashboardContent.jsx"
import { PolicyRepositoryContent } from "./PolicyRepositoryContent.jsx"
import { ProjectTemplatesContent } from "./ProjectTemplatesContent.jsx"
import { ProjectScopingContent } from "./ProjectScopingContent.jsx"
import { MyTasksContent } from "./MyTasksContent.jsx"
import { ReviewQueueContent } from "./ReviewQueueContent.jsx"
import { OrganizationsContent } from "./OrganizationsContent.jsx"
import "../../assets/css/custom-css/Dashboard.css"
import "../../assets/css/custom-css/ISMS.css"
import iconDashboard from "../../assets/icons/dashboard.svg"
import iconDocument from "../../assets/icons/document.svg"
import iconTemplate from "../../assets/icons/list.svg"
import iconTrust from "../../assets/icons/trust.svg"
import iconFamilies from "../../assets/icons/families.svg"
import iconBook from "../../assets/icons/book.svg"
import iconReports from "../../assets/icons/reports.svg"
import iconScoping from "../../assets/icons/scoping.svg"
import iconTasks from "../../assets/icons/tasks.svg"
import iconReviewQueue from "../../assets/icons/review-queue.svg"
import iconOrganization from "../../assets/icons/organization.svg"

const SIDEBAR_ITEMS = [
  { key: "isms-dashboard", label: "ISMS Dashboard", path: "/isms", icon: "dashboard" },
  { key: "project-templates", label: "Project Templates", path: "/isms/project-templates", icon: "template" },
  { key: "project-scoping", label: "Project Scoping", path: "/isms/project-scoping", icon: "scoping" },
  { key: "controls", label: "Controls", path: "/isms/controls", icon: "document" },
  { key: "my-tasks", label: "My Tasks", path: "/isms/my-tasks", icon: "tasks" },
  { key: "review-queue", label: "Review Queue", path: "/isms/review-queue", icon: "reviewQueue" },
  { key: "trust-service-criteria", label: "Trust Service Criteria", path: "/isms/trust-service-criteria", icon: "trust" },
  { key: "control-families", label: "Control Families", path: "/isms/control-families", icon: "families" },
  { key: "organizations", label: "Organizations", path: "/isms/organizations", icon: "organization", adminOnly: true },
  { key: "policy-repository", label: "Policy Repository", path: "/isms/policy-repository", icon: "book" },
  { key: "reports", label: "Reports", path: "/isms/reports", icon: "reports" },
]

const ICON_MAP = {
  dashboard: iconDashboard,
  template: iconTemplate,
  document: iconDocument,
  trust: iconTrust,
  families: iconFamilies,
  book: iconBook,
  reports: iconReports,
  scoping: iconScoping,
  tasks: iconTasks,
  reviewQueue: iconReviewQueue,
  organization: iconOrganization,
}

function ISMS() {
  const location = useLocation()
  const { role, userObj } = useSelector((state) => state.user || {})

  const roleValue = role ?? userObj?.role ?? userObj?.data?.role
  const currentRole =
    typeof roleValue === "string"
      ? roleValue.trim().toUpperCase().replace(/^ROLE_/, "")
      : String(
          roleValue?.roleName ??
          roleValue?.name ??
          roleValue?.authority ??
          ""
        ).trim().toUpperCase().replace(/^ROLE_/, "")

  const isPortalAdmin = ["ADMIN", "PORTAL_ADMIN"].includes(currentRole)

  if (
    location.pathname.startsWith("/isms/organizations") &&
    !isPortalAdmin
  ) {
    return <Navigate to="/dashboard" replace />
  }

  const pathname = location.pathname.replace(/\/$/, "") || "/isms"
  const controlDetailMatch = pathname.match(/^\/isms\/controls\/([^/]+)$/)
  const controlIdFromUrl = controlDetailMatch
    ? controlDetailMatch[1]
    : null

  const activeSidebarKey = (() => {
    const currentPath = location.pathname.replace(/\/$/, "") || "/isms"
    const matches = SIDEBAR_ITEMS.filter(
      (item) =>
        currentPath === item.path ||
        currentPath.startsWith(item.path + "/")
    )
    const current = matches.sort(
      (a, b) => b.path.length - a.path.length
    )[0]

    return current ? current.key : "isms-dashboard"
  })()

  return (
    <div className="dashboard-page isms-page">
      <Header />
      <h1 className="isms-page-title">
        {activeSidebarKey === "reports"
          ? "ISMS Reports"
          : activeSidebarKey === "organizations"
            ? "Organizations"
            : "ISMS Dashboard"}
      </h1>

      <div className="isms-layout">
        <aside className="isms-sidebar">
          <ul className="isms-sidebar-nav">
            {SIDEBAR_ITEMS
              .filter((item) => !item.adminOnly || isPortalAdmin)
              .map((item) => {
                const iconSrc = ICON_MAP[item.icon] || iconDocument

                return (
                  <li
                    key={item.key}
                    className={`isms-sidebar-item ${
                      activeSidebarKey === item.key ? "active" : ""
                    }`}
                  >
                    <Link to={item.path} className="isms-sidebar-link">
                      <img
                        src={iconSrc}
                        alt=""
                        className="isms-sidebar-icon"
                        aria-hidden="true"
                      />
                      {item.label}
                    </Link>
                  </li>
                )
              })}
          </ul>
        </aside>

        <section className="isms-main">
          {controlIdFromUrl ? (
            <ControlDetailView controlId={controlIdFromUrl} />
          ) : activeSidebarKey === "project-templates" ? (
            <ProjectTemplatesContent />
          ) : activeSidebarKey === "project-scoping" ? (
            <ProjectScopingContent />
          ) : activeSidebarKey === "my-tasks" ? (
            <MyTasksContent />
          ) : activeSidebarKey === "review-queue" ? (
            <ReviewQueueContent />
          ) : activeSidebarKey === "trust-service-criteria" ? (
            <TrustServiceCriteriaContent />
          ) : activeSidebarKey === "control-families" ? (
            <ControlFamiliesContent />
          ) : activeSidebarKey === "organizations" ? (
            <OrganizationsContent />
          ) : activeSidebarKey === "policy-repository" ? (
            <PolicyRepositoryContent />
          ) : activeSidebarKey === "controls" ? (
            <ControlsContent />
          ) : activeSidebarKey === "isms-dashboard" ? (
            <ISMSDashboardContent />
          ) : activeSidebarKey === "reports" ? (
            <>
              <h2 className="isms-main-title">ISMS Reports</h2>
              <div className="isms-content-placeholder">
                Reports functionality coming soon...
              </div>
            </>
          ) : (
            <>
              <h2 className="isms-main-title">ISMS Dashboard</h2>
              <div className="isms-content-placeholder">
                Select a section from the sidebar
              </div>
            </>
          )}
        </section>
      </div>
    </div>
  )
}

export default ISMS
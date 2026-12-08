import React from "react"
import { Navigate } from "react-router-dom"
import { useSelector } from "react-redux"
import { useLocation, Link } from "react-router-dom"
import Header from "../../components/Header.jsx"

import { TrustServiceCriteriaContent } from "./TrustServiceCriteriaContent.jsx"
import { ControlFamiliesContent } from "./ControlFamiliesContent.jsx"
import { ControlDetailView } from "./ControlDetailView.jsx"
import { ControlsContent } from "./ControlsContent.jsx"
import { ISMSDashboardContent } from "./ISMSDashboardContent.jsx"
import { PolicyRepositoryContent } from "./PolicyRepositoryContent.jsx"
import { ProjectTemplatesContent } from "./ProjectTemplatesContent.jsx"
import { ProjectsContent } from "./ProjectsContent.jsx"
import { ProjectScopingContent } from "./ProjectScopingContent.jsx"
import { MyTasksContent } from "./MyTasksContent.jsx"
import { ReviewQueueContent } from "./ReviewQueueContent.jsx"
import { OrganizationProfileContent, OrganizationsContent } from "./OrganizationsContent.jsx"
import { DepartmentsContent } from "./DepartmentsContent.jsx"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"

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
  {
    key: "isms-dashboard",
    label: "ISMS Dashboard",
    path: "/isms",
    icon: "dashboard",
  },
  {
    key: "projects",
    label: "Projects",
    path: "/isms/projects",
    icon: "template",
  },
  {
    key: "project-templates",
    label: "Project Templates",
    path: "/isms/project-templates",
    icon: "template",
    portalAdminOnly: true,
  },
  {
    key: "project-scoping",
    label: "Project Scoping",
    path: "/isms/project-scoping",
    icon: "scoping",
    hideFromPortalAdmin: true,
  },
  {
    key: "controls",
    label: "Controls",
    path: "/isms/controls",
    icon: "document",
  },
  {
    key: "my-tasks",
    label: "My Tasks",
    path: "/isms/my-tasks",
    icon: "tasks",
    hideFromPortalAdmin: true,
  },
  {
    key: "review-queue",
    label: "Review Queue",
    path: "/isms/review-queue",
    icon: "reviewQueue",
    hideFromPortalAdmin: true,
  },
  {
    key: "trust-service-criteria",
    label: "Trust Service Criteria",
    path: "/isms/trust-service-criteria",
    icon: "trust",
  },
  {
    key: "control-families",
    label: "Control Families",
    path: "/isms/control-families",
    icon: "families",
  },
  {
    key: "organizations",
    label: "Organizations",
    path: "/isms/organizations",
    icon: "organization",
    adminOnly: true,
  },
  {
    key: "departments",
    label: "Departments",
    path: "/isms/departments",
    icon: "families",
  },
  {
    key: "policy-repository",
    label: "Policy Repository",
    path: "/isms/policy-repository",
    icon: "book",
  },
  {
    key: "reports",
    label: "Reports",
    path: "/isms/reports",
    icon: "reports",
  },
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

  const { userObj } = useSelector(
    (state) => state.user || {}
  )

  const claims = getAuthClaims()
  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isDepartmentHead = hasAnyRole(claims, "DEPT_HEAD")
  const isEvidenceCollectorOnly =
    hasAnyRole(claims, "EVIDENCE_COLLECTOR") &&
    !hasAnyRole(
      claims,
      "ADMIN",
      "PORTAL_ADMIN",
      "ORG_ADMIN",
      "DEPT_HEAD",
      "DEPT_INTERNAL_AUDITOR",
      "ORG_INTERNAL_AUDITOR",
      "EXTERNAL_AUDITOR"
    )
  const organizationName =
    userObj?.organizationName ??
    userObj?.organization?.name ??
    userObj?.data?.organizationName ??
    userObj?.data?.organization?.name

  if (
    location.pathname.startsWith("/isms/organizations") &&
    !isPortalAdmin
  ) {
    return <Navigate to="/isms/dashboard" replace />
  }
  if (
    location.pathname.startsWith("/isms/project-templates") &&
    !isPortalAdmin
  ) {
    return <Navigate to="/isms/dashboard" replace />
  }
  if (
    location.pathname.startsWith("/isms/project-scoping") &&
    isEvidenceCollectorOnly
  ) {
    return <Navigate to="/isms/my-tasks" replace />
  }

  const pathname =
    location.pathname.replace(/\/$/, "") || "/isms"

  const controlDetailMatch = pathname.match(
    /^\/isms\/controls\/([^/]+)$/
  )

  const controlIdFromUrl = controlDetailMatch
    ? controlDetailMatch[1]
    : null
  const organizationProfileMatch = pathname.match(
    /^\/isms\/organizations\/([^/]+)$/
  )
  const organizationIdFromUrl = organizationProfileMatch
    ? organizationProfileMatch[1]
    : null

  const activeSidebarKey = (() => {
    const currentPath =
      location.pathname.replace(/\/$/, "") || "/isms"

    const matches = SIDEBAR_ITEMS.filter(
      (item) =>
        currentPath === item.path ||
        currentPath.startsWith(item.path + "/")
    )

    const current = matches.sort(
      (a, b) => b.path.length - a.path.length
    )[0]

    return current
      ? current.key
      : "isms-dashboard"
  })()

  return (
    <div className="dashboard-page isms-page">

      <Header />

      <div className="isms-layout">

        {/* Sidebar */}
        <aside className="isms-sidebar">
          <ul className="isms-sidebar-nav">

            {SIDEBAR_ITEMS
              .filter(
                (item) =>
                  (!item.adminOnly || isPortalAdmin) &&
                  (!item.portalAdminOnly || isPortalAdmin) &&
                  !(item.hideFromPortalAdmin && isPortalAdmin) &&
                  !(item.key === "project-scoping" && isEvidenceCollectorOnly) &&
                  !(item.key === "review-queue" && isEvidenceCollectorOnly) &&
                  !(isDepartmentHead && ["projects", "departments"].includes(item.key))
              )
              .map((item) => {
                const iconSrc =
                  ICON_MAP[item.icon] || iconDocument

                return (
                  <li
                    key={item.key}
                    className={`isms-sidebar-item ${
                      activeSidebarKey === item.key
                        ? "active"
                        : ""
                    }`}
                  >
                    <Link
                      to={item.path}
                      className="isms-sidebar-link"
                    >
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

        {/* Main content */}
        <section className="isms-main">

          {controlIdFromUrl ? (
            <ControlDetailView
              controlId={controlIdFromUrl}
            />
          ) : organizationIdFromUrl ? (
            <OrganizationProfileContent organizationId={organizationIdFromUrl} />
          ) : activeSidebarKey === "projects" ? (
            <ProjectsContent />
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
          ) : activeSidebarKey === "departments" ? (
            <DepartmentsContent />
          ) : activeSidebarKey === "policy-repository" ? (
            <PolicyRepositoryContent />
          ) : activeSidebarKey === "controls" ? (
            <ControlsContent />
          ) : activeSidebarKey === "isms-dashboard" ? (
            <ISMSDashboardContent organizationName={organizationName} />
          ) : activeSidebarKey === "reports" ? (
            <>
              <h2 className="isms-main-title">
                ISMS Reports
              </h2>

              <div className="isms-content-placeholder">
                Reports functionality coming soon...
              </div>
            </>
          ) : (
            <>
              <h2 className="isms-main-title">
               isms
              </h2>

              <div className="isms-content-placeholder">
                Select a section from the sidebar
              </div>
            </>
          )
          }

        </section>
      </div>
    </div>
  )
}

export default ISMS
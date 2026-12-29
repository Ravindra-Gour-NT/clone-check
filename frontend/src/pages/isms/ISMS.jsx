import React, { lazy, Suspense } from "react"
import { Navigate } from "react-router-dom"
import { useSelector } from "react-redux"
import { useLocation, Link } from "react-router-dom"
import Header from "../../components/Header.jsx"

const TrustServiceCriteriaContent = lazy(() => import("./TrustServiceCriteriaContent.jsx")
  .then((module) => ({ default: module.TrustServiceCriteriaContent })))
const ControlFamiliesContent = lazy(() => import("./ControlFamiliesContent.jsx")
  .then((module) => ({ default: module.ControlFamiliesContent })))
const ControlDetailView = lazy(() => import("./ControlDetailView.jsx")
  .then((module) => ({ default: module.ControlDetailView })))
const ControlsContent = lazy(() => import("./ControlsContent.jsx")
  .then((module) => ({ default: module.ControlsContent })))
const ISMSDashboardContent = lazy(() => import("./ISMSDashboardContent.jsx")
  .then((module) => ({ default: module.ISMSDashboardContent })))
const PolicyRepositoryContent = lazy(() => import("./PolicyRepositoryContent.jsx")
  .then((module) => ({ default: module.PolicyRepositoryContent })))
const ProjectTemplatesContent = lazy(() => import("./ProjectTemplatesContent.jsx")
  .then((module) => ({ default: module.ProjectTemplatesContent })))
const ProjectsContent = lazy(() => import("./ProjectsContent.jsx")
  .then((module) => ({ default: module.ProjectsContent })))
const ProjectScopingContent = lazy(() => import("./ProjectScopingContent.jsx")
  .then((module) => ({ default: module.ProjectScopingContent })))
const MyTasksContent = lazy(() => import("./MyTasksContent.jsx")
  .then((module) => ({ default: module.MyTasksContent })))
const ReviewQueueContent = lazy(() => import("./ReviewQueueContent.jsx")
  .then((module) => ({ default: module.ReviewQueueContent })))
const OrganizationProfileContent = lazy(() => import("./OrganizationsContent.jsx")
  .then((module) => ({ default: module.OrganizationProfileContent })))
const OrganizationsContent = lazy(() => import("./OrganizationsContent.jsx")
  .then((module) => ({ default: module.OrganizationsContent })))
const DepartmentsContent = lazy(() => import("./DepartmentsContent.jsx")
  .then((module) => ({ default: module.DepartmentsContent })))
import { getAuthClaims, getDefaultLandingPath, hasAnyRole } from "../../utils/authClaims.js"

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
    allowedRoles: ["PORTAL_ADMIN", "ADMIN", "ORG_ADMIN", "DEPT_HEAD"],
  },
  {
    key: "projects",
    label: "Projects",
    path: "/isms/projects",
    icon: "template",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN", "ORG_ADMIN"],
  },
  {
    key: "project-templates",
    label: "Project Templates",
    path: "/isms/project-templates",
    icon: "template",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN"],
  },
  {
    key: "project-scoping",
    label: "Project Scope",
    path: "/isms/project-scoping",
    icon: "scoping",
    hideFromPortalAdmin: true,
  },
  {
    key: "controls",
    label: "Controls",
    path: "/isms/controls",
    icon: "document",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN", "ORG_ADMIN", "DEPT_HEAD"],
  },
  {
    key: "my-tasks",
    label: "My Tasks",
    path: "/isms/my-tasks",
    icon: "tasks",
    allowedRoles: ["EVIDENCE_COLLECTOR"],
  },
  {
    key: "review-queue",
    label: "Review Queue",
    path: "/isms/review-queue",
    icon: "reviewQueue",
    hideFromPortalAdmin: true,
    allowedRoles: [
      "ORG_ADMIN",
      "DEPT_HEAD",
      "ORG_INTERNAL_AUDITOR",
      "EXTERNAL_AUDITOR",
    ],
  },
  {
    key: "trust-service-criteria",
    label: "Trust Service Criteria",
    path: "/isms/trust-service-criteria",
    icon: "trust",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN", "ORG_ADMIN", "DEPT_HEAD"],
  },
  {
    key: "control-families",
    label: "Control Families",
    path: "/isms/control-families",
    icon: "families",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN", "ORG_ADMIN", "DEPT_HEAD"],
  },
  {
    key: "organizations",
    label: "Organizations",
    path: "/isms/organizations",
    icon: "organization",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN"],
  },
  {
    key: "departments",
    label: "Departments",
    path: "/isms/departments",
    icon: "families",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN", "ORG_ADMIN"],
  },
  {
    key: "policy-repository",
    label: "Policy ",
    path: "/isms/policy",
    icon: "book",
    allowedRoles: ["PORTAL_ADMIN", "ADMIN", "ORG_ADMIN", "DEPT_HEAD"],
  },
  {
    key: "reports",
    label: "Reports",
    path: "/isms/reports",
    icon: "reports",
    allowedRoles: [
      "PORTAL_ADMIN",
      "ADMIN",
      "ORG_ADMIN",
      "DEPT_HEAD",
      "ORG_INTERNAL_AUDITOR",
      "EXTERNAL_AUDITOR",
    ],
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
  const isOrgAdmin = hasAnyRole(claims, "ORG_ADMIN")
  const isDepartmentHead = hasAnyRole(claims, "DEPT_HEAD")
  const isDepartmentHeadOnly = isDepartmentHead && !isPortalAdmin && !isOrgAdmin
  const isExternalAuditorOnly =
    hasAnyRole(claims, "EXTERNAL_AUDITOR") &&
    !hasAnyRole(
      claims,
      "ADMIN",
      "PORTAL_ADMIN",
      "ORG_ADMIN",
      "DEPT_HEAD",
      "ORG_INTERNAL_AUDITOR"
    )
  const isEvidenceCollectorOnly =
    hasAnyRole(claims, "EVIDENCE_COLLECTOR") &&
    !hasAnyRole(
      claims,
      "ADMIN",
      "PORTAL_ADMIN",
      "ORG_ADMIN",
      "DEPT_HEAD",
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
  if (
    location.pathname.startsWith("/isms/project-scoping") &&
    isDepartmentHeadOnly
  ) {
    return <Navigate to="/isms/dashboard" replace />
  }
  if (
    (location.pathname.startsWith("/isms/project-scoping") ||
      location.pathname.startsWith("/isms/reports")) &&
    isExternalAuditorOnly
  ) {
    return <Navigate to="/isms/review-queue" replace />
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

  const activeItem = (() => {
    const matches = SIDEBAR_ITEMS.filter(
      (item) =>
        pathname === item.path ||
        pathname.startsWith(item.path + "/")
    )

    return (
      matches.sort((a, b) => b.path.length - a.path.length)[0] ??
      SIDEBAR_ITEMS[0]
    )
  })()

  const activeSidebarKey = activeItem.key

  const landingPath = getDefaultLandingPath(claims.roles)
  if (
    claims.roles.length > 0 &&
    activeItem.allowedRoles &&
    !hasAnyRole(claims, ...activeItem.allowedRoles) &&
    pathname !== landingPath
  ) {
    return <Navigate to={landingPath} replace />
  }

  const visibleSidebarItems = SIDEBAR_ITEMS.filter(
    (item) => !item.allowedRoles || hasAnyRole(claims, ...item.allowedRoles)
  )

  return (
    <div className="dashboard-page isms-page">

      <Header />

      <div className={`isms-layout ${["my-tasks", "review-queue"].includes(activeSidebarKey) ? "isms-layout--full-height" : ""}`}>

        {/* Sidebar */}
        <aside className="isms-sidebar">
          <ul className="isms-sidebar-nav">

            {visibleSidebarItems
              .filter(
                (item) =>
                  (!item.adminOnly || isPortalAdmin) &&
                  (!item.portalAdminOnly || isPortalAdmin) &&
                  !(item.hideFromPortalAdmin && isPortalAdmin) &&
                  !(item.key === "project-scoping" && isEvidenceCollectorOnly) &&
                  !(item.key === "review-queue" && isEvidenceCollectorOnly) &&
                  !(isDepartmentHead && ["projects", "departments"].includes(item.key)) &&
                  !(isDepartmentHeadOnly && item.key === "project-scoping") &&
                  !(isExternalAuditorOnly && ["project-scoping", "reports"].includes(item.key))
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

          <Suspense fallback={<div className="isms-content-loading" role="status">Loading page...</div>}>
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
          </Suspense>

        </section>
      </div>
    </div>
  )
}

export default ISMS
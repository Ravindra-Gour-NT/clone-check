import React, { useEffect, useMemo, useRef, useState } from "react"
import { Link, useLocation, useNavigate } from "react-router-dom"
import { useDispatch, useSelector } from "react-redux"
import { logout } from "../store/slice/userSlice.js"
import { showSuccessMessage } from "../service/messageService.js"
import { clearAll as clearApiCache } from "../service/apiCache.js"
import { normalizeRoleName } from "../pages/users/utils/usersHelpers.js"
import "../assets/css/custom-css/header.css"

const ALL_NAV_TABS = [
  { key: "isms", label: "ISMS", path: "/isms" },
  { key: "users", label: "Users", path: "/isms/users" },
]

function Header() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const location = useLocation()
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const accountMenuRef = useRef(null)

  const { userObj, role } = useSelector((state) => state.user || {})
  const firstName = String(
    userObj?.firstName ?? userObj?.data?.firstName ?? ""
  ).trim()
  const lastName = String(
    userObj?.lastName ?? userObj?.data?.lastName ?? ""
  ).trim()
  const profileName = String(
    userObj?.fullName ??
    userObj?.data?.fullName ??
    [firstName, lastName].filter(Boolean).join(" ")
  ).trim() || "My Profile"
  const profileEmail = String(
    userObj?.email ?? userObj?.data?.email ?? ""
  ).trim()
  const profileInitials =
    [firstName, lastName]
      .filter(Boolean)
      .map((name) => name[0])
      .join("")
      .toUpperCase() || "U"
  const organizationName = String(
    userObj?.organizationName ??
    userObj?.organization?.name ??
    userObj?.data?.organizationName ??
    userObj?.data?.organization?.name ??
    ""
  ).trim()
  const currentRole = normalizeRoleName(
    (typeof role === "string" ? role : null) ??
    role?.roleName ??
    (typeof userObj?.role === "string" ? userObj.role : null) ??
    userObj?.role?.roleName ??
    userObj?.roleName ??
    (typeof userObj?.data?.role === "string" ? userObj.data.role : null) ??
    userObj?.data?.role?.roleName ??
    userObj?.data?.roleName ??
    null
  )

  // Only ORG_ADMIN and DEPT_HEAD can see Users navigation
  const canSeeUsers = currentRole === "ORG_ADMIN" || currentRole === "DEPT_HEAD"

  const visibleNavTabs = useMemo(() => {
    return ALL_NAV_TABS.filter((tab) => tab.key !== "users" || canSeeUsers)
  }, [canSeeUsers])

  const activeItem = useMemo(() => {
    const current = visibleNavTabs
      .filter(
        (item) =>
          location.pathname === item.path ||
          location.pathname.startsWith(`${item.path}/`)
      )
      .sort((a, b) => b.path.length - a.path.length)[0]
    if (current) return current.label
    return location.pathname.startsWith("/profile") ? "" : "Dashboard"
  }, [location.pathname, visibleNavTabs])

  const handleNavClick = () => {
    setMobileMenuOpen(false)
  }

  const toggleMobileMenu = () => {
    setMobileMenuOpen((prev) => !prev)
  }

  const handleProfileBack = () => {
    const previousPath = location.state?.from
    const previousPathname =
      typeof previousPath === "string" ? previousPath.split(/[?#]/, 1)[0] : ""
    const hasSafePreviousPath =
      typeof previousPath === "string" &&
      previousPath.startsWith("/") &&
      !previousPath.startsWith("//") &&
      previousPathname.replace(/\/+$/, "") !== "/profile"

    navigate(hasSafePreviousPath ? previousPath : "/isms/dashboard", { replace: true })
  }

  useEffect(() => {
    if (!mobileMenuOpen) return undefined

    const closeOnOutsideClick = (event) => {
      if (!accountMenuRef.current?.contains(event.target)) {
        setMobileMenuOpen(false)
      }
    }

    document.addEventListener("pointerdown", closeOnOutsideClick)
    return () => {
      document.removeEventListener("pointerdown", closeOnOutsideClick)
    }
  }, [mobileMenuOpen])

  const handleLogout = () => {
    clearApiCache()
    dispatch(logout())
    localStorage.clear()
    showSuccessMessage("Successfully Logged Out.")
    navigate("/login", { replace: true })
  }

  return (
    <header className="header">
      <div className="container">
        <div className="logo">
          <div className="logo-brand">
            <div className="logo-icon">ISMS</div>
            {organizationName && (
              <span className="logo-organization-name" title={organizationName}>
                {organizationName}
              </span>
            )}
          </div>
        </div>

        <nav className="nav">
          <ul className={`nav-list ${mobileMenuOpen ? "mobile-open" : ""}`}>
            {visibleNavTabs.map((item) => (
              <li key={item.key} className={`nav-item ${activeItem === item.label ? "active" : ""}`}>
                <Link
                  to={item.path}
                  className="nav-link"
                  onClick={handleNavClick}
                  aria-current={activeItem === item.label ? "page" : undefined}
                >
                  {item.label}
                </Link>
              </li>
            ))}

            <li className="nav-item cta-item" ref={accountMenuRef}>
              {location.pathname === "/profile" ? (
                <button
                  type="button"
                  className="hamburger-menu"
                  onClick={handleProfileBack}
                  aria-label="Go back to the previous page"
                  title="Go back"
                >
                  <svg
                    className="header-back-icon"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    aria-hidden="true"
                  >
                    <path d="M19 12H5" />
                    <path d="m12 19-7-7 7-7" />
                  </svg>
                </button>
              ) : (
                <>
                  <button
                    type="button"
                    className="hamburger-menu"
                    onClick={toggleMobileMenu}
                    aria-label={mobileMenuOpen ? "Close profile menu" : "Open profile menu"}
                    aria-expanded={mobileMenuOpen}
                    aria-controls="profile-menu"
                  >
                    <div className={`hamburger-icon ${mobileMenuOpen ? "open" : ""}`}>
                      <span />
                      <span />
                      <span />
                    </div>
                  </button>

                  {mobileMenuOpen && (
                    <ul className="ham-menus ham-menus--account" id="profile-menu">
                      <li>
                        <Link
                          to="/profile"
                          state={{
                            from: `${location.pathname}${location.search}${location.hash}`,
                          }}
                          className="dropdowns-link profile-menu-link"
                          aria-label={`Open profile for ${profileName}`}
                          onClick={handleNavClick}
                        >
                          <span className="profile-menu-avatar" aria-hidden="true">
                            {profileInitials}
                          </span>
                          <span className="profile-menu-identity">
                            <span className="profile-menu-name">{profileName}</span>
                            <span className="profile-menu-email">
                              {profileEmail || "Email not available"}
                            </span>
                          </span>
                        </Link>
                      </li>
                      <li>
                        <button
                          className="logout-hdr-btn"
                          onClick={handleLogout}
                        >
                          Logout
                        </button>
                      </li>
                    </ul>
                  )}
                </>
              )}
            </li>
          </ul>
        </nav>
      </div>
    </header>
  )
}

export default Header
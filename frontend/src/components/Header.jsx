// import React, { useMemo, useState } from "react"
// import { Link, useLocation, useNavigate } from "react-router-dom"
// import { useDispatch } from "react-redux"
// import { logout } from "../store/slice/userSlice.js"
// import { showSuccessMessage } from "../service/messageService.js"
// import { clearAll as clearApiCache } from "../service/apiCache.js"
// import "../assets/css/custom-css/header.css"

// const NAV_TABS = [
//   { key: "dashboard", label: "Dashboard", path: "/dashboard" },
//   { key: "account", label: "Account", path: "/account" },
//   { key: "isms", label: "ISMS", path: "/isms" },
// ]

// function Header() {
//   const dispatch = useDispatch()
//   const navigate = useNavigate()
//   const location = useLocation()
//   const [mobileMenuOpen, setMobileMenuOpen] = useState(false)

//   const activeItem = useMemo(() => {
//     const current = NAV_TABS.find((item) => location.pathname.startsWith(item.path))
//     return current ? current.label : "Dashboard"
//   }, [location.pathname])

//   const handleNavClick = () => {
//     setMobileMenuOpen(false)
//   }

//   const toggleMobileMenu = () => {
//     setMobileMenuOpen((prev) => !prev)
//   }

//   const handleLogout = () => {
//     clearApiCache()
//     dispatch(logout())
//     localStorage.clear()
//     showSuccessMessage("Successfully Logged Out.")
//     navigate("/login", { replace: true })
//   }

//   return (
//     <header className="header">
//       <div className="container">
//         <div className="logo">
//           <div className="logo-icon">ISMS</div>
//         </div>

//         <nav className="nav">
//           <ul className={`nav-list ${mobileMenuOpen ? "mobile-open" : ""}`}>
//             {NAV_TABS.map((item) => (
//               <li key={item.key} className={`nav-item ${activeItem === item.label ? "active" : ""}`}>
//                 <Link to={item.path} className="nav-link" onClick={handleNavClick}>
//                   {item.label}
//                 </Link>
//               </li>
//             ))}

//             <li className="nav-item cta-item">
//               <button className="hamburger-menu" onClick={toggleMobileMenu} aria-label="Toggle menu">
//                 <div className={`hamburger-icon ${mobileMenuOpen ? "open" : ""}`}>
//                   <span />
//                   <span />
//                   <span />
//                 </div>
//               </button>

//               {mobileMenuOpen && (
//                 <ul className="ham-menus">
//                   <li>
//                     <Link to="/profile" className="dropdowns-link" onClick={handleNavClick}>
//                       Profile
//                     </Link>
//                   </li>
//                   <li>
//                     <button className="logout-hdr-btn" onClick={handleLogout}>
//                       Logout
//                     </button>
//                   </li>
//                 </ul>
//               )}
//             </li>
//           </ul>
//         </nav>
//       </div>
//     </header>
//   )
// }

// export default Header




import React, { useMemo, useState } from "react"
import { Link, useLocation, useNavigate } from "react-router-dom"
import { useDispatch, useSelector } from "react-redux"
import { logout } from "../store/slice/userSlice.js"
import { showSuccessMessage } from "../service/messageService.js"
import { clearAll as clearApiCache } from "../service/apiCache.js"
import "../assets/css/custom-css/header.css"

const ALL_NAV_TABS = [
  { key: "dashboard", label: "Dashboard", path: "/dashboard" },
  { key: "account", label: "Account", path: "/account" },
  { key: "isms", label: "ISMS", path: "/isms" },
  { key: "users", label: "Users", path: "/users" },
]

function Header() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const location = useLocation()
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)

  const { userObj, role } = useSelector((state) => state.user || {})
  const organizationName = String(
    userObj?.organizationName ??
    userObj?.organization?.name ??
    userObj?.data?.organizationName ??
    userObj?.data?.organization?.name ??
    ""
  ).trim()
  const currentRole =
    (typeof role === "string" ? role : null) ??
    role?.roleName ??
    (typeof userObj?.role === "string" ? userObj.role : null) ??
    userObj?.role?.roleName ??
    userObj?.roleName ??
    (typeof userObj?.data?.role === "string" ? userObj.data.role : null) ??
    userObj?.data?.role?.roleName ??
    userObj?.data?.roleName ??
    null

  // Only ORG_ADMIN and DEPT_HEAD can see Users navigation
  const canSeeUsers = currentRole === "ORG_ADMIN" || currentRole === "DEPT_HEAD"

  const visibleNavTabs = useMemo(() => {
    return ALL_NAV_TABS.filter((tab) => tab.key !== "users" || canSeeUsers)
  }, [canSeeUsers])

  const activeItem = useMemo(() => {
    const current = visibleNavTabs.find((item) => location.pathname.startsWith(item.path))
    return current ? current.label : "Dashboard"
  }, [location.pathname, visibleNavTabs])

  const handleNavClick = () => {
    setMobileMenuOpen(false)
  }

  const toggleMobileMenu = () => {
    setMobileMenuOpen((prev) => !prev)
  }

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
                <Link to={item.path} className="nav-link" onClick={handleNavClick}>
                  {item.label}
                </Link>
              </li>
            ))}

            <li className="nav-item cta-item">
              <button
                className="hamburger-menu"
                onClick={toggleMobileMenu}
                aria-label="Toggle menu"
              >
                <div className={`hamburger-icon ${mobileMenuOpen ? "open" : ""}`}>
                  <span />
                  <span />
                  <span />
                </div>
              </button>

              {mobileMenuOpen && (
                <ul className="ham-menus">
                  <li>
                    <Link
                      to="/profile"
                      className="dropdowns-link"
                      onClick={handleNavClick}
                    >
                      Profile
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
            </li>
          </ul>
        </nav>
      </div>
    </header>
  )
}

export default Header
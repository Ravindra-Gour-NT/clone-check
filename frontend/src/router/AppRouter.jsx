import React from "react"
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom"
import { ProtectedRoute } from "./ProtectedRoute.jsx"
import { DefaultRedirect } from "./DefaultRedirect.jsx"
import Login from "../pages/login/Login.jsx"
import Dashboard from "../pages/dashboard/Dashboard.jsx"
import ForgetPassword from "../pages/forget-password/ForgetPassword.jsx"
import UpdatePassword from "../pages/update-password/UpdatePassword.jsx"
import Account from "../pages/account/Account.jsx"
import ISMS from "../pages/isms/ISMS.jsx"
import Users from "../pages/users/Users.jsx"
import Profile from "../pages/profile/Profile.jsx"

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/forget-password" element={<ForgetPassword />} />
        <Route path="/update-password" element={<UpdatePassword />} />
        <Route path="/reset-password" element={<UpdatePassword />} />
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <Dashboard />
            </ProtectedRoute>
          }
        />

        <Route
          path="/account"
          element={
            <ProtectedRoute>
              <Account />
            </ProtectedRoute>
          }
        />

        <Route
          path="/profile"
          element={
            <ProtectedRoute>
              <Profile />
            </ProtectedRoute>
          }
        />

        <Route
          path="/portal-admin/organizations"
          element={<Navigate to="/isms/organizations" replace />}
        />

        <Route
          path="/isms/*"
          element={
            <ProtectedRoute>
              <ISMS />
            </ProtectedRoute>
          }
        />
        <Route
          path="/users/*"
          element={
            <ProtectedRoute>
              <Users />
            </ProtectedRoute>
          }
        />
        <Route path="/" element={<DefaultRedirect />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    </BrowserRouter>
  )
}

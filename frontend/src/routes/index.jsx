import React from "react"
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom"
import { ProtectedRoute } from "../components/ProtectedRoute.jsx"
import { DefaultRedirect } from "../components/DefaultRedirect.jsx"
import Login from "../pages/login/Login.jsx"
import Dashboard from "../pages/dashboard/Dashboard.jsx"
import ForgetPassword from "../pages/forget-password/ForgetPassword.jsx"

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/forget-password" element={<ForgetPassword />} />
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <Dashboard />
            </ProtectedRoute>
          }
        />
        <Route path="/" element={<DefaultRedirect />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    </BrowserRouter>
  )
}

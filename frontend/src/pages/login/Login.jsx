import React, { useEffect, useState } from "react"
import { useNavigate, Link } from "react-router-dom"
import { useDispatch, useSelector } from "react-redux"
import { loginUser, clearError } from "../../store/userSlice.js"
import { isValidLoginEmail, isValidPassword } from "../../validations/InputValidator.js"
import { showSuccessMessage, showErrorMessage } from "../../services/messageService.js"

const PRODUCT_NAME = "ISMS"

function Login() {
  const navigate = useNavigate()
  const dispatch = useDispatch()
  const { userObj, role, loading, error } = useSelector((state) => state.user)

  const [formData, setFormData] = useState({ email: "", password: "" })
  const [emailError, setEmailError] = useState("")
  const [passwordError, setPasswordError] = useState("")
  const [showPassword, setShowPassword] = useState(false)

  const isLoggedIn =
    userObj != null &&
    (userObj?.data?.employeeId != null || userObj?.employeeId != null || Object.keys(userObj || {}).length > 0) &&
    (role != null || userObj?.role != null)

  useEffect(() => {
    if (isLoggedIn) {
      navigate("/dashboard", { replace: true })
    }
  }, [isLoggedIn, navigate])

  useEffect(() => {
    if (error) {
      showErrorMessage(error)
      dispatch(clearError())
    }
  }, [error, dispatch])

  const handleChange = (field, value) => {
    setFormData((prev) => ({ ...prev, [field]: value }))
    if (field === "email") setEmailError("")
    if (field === "password") setPasswordError("")
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    const email = formData.email.trim().toLowerCase()
    const password = formData.password

    const eErr = isValidLoginEmail(email)
    const pErr = isValidPassword(password)
    setEmailError(eErr)
    setPasswordError(pErr)

    if (eErr || pErr) {
      setFormData({ email: "", password: "" })
      return
    }

    const result = await dispatch(loginUser({ email, password }))
    if (result.meta?.requestStatus === "fulfilled") {
      showSuccessMessage("Login successful")
      navigate("/dashboard", { replace: true })
      if (typeof window !== "undefined") window.location.reload()
    }
  }

  return (
    <div className="login-page">
      <div className="login-container">
        <h1 className="login-title">Login</h1>
        <p className="login-subtitle">Access to {PRODUCT_NAME} Dashboard</p>

        <form onSubmit={handleSubmit} noValidate>
          <div className="form-group">
            <div className="input-container">
              <input
                type="email"
                className={`form-input ${emailError ? "error" : ""}`}
                placeholder={emailError || "Email"}
                value={formData.email}
                onChange={(e) => handleChange("email", e.target.value)}
                autoComplete="email"
              />
              {emailError && (
                <span className="warning-icon" aria-hidden>
                  !
                </span>
              )}
            </div>
          </div>

          <div className="form-group">
            <div className="password-input-container">
              <input
                type={showPassword ? "text" : "password"}
                className={`form-input ${passwordError ? "error" : ""}`}
                placeholder={passwordError || "Password"}
                value={formData.password}
                onChange={(e) => handleChange("password", e.target.value)}
                autoComplete="current-password"
              />
              <button
                type="button"
                className="password-toggle"
                onClick={() => setShowPassword((s) => !s)}
                aria-label={showPassword ? "Hide password" : "Show password"}
              >
                <EyeIcon open={showPassword} />
              </button>
            </div>
          </div>

          <button type="submit" className="login-button" disabled={loading}>
            {loading ? "Signing in…" : "Login"}
          </button>
        </form>

        <Link to="/forget-password" className="forgot-password">
          Forgot Password?
        </Link>

        <div className="divider">
          <span>Or</span>
        </div>

        {/* Google Sign-In: stub; enable when using @react-oauth/google and backend */}
        {false && (
          <button type="button" className="google-login-button" disabled>
            Sign in with Google
          </button>
        )}
      </div>
    </div>
  )
}

function EyeIcon({ open }) {
  if (open) {
    return (
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
        <path d="M17.94 17.94A10.07 10.07 0 0112 20c-7 0-11-8-11-8a18.45 18.45 0 015.06-5.94M9.9 4.24A9.12 9.12 0 0112 4c7 0 11 8 11 8a18.5 18.5 0 01-2.16 3.19m-6.72-1.07a3 3 0 11-4.24-4.24" />
        <line x1="1" y1="1" x2="23" y2="23" />
      </svg>
    )
  }
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
      <circle cx="12" cy="12" r="3" />
    </svg>
  )
}

export default Login

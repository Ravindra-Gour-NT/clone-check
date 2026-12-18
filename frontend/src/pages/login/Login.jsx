import React, { useEffect, useState } from "react"
import { useNavigate, Link } from "react-router-dom"
import { useDispatch, useSelector } from "react-redux"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { loginUser, clearError } from "../../store/slice/userSlice.js"
import { getDefaultLandingPath } from "../../utils/authClaims.js"
import { isValidLoginEmail, isValidPassword } from "../../utility/validators/InputValidator.js"
import { showSuccessMessage, showErrorMessage } from "../../service/messageService.js"
import iconEye from "../../assets/icons/eye.svg"
import iconEyeSlash from "../../assets/icons/eye-slash.svg"
import iconGoogle from "../../assets/icons/google.svg"

const PRODUCT_NAME = "ISMS"

function Login() {
  const navigate = useNavigate()
  const dispatch = useDispatch()
  const { userObj, role, loading, error } = useSelector((state) => state.user)

  const [formData, setFormData] = useState({ email: "", password: "" })
  const [emailError, setEmailError] = useState("")
  const [passwordError, setPasswordError] = useState("")
  const [showPassword, setShowPassword] = useState(false)

  const isLoggedIn = Boolean(
    userObj != null &&
      (userObj?.data?.employeeId != null ||
        userObj?.employeeId != null ||
        userObj?.userId != null ||
        (typeof userObj === "object" && Object.keys(userObj).length > 0)) &&
      (role != null || userObj?.role != null)
  )

  useEffect(() => {
    if (isLoggedIn) navigate(getDefaultLandingPath(), { replace: true })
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
    const email = (formData.email || "").trim().toLowerCase()
    const password = formData.password || ""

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
              <label className="sr-only" htmlFor="login-email">Email</label>
              <input
                id="login-email"
                type="email"
                className={`form-input ${emailError ? "error" : ""}`}
                placeholder="Email"
                value={formData.email}
                onChange={(e) => handleChange("email", e.target.value)}
                autoComplete="email"
                aria-invalid={Boolean(emailError)}
                aria-describedby={emailError ? "login-email-error" : undefined}
              />
              {emailError && (
                <span className="warning-icon error" aria-hidden>
                  !
                </span>
              )}
            </div>
            {emailError && (
              <span id="login-email-error" className="login-field-error" role="alert">
                {emailError}
              </span>
            )}
          </div>

          <div className="form-group">
            <div className="password-input-container">
              <label className="sr-only" htmlFor="login-password">Password</label>
              <input
                id="login-password"
                type={showPassword ? "text" : "password"}
                className={`form-input ${passwordError ? "error" : ""}`}
                placeholder="Password"
                value={formData.password}
                onChange={(e) => handleChange("password", e.target.value)}
                autoComplete="current-password"
                aria-invalid={Boolean(passwordError)}
                aria-describedby={passwordError ? "login-password-error" : undefined}
              />
              <button
                type="button"
                className="password-toggle"
                onClick={() => setShowPassword((s) => !s)}
                aria-label={showPassword ? "Hide password" : "Show password"}
              >
                <img src={showPassword ? iconEyeSlash : iconEye} alt="" className="eye-icon" aria-hidden="true" />
              </button>
            </div>
            {passwordError && (
              <span id="login-password-error" className="login-field-error" role="alert">
                {passwordError}
              </span>
            )}
          </div>

          <button
            type="submit"
            className="login-button"
            disabled={loading}
            aria-busy={loading || undefined}
          >
            {loading && <LoadingSpinner size="small" />}
            {loading ? "Signing in…" : "Login"}
          </button>
        </form>

        <Link to="/forget-password" className="forgot-password">
          Forgot Password?
        </Link>
        <div className="divider">
          <span>Or</span>
        </div>

        <button
          type="button"
          className="google-login-button"
          disabled
          aria-label="Sign in with Google"
        >
          <img src={iconGoogle} alt="" className="google-icon" aria-hidden="true" />
          Sign in with Google
        </button>
      </div>
    </div>
  )
}

export default Login
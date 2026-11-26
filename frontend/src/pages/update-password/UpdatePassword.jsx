import React from "react"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { useUpdatePassword } from "./hooks/useUpdatePassword.js"
import { UPDATE_PASSWORD_TEXTS } from "./constants/updatePasswordConstants.js"
import iconEye from "../../assets/icons/eye.svg"
import iconEyeSlash from "../../assets/icons/eye-slash.svg"
import "../../assets/css/custom-css/LoginForm.css"
import "./UpdatePassword.css"

function UpdatePassword() {
  const {
    formData,
    errors,
    touched,
    showNewPassword,
    showConfirmPassword,
    isSubmitting,
    isSuccess,
    handleChange,
    handleBlur,
    toggleNewPassword,
    toggleConfirmPassword,
    handleSubmit,
    handleBackToLogin,
  } = useUpdatePassword()

  const hasNewPasswordError = Boolean(touched.newPassword && errors.newPassword)
  const hasConfirmPasswordError = Boolean(
    touched.confirmPassword && errors.confirmPassword
  )

  return (
    <div className="login-page">
      <div className="login-container update-password-card">
        {isSuccess ? (
          <div className="reset-success-card">
            <div className="reset-success-icon-wrapper">✓</div>
            <h2 className="reset-success-title">
              {UPDATE_PASSWORD_TEXTS.successTitle}
            </h2>
            <p className="reset-success-subtitle">
              {UPDATE_PASSWORD_TEXTS.successSubtitle}
            </p>
            <button
              type="button"
              className="login-button"
              onClick={handleBackToLogin}
            >
              {UPDATE_PASSWORD_TEXTS.proceedToLoginButton}
            </button>
          </div>
        ) : (
          <>
            <h1 className="login-title">{UPDATE_PASSWORD_TEXTS.title}</h1>
            <p className="login-subtitle">{UPDATE_PASSWORD_TEXTS.subtitle}</p>

            <form onSubmit={handleSubmit} noValidate>
              {/* New Password Field */}
              <div className="form-group">
                <label
                  className="update-password-field-label"
                  htmlFor="newPassword"
                >
                  {UPDATE_PASSWORD_TEXTS.newPasswordLabel}
                </label>
                <div className="password-input-container">
                  <input
                    id="newPassword"
                    type={showNewPassword ? "text" : "password"}
                    className={`form-input ${hasNewPasswordError ? "error" : ""}`}
                    placeholder={UPDATE_PASSWORD_TEXTS.newPasswordPlaceholder}
                    value={formData.newPassword}
                    onChange={(e) => handleChange("newPassword", e.target.value)}
                    onBlur={() => handleBlur("newPassword")}
                    autoComplete="new-password"
                    aria-invalid={hasNewPasswordError}
                    aria-describedby="newPassword-policy"
                  />
                  <button
                    type="button"
                    className="password-toggle"
                    onClick={toggleNewPassword}
                    aria-label={
                      showNewPassword ? "Hide password" : "Show password"
                    }
                  >
                    <img
                      src={showNewPassword ? iconEyeSlash : iconEye}
                      alt=""
                      className="eye-icon"
                      aria-hidden="true"
                    />
                  </button>
                </div>
                <p id="newPassword-policy" className="password-policy-hint">
                  {UPDATE_PASSWORD_TEXTS.passwordPolicyHint}
                </p>
                {hasNewPasswordError && (
                  <div className="field-error-message">
                    <span role="alert">{errors.newPassword}</span>
                  </div>
                )}
              </div>

              {/* Confirm Password Field */}
              <div className="form-group">
                <label
                  className="update-password-field-label"
                  htmlFor="confirmPassword"
                >
                  {UPDATE_PASSWORD_TEXTS.confirmPasswordLabel}
                </label>
                <div className="password-input-container">
                  <input
                    id="confirmPassword"
                    type={showConfirmPassword ? "text" : "password"}
                    className={`form-input ${
                      hasConfirmPasswordError ? "error" : ""
                    }`}
                    placeholder={UPDATE_PASSWORD_TEXTS.confirmPasswordPlaceholder}
                    value={formData.confirmPassword}
                    onChange={(e) =>
                      handleChange("confirmPassword", e.target.value)
                    }
                    onBlur={() => handleBlur("confirmPassword")}
                    autoComplete="new-password"
                    aria-invalid={hasConfirmPasswordError}
                    aria-describedby={
                      hasConfirmPasswordError ? "confirmPassword-error" : undefined
                    }
                  />
                  <button
                    type="button"
                    className="password-toggle"
                    onClick={toggleConfirmPassword}
                    aria-label={
                      showConfirmPassword ? "Hide password" : "Show password"
                    }
                  >
                    <img
                      src={showConfirmPassword ? iconEyeSlash : iconEye}
                      alt=""
                      className="eye-icon"
                      aria-hidden="true"
                    />
                  </button>
                </div>
                {hasConfirmPasswordError && (
                  <div id="confirmPassword-error" className="field-error-message">
                    <span role="alert">{errors.confirmPassword}</span>
                  </div>
                )}
              </div>

              {/* Action Buttons */}
              <div className="update-password-actions">
                <button
                  type="submit"
                  className="login-button"
                  disabled={isSubmitting}
                  aria-busy={isSubmitting || undefined}
                >
                  {isSubmitting && <LoadingSpinner size="small" />}
                  {isSubmitting
                    ? UPDATE_PASSWORD_TEXTS.submittingButton
                    : UPDATE_PASSWORD_TEXTS.submitButton}
                </button>

                <button
                  type="button"
                  className="back-to-login-button"
                  onClick={handleBackToLogin}
                >
                  ← {UPDATE_PASSWORD_TEXTS.backToLogin}
                </button>
              </div>
            </form>
          </>
        )}
      </div>
    </div>
  )
}

export default UpdatePassword

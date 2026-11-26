import React from "react"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { useForgetPassword } from "./hooks/useForgetPassword.js"
import { FORGET_PASSWORD_TEXTS } from "./constants/forgetPasswordConstants.js"
import "../../assets/css/custom-css/LoginForm.css"
import "./ForgetPassword.css"

function ForgetPassword() {
  const {
    email,
    error,
    isSubmitting,
    isSuccess,
    handleChange,
    handleSubmit,
    handleBackToLogin,
  } = useForgetPassword()

  return (
    <div className="login-page">
      <div className="login-container forget-password-card">
        {isSuccess ? (
          <div className="reset-success-card">
            <div className="reset-success-icon-wrapper">✉️</div>
            <h2 className="reset-success-title">
              {FORGET_PASSWORD_TEXTS.successTitle}
            </h2>
            <p className="reset-success-subtitle">
              {FORGET_PASSWORD_TEXTS.successSubtitle}
            </p>

            <div className="forget-password-actions" style={{ width: "100%" }}>
              <button
                type="button"
                className="login-button"
                onClick={handleBackToLogin}
              >
                ← {FORGET_PASSWORD_TEXTS.backToLogin}
              </button>
            </div>
          </div>
        ) : (
          <>
            <h1 className="login-title">{FORGET_PASSWORD_TEXTS.title}</h1>
            <p className="login-subtitle">{FORGET_PASSWORD_TEXTS.subtitle}</p>

            <form onSubmit={handleSubmit} noValidate>
              <div className="form-group">
                <label className="forget-password-field-label" htmlFor="email">
                  Registered Email
                </label>
                <div className="input-container">
                  <input
                    id="email"
                    type="email"
                    className={`form-input ${error ? "error" : ""}`}
                    placeholder={FORGET_PASSWORD_TEXTS.emailPlaceholder}
                    value={email}
                    onChange={(e) => handleChange(e.target.value)}
                    autoComplete="email"
                  />
                  {error && (
                    <span className="warning-icon error" aria-hidden="true">
                      !
                    </span>
                  )}
                </div>
                {error && (
                  <div className="field-error-message">
                    <span>{error}</span>
                  </div>
                )}
              </div>

              <div className="forget-password-actions">
                <button
                  type="submit"
                  className="login-button"
                  disabled={isSubmitting}
                  aria-busy={isSubmitting || undefined}
                >
                  {isSubmitting && <LoadingSpinner size="small" />}
                  {isSubmitting
                    ? FORGET_PASSWORD_TEXTS.submittingButton
                    : FORGET_PASSWORD_TEXTS.submitButton}
                </button>

                <button
                  type="button"
                  className="back-to-login-button"
                  onClick={handleBackToLogin}
                >
                  ← {FORGET_PASSWORD_TEXTS.backToLogin}
                </button>
              </div>
            </form>
          </>
        )}
      </div>
    </div>
  )
}

export default ForgetPassword

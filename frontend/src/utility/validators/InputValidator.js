/**
 * Centralized Input Validation Utilities for ISMS Frontend
 * Returns an error message string, or "" if valid.
 */

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const SPECIAL_CHAR_REGEX = /[!@#$%^&*(),.?":{}|<>_\-+=[\]\\/`~]/

/**
 * Validates login email.
 * @param {string} email
 * @returns {string} Error message or ""
 */
export function isValidLoginEmail(email) {
  const trimmed = (email || "").trim()
  if (!trimmed) return "Email is required"
  if (!EMAIL_REGEX.test(trimmed)) return "Enter a valid email address"
  return ""
}

/**
 * Basic password validation for login.
 * @param {string} password
 * @returns {string} Error message or ""
 */
export function isValidPassword(password) {
  const pwd = password || ""
  if (!pwd) return "Password is required"
  if (pwd.length < 8) return "Password must be at least 8 characters"
  return ""
}

/**
 * Checks detailed password security requirements.
 * Used for live feedback checklist.
 * @param {string} password
 * @returns {{ minLength: boolean, hasUpper: boolean, hasLower: boolean, hasNumber: boolean, hasSpecial: boolean }}
 */
export function getPasswordRuleStatus(password = "") {
  const pwd = password || ""
  return {
    minLength: pwd.length >= 8,
    hasUpper: /[A-Z]/.test(pwd),
    hasLower: /[a-z]/.test(pwd),
    hasNumber: /[0-9]/.test(pwd),
    hasSpecial: SPECIAL_CHAR_REGEX.test(pwd),
  }
}

/**
 * Comprehensive new password validator.
 * @param {string} password
 * @returns {string} Error message or ""
 */
export function isValidNewPassword(password) {
  const pwd = password || ""
  if (!pwd) return "New password is required"
  if (pwd.length < 8) return "Password must be at least 8 characters"
  if (!/[A-Z]/.test(pwd)) return "Must include at least 1 uppercase letter"
  if (!/[a-z]/.test(pwd)) return "Must include at least 1 lowercase letter"
  if (!/[0-9]/.test(pwd)) return "Must include at least 1 number"
  if (!SPECIAL_CHAR_REGEX.test(pwd)) return "Must include at least 1 special character"
  return ""
}

/**
 * Validates that confirm password matches the new password.
 * @param {string} password
 * @param {string} confirmPassword
 * @returns {string} Error message or ""
 */
export function isValidConfirmPassword(password, confirmPassword) {
  const conf = confirmPassword || ""
  if (!conf) return "Please confirm your password"
  if (password !== conf) return "Passwords do not match"
  return ""
}

/**
 * Validates user full name.
 * @param {string} name
 * @returns {string} Error message or ""
 */
export function validateName(name) {
  const trimmed = (name || "").trim()
  if (!trimmed) return "Name is required"
  if (trimmed.length < 2) return "Name must be at least 2 characters"
  return ""
}

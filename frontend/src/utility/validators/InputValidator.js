/**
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
 * Validates a required name containing at least two letters.
 * @param {string} value
 * @param {string} fieldLabel
 * @returns {string} Error message or ""
 */
export function validateName(value, fieldLabel = "Name") {
  const name = (value || "").trim()
  if (!name) return `${fieldLabel} is required`
  if (name.length < 2) return `${fieldLabel} must be at least 2 characters`
  if (/[^a-zA-Z]/.test(name)) {
    return `${fieldLabel} must contain letters only (no spaces, digits or special characters)`
  }
  return ""
}

/**
 * Validates an email and optionally checks it against existing emails.
 * @param {string} value
 * @param {string[]} existingEmails
 * @param {string} excludeEmail
 * @returns {string} Error message or ""
 */
export function validateEmail(value, existingEmails = [], excludeEmail = "") {
  const email = (value || "").trim()
  if (!email) return "Email is required"
  if (!EMAIL_REGEX.test(email)) return "Enter a valid email address"

  const normalizedEmail = email.toLowerCase()
  const normalizedExcludeEmail = (excludeEmail || "").toLowerCase()
  const isDuplicate = existingEmails.some(
    (existingEmail) =>
      existingEmail.toLowerCase() === normalizedEmail &&
      existingEmail.toLowerCase() !== normalizedExcludeEmail
  )

  if (isDuplicate) return "This email is already registered in the system"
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
 * Validates a new password against the reset-password API requirements.
 * @param {string} password
 * @returns {string} Error message or ""
 */
export function isValidNewPassword(password) {
  const pwd = password || ""
  if (!pwd.trim()) return "New password is required"
  if (pwd.length < 8) return "Password must be at least 8 characters"
  return ""
}

/**
 * Validates that a confirmation is present and matches the new password.
 * @param {string} newPassword
 * @param {string} confirmPassword
 * @returns {string} Error message or ""
 */
export function isValidConfirmPassword(newPassword, confirmPassword) {
  const confirmation = confirmPassword || ""
  if (!confirmation.trim()) return "Confirm password is required"
  if (newPassword !== confirmation) return "Passwords do not match"
  return ""
}

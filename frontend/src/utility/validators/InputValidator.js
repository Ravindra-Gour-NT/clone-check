/**
 * InputValidator.js
 * Centralized input validation functions used across the ISMS frontend.
 * Pure utility functions with zero side-effects — safe to import in any module.
 */

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * Validates login email. Generic format; use *@yourcompany.com if needed.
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
 * Validates password: not empty, min length 8.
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
 * Validates a name field (First name / Last name).
 * Centralized rule: Required, min 2 characters, letters only (no spaces, numbers, or symbols).
 * @param {string} value
 * @param {string} fieldLabel - e.g. "First name", "Last name"
 * @returns {string} Error message, or "" if valid
 */
export function validateName(value, fieldLabel = "Name") {
  const v = (value || "").trim()
  if (!v) return `${fieldLabel} is required`
  if (v.length < 2) return `${fieldLabel} must be at least 2 characters`
  if (/[^a-zA-Z]/.test(v))
    return `${fieldLabel} must contain letters only (no spaces, digits or special characters)`
  return ""
}

/**
 * Validates an email address for creation or editing.
 * Centralized rule: Required, valid format, uniqueness check across existing emails.
 * @param {string} value
 * @param {string[]} existingEmails - List of emails already in the system
 * @param {string} [excludeEmail] - Optional email of user being edited (allowed to keep own email)
 * @returns {string} Error message, or "" if valid
 */
export function validateEmail(value, existingEmails = [], excludeEmail = "") {
  const v = (value || "").trim()
  if (!v) return "Email is required"
  if (!EMAIL_REGEX.test(v)) return "Enter a valid email address"
  const isDuplicate = existingEmails.some(
    (e) => e.toLowerCase() === v.toLowerCase() && e.toLowerCase() !== excludeEmail.toLowerCase()
  )
  if (isDuplicate) return "This email is already registered in the system"
  return ""
}

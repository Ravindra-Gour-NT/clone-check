/**
 * Returns an error message string, or "" if valid.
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

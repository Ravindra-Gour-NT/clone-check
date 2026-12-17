/**
 * Backend API base URL. Override with VITE_API_BASE_URL for different environments.
 */
export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080"

export const LOGIN_PATH = "/auth/login"
export const GOOGLE_LOGIN_PATH = "/auth/google-login"
export const FORGOT_PASSWORD_PATH = "/auth/forgot-password"
export const RESET_PASSWORD_PATH = "/auth/reset-password"

export const LOGIN_URL = `${API_BASE_URL}${LOGIN_PATH}`
export const GOOGLE_LOGIN_URL = `${API_BASE_URL}${GOOGLE_LOGIN_PATH}`
export const FORGOT_PASSWORD_URL = `${API_BASE_URL}${FORGOT_PASSWORD_PATH}`
export const RESET_PASSWORD_URL = `${API_BASE_URL}${RESET_PASSWORD_PATH}`

export default API_BASE_URL

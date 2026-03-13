/**
 * Backend API base URL. Override with VITE_API_BASE_URL for different environments.
 */
export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080"

export const LOGIN_PATH = "/auth/login"
export const GOOGLE_LOGIN_PATH = "/auth/google-login"

export const LOGIN_URL = `${API_BASE_URL}${LOGIN_PATH}`
export const GOOGLE_LOGIN_URL = `${API_BASE_URL}${GOOGLE_LOGIN_PATH}`

export default API_BASE_URL
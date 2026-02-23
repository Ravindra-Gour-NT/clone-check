/**
 * API base URL for auth. Override via env or default.
 */
export const AUTH_BASE_URL =
  import.meta.env.VITE_AUTH_BASE_URL || "http://localhost:3000/api"

export const LOGIN_PATH = "/auth/login"
export const GOOGLE_LOGIN_PATH = "/auth/google-login"

export const LOGIN_URL = `${AUTH_BASE_URL}${LOGIN_PATH}`
export const GOOGLE_LOGIN_URL = `${AUTH_BASE_URL}${GOOGLE_LOGIN_PATH}`

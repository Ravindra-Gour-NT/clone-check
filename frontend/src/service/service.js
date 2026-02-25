import axios from "axios"
import { AUTH_BASE_URL } from "./URLs.js"

/**
 * Default axios instance for API requests.
 * Attach interceptors (auth, errors) in utility/interceptors when needed.
 */
export const api = axios.create({
  baseURL: AUTH_BASE_URL,
  headers: { "Content-Type": "application/json" },
})

export default api

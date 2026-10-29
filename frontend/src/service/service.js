import axios from "axios"
import { API_BASE_URL } from "./URLs.js"

const STORAGE_ACCESS = "accessToken"

/**
 * Default axios instance for backend API requests.
 * Automatically attaches JWT from localStorage to requests.
 * Content-Type is inferred per request so multipart uploads work correctly.
 */
export const api = axios.create({
  baseURL: API_BASE_URL,
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.clear()
       if (window.location.pathname !== "/login") {
        window.location.href = "/login"
      }
    
  }
  return Promise.reject(error)
}
)

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(STORAGE_ACCESS)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export default api
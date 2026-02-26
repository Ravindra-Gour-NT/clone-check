import axios from "axios"
import { API_BASE_URL } from "./URLs.js"

const STORAGE_ACCESS = "accessToken"

/**
 * Default axios instance for backend API requests.
 * Automatically attaches JWT from localStorage to requests.
 */
export const api = axios.create({
  baseURL: API_BASE_URL,
  headers: { "Content-Type": "application/json" },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(STORAGE_ACCESS)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export default api

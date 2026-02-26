import axios from "axios"
import { PayloadBuilder } from "../utility/builders/PayloadBuilder.js"
import { LOGIN_URL, GOOGLE_LOGIN_URL } from "./URLs.js"

const STORAGE_ACCESS = "accessToken"
const STORAGE_REFRESH = "refreshToken"

/**
 * Store token from backend login response.
 * Backend returns { success, message, data: { token, expiresIn, userId, email, firstName, lastName, role } }
 */
function storeTokensFromResponse(response) {
  const body = response.data
  const data = body?.data
  if (data?.token) localStorage.setItem(STORAGE_ACCESS, data.token)
  if (body?.refreshToken) localStorage.setItem(STORAGE_REFRESH, body.refreshToken)
}

/**
 * Login with email and password via backend API.
 * @param {{ email: string, password: string }} payload - lowercase email recommended
 * @returns {{ success: boolean, data?: any }} - on success, data is backend AuthResponse (token, userId, email, firstName, lastName, role)
 */
export async function loginWithEmail(payload) {
  try {
    const body = new PayloadBuilder()
      .set("email", (payload.email || "").toLowerCase().trim())
      .set("password", payload.password || "")
      .build()

    const response = await axios.post(LOGIN_URL, body, {
      headers: { "Content-Type": "application/json" },
      validateStatus: () => true,
    })

    if (response.status >= 200 && response.status < 300) {
      const apiData = response.data?.data
      if (apiData?.token) storeTokensFromResponse(response)
      return { success: true, data: apiData ?? response.data }
    }

    const message =
      response.data?.message ??
      response.data?.error ??
      "Login failed"
    return { success: false, data: typeof message === "string" ? message : "Login failed" }
  } catch (err) {
    const message =
      err.response?.data?.message ??
      err.response?.data?.error ??
      err.message ??
      "Network error"
    return {
      success: false,
      data: typeof message === "string" ? message : "Login failed",
    }
  }
}

/**
 * Login with Google ID token (optional; backend may not implement).
 * @param {{ googleToken: string }} payload
 * @returns {{ success: boolean, data?: any }}
 */
export async function loginWithGoogle(payload) {
  try {
    const body = new PayloadBuilder().set("googleToken", payload.googleToken || "").build()
    const response = await axios.post(GOOGLE_LOGIN_URL, body, {
      validateStatus: () => true,
    })

    if (response.status >= 200 && response.status < 300) {
      storeTokensFromResponse(response)
      return { success: true, data: response.data?.data ?? response.data }
    }

    const message =
      response.data?.message ??
      response.data?.error ??
      "Google sign-in failed"
    return { success: false, data: typeof message === "string" ? message : "Google sign-in failed" }
  } catch (err) {
    const message =
      err.response?.data?.message ??
      err.response?.data?.error ??
      err.message ??
      "Network error"
    return {
      success: false,
      data: typeof message === "string" ? message : "Google sign-in failed",
    }
  }
}

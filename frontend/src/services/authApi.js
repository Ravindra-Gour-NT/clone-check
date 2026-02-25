import axios from "axios"
import { PayloadBuilder } from "../utils/PayloadBuilder.js"
import { LOGIN_URL, GOOGLE_LOGIN_URL } from "../config/api.js"

const TOKEN_ACCESS_HEADER = "x-auth-plasma-code"
const TOKEN_REFRESH_HEADER = "x-auth-plasma-refresh-code"
const STORAGE_ACCESS = "accessToken"
const STORAGE_REFRESH = "refreshToken"

function storeTokensFromResponse(response) {
  const access = response.headers?.[TOKEN_ACCESS_HEADER]
  const refresh = response.headers?.[TOKEN_REFRESH_HEADER]
  if (access) localStorage.setItem(STORAGE_ACCESS, access)
  if (refresh) localStorage.setItem(STORAGE_REFRESH, refresh)
  const body = response.data
  if (body?.accessToken) localStorage.setItem(STORAGE_ACCESS, body.accessToken)
  if (body?.refreshToken) localStorage.setItem(STORAGE_REFRESH, body.refreshToken)
}

/**
 * Login with email and password.
 * @param {{ email: string, password: string }} payload - lowercase email recommended
 * @returns {{ success: boolean, data?: any }}
 */
export async function loginWithEmail(payload) {
  try {
    const body = new PayloadBuilder()
      .set("email", (payload.email || "").toLowerCase().trim())
      .set("password", payload.password || "")
      .build()

    const response = await axios.post(LOGIN_URL, body, {
      validateStatus: () => true,
    })

    if (response.status >= 200 && response.status < 300) {
      storeTokensFromResponse(response)
      return { success: true, data: response.data }
    }

    const message =
      response.data?.message ??
      response.data?.data ??
      response.data?.error ??
      "Login failed"
    return { success: false, data: typeof message === "string" ? message : "Login failed" }
  } catch (err) {
    const message =
      err.response?.data?.message ??
      err.response?.data?.data ??
      err.message ??
      "Network error"
    return {
      success: false,
      data: typeof message === "string" ? message : "Login failed",
    }
  }
}

/**
 * Login with Google ID token (optional).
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
      return { success: true, data: response.data }
    }

    const message =
      response.data?.message ??
      response.data?.data ??
      response.data?.error ??
      "Google sign-in failed"
    return { success: false, data: typeof message === "string" ? message : "Google sign-in failed" }
  } catch (err) {
    const message =
      err.response?.data?.message ??
      err.response?.data?.data ??
      err.message ??
      "Network error"
    return {
      success: false,
      data: typeof message === "string" ? message : "Google sign-in failed",
    }
  }
}

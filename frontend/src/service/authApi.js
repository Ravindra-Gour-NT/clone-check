import axios from "axios"
import { PayloadBuilder } from "../utility/builders/PayloadBuilder.js"
import { GOOGLE_LOGIN_URL } from "./URLs.js"

const TOKEN_ACCESS_HEADER = "x-auth-plasma-code"
const TOKEN_REFRESH_HEADER = "x-auth-plasma-refresh-code"
const STORAGE_ACCESS = "accessToken"
const STORAGE_REFRESH = "refreshToken"
const TEMP_LOGIN_EMAIL = "admin@nucleusteq.com"
const TEMP_LOGIN_PASSWORD = "Admin@123"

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
  const email = (payload.email || "").toLowerCase().trim()
  const password = payload.password || ""

  if (email === TEMP_LOGIN_EMAIL && password === TEMP_LOGIN_PASSWORD) {
    return {
      success: true,
      data: {
        user: {
          employeeId: 1,
          email: TEMP_LOGIN_EMAIL,
          fullName: "Admin User",
        },
        role: "ADMIN",
      },
    }
  }

  return { success: false, data: "Invalid email or password" }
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

import axios from "axios"
import { PayloadBuilder } from "../utility/builders/PayloadBuilder.js"
import {
  LOGIN_URL,
  GOOGLE_LOGIN_URL,
  FORGOT_PASSWORD_URL,
  RESET_PASSWORD_URL,
} from "./URLs.js"

const STORAGE_ACCESS = "accessToken"
const STORAGE_REFRESH = "refreshToken"

/**
 * Store token from backend login response.
 * Backend returns { success, message, data: { token, expiresIn, userId, organizationId, organizationName, email, firstName, lastName, role } }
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
 * @returns {{ success: boolean, data?: any }} - on success, data is backend AuthResponse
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

/**
 * Request password reset email via backend API.
 * @param {string} email
 * @returns {Promise<{ success: boolean, message?: string, data?: any }>}
 */
export async function sendForgotPasswordEmail(email) {
  const normalizedEmail = (email || "").toLowerCase().trim()
  try {
    const body = new PayloadBuilder().set("email", normalizedEmail).build()
    const response = await axios.post(FORGOT_PASSWORD_URL, body, {
      headers: { "Content-Type": "application/json" },
      validateStatus: () => true,
    })

    if (response.status >= 200 && response.status < 300) {
      return {
        success: true,
        message:
          response.data?.message ||
          "Password reset link has been sent to your email",
        data: response.data?.data ?? response.data,
      }
    }

    const message =
      response.data?.message ??
      response.data?.error ??
      "Failed to send reset link"
    return {
      success: false,
      message: typeof message === "string" ? message : "Failed to send reset link",
    }
  } catch (err) {
    const message =
      err.response?.data?.message ??
      err.response?.data?.error ??
      err.message ??
      "Network error"
    return {
      success: false,
      message: typeof message === "string" ? message : "Failed to send reset link",
    }
  }
}

/**
 * Update / Reset password via backend API.
 * @param {{ newPassword: string, confirmPassword: string, token?: string, email?: string }} payload
 * @returns {Promise<{ success: boolean, message?: string, data?: any }>}
 */
export async function resetPassword(payload) {
  try {
    const builder = new PayloadBuilder()
      .set("newPassword", payload.newPassword || "")
      .set("confirmPassword", payload.confirmPassword || "")

    if (payload.token) builder.set("token", payload.token)
    if (payload.email) builder.set("email", payload.email.toLowerCase().trim())

    const body = builder.build()

    const response = await axios.post(RESET_PASSWORD_URL, body, {
      headers: { "Content-Type": "application/json" },
      validateStatus: () => true,
    })

    if (response.status >= 200 && response.status < 300) {
      return {
        success: true,
        message: response.data?.message || "Password updated successfully",
        data: response.data?.data ?? response.data,
      }
    }

    const errorDetails = response.data?.error
    const fieldErrors = errorDetails?.details?.fieldErrors ?? {}
    const message =
      Object.values(fieldErrors)[0] ??
      errorDetails?.message ??
      response.data?.message ??
      "Failed to update password"
    return {
      success: false,
      message: typeof message === "string" ? message : "Failed to update password",
      fieldErrors,
    }
  } catch (err) {
    const errorDetails = err.response?.data?.error
    const fieldErrors = errorDetails?.details?.fieldErrors ?? {}
    const message =
      Object.values(fieldErrors)[0] ??
      errorDetails?.message ??
      err.response?.data?.message ??
      err.message ??
      "Network error"
    return {
      success: false,
      message: typeof message === "string" ? message : "Failed to update password",
      fieldErrors,
    }
  }
}

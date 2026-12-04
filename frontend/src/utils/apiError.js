/**
 * Reads the user-facing message from a backend error.
 *
 * Backend errors look like { success: false, message: "BAD_REQUEST", error: { message: "<human text>" } },
 * so error.message must be preferred over the top-level message (which is only a code).
 */
export function getApiErrorMessage(error, fallback = "Something went wrong. Please try again.") {
  const body = error?.response?.data

  if (typeof body === "string" && body.trim()) {
    return body
  }

  return (
    body?.error?.message ||
    body?.message ||
    body?.detail ||
    (typeof body?.error === "string" ? body.error : null) ||
    error?.message ||
    fallback
  )
}

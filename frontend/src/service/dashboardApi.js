import api from "./service.js"

let dashboardSummaryRequest

function unwrapApiResponse(response, fallbackMessage) {
  const body = response?.data
  if (body?.success === false) {
    throw new Error(body.message || fallbackMessage)
  }
  return body?.data ?? body
}

export function getDashboardSummary() {
  if (!dashboardSummaryRequest) {
    dashboardSummaryRequest = api.get("/api/dashboard/summary")
      .then((response) =>
        unwrapApiResponse(response, "Unable to load dashboard summary.")
      )
      .finally(() => {
        dashboardSummaryRequest = undefined
      })
  }
  return dashboardSummaryRequest
}

export async function searchDashboard(query) {
  const response = await api.get("/api/dashboard/search", {
    params: { query },
  })
  return unwrapApiResponse(response, "Dashboard search failed.")
}

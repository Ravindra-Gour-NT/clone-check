import api from "./service.js"
import { getCached } from "./apiCache.js"

const LOCATION_TTL_MS = 30 * 60 * 1000 // 30 minutes (static reference data)

function unwrapResponse(response) {
  return response.data?.data ?? response.data
}

export async function getCountries() {
  return getCached(
    "loc_countries",
    async () => {
      const response = await api.get("/api/reference-data/countries")
      return unwrapResponse(response)
    },
    LOCATION_TTL_MS
  )
}

export async function getCountryStates(countryCode) {
  const code = String(countryCode ?? "").trim()
  return getCached(
    `loc_states:${code}`,
    async () => {
      const response = await api.get(
        `/api/reference-data/countries/${encodeURIComponent(code)}/states`
      )
      return unwrapResponse(response)
    },
    LOCATION_TTL_MS
  )
}

export async function getCountryCities(countryCode, state) {
  const code = String(countryCode ?? "").trim()
  const st = String(state ?? "").trim()
  return getCached(
    `loc_cities:${code}:${st}`,
    async () => {
      const response = await api.get(
        `/api/reference-data/countries/${encodeURIComponent(code)}/cities`,
        { params: st ? { state: st } : undefined }
      )
      return unwrapResponse(response)
    },
    LOCATION_TTL_MS
  )
}

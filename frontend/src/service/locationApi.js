import api from "./service.js"

function unwrapResponse(response) {
  return response.data?.data ?? response.data
}

export async function getCountries() {
  const response = await api.get("/api/reference-data/countries")
  return unwrapResponse(response)
}

export async function getCountryStates(countryCode) {
  const response = await api.get(
    `/api/reference-data/countries/${encodeURIComponent(countryCode)}/states`
  )
  return unwrapResponse(response)
}

export async function getCountryCities(countryCode, state) {
  const response = await api.get(
    `/api/reference-data/countries/${encodeURIComponent(countryCode)}/cities`,
    { params: state ? { state } : undefined }
  )
  return unwrapResponse(response)
}

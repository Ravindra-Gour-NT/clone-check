import api from "./service.js"

const PROFILE_URL = "/api/v1/users/me"

export async function getMyProfile({ signal } = {}) {
  const response = await api.get(PROFILE_URL, { signal })
  return response.data
}

export async function updateMyProfile(payload) {
  const response = await api.patch(PROFILE_URL, payload)
  return response.data
}

export async function changeMyPassword(payload) {
  await api.post(`${PROFILE_URL}/change-password`, payload)
}

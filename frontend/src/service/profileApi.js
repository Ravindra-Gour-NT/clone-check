import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const PROFILE_URL = "/api/v1/users/me"
const CACHE_KEY_PROFILE = "profile_me"

export async function getMyProfile() {
  return getCached(CACHE_KEY_PROFILE, async () => {
    const response = await api.get(PROFILE_URL)
    return response.data
  })
}

export async function updateMyProfile(payload) {
  invalidatePrefix(CACHE_KEY_PROFILE)
  const response = await api.patch(PROFILE_URL, payload)
  return response.data
}

export async function changeMyPassword(payload) {
  await api.post(`${PROFILE_URL}/change-password`, payload)
}

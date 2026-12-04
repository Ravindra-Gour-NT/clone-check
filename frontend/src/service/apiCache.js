/**
 * In-memory cache for GET API responses to avoid repeated calls.
 * TTL in ms; after expiry the next request refetches.
 */

import { getAuthClaims } from "../utils/authClaims.js"

const CACHE_TTL_MS = 2 * 60 * 1000 // 2 minutes

const store = new Map()

function isExpired(entry) {
  return !entry || Date.now() > entry.expiresAt
}

function scopedKey(key) {
  const claims = getAuthClaims()
  const roles = [...claims.roles].sort().join(",")
  const departments = [...claims.departmentIds].sort((a, b) => a - b).join(",")
  return `${key}::${claims.userId ?? "anonymous"}:${claims.organizationId ?? ""}:${roles}:${departments}`
}

/**
 * @param {string} key - Cache key (e.g. "controls", "policies", "control:123")
 * @param {() => Promise<any>} fetchFn - Function that returns the API promise
 * @returns {Promise<any>} Cached data or result of fetchFn
 */
export async function getCached(key, fetchFn) {
  const cacheKey = scopedKey(key)
  const entry = store.get(cacheKey)
  if (!isExpired(entry)) {
    return entry.data
  }
  const data = await fetchFn()
  store.set(cacheKey, { data, expiresAt: Date.now() + CACHE_TTL_MS })
  return data
}

/** Remove one key (e.g. after create/update/delete) */
export function invalidate(key) {
  store.delete(scopedKey(key))
}

/** Remove all keys that start with prefix (e.g. "controls" or "control:") */
export function invalidatePrefix(prefix) {
  for (const key of store.keys()) {
    if (key.startsWith(prefix)) store.delete(key)
  }
}

/** Clear entire cache (e.g. on logout) */
export function clearAll() {
  store.clear()
}

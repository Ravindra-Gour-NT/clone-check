/**
 * In-memory cache for GET API responses with in-flight request deduplication.
 * TTL in ms; after expiry the next request refetches.
 */

import { getAuthClaims } from "../utils/authClaims.js"

const CACHE_TTL_MS = 2 * 60 * 1000 // 2 minutes

const store = new Map()
const inFlight = new Map()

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
 * @param {number} [ttlMs=120000] - Optional TTL override in milliseconds
 * @returns {Promise<any>} Cached data or result of fetchFn
 */
export async function getCached(key, fetchFn, ttlMs = CACHE_TTL_MS) {
  const cacheKey = scopedKey(key)
  const entry = store.get(cacheKey)
  if (!isExpired(entry)) {
    return entry.data
  }

  if (inFlight.has(cacheKey)) {
    return inFlight.get(cacheKey)
  }

  let promise
  promise = Promise.resolve()
    .then(fetchFn)
    .then((data) => {
      if (inFlight.get(cacheKey) === promise) {
        store.set(cacheKey, { data, expiresAt: Date.now() + ttlMs })
      }
      return data
    })
    .finally(() => {
      if (inFlight.get(cacheKey) === promise) {
        inFlight.delete(cacheKey)
      }
    })

  inFlight.set(cacheKey, promise)
  return promise
}

/** Remove one key (e.g. after create/update/delete) */
export function invalidate(key) {
  const cacheKey = scopedKey(key)
  store.delete(cacheKey)
  inFlight.delete(cacheKey)
}

/** Remove all keys that start with prefix (e.g. "controls" or "organizations") */
export function invalidatePrefix(prefix) {
  for (const key of store.keys()) {
    if (key.startsWith(prefix)) store.delete(key)
  }
  for (const key of inFlight.keys()) {
    if (key.startsWith(prefix)) inFlight.delete(key)
  }
}

/** Clear entire cache (e.g. on logout) */
export function clearAll() {
  store.clear()
  inFlight.clear()
}

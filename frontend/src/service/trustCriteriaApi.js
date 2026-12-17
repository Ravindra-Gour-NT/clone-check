import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_CRITERIA = "criteria"
const CACHE_KEY_CRITERION = "criterion:"

export const getAllCriteria = async () => {
    return getCached(CACHE_KEY_CRITERIA, async () => {
        const res = await api.get("/api/trust-services-criteria")
        return res.data?.data ?? res.data
    })
}

export const createCriteria = async (data) => {
    const res = await api.post("/api/trust-services-criteria", data)
    invalidatePrefix(CACHE_KEY_CRITERIA)
    invalidatePrefix(CACHE_KEY_CRITERION)
    return res.data.data
}

export const updateCriteria = async (id, data) => {
    const res = await api.put(`/api/trust-services-criteria/${id}`, data)
    invalidatePrefix(CACHE_KEY_CRITERIA)
    invalidatePrefix(CACHE_KEY_CRITERION)
    return res.data.data
}

export const deleteCriteria = async (id,reason) => {
    const res = await api.delete(`/api/trust-services-criteria/${id}?reason=${encodeURIComponent(reason)}`)
    invalidatePrefix(CACHE_KEY_CRITERIA)
    invalidatePrefix(CACHE_KEY_CRITERION)
    return res.data
}

export const toggleCriteriaStatus = async (id) => {
    const res = await api.patch(`/api/trust-services-criteria/${id}/status`)
    invalidatePrefix(CACHE_KEY_CRITERIA)
    invalidatePrefix(CACHE_KEY_CRITERION)
    return res.data.data
}
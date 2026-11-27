import api from "./service.js"
import { getCached, invalidatePrefix} from "./apiCache.js";

const CACHE_KEY_FAMILIES = "control-families"

export const getAllControlFamilies = async () => {
    return getCached(CACHE_KEY_FAMILIES, async () => {
        const res = await api.get("/api/control-families")
        return res.data?.data ?? res.data
    })
}

export const createControlFamily = async (data) => {
    const res = await api.post("/api/control-families", data)
    invalidatePrefix(CACHE_KEY_FAMILIES)
    return res.data
}

export const updateControlFamily = async (id, data) => {
    const res = await api.put(`/api/control-families/${id}`, data)
    invalidatePrefix(CACHE_KEY_FAMILIES)
    return res.data
}

export const toggleControlFamilyStatus = async (id) => {
    const res = await api.patch(`/api/control-families/${id}/status`)
    invalidatePrefix(CACHE_KEY_FAMILIES)
    return res.data
}

export const deleteControlFamily = async (id,reason) => {
    const res = await api.delete(`/api/control-families/${id}?reason=${encodeURIComponent(reason)}`)
    invalidatePrefix(CACHE_KEY_FAMILIES)
    return res.data
}
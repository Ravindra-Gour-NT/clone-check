import api from "./service.js"

export const getAllControlFamilies = async () => {
    const res = await api.get("/api/control-families")
    return res.data
}

export const createControlFamily = async (data) => {
    const res = await api.post("/api/control-families", data)
    return res.data
}

export const updateControlFamily = async (id, data) => {
    const res = await api.put(`/api/control-families/${id}`, data)
    return res.data
}

export const toggleControlFamilyStatus = async (id) => {
    const res = await api.patch(`/api/control-families/${id}/status`)
    return res.data
}

export const deleteControlFamily = async (id,reason) => {
    const res = await api.delete(`/api/control-families/${id}?reason=${encodeURIComponent(reason)}`)
    return res.data
}
import api from "./service.js"

export const getAllCriteria = async () => {
    const res = await api.get("/api/trust-services-criteria")
    return res.data.data
}

export const createCriteria = async (data) => {
    const res = await api.post("/api/trust-services-criteria", data)
    return res.data.data
}

export const updateCriteria = async (id, data) => {
    const res = await api.put(`/api/trust-services-criteria/${id}`, data)
    return res.data.data
}

export const deleteCriteria = async (id,reason) => {
    const res = await api.delete(`/api/trust-services-criteria/${id}?reason=${encodeURIComponent(reason)}`)
    return res.data
}

export const toggleCriteriaStatus = async (id) => {
    const res = await api.patch(`/api/trust-services-criteria/${id}/status`)
    return res.data.data
}
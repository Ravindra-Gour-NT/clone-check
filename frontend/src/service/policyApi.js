import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_POLICIES = "policies"
const CACHE_KEY_POLICY = "policy:"

export const getAllPolicies = async () => {
    return getCached(CACHE_KEY_POLICIES, async () => {
        const res = await api.get("/api/policies")
        return res.data
    })
}

export const createPolicy = async (data) => {
    const res = await api.post("/api/policies", data)
    invalidatePrefix(CACHE_KEY_POLICIES)
    invalidatePrefix(CACHE_KEY_POLICY)
    return res.data
}

export const updatePolicy = async (id, data) => {
    const res = await api.put(`/api/policies/${id}`, data)
    invalidatePrefix(CACHE_KEY_POLICIES)
    invalidatePrefix(CACHE_KEY_POLICY)
    return res.data
}

export const togglePolicyStatus = async (id, status) => {
    const res = await api.patch(
        `/api/policies/${id}/status`,
        `"${status}"`,
        { headers: { "Content-Type": "application/json" } }
    )
    invalidatePrefix(CACHE_KEY_POLICIES)
    invalidatePrefix(CACHE_KEY_POLICY)
    return res.data
}

export const deletePolicy = async (id, reason) => {
    const res = await api.delete(`/api/policies/${id}`, {
        params: { reason: reason || "" }
    })
    invalidatePrefix(CACHE_KEY_POLICIES)
    invalidatePrefix(CACHE_KEY_POLICY)
    return res.data
}

export const downloadPolicyFile = async (id) => {
    try {
        const res = await api.get(`/api/policies/${id}/file`, {
            responseType: "blob"
        })

        const url = window.URL.createObjectURL(new Blob([res.data]))
        const link = document.createElement("a")

        link.href = url
        link.download = `policy-${id}.pdf`
        document.body.appendChild(link)
        link.click()
    } catch (err) {
        alert("File not found or not uploaded")
    }
}

export const uploadPolicyFile = async (id, file) => {
    const formData = new FormData()
    formData.append("file", file)

    const res = await api.post(
        `/api/policies/${id}/upload`,
        formData,
        {
            headers: {
                "Content-Type": "multipart/form-data"
            }
        }
    )
    invalidatePrefix(CACHE_KEY_POLICIES)
    invalidatePrefix(CACHE_KEY_POLICY)
    return res.data
}
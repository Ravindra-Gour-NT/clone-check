import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_POLICIES = "policies"
const CACHE_KEY_POLICY = "policy:"

export const getAllPolicies = async () => {
    return getCached(CACHE_KEY_POLICIES, async () => {
        const res = await api.get("/api/policies")
        return res.data?.data ?? res.data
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
    const res = await api.get(`/api/policies/${id}/file`, {
        responseType: "blob"
    })

    const url = window.URL.createObjectURL(new Blob([res.data]))
    const link = document.createElement("a")
    const contentDisposition = res.headers["content-disposition"] || ""
    const utf8Filename = contentDisposition.match(/filename\*=UTF-8''([^;]+)/i)?.[1]
    const plainFilename = contentDisposition.match(/filename="?([^";]+)"?/i)?.[1]
    let filename = utf8Filename || plainFilename || `policy-${id}.pdf`

    if (utf8Filename) {
        try {
            filename = decodeURIComponent(utf8Filename)
        } catch {
            filename = utf8Filename
        }
    }

    link.href = url
    link.download = filename.replace(/^.*[\\/]/, "")
    document.body.appendChild(link)
    link.click()
}

export const getPolicyFileBlobUrl = async (id, filePath = "") => {
    const res = await api.get(`/api/policies/${id}/file`, {
        responseType: "blob"
    })
    const contentType =
        res.headers?.["content-type"] ||
        res.data?.type ||
        ""
    const extension = String(filePath).split(".").pop()?.toLowerCase()
    const mediaTypes = {
        pdf: "application/pdf",
        doc: "application/msword",
        docx: "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        xls: "application/vnd.ms-excel",
        xlsx: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        csv: "text/csv",
        png: "image/png",
        jpg: "image/jpeg",
        jpeg: "image/jpeg",
    }
    const type =
        contentType && contentType !== "application/octet-stream"
            ? contentType.split(";")[0].trim()
            : mediaTypes[extension] || "application/octet-stream"

    return URL.createObjectURL(new Blob([res.data], { type }))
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
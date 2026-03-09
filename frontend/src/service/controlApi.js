import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_KEY_CONTROLS = "controls"
const CACHE_KEY_CONTROL = "control:"

/**
 * Fetch all controls with optional filters (cached 2 min).
 * @param {{ policyId?: number, familyId?: number, criteriaId?: number, status?: string, isActive?: boolean }} params
 */
export const getControls = async (params = {}) => {
  const key = `${CACHE_KEY_CONTROLS}:${JSON.stringify(params)}`
  return getCached(key, async () => {
    const res = await api.get("/api/controls", { params })
    return res.data
  })
}

/** Fetch a single control by id (cached 2 min) */
export const getControlById = async (id) => {
  return getCached(`${CACHE_KEY_CONTROL}${id}`, async () => {
    const res = await api.get(`/api/controls/${id}`)
    return res.data
  })
}

/**
 * Create a new control.
 * @param {{
 *   controlCode: string,
 *   controlStatement: string,
 *   controlObjective?: string,
 *   controlDefinition?: string,
 *   controlPurpose?: string,
 *   keyComponents?: string,
 *   implementation?: string,
 *   evidenceExamples?: string,
 *   faq?: string,
 *   relationshipToOtherControls?: string,
 *   checklist?: string,
 *   pitfalls?: string,
 *   policyId?: number | null,
 *   trustServicesCriteriaId?: number | null,
 *   controlFamilyId: number,
 *   isActive?: boolean
 * }} data
 */
export const createControl = async (data) => {
  const res = await api.post("/api/controls", data)
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
  return res.data
}

/**
 * Update an existing control.
 * @param {number} id
 * @param {Object} data - same shape as create (without controlCode if backend doesn't allow change)
 */
export const updateControl = async (id, data) => {
  const res = await api.put(`/api/controls/${id}`, data)
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
  return res.data
}

/** Delete a control */
/**
 * Delete a control. Optionally pass reason for audit (sent in request body).
 * @param {number} id - Control ID
 * @param {{ reason?: string }} [payload] - Optional; reason for deletion (required by UI drawer for audit)
 */
export const deleteControl = async (id, payload) => {
  await api.delete(`/api/controls/${id}`, { data: payload || {} })
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
}

/**
 * Attach a file to an evidence point.
 * @param {number} controlId
 * @param {number} evidenceId
 * @param {File} file
 */
export const attachEvidenceFile = async (controlId, evidenceId, file) => {
  const formData = new FormData()
  formData.append("file", file)
  console.log("[attachEvidenceFile] controlId", controlId, "evidenceId", evidenceId, "file", {
    name: file?.name,
    type: file?.type,
    size: file?.size,
  })
  try {
    const res = await api.post(`/api/controls/${controlId}/evidence/${evidenceId}/attach`, formData)
    console.log("[attachEvidenceFile] success", res.status, res.statusText)
    invalidatePrefix(CACHE_KEY_CONTROLS)
    invalidatePrefix(CACHE_KEY_CONTROL)
  } catch (err) {
    console.error("[attachEvidenceFile] error", {
      message: err?.message,
      status: err?.response?.status,
      statusText: err?.response?.statusText,
      data: err?.response?.data,
    })
    throw err
  }
}

/**
 * Clear the attachment from an evidence point.
 * @param {number} controlId
 * @param {number} evidenceId
 */
export const clearEvidenceAttachment = async (controlId, evidenceId) => {
  await api.delete(`/api/controls/${controlId}/evidence/${evidenceId}/attachment`)
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
}

/**
 * Get URL to view an evidence file (fetches as blob and returns object URL so auth is sent).
 * Caller should revoke the object URL when done (URL.revokeObjectURL).
 * @param {number} controlId
 * @param {number} evidenceId
 * @param {number} [fileId] - If provided, fetches this specific file; otherwise the latest file for the evidence point
 * @returns {Promise<string>} Object URL for the blob
 */
export const getEvidenceFileBlobUrl = async (controlId, evidenceId, fileId) => {
  const url = fileId != null
    ? `/api/controls/${controlId}/evidence/${evidenceId}/files/${fileId}`
    : `/api/controls/${controlId}/evidence/${evidenceId}/file`
  const res = await api.get(url, { responseType: "blob" })
  const contentType =
    (res.headers && (res.headers["content-type"] || res.headers["Content-Type"])) ||
    (res.data && res.data.type) ||
    "application/pdf"
  const type = contentType.split(";")[0].trim() || "application/pdf"
  const blob = new Blob([res.data], { type })
  return URL.createObjectURL(blob)
}

/**
 * Delete a single evidence file by id.
 * @param {number} controlId
 * @param {number} evidenceId
 * @param {number} fileId
 */
export const deleteEvidenceFile = async (controlId, evidenceId, fileId) => {
  await api.delete(`/api/controls/${controlId}/evidence/${evidenceId}/files/${fileId}`)
  invalidatePrefix(CACHE_KEY_CONTROLS)
  invalidatePrefix(CACHE_KEY_CONTROL)
}

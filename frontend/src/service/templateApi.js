import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const BASE = "/api/v1/templates"

export const templateApi = {
  getAllTemplates: async ({ framework, activeOnly } = {}) => {
    const cacheKey = `templates_${framework || "all"}_${activeOnly ? "active" : "all"}`
    return getCached(cacheKey, async () => {
      const params = {}
      if (framework) params.framework = framework
      if (activeOnly !== undefined) params.activeOnly = activeOnly
      const res = await api.get(BASE, { params })
      return res.data?.data ?? []
    })
  },

  /** Global controls library (the only valid source of template control ids). */
  getLibraryControls: async ({ framework } = {}) => {
    return getCached(`controls-library_${framework || "all"}`, async () => {
      const res = await api.get("/api/v1/controls-library", {
        params: framework ? { framework } : undefined,
      })
      return res.data?.data ?? []
    })
  },

  getTemplateById: async (id) => {
    const res = await api.get(`${BASE}/${id}`)
    return res.data?.data
  },

  createTemplate: async (payload) => {
    invalidatePrefix("templates")
    const res = await api.post(BASE, payload)
    return res.data?.data
  },

  updateTemplate: async (id, payload) => {
    invalidatePrefix("templates")
    const res = await api.put(`${BASE}/${id}`, payload)
    return res.data?.data
  },

  toggleTemplateStatus: async (id) => {
    invalidatePrefix("templates")
    const res = await api.patch(`${BASE}/${id}/status`)
    return res.data?.data
  },

  deleteTemplate: async (id, reason) => {
    invalidatePrefix("templates")
    const res = await api.delete(`${BASE}/${id}`, {
      params: reason ? { reason } : undefined,
    })
    return res.data
  },
}

import { useCallback, useRef, useState } from "react"

const GSI_SCRIPT_SRC = "https://accounts.google.com/gsi/client"
const GAPI_SCRIPT_SRC = "https://apis.google.com/js/api.js"
const DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"

const DEFAULT_MIME_TYPES = [
  "application/pdf",
  "image/jpeg",
  "image/png",
  "application/vnd.google-apps.document",
  "application/vnd.google-apps.spreadsheet",
  "application/vnd.google-apps.presentation",
]

const loadedScripts = new Map()

function loadScriptOnce(src) {
  if (loadedScripts.has(src)) {
    return loadedScripts.get(src)
  }
  const promise = new Promise((resolve, reject) => {
    const existing = document.querySelector(`script[src="${src}"]`)
    if (existing && existing.dataset.loaded === "true") {
      resolve()
      return
    }
    const script = existing || document.createElement("script")
    script.src = src
    script.async = true
    script.defer = true
    script.onload = () => {
      script.dataset.loaded = "true"
      resolve()
    }
    script.onerror = () => {
      loadedScripts.delete(src)
      reject(new Error(`Could not load Google script: ${src}`))
    }
    if (!existing) {
      document.head.appendChild(script)
    }
  })
  loadedScripts.set(src, promise)
  return promise
}

function loadPickerLibrary() {
  return new Promise((resolve, reject) => {
    if (window.google?.picker) {
      resolve()
      return
    }
    window.gapi.load("picker", {
      callback: () => resolve(),
      onerror: () => reject(new Error("Could not initialize Google Picker.")),
    })
  })
}

/**
 * Reusable hook to connect a user's Google Drive and pick files using the least-privilege
 * `drive.file` scope (grants access ONLY to files the user explicitly selects).
 */
export function useGoogleDrivePicker({
  multiple = true,
  allowedMimeTypes = DEFAULT_MIME_TYPES,
  onFilesSelected,
} = {}) {
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState("")
  const tokenRef = useRef(null)

  const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID
  const apiKey = import.meta.env.VITE_GOOGLE_API_KEY
  const appId = import.meta.env.VITE_GOOGLE_APP_ID
  const isConfigured = Boolean(clientId && apiKey && appId)

  const openPickerWithToken = useCallback(
    (accessToken) => {
      const view = new window.google.picker.DocsView(window.google.picker.ViewId.DOCS)
        .setIncludeFolders(true)
        .setSelectFolderEnabled(false)
      if (allowedMimeTypes?.length) {
        view.setMimeTypes(allowedMimeTypes.join(","))
      }

      const builder = new window.google.picker.PickerBuilder()
        .addView(view)
        .setOAuthToken(accessToken)
        .setDeveloperKey(apiKey)
        .setAppId(appId)
        .setCallback((data) => {
          if (data.action === window.google.picker.Action.PICKED) {
            const docs = (data.docs ?? []).map((doc) => ({
              id: doc.id,
              name: doc.name,
              mimeType: doc.mimeType,
              sizeBytes: doc.sizeBytes ?? 0,
              iconUrl: doc.iconUrl,
            }))
            onFilesSelected?.(docs, accessToken)
          }
          setLoading(false)
        })

      if (multiple) {
        builder.enableFeature(window.google.picker.Feature.MULTISELECT_ENABLED)
      }

      builder.build().setVisible(true)
    },
    [allowedMimeTypes, apiKey, appId, multiple, onFilesSelected]
  )

  const openPicker = useCallback(async () => {
    setError("")
    if (!isConfigured) {
      setError(
        "Google Drive is not configured yet. Add VITE_GOOGLE_CLIENT_ID, VITE_GOOGLE_API_KEY, and VITE_GOOGLE_APP_ID to frontend/.env."
      )
      return
    }
    setLoading(true)
    try {
      await Promise.all([loadScriptOnce(GSI_SCRIPT_SRC), loadScriptOnce(GAPI_SCRIPT_SRC)])
      await loadPickerLibrary()

      if (tokenRef.current) {
        openPickerWithToken(tokenRef.current)
        return
      }

      const tokenClient = window.google.accounts.oauth2.initTokenClient({
        client_id: clientId,
        scope: DRIVE_SCOPE,
        callback: (response) => {
          if (response?.error) {
            setError(
              response.error === "access_denied"
                ? "Google Drive access was cancelled."
                : "Could not connect to Google Drive. Please try again."
            )
            setLoading(false)
            return
          }
          if (!response?.access_token) {
            setError("Could not obtain a Google Drive session token. Please try again.")
            setLoading(false)
            return
          }
          tokenRef.current = response.access_token
          openPickerWithToken(response.access_token)
        },
        error_callback: () => {
          setError("Google sign-in popup was closed or blocked. Please allow popups and try again.")
          setLoading(false)
        },
      })
      tokenClient.requestAccessToken({ prompt: "" })
    } catch (err) {
      setError(err?.message || "Could not open Google Drive picker. Please try again.")
      setLoading(false)
    }
  }, [clientId, isConfigured, openPickerWithToken])

  const clearError = useCallback(() => setError(""), [])

  return { openPicker, loading, error, clearError, isConfigured }
}

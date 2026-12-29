import React, { useEffect } from "react"
import { Button } from "../button/Button.jsx"
import { LoadingSpinner } from "../loading-spinner/LoadingSpinner.jsx"
import "./file-viewer.css"

function resolveFileKind(fileName = "", contentType = "") {
  const lowerName = String(fileName).toLowerCase()
  const lowerType = String(contentType).toLowerCase()
  if (lowerType.includes("pdf") || lowerName.endsWith(".pdf")) {
    return "pdf"
  }
  if (
    lowerType.startsWith("image/") ||
    /\.(png|jpe?g|gif|webp|bmp|svg)$/.test(lowerName)
  ) {
    return "image"
  }
  return "other"
}

/**
 * Reusable in-app file viewer modal for PDFs, images, and downloadable fallback files.
 *
 * @param {object} props
 * @param {boolean} props.open
 * @param {() => void} props.onClose
 * @param {string} [props.fileName]
 * @param {string} [props.contentType]
 * @param {string|null} [props.blobUrl]
 * @param {string} [props.subtitle]
 * @param {boolean} [props.loading]
 * @param {string} [props.error]
 */
export function FileViewerModal({
  open,
  onClose,
  fileName = "Evidence file",
  contentType = "",
  blobUrl = null,
  subtitle = "",
  loading = false,
  error = "",
}) {
  useEffect(() => {
    if (!open) return undefined
    const handleKeyDown = (event) => {
      if (event.key === "Escape") onClose?.()
    }
    document.addEventListener("keydown", handleKeyDown)
    return () => document.removeEventListener("keydown", handleKeyDown)
  }, [open, onClose])

  if (!open) return null

  const kind = resolveFileKind(fileName, contentType)

  const handleOpenNewTab = () => {
    if (!blobUrl) return
    window.open(blobUrl, "_blank", "noopener,noreferrer")
  }

  const handleDownload = () => {
    if (!blobUrl) return
    const link = document.createElement("a")
    link.href = blobUrl
    link.download = fileName || "evidence"
    document.body.appendChild(link)
    link.click()
    link.remove()
  }

  return (
    <div
      className="file-viewer-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label={`Preview ${fileName}`}
      onClick={(event) => {
        if (event.target === event.currentTarget) onClose?.()
      }}
    >
      <div className="file-viewer-dialog">
        <header className="file-viewer-header">
          <div className="file-viewer-title-group">
            <h3 className="file-viewer-title" title={fileName}>{fileName}</h3>
            {subtitle && <p className="file-viewer-subtitle">{subtitle}</p>}
          </div>
          <div className="file-viewer-actions">
            {blobUrl && !loading && !error && (
              <>
                <Button variant="ghost" onClick={handleOpenNewTab}>Open in tab</Button>
                <Button variant="secondary" onClick={handleDownload}>Download</Button>
              </>
            )}
            <Button variant="primary" onClick={onClose}>Close</Button>
          </div>
        </header>

        <div className="file-viewer-body">
          {loading ? (
            <LoadingSpinner size="large" label="Loading file preview..." />
          ) : error ? (
            <div className="file-viewer-error" role="alert">{error}</div>
          ) : !blobUrl ? (
            <div className="file-viewer-error">No preview available for this file.</div>
          ) : kind === "pdf" ? (
            <iframe
              className="file-viewer-iframe"
              title={fileName}
              src={blobUrl}
            />
          ) : kind === "image" ? (
            <img
              className="file-viewer-image"
              src={blobUrl}
              alt={fileName}
            />
          ) : (
            <div className="file-viewer-fallback">
              <h4>Preview not available</h4>
              <p>This file type cannot be displayed inline. You can download it to view.</p>
              <Button variant="primary" onClick={handleDownload}>Download {fileName}</Button>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}

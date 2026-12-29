import React from "react"
import { Button } from "../button/Button.jsx"
import iconGoogle from "../../assets/icons/google.svg"
import { useGoogleDrivePicker } from "./useGoogleDrivePicker.js"

/**
 * Reusable button that opens Google Drive Picker and returns selected files + short-lived access token.
 */
export function GoogleDrivePickerButton({
  multiple = true,
  allowedMimeTypes,
  onFilesSelected,
  onError,
  disabled = false,
  label = "From Google Drive",
  variant = "secondary",
  className = "",
}) {
  const { openPicker, loading, error } = useGoogleDrivePicker({
    multiple,
    allowedMimeTypes,
    onFilesSelected,
  })

  React.useEffect(() => {
    if (error) {
      onError?.(error)
    }
  }, [error, onError])

  return (
    <Button
      variant={variant}
      className={className}
      disabled={disabled || loading}
      loading={loading}
      onClick={openPicker}
    >
      <span style={{ display: "inline-flex", alignItems: "center", gap: "7px" }}>
        <img src={iconGoogle} alt="" aria-hidden="true" style={{ width: "16px", height: "16px" }} />
        <span>{label}</span>
      </span>
    </Button>
  )
}

import toast from "react-hot-toast"

export function showSuccessMessage(text) {
  toast.success(text)
}

export function showErrorMessage(text) {
  toast.error(text || "Something went wrong")
}

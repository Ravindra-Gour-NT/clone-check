import { useState } from "react"
import { useNavigate, useSearchParams } from "react-router-dom"
import { INITIAL_UPDATE_PASSWORD_FORM } from "../constants/updatePasswordConstants.js"
import {
  isValidNewPassword,
  isValidConfirmPassword,
} from "../../../utility/validators/InputValidator.js"
import { resetPassword } from "../../../service/authApi.js"
import {
  showSuccessMessage,
  showErrorMessage,
} from "../../../service/messageService.js"

export function useUpdatePassword() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()

  const [formData, setFormData] = useState(INITIAL_UPDATE_PASSWORD_FORM)
  const [errors, setErrors] = useState({ newPassword: "", confirmPassword: "" })
  const [touched, setTouched] = useState({ newPassword: false, confirmPassword: false })
  const [showNewPassword, setShowNewPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isSuccess, setIsSuccess] = useState(false)

  const token = searchParams.get("token") || ""
  const email = searchParams.get("email") || ""

  const handleChange = (field, value) => {
    const updatedForm = { ...formData, [field]: value }
    setFormData(updatedForm)
    setTouched((prev) => ({ ...prev, [field]: true }))

    // Real-time validation below the field as user types
    if (field === "newPassword") {
      const newPwdErr = isValidNewPassword(value)
      setErrors((prev) => ({
        ...prev,
        newPassword: newPwdErr,
        // If confirmPassword was already entered, check matching
        confirmPassword: updatedForm.confirmPassword
          ? isValidConfirmPassword(value, updatedForm.confirmPassword)
          : prev.confirmPassword,
      }))
    } else if (field === "confirmPassword") {
      const confErr = isValidConfirmPassword(updatedForm.newPassword, value)
      setErrors((prev) => ({
        ...prev,
        confirmPassword: confErr,
      }))
    }
  }

  const handleBlur = (field) => {
    setTouched((prev) => ({ ...prev, [field]: true }))
    if (field === "newPassword") {
      setErrors((prev) => ({
        ...prev,
        newPassword: isValidNewPassword(formData.newPassword),
      }))
    } else if (field === "confirmPassword") {
      setErrors((prev) => ({
        ...prev,
        confirmPassword: isValidConfirmPassword(
          formData.newPassword,
          formData.confirmPassword
        ),
      }))
    }
  }

  const toggleNewPassword = () => setShowNewPassword((prev) => !prev)
  const toggleConfirmPassword = () => setShowConfirmPassword((prev) => !prev)

  const handleSubmit = async (e) => {
    if (e && e.preventDefault) e.preventDefault()

    const newPwdErr = isValidNewPassword(formData.newPassword)
    const confPwdErr = isValidConfirmPassword(
      formData.newPassword,
      formData.confirmPassword
    )

    setTouched({ newPassword: true, confirmPassword: true })
    setErrors({
      newPassword: newPwdErr,
      confirmPassword: confPwdErr,
    })

    if (newPwdErr || confPwdErr) {
      return
    }

    setIsSubmitting(true)

    try {
      const response = await resetPassword({
        newPassword: formData.newPassword,
        confirmPassword: formData.confirmPassword,
        token,
        email,
      })

      if (response.success) {
        showSuccessMessage(response.message || "Password updated successfully")
        setIsSuccess(true)
      } else {
        const fieldErrors = response.fieldErrors || {}
        const hasFieldErrors =
          Boolean(fieldErrors.newPassword) || Boolean(fieldErrors.confirmPassword)

        if (hasFieldErrors) {
          setErrors((previous) => ({
            ...previous,
            newPassword: fieldErrors.newPassword || previous.newPassword,
            confirmPassword:
              fieldErrors.confirmPassword || previous.confirmPassword,
          }))
          setTouched((previous) => ({
            ...previous,
            newPassword: previous.newPassword || Boolean(fieldErrors.newPassword),
            confirmPassword:
              previous.confirmPassword || Boolean(fieldErrors.confirmPassword),
          }))
        }

        const hasUnmappedFieldErrors = Object.keys(fieldErrors).some(
          (field) => field !== "newPassword" && field !== "confirmPassword"
        )
        if (!hasFieldErrors || hasUnmappedFieldErrors) {
          showErrorMessage(response.message || "Failed to update password")
        }
      }
    } catch (err) {
      showErrorMessage(err?.message || "Failed to update password")
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleBackToLogin = () => {
    navigate("/login")
  }

  return {
    formData,
    errors,
    touched,
    showNewPassword,
    showConfirmPassword,
    isSubmitting,
    isSuccess,
    handleChange,
    handleBlur,
    toggleNewPassword,
    toggleConfirmPassword,
    handleSubmit,
    handleBackToLogin,
  }
}

import { useState } from "react"
import { useNavigate } from "react-router-dom"
import { isValidLoginEmail } from "../../../utility/validators/InputValidator.js"
import { sendForgotPasswordEmail } from "../../../service/authApi.js"
import {
  showSuccessMessage,
  showErrorMessage,
} from "../../../service/messageService.js"

export function useForgetPassword() {
  const navigate = useNavigate()
  const [email, setEmail] = useState("")
  const [error, setError] = useState("")
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isSuccess, setIsSuccess] = useState(false)

  const handleChange = (value) => {
    setEmail(value)
    if (error) {
      const err = isValidLoginEmail(value)
      setError(err)
    }
  }

  const handleSubmit = async (e) => {
    if (e && e.preventDefault) e.preventDefault()

    const err = isValidLoginEmail(email)
    if (err) {
      setError(err)
      return
    }

    setIsSubmitting(true)
    setError("")

    try {
      const response = await sendForgotPasswordEmail(email)
      if (response.success) {
        showSuccessMessage(response.message || "Reset link sent successfully")
        setIsSuccess(true)
      } else {
        const msg = response.message || "Failed to send reset link"
        setError(msg)
        showErrorMessage(msg)
      }
    } catch (err) {
      const msg = err?.message || "Failed to send reset link"
      setError(msg)
      showErrorMessage(msg)
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleBackToLogin = () => {
    navigate("/login")
  }

  return {
    email,
    error,
    isSubmitting,
    isSuccess,
    handleChange,
    handleSubmit,
    handleBackToLogin,
  }
}

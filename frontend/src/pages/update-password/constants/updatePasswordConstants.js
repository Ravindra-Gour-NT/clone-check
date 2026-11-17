/**
 * Constants for the Update Password feature
 */

export const INITIAL_UPDATE_PASSWORD_FORM = {
  newPassword: "",
  confirmPassword: "",
}

export const UPDATE_PASSWORD_TEXTS = {
  title: "Update Password",
  subtitle: "Enter your new password to regain access to your account.",
  newPasswordLabel: "New Password",
  newPasswordPlaceholder: "Enter new password",
  passwordPolicyHint:
    "Use at least 14 characters, including an uppercase letter and a special character. Spaces are not allowed; passwords are limited to 72 UTF-8 bytes.",
  confirmPasswordLabel: "Confirm Password",
  confirmPasswordPlaceholder: "Confirm your new password",
  submitButton: "Update",
  submittingButton: "Updating…",
  backToLogin: "Back to Login",
  successTitle: "Password Updated Successfully!",
  successSubtitle:
    "Your password has been changed. You can now log in with your updated credentials.",
  proceedToLoginButton: "Proceed to Login",
}

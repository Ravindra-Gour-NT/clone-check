import React, { useCallback, useEffect, useMemo, useState } from "react"
import { useDispatch, useSelector } from "react-redux"
import Header from "../../components/Header.jsx"
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { setUser } from "../../store/slice/userSlice.js"
import { showErrorMessage, showSuccessMessage } from "../../service/messageService.js"
import iconEye from "../../assets/icons/eye.svg"
import iconEyeSlash from "../../assets/icons/eye-slash.svg"
import {
  changeMyPassword,
  getMyProfile,
  updateMyProfile,
} from "../../service/profileApi.js"
import { ROLE_LABELS } from "../users/constants/usersConstants.js"
import "../../assets/css/custom-css/Profile.css"

const EMPTY_PASSWORD = {
  currentPassword: "",
  newPassword: "",
  confirmPassword: "",
}

const ORG_WIDE_ROLES = new Set(["ORG_ADMIN", "ORG_INTERNAL_AUDITOR"])
const PORTAL_ROLES = new Set(["PORTAL_ADMIN", "ADMIN"])

// Backend errors come back as ApiResponse: { message, error: { message, ... } }.
// Prefer the detailed error message, and never return a non-string (React can't render objects).
const errorText = (error) => {
  const data = error?.response?.data
  const candidates = [data?.error?.message, data?.message, error?.message]
  const text = candidates.find(
    (value) => typeof value === "string" && value.trim() && value !== "ERROR"
  )
  return text || "Something went wrong."
}

const toForm = (data) => ({
  firstName: data?.firstName || "",
  middleName: data?.middleName || "",
  lastName: data?.lastName || "",
})

const normalizeRole = (role) =>
  String(role ?? "")
    .trim()
    .toUpperCase()
    .replace(/^ROLE_/, "")

const displayRole = (role) => {
  const normalized = normalizeRole(role)
  return ROLE_LABELS[normalized] ?? normalized.replaceAll("_", " ")
}

const roleScope = (assignment) => {
  if (assignment.departmentName) return assignment.departmentName
  const normalized = normalizeRole(assignment.role)
  if (PORTAL_ROLES.has(normalized)) return "Portal-wide"
  if (ORG_WIDE_ROLES.has(normalized)) return "All departments (Organization-wide)"
  return "Organization-wide"
}

const formatDate = (value) => {
  if (!value) return "—"
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? "—"
    : date.toLocaleDateString(undefined, { day: "2-digit", month: "short", year: "numeric" })
}

export default function Profile() {
  const dispatch = useDispatch()
  const { userObj, role } = useSelector((state) => state.user)

  const [profile, setProfile] = useState(null)
  const [form, setForm] = useState(toForm(null))
  const [password, setPassword] = useState(EMPTY_PASSWORD)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState("")
  const [savingProfile, setSavingProfile] = useState(false)
  const [savingPassword, setSavingPassword] = useState(false)
  const [passwordError, setPasswordError] = useState("")
  const [visiblePasswords, setVisiblePasswords] = useState({
    currentPassword: false,
    newPassword: false,
    confirmPassword: false,
  })

  const load = useCallback(async (signal) => {
    setLoading(true)
    setLoadError("")

    try {
      const data = await getMyProfile({ signal })
      setProfile(data)
      setForm(toForm(data))
    } catch (e) {
      if (e?.code !== "ERR_CANCELED") setLoadError(errorText(e))
    } finally {
      if (!signal?.aborted) setLoading(false)
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    load(controller.signal)
    return () => controller.abort()
  }, [load])

  const isDirty = useMemo(() => {
    if (!profile) return false
    const original = toForm(profile)
    return Object.keys(original).some(
      (key) => form[key].trim() !== original[key].trim()
    )
  }, [form, profile])

  const updateField = (setter, field) => (event) =>
    setter((current) => ({ ...current, [field]: event.target.value }))

  const togglePasswordVisibility = (field) => {
    setVisiblePasswords((current) => ({
      ...current,
      [field]: !current[field],
    }))
  }

  const saveProfile = async (event) => {
    event.preventDefault()

    const payload = {
      firstName: form.firstName.trim(),
      middleName: form.middleName.trim(),
      lastName: form.lastName.trim(),
    }

    if (!payload.firstName || !payload.lastName) {
      showErrorMessage("First name and last name are required.")
      return
    }

    setSavingProfile(true)

    try {
      const updated = await updateMyProfile(payload)
      setProfile(updated)
      setForm(toForm(updated))

      // Merge only the name fields into the logged-in user. Replacing the whole
      // object would drop the login payload (role, token data, etc.) and break
      // role-based navigation / ProtectedRoute after a refresh.
      const mergedUser = {
        ...(userObj ?? {}),
        firstName: updated.firstName,
        middleName: updated.middleName,
        lastName: updated.lastName,
        fullName: updated.fullName,
      }
      dispatch(setUser({ userObj: mergedUser, role }))
      localStorage.setItem("user", JSON.stringify(mergedUser))

      showSuccessMessage("Profile updated successfully.")
    } catch (e) {
      showErrorMessage(errorText(e))
    } finally {
      setSavingProfile(false)
    }
  }

  const savePassword = async (event) => {
    event.preventDefault()
    setPasswordError("")

    if (password.newPassword.length < 8 || password.newPassword.length > 72) {
      setPasswordError("New password must be between 8 and 72 characters.")
      return
    }

    if (password.newPassword !== password.confirmPassword) {
      setPasswordError("New password and confirmation do not match.")
      return
    }

    if (password.newPassword === password.currentPassword) {
      setPasswordError("New password must be different from the current password.")
      return
    }

    setSavingPassword(true)

    try {
      await changeMyPassword({
        currentPassword: password.currentPassword,
        newPassword: password.newPassword,
      })
      setPassword(EMPTY_PASSWORD)
      showSuccessMessage("Password updated successfully.")
    } catch (e) {
      const text = errorText(e)
      setPasswordError(text)
      showErrorMessage(text)
    } finally {
      setSavingPassword(false)
    }
  }

  const initials =
    ((profile?.firstName?.[0] || "U") + (profile?.lastName?.[0] || "")).toUpperCase()
  const roleAssignments = profile?.roleAssignments ?? []

  return (
    <div className="profile-page">
      <Header />

      <main className="profile-content">
        <section className="profile-heading">
          <h1>My Profile</h1>
          <p>Manage your personal details and account security.</p>
        </section>

        {loading ? (
          <div className="profile-card profile-state">
            <LoadingSpinner label="Loading your profile…" />
          </div>
        ) : loadError || !profile ? (
          <div className="profile-card profile-state profile-state--error" role="alert">
            <p>{loadError || "We couldn't load your profile."}</p>
            <Button variant="primary" onClick={() => load()}>
              Try again
            </Button>
          </div>
        ) : (
          <>
            <section className="profile-card profile-identity">
              <div className="profile-avatar" aria-hidden="true">
                {initials}
              </div>
              <div className="profile-identity__text">
                <h2>{profile.fullName || `${profile.firstName} ${profile.lastName}`}</h2>
                <p>{profile.email}</p>
                <div className="profile-badges">
                  <span
                    className={`profile-status ${
                      profile.active ? "profile-status--active" : "profile-status--inactive"
                    }`}
                  >
                    {profile.active ? "Active" : "Inactive"}
                  </span>
                  {roleAssignments.slice(0, 3).map((assignment, index) => (
                    <span className="profile-badge" key={`${assignment.role}-${index}`}>
                      {displayRole(assignment.role)}
                    </span>
                  ))}
                </div>
              </div>
            </section>

            <div className="profile-grid">
              <section className="profile-card">
                <div className="profile-card__header">
                  <h3>Personal information</h3>
                  <p>Your name as it appears across the ISMS platform.</p>
                </div>

                <form onSubmit={saveProfile} className="profile-form" noValidate>
                  <div className="profile-field">
                    <label htmlFor="profile-first-name">
                      First name <span className="profile-required">*</span>
                    </label>
                    <input
                      id="profile-first-name"
                      maxLength={100}
                      autoComplete="given-name"
                      value={form.firstName}
                      onChange={updateField(setForm, "firstName")}
                    />
                  </div>

                  <div className="profile-field">
                    <label htmlFor="profile-middle-name">Middle name</label>
                    <input
                      id="profile-middle-name"
                      maxLength={100}
                      autoComplete="additional-name"
                      value={form.middleName}
                      onChange={updateField(setForm, "middleName")}
                    />
                  </div>

                  <div className="profile-field">
                    <label htmlFor="profile-last-name">
                      Last name <span className="profile-required">*</span>
                    </label>
                    <input
                      id="profile-last-name"
                      maxLength={100}
                      autoComplete="family-name"
                      value={form.lastName}
                      onChange={updateField(setForm, "lastName")}
                    />
                  </div>

                  <div className="profile-field">
                    <label htmlFor="profile-email">Email address</label>
                    <input id="profile-email" value={profile.email || ""} disabled readOnly />
                    <small>Email changes require a separate verification workflow.</small>
                  </div>

                  <div className="profile-actions">
                    <Button
                      variant="secondary"
                      disabled={!isDirty || savingProfile}
                      onClick={() => setForm(toForm(profile))}
                    >
                      Cancel
                    </Button>
                    <Button
                      variant="primary"
                      type="submit"
                      loading={savingProfile}
                      disabled={!isDirty}
                    >
                      {savingProfile ? "Saving…" : "Save changes"}
                    </Button>
                  </div>
                </form>
              </section>

              <section className="profile-card">
                <div className="profile-card__header">
                  <h3>Organization &amp; access</h3>
                  <p>Managed by your administrator.</p>
                </div>

                <dl className="profile-details">
                  <div>
                    <dt>Organization</dt>
                    <dd>{profile.organizationName || "Platform-level account"}</dd>
                  </div>
                  <div>
                    <dt>Account status</dt>
                    <dd>{profile.active ? "Active" : "Inactive"}</dd>
                  </div>
                  <div>
                    <dt>Member since</dt>
                    <dd>{formatDate(profile.createdAt)}</dd>
                  </div>
                </dl>

                <h4 className="profile-subheading">Assigned roles</h4>
                {roleAssignments.length ? (
                  <ul className="profile-role-list">
                    {roleAssignments.map((assignment, index) => (
                      <li
                        className="profile-role-item"
                        key={`${assignment.role}-${assignment.departmentId ?? "org"}-${index}`}
                      >
                        <strong>{displayRole(assignment.role)}</strong>
                        <span>{roleScope(assignment)}</span>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="profile-muted">No role assignments found.</p>
                )}

                <p className="profile-readonly-note">
                  Organization, roles, department assignments and account status can only
                  be changed by an administrator.
                </p>
              </section>
            </div>

            <section className="profile-card">
              <div className="profile-card__header">
                <h3>Change password</h3>
                <p>Use at least 8 characters. You'll keep your current session.</p>
              </div>

              <form onSubmit={savePassword} className="profile-form profile-form--password" noValidate>
                <div className="profile-field">
                  <label htmlFor="profile-current-password">
                    Current password <span className="profile-required">*</span>
                  </label>
                  <div className="profile-password-input">
                    <input
                      id="profile-current-password"
                      type={visiblePasswords.currentPassword ? "text" : "password"}
                      autoComplete="current-password"
                      value={password.currentPassword}
                      onChange={updateField(setPassword, "currentPassword")}
                    />
                    <button
                      type="button"
                      className="profile-password-toggle"
                      onClick={() => togglePasswordVisibility("currentPassword")}
                      aria-label={visiblePasswords.currentPassword ? "Hide current password" : "Show current password"}
                      aria-controls="profile-current-password"
                    >
                      <img src={visiblePasswords.currentPassword ? iconEyeSlash : iconEye} alt="" aria-hidden="true" />
                    </button>
                  </div>
                </div>

                <div className="profile-field">
                  <label htmlFor="profile-new-password">
                    New password <span className="profile-required">*</span>
                  </label>
                  <div className="profile-password-input">
                    <input
                      id="profile-new-password"
                      type={visiblePasswords.newPassword ? "text" : "password"}
                      autoComplete="new-password"
                      maxLength={72}
                      value={password.newPassword}
                      onChange={updateField(setPassword, "newPassword")}
                    />
                    <button
                      type="button"
                      className="profile-password-toggle"
                      onClick={() => togglePasswordVisibility("newPassword")}
                      aria-label={visiblePasswords.newPassword ? "Hide new password" : "Show new password"}
                      aria-controls="profile-new-password"
                    >
                      <img src={visiblePasswords.newPassword ? iconEyeSlash : iconEye} alt="" aria-hidden="true" />
                    </button>
                  </div>
                </div>

                <div className="profile-field">
                  <label htmlFor="profile-confirm-password">
                    Confirm new password <span className="profile-required">*</span>
                  </label>
                  <div className="profile-password-input">
                    <input
                      id="profile-confirm-password"
                      type={visiblePasswords.confirmPassword ? "text" : "password"}
                      autoComplete="new-password"
                      maxLength={72}
                      value={password.confirmPassword}
                      onChange={updateField(setPassword, "confirmPassword")}
                    />
                    <button
                      type="button"
                      className="profile-password-toggle"
                      onClick={() => togglePasswordVisibility("confirmPassword")}
                      aria-label={visiblePasswords.confirmPassword ? "Hide confirmation password" : "Show confirmation password"}
                      aria-controls="profile-confirm-password"
                    >
                      <img src={visiblePasswords.confirmPassword ? iconEyeSlash : iconEye} alt="" aria-hidden="true" />
                    </button>
                  </div>
                </div>

                {passwordError && (
                  <p className="profile-field-error" role="alert">
                    {passwordError}
                  </p>
                )}

                <div className="profile-actions">
                  <Button
                    variant="primary"
                    type="submit"
                    loading={savingPassword}
                    disabled={
                      !password.currentPassword ||
                      !password.newPassword ||
                      !password.confirmPassword
                    }
                  >
                    {savingPassword ? "Updating…" : "Update password"}
                  </Button>
                </div>
              </form>
            </section>
          </>
        )}
      </main>
    </div>
  )
}

import React, { useCallback, useEffect, useRef, useState } from "react"
import { useNavigate } from "react-router-dom"
import { Link } from "react-router-dom"
import { createPortal } from "react-dom"
import "../../assets/css/custom-css/trust-services.css"
import { Button } from "../../components/button/Button.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Table } from "../../components/table/Table.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import iconEye from "../../assets/icons/eye.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import { AllotProjectModal } from "../../components/allot-project-modal/AllotProjectModal.jsx"
import {
  createOrganization,
  getOrganizationsPage,
  getOrganizationById,
  updateOrganization,
  activateOrganization,
  deactivateOrganization,
  organizationApiUsesMockData,
} from "../../service/OrganizationApi.js"
import {
  getCountries,
  getCountryCities,
  getCountryStates,
} from "../../service/locationApi.js"
import { templateApi } from "../../service/templateApi.js"
import "./organizations-content.css"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"


const EMPTY_FORM = {
  name: "",
  planType: "STARTER",
  addressLine: "",
  city: "",
  state: "",
  country: "",
  zipPinCode: "",
  countryCode: "",
  contactName: "",
  contactEmail: "",
  contactPhone: "",
  adminFirstName: "",
  adminMiddleName: "",
  adminLastName: "",
  adminEmail: "",
  initialTemplateId: "",
  initialProjectName: "",
  initialProjectDescription: "",
}

const PERSON_NAME_PATTERN = /^[\p{L}\p{M} .'-]+$/u
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const ZIP_PIN_PATTERN = /^[A-Za-z0-9\s-]{0,20}$/
const PHONE_PATTERN = /^[0-9+()\-\s]{0,30}$/

const ORGANIZATION_FIELD_PATHS = {
  "organization.name": "name",
  name: "name",
  "address.addressLine": "addressLine",
  "address.city": "city",
  "address.state": "state",
  "address.country": "country",
  "address.zipPinCode": "zipPinCode",
  "contact.name": "contactName",
  "contact.email": "contactEmail",
  "contact.phone": "contactPhone",
  "admin.firstName": "adminFirstName",
  "admin.middleName": "adminMiddleName",
  "admin.lastName": "adminLastName",
  "admin.email": "adminEmail",
  "initialProject.name": "initialProjectName",
  "initialProject.description": "initialProjectDescription",
}

const ORGANIZATION_FIELD_LABELS = {
  name: "Organization name",
  addressLine: "Address line",
  city: "City",
  state: "State / Province",
  country: "Country",
  zipPinCode: "ZIP/PIN code",
  contactName: "Point of contact name",
  contactEmail: "Point of contact email",
  contactPhone: "Point of contact phone",
  adminFirstName: "Org Admin first name",
  adminMiddleName: "Org Admin middle name",
  adminLastName: "Org Admin last name",
  adminEmail: "Org Admin email",
  initialProjectName: "Project name",
  initialProjectDescription: "Project description",
}

// function StatusBadge({ status }) {
//   const value = String(status || "UNKNOWN").toUpperCase()
//   return <span className={`org-list-status org-list-status--${value.toLowerCase()}`}>{value}</span>
// }

function formFromOrganization(org) {
  return {
    ...EMPTY_FORM,
    name: org?.name ?? org?.organization?.name ?? "",
    planType: org?.planType ?? org?.organization?.planType ?? "STARTER",
    addressLine: org?.address?.addressLine ?? org?.addressLine ?? "",
    city: org?.address?.city ?? org?.city ?? "",
    state: org?.address?.state ?? org?.state ?? "",
    country: org?.address?.country ?? org?.country ?? "",
    countryCode: "",
    zipPinCode: org?.address?.zipPinCode ?? org?.zipPinCode ?? "",
    contactName: org?.contact?.name ?? org?.contactName ?? "",
    contactEmail: org?.contact?.email ?? org?.contactEmail ?? "",
    contactPhone: org?.contact?.phone ?? org?.contactPhone ?? "",
  }
}

function organizationPayloadFromForm(form) {
  return {
    organization: {
      name: form.name.trim(),
      planType: form.planType,
    },
    address: {
      addressLine: form.addressLine.trim(),
      city: form.city.trim(),
      state: form.state.trim(),
      country: form.country.trim(),
      zipPinCode: form.zipPinCode.trim(),
    },
    contact: {
      name: form.contactName.trim(),
      email: form.contactEmail.trim(),
      phone: form.contactPhone.trim(),
    },
  }
}

function getOrganizationFieldErrors(error) {
  const fieldErrors = error?.response?.data?.error?.details?.fieldErrors
  if (!fieldErrors || typeof fieldErrors !== "object") return {}

  return Object.entries(fieldErrors).reduce((mapped, [path, message]) => {
    const field = ORGANIZATION_FIELD_PATHS[path]
    if (!field) return mapped

    const serverMessage = String(message ?? "")
    if (/zip\/pin code/i.test(path) || path === "address.zipPinCode") {
      mapped[field] = "Use up to 20 letters or numbers; spaces and hyphens are allowed."
    } else if (
      path.startsWith("admin.") &&
      /contains invalid characters/i.test(serverMessage)
    ) {
      mapped[field] = `${ORGANIZATION_FIELD_LABELS[field]} contains invalid characters. Use letters, spaces, periods, apostrophes, or hyphens only.`
    } else if (path === "admin.email" && /email/i.test(serverMessage)) {
      mapped[field] = "Enter a valid Org Admin email (name@example.com); spaces are not allowed."
    } else if (
      path === "contact.name" &&
      /contains invalid characters/i.test(serverMessage)
    ) {
      mapped[field] = "Use letters, spaces, periods, apostrophes, or hyphens only."
    } else {
      mapped[field] = serverMessage
    }

    return mapped
  }, {})
}

function getOrganizationSaveErrorMessage(error) {
  return (
    error?.response?.data?.error?.message ||
    error?.response?.data?.message ||
    error?.message ||
    "Could not save organization."
  )
}

function findCountryByName(countries, name) {
  return countries.find((country) =>
    country.name.toLocaleLowerCase() === String(name ?? "").trim().toLocaleLowerCase()
  )
}

function getOrganizationErrorDetails(error, row) {
  const apiError = error?.response?.data?.error
  const detailMessage =
    apiError?.message ||
    error?.response?.data?.message ||
    error?.message ||
    "Unable to load organization details."

  const orgName = row?.name ?? row?.organization?.name ?? `Organization #${row?.id ?? ""}`

  // Handle missing or not-yet-activated Org Admin
  if (/organization admin not found/i.test(detailMessage)) {
    return {
      title: "Organization Admin Not Activated",
      message: `Details are unavailable because the Organization Admin has not yet activated their account`,
    }
  }

  return {
    title: "Unable to Load Organization",
    message: detailMessage,
  }
}

export function OrganizationsContent() {
  const dialog = useDialog()
  const navigate = useNavigate()
  const [organizations, setOrganizations] = useState([])
  const [summary, setSummary] = useState({ total: 0, active: 0, inactive: 0 })
  const [pagination, setPagination] = useState({ totalElements: 0, totalPages: 1 })
  const [searchQuery, setSearchQuery] = useState("")
  const [debouncedSearchQuery, setDebouncedSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("ALL")
  const [page, setPage] = useState(1)
  const [formOpen, setFormOpen] = useState(false)
  const [editingId, setEditingId] = useState(null)
  const [form, setForm] = useState({ ...EMPTY_FORM })
  const [errors, setErrors] = useState({})
  const [locationCountries, setLocationCountries] = useState([])
  const [locationStates, setLocationStates] = useState([])
  const [locationCities, setLocationCities] = useState([])
  const [countriesLoading, setCountriesLoading] = useState(true)
  const [statesLoading, setStatesLoading] = useState(false)
  const [citiesLoading, setCitiesLoading] = useState(false)
  const [countriesError, setCountriesError] = useState("")
  const [statesError, setStatesError] = useState("")
  const [citiesError, setCitiesError] = useState("")
  const [statesCountryCode, setStatesCountryCode] = useState("")
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
  const [toastType, setToastType] = useState("success")
  const [allotOrg, setAllotOrg] = useState(null)
  const [activeTemplates, setActiveTemplates] = useState([])
  const [templatesLoading, setTemplatesLoading] = useState(false)
  const [templatesError, setTemplatesError] = useState("")
  const [openActionMenu, setOpenActionMenu] = useState(null)
  const mockMode = organizationApiUsesMockData()
  const requestSequence = useRef(0)
  const actionMenuRootRef = useRef(null)
  const actionMenuRef = useRef(null)

  useEffect(() => {
    const timeout = window.setTimeout(
      () => setDebouncedSearchQuery(searchQuery),
      400
    )
    return () => window.clearTimeout(timeout)
  }, [searchQuery])

  const loadLocationCountries = useCallback(async () => {
    setCountriesLoading(true)
    setCountriesError("")
    try {
      setLocationCountries(await getCountries())
    } catch (error) {
      setCountriesError("Could not load country suggestions. You can enter the country manually.")
      console.error("Could not load location countries", error)
    } finally {
      setCountriesLoading(false)
    }
  }, [])

  useEffect(() => {
    loadLocationCountries()
  }, [loadLocationCountries])

  useEffect(() => {
    const country = findCountryByName(locationCountries, form.country)
    if (!country || form.countryCode === country.code) return
    setForm((current) => current.country === form.country
      ? {
          ...current,
          countryCode: country.code,
        }
      : current)
  }, [form.country, form.countryCode, locationCountries])

  useEffect(() => {
    const countryCode = form.countryCode
    if (!countryCode) {
      setLocationStates([])
      setLocationCities([])
      setStatesCountryCode("")
      setStatesLoading(false)
      setCitiesLoading(false)
      return undefined
    }

    let active = true
    setLocationStates([])
    setLocationCities([])
    setStatesCountryCode("")
    setStatesLoading(true)
    setCitiesLoading(false)
    setStatesError("")
    setCitiesError("")
    getCountryStates(countryCode)
      .then((states) => {
        if (active) {
          setLocationStates(states)
          setStatesCountryCode(countryCode)
        }
      })
      .catch((error) => {
        if (active) {
          setStatesError("Could not load state/province suggestions. You can enter a value manually.")
          setStatesCountryCode(countryCode)
          console.error("Could not load location states", error)
        }
      })
      .finally(() => {
        if (active) setStatesLoading(false)
      })

    return () => {
      active = false
    }
  }, [form.countryCode])

  useEffect(() => {
    if (!form.countryCode || statesCountryCode !== form.countryCode || statesError) {
      setCitiesLoading(false)
      return undefined
    }

    let stateName
    if (locationStates.length) {
      stateName = locationStates.find((state) =>
        state.toLocaleLowerCase() === form.state.trim().toLocaleLowerCase()
      )
      if (!stateName) {
        setLocationCities([])
        setCitiesLoading(false)
        return undefined
      }
    } else if (form.state.trim()) {
      setLocationCities([])
      setCitiesLoading(false)
      return undefined
    }

    let active = true
    setCitiesLoading(true)
    setCitiesError("")
    getCountryCities(form.countryCode, stateName)
      .then((cities) => {
        if (active) setLocationCities(cities)
      })
      .catch((error) => {
        if (active) {
          setCitiesError("Could not load city suggestions. You can enter a value manually.")
          console.error("Could not load location cities", error)
        }
      })
      .finally(() => {
        if (active) setCitiesLoading(false)
      })

    return () => {
      active = false
    }
  }, [form.countryCode, form.state, locationStates, statesCountryCode, statesError])

  const showToast = (message, type = "success") => {
    setToastMessage(message)
    setToastType(type)
    setToastVisible(true)
  }

  const loadData = useCallback(async ({ showLoading = true, requestedPage = page } = {}) => {
    const requestId = ++requestSequence.current
    if (showLoading) setLoading(true)
    try {
      const result = await getOrganizationsPage({
        page: requestedPage - 1,
        size: 10,
        search: debouncedSearchQuery,
        status: statusFilter,
      })
      if (requestId !== requestSequence.current) return
      setOrganizations(result.content || [])
      setSummary({
        total: result.organizationCount,
        active: result.activeCount,
        inactive: result.inactiveCount,
      })
      setPagination({
        totalElements: result.totalElements,
        totalPages: Math.max(1, result.totalPages),
      })
      const lastPage = Math.max(1, result.totalPages)
      if (requestedPage > lastPage) setPage(lastPage)
    } catch (error) {
      if (requestId === requestSequence.current) {
        showToast(error?.response?.data?.message || error?.message || "Unable to load organizations.")
      }
    } finally {
      if (requestId === requestSequence.current) setLoading(false)
    }
  }, [debouncedSearchQuery, page, statusFilter])

  useEffect(() => { loadData() }, [loadData])

  useEffect(() => {
    if (!formOpen || editingId) return undefined

    let active = true
    setTemplatesLoading(true)
    setTemplatesError("")
    templateApi.getAllTemplates({ activeOnly: true })
      .then((templates) => {
        if (active) setActiveTemplates(Array.isArray(templates) ? templates : [])
      })
      .catch((error) => {
        if (!active) return
        setActiveTemplates([])
        setTemplatesError(
          error?.response?.data?.message ||
            error?.message ||
            "Could not load active project templates."
        )
      })
      .finally(() => {
        if (active) setTemplatesLoading(false)
      })

    return () => {
      active = false
    }
  }, [formOpen, editingId])

  useEffect(() => {
    if (openActionMenu == null) return undefined

    const closeOnOutsideClick = (event) => {
      if (!actionMenuRootRef.current?.contains(event.target)
          && !actionMenuRef.current?.contains(event.target)) {
        setOpenActionMenu(null)
      }
    }
    const closeOnEscape = (event) => {
      if (event.key === "Escape") setOpenActionMenu(null)
    }
    const closeOnScroll = () => {
      setOpenActionMenu(null)
    }

    document.addEventListener("pointerdown", closeOnOutsideClick)
    document.addEventListener("keydown", closeOnEscape)
    window.addEventListener("scroll", closeOnScroll, true)
    return () => {
      document.removeEventListener("pointerdown", closeOnOutsideClick)
      document.removeEventListener("keydown", closeOnEscape)
      window.removeEventListener("scroll", closeOnScroll, true)
    }
  }, [openActionMenu])

  const tableRows = organizations

  const changeSearch = (value) => {
    setSearchQuery(value)
    setPage(1)
  }

  const changeStatusFilter = (value) => {
    setStatusFilter(value)
    setPage(1)
  }

  const updateField = (key, value) => {
    setForm((current) => ({ ...current, [key]: value }))
    setErrors((current) => ({ ...current, [key]: undefined }))
  }

  const handleCountryChange = (value) => {
    if (form.country === value) return
    const country = findCountryByName(locationCountries, value)
    setForm((current) => {
      return {
        ...current,
        country: value,
        countryCode: country?.code ?? "",
        state: "",
        city: "",
      }
    })
    setErrors((current) => ({
      ...current,
      country: undefined,
      state: undefined,
      city: undefined,
    }))
    setLocationStates([])
    setLocationCities([])
    setStatesError("")
    setCitiesError("")
    setCitiesLoading(false)
  }

  const handleStateChange = (value) => {
    setForm((current) => ({ ...current, state: value, city: "" }))
    setErrors((current) => ({ ...current, state: undefined, city: undefined }))
    setLocationCities([])
    setCitiesError("")
    setCitiesLoading(false)
  }

  const openCreate = () => {
    setEditingId(null)
    setForm({ ...EMPTY_FORM })
    setErrors({})
    setLocationStates([])
    setLocationCities([])
    setStatesError("")
    setCitiesError("")
    setFormOpen(true)
  }

  const openEdit = async (row) => {
    try {
      const org = await getOrganizationById(row.id)
      setEditingId(row.id)
      setForm(formFromOrganization(org))
      setErrors({})
      setFormOpen(true)
    } catch (error) {
      showToast(error?.response?.data?.message || error?.message || "Unable to load organization.")
    }
  }

  const validate = () => {
    const next = {}
    const validateName = (field, label, required, maxLength) => {
      const value = form[field].trim()
      if (required && !value) {
        next[field] = `${label} is required.`
      } else if (value.length > maxLength) {
        next[field] = `${label} must be ${maxLength} characters or fewer.`
      } else if (value && !PERSON_NAME_PATTERN.test(value)) {
        next[field] = `${label} contains invalid characters. Use letters, spaces, periods, apostrophes, or hyphens only.`
      }
    }
    const validateRequiredText = (field, label, maxLength) => {
      const value = form[field].trim()
      if (!value) {
        next[field] = `${label} is required.`
      } else if (value.length > maxLength) {
        next[field] = `${label} must be ${maxLength} characters or fewer.`
      }
    }

    validateRequiredText("name", "Organization name", 255)
    validateRequiredText("addressLine", "Address line", 255)
    validateRequiredText("city", "City", 100)
    validateRequiredText("country", "Country", 100)
    if (form.state.trim().length > 100) {
      next.state = "State / Province must be 100 characters or fewer."
    }
    if (form.zipPinCode.trim() && !ZIP_PIN_PATTERN.test(form.zipPinCode.trim())) {
      next.zipPinCode = "Use up to 20 letters or numbers; spaces and hyphens are allowed."
    }

    validateName("contactName", "Point of contact name", true, 200)
    if (form.contactEmail.trim()) {
      if (form.contactEmail.trim().length > 255) {
        next.contactEmail = "Point of contact email must be 255 characters or fewer."
      } else if (!EMAIL_PATTERN.test(form.contactEmail.trim())) {
        next.contactEmail = "Enter a valid point of contact email address."
      }
    }
    if (form.contactPhone.trim() && !PHONE_PATTERN.test(form.contactPhone.trim())) {
      next.contactPhone = "Use only digits, spaces, +, -, or parentheses (30 characters maximum)."
    }

    if (!editingId) {
      validateName("adminFirstName", "Org Admin first name", true, 100)
      validateName("adminMiddleName", "Org Admin middle name", false, 100)
      validateName("adminLastName", "Org Admin last name", true, 100)

      const adminEmail = form.adminEmail.trim()
      if (!adminEmail) {
        next.adminEmail = "Org Admin email is required."
      } else if (adminEmail.length > 255) {
        next.adminEmail = "Org Admin email must be 255 characters or fewer."
      } else if (!EMAIL_PATTERN.test(adminEmail)) {
        next.adminEmail = "Enter a valid Org Admin email (name@example.com); spaces are not allowed."
      }

      if (form.initialTemplateId) {
        const projectName = form.initialProjectName.trim() ||
          `${form.name.trim()} Compliance Audit`
        if (projectName.length < 2 || projectName.length > 255) {
          next.initialProjectName = "Project name must be between 2 and 255 characters."
        }
        if (form.initialProjectDescription.trim().length > 2000) {
          next.initialProjectDescription = "Project description must not exceed 2000 characters."
        }
      }
    }
    setErrors(next)
    if (Object.keys(next).length > 0) {
      showToast(`Please correct the highlighted fields. ${Object.values(next)[0]}`, "error")
    }
    return Object.keys(next).length === 0
  }

  const handleSave = async () => {
    if (!validate()) return
    setSubmitting(true)
    try {
      const basePayload = organizationPayloadFromForm(form)
      if (editingId) {
        // Update sends the same organization/address/contact sections as create.
        await updateOrganization(editingId, basePayload)
        showToast("Organization updated successfully.")
      } else {
        const initialProject = form.initialTemplateId
          ? {
              templateId: Number(form.initialTemplateId),
              name: form.initialProjectName.trim() ||
                `${form.name.trim()} Compliance Audit`,
              description: form.initialProjectDescription.trim() || null,
            }
          : undefined
        const created = await createOrganization({
          ...basePayload,
          admin: {
            firstName: form.adminFirstName.trim(),
            middleName: form.adminMiddleName.trim(),
            lastName: form.adminLastName.trim(),
            email: form.adminEmail.trim(),
          },
          ...(initialProject ? { initialProject } : {}),
        })
        showToast(
          created?.allottedProject
            ? `Organization and project "${created.allottedProject.name}" created. The Org Admin can access it after setting up their account.`
            : "Organization, POC, address, and initial Org Admin created."
        )
      }
      setFormOpen(false)
      setForm({ ...EMPTY_FORM })
      await loadData({
        showLoading: false,
        requestedPage: editingId ? page : 1,
      })
      if (!editingId && page !== 1) setPage(1)
    } catch (error) {
      const fieldErrors = getOrganizationFieldErrors(error)
      if (Object.keys(fieldErrors).length > 0) {
        setErrors(fieldErrors)
        const [field, message] = Object.entries(fieldErrors)[0]
        showToast(
          `Please correct the highlighted fields. ${ORGANIZATION_FIELD_LABELS[field]}: ${message}`,
          "error"
        )
      } else {
        showToast(getOrganizationSaveErrorMessage(error), "error")
      }
    } finally {
      setSubmitting(false)
    }
  }

  const handleView = (row) => {
    navigate(`/isms/organizations/${row.id}`)
  }

  const handleStatusChange = async (row, isActive) => {
    const name = row.name ?? row.organization?.name ?? "this organization"
    const confirmed = await dialog.confirm({
      title: "Confirm organization status change",
      message: isActive
        ? `Reactivate "${name}"?`
        : `Mark "${name}" as inactive? Its records will be retained.`,
    })
    if (!confirmed) return

    try {
      if (isActive) {
        await activateOrganization(row.id)
        showToast(`${name} is now active.`)
      } else {
        await deactivateOrganization(row.id)
        showToast(`${name} marked inactive.`)
      }
      await loadData({ showLoading: false })
    } catch (error) {
      showToast(error?.response?.data?.message || error?.message || `Could not ${isActive ? "activate" : "deactivate"} organization.`)
    }
  }

  const columns = [
    {
      id: "name",
      label: "Organization",
      renderCell: (_, row) => (
        <Link
          className="organizations-name-link"
          to={`/isms/organizations/${row.id}`}
        >
          {row.name ?? row.organization?.name ?? `Organization #${row.id}`}
        </Link>
      ),
    },
    { id: "planType", label: "Plan" },
    {
      id: "adminName",
      label: "Admin Contact",
      renderCell: (_, row) => {
        const adminName = row.adminName ?? [
          row.orgAdmin?.firstName,
          row.orgAdmin?.middleName,
          row.orgAdmin?.lastName,
        ].filter(Boolean).join(" ")
        const adminEmail = row.adminEmail ?? row.orgAdmin?.email
        return (
          <div className="organizations-admin-contact">
            <strong>{adminName || "—"}</strong>
            {adminEmail && <span>{adminEmail}</span>}
          </div>
        )
      },
    },
    {
      id: "status",
      label: "Status",
      renderCell: (_, row) => {
        const isActive = String(row.status || "").toUpperCase() === "ACTIVE"
        return (
          <div className="organizations-status-control">
            <Toggle
              checked={isActive}
              onChange={(active) => handleStatusChange(row, active)}
              ariaLabel={`${isActive ? "Deactivate" : "Activate"} ${row.name ?? row.organization?.name ?? "organization"}`}
            />
            <span className={isActive ? "organizations-status-label is-active" : "organizations-status-label"}>
              {isActive ? "Active" : "Inactive"}
            </span>
          </div>
        )
      },
    },
    {
      id: "adminOnboardingStatus",
      label: "Admin Onboarding",
      renderCell: (status, row) => {
        const currentStatus = status ?? (
          !row.orgAdmin
            ? "NOT_INVITED"
            : row.orgAdmin.isActive === false
              ? "PASSWORD_PENDING"
              : "PASSWORD_SET"
        )
        const passwordSet = currentStatus === "PASSWORD_SET"
        const passwordPending = currentStatus === "PASSWORD_PENDING"
        const label = passwordSet
          ? "Password Set (Complete)"
          : passwordPending
            ? "Invite Sent (Pending Password)"
            : "Invite Not Sent (No Admin)"
        return (
          <span
            className={`organizations-onboarding-badge organizations-onboarding-badge--${
              passwordSet ? "complete" : passwordPending ? "pending" : "unavailable"
            }`}
          >
            <span aria-hidden="true">{passwordSet ? "✓" : passwordPending ? "◷" : "!"}</span>
            {label}
          </span>
        )
      },
    },
    { id: "_action", label: "Actions", type: "action" },
  ]

  const summaryCards = [
    { key: "ALL", label: "Total organizations", value: summary.total },
    { key: "ACTIVE", label: "Active", value: summary.active },
    { key: "INACTIVE", label: "Inactive", value: summary.inactive },
  ]

  return (
    <div className="organizations-content">
      <div className="organizations-heading-row">
        <div>
          <h2 className="tsc-title">Organizations</h2>
          <p className="organizations-subtitle">Create, view, update, and deactivate organizations.</p>
        </div>
        <div className="organizations-header-actions">
          <Searchbar
            placeholder="Search organizations..."
            value={searchQuery}
            onChange={changeSearch}
            ariaLabel="Search organizations"
          />
          <label className="organizations-filter">
            <span>Status:</span>
            <select
              value={statusFilter}
              onChange={(event) => changeStatusFilter(event.target.value)}
              aria-label="Filter organizations by status"
            >
              <option value="ALL">All</option>
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
          </label>
          <Button variant="primary" onClick={openCreate}>+ Add Organization</Button>
        </div>
      </div>

      {mockMode && <div className="organizations-demo-note">Demo mode: changes are saved in this browser and are not sent to the backend.</div>}

      <div className="organizations-summary-grid organizations-summary-grid--three" aria-label="Organization summary">
        {summaryCards.map((card) => (
          <div key={card.key} className="organizations-summary-card">
            <span>{card.label}</span><strong>{card.value}</strong>
          </div>
        ))}
      </div>

      {loading && organizations.length === 0 ? (
        <div className="organizations-state">
          <LoadingSpinner label="Loading organizations..." size="large" />
        </div>
      ) : tableRows.length ? (
        <div className="organizations-table-wrap" ref={actionMenuRootRef}>
        <Table columns={columns} data={tableRows} getRowId={(row) => row.id} totalLabel="Organizations" itemsPerPage={10} showPagination={false} renderActions={(row) => (
          <div className="organizations-row-actions">
            <button
              type="button"
              className="organizations-actions-trigger"
              aria-label={`Open actions for ${row.name ?? "organization"}`}
              aria-haspopup="menu"
              aria-expanded={openActionMenu?.row.id === row.id}
              onClick={(event) => {
                event.stopPropagation()
                const rect = event.currentTarget.getBoundingClientRect()
                setOpenActionMenu((current) => {
                  if (current?.row.id === row.id) return null
                  const menuHeight = 150
                  const top = window.innerHeight - rect.bottom < menuHeight
                    ? Math.max(8, rect.top - menuHeight - 4)
                    : rect.bottom + 4
                  const left = Math.max(
                    8,
                    Math.min(rect.right - 176, window.innerWidth - 184)
                  )
                  return { row, top, left }
                })
              }}
            >
              <span aria-hidden="true">⋯</span>
            </button>
          </div>
        )} />
        <Pagination
          totalLabel="Organizations"
          totalCount={pagination.totalElements}
          page={page}
          totalPages={pagination.totalPages}
          onPageChange={setPage}
        />
        </div>
      ) : <div className="organizations-state"><strong>No organizations found.</strong><p>Try another search/status or add an organization.</p></div>}

      {openActionMenu && createPortal(
        <div
          ref={actionMenuRef}
          className="organizations-actions-menu"
          role="menu"
          aria-label={`${openActionMenu.row.name} actions`}
          style={{ top: openActionMenu.top, left: openActionMenu.left }}
        >
          <button type="button" role="menuitem" onClick={() => {
            const row = openActionMenu.row
            setOpenActionMenu(null)
            handleView(row)
          }}>
            <img src={iconEye} alt="" aria-hidden="true" />
            View details
          </button>
          <button type="button" role="menuitem" onClick={() => {
            const row = openActionMenu.row
            setOpenActionMenu(null)
            openEdit(row)
          }}>
            <img src={iconPencil} alt="" aria-hidden="true" />
            Edit
          </button>
          {String(openActionMenu.row.status || "").toUpperCase() === "ACTIVE"
            && !(openActionMenu.row.hasProject ?? Boolean(openActionMenu.row.allottedProject)) && (
              <button type="button" role="menuitem" onClick={() => {
                const row = openActionMenu.row
                setOpenActionMenu(null)
                setAllotOrg(row)
              }}>
                Assign project
              </button>
            )}
        </div>,
        document.body
      )}

      <Drawer open={formOpen} onClose={() => setFormOpen(false)} title={editingId ? "Edit Organization" : "Add Organization"} panelClassName="drawer-panel--wide" footer={(
        <><Button variant="ghost" onClick={() => setFormOpen(false)} disabled={submitting}>Cancel</Button><Button variant="primary" loading={submitting} onClick={handleSave}>{editingId ? "Save Changes" : "Create Organization"}</Button></>
      )}>
        <div className="organizations-form-section">
          <h3>Organization Details</h3>
          <div className="organizations-form-grid">
            <Field label="Organization Name *" value={form.name} error={errors.name} onChange={(value) => updateField("name", value)} />
            <label className="organizations-field"><span>Plan Type</span><select value={form.planType} onChange={(event) => updateField("planType", event.target.value)}><option value="STARTER">STARTER</option><option value="PROFESSIONAL">PROFESSIONAL</option><option value="ENTERPRISE">ENTERPRISE</option></select></label>
          </div>
        </div>

        <div className="organizations-form-section">
          <h3>Organization Point of Contact Details</h3>
          <div className="organizations-form-grid">
            <Field label="Name *" value={form.contactName} error={errors.contactName} onChange={(value) => updateField("contactName", value)} />
            <Field label="Email" type="email" value={form.contactEmail} error={errors.contactEmail} onChange={(value) => updateField("contactEmail", value)} />
            <Field label="Phone" type="tel" value={form.contactPhone} error={errors.contactPhone} onChange={(value) => updateField("contactPhone", value)} />
          </div>
        </div>

        <div className="organizations-form-section">
          <h3>Headquarters Address</h3>
          <div className="organizations-form-grid">
            <Field label="Address Line *" value={form.addressLine} error={errors.addressLine} onChange={(value) => updateField("addressLine", value)} />
            <Field
              label="Country *"
              list="organization-country-options"
              value={form.country}
              error={errors.country}
              hint={countriesLoading ? <LoadingSpinner size="small" label="Loading countries..." /> : countriesError}
              autoComplete="country-name"
              onChange={handleCountryChange}
            />
            <datalist id="organization-country-options">
              {locationCountries.map((country) => <option key={country.code} value={country.name} />)}
            </datalist>
            <Field
              label="State / Province"
              list="organization-state-options"
              value={form.state}
              error={errors.state}
              hint={statesLoading ? <LoadingSpinner size="small" label="Loading state/province suggestions..." /> : statesError}
              onChange={handleStateChange}
            />
            <datalist id="organization-state-options">
              {locationStates.map((state) => <option key={state} value={state} />)}
            </datalist>
            <Field
              label="City *"
              list="organization-city-options"
              value={form.city}
              error={errors.city}
              hint={citiesLoading ? <LoadingSpinner size="small" label="Loading city suggestions..." /> : citiesError}
              onChange={(value) => updateField("city", value)}
            />
            <datalist id="organization-city-options">
              {locationCities.map((city) => <option key={city} value={city} />)}
            </datalist>
            <Field
              label="ZIP/PIN Code"
              value={form.zipPinCode}
              error={errors.zipPinCode}
              hint="Up to 20 letters or numbers; spaces and hyphens are allowed."
              onChange={(value) => updateField("zipPinCode", value)}
            />
          </div>
          {countriesError && (
            <button type="button" className="organizations-retry-button" onClick={loadLocationCountries}>
              Retry country suggestions
            </button>
          )}
        </div>

        {!editingId && <div className="organizations-form-section">
          <h3>Initial Org Admin Details</h3>
          <p>The organization is active immediately. The Org Admin receives an email link and remains unable to sign in until they complete password setup.</p>
          <div className="organizations-form-grid">
            <Field label="First Name *" value={form.adminFirstName} error={errors.adminFirstName} onChange={(value) => updateField("adminFirstName", value)} />
            <Field label="Middle Name" value={form.adminMiddleName} error={errors.adminMiddleName} onChange={(value) => updateField("adminMiddleName", value)} />
            <Field label="Last Name *" value={form.adminLastName} error={errors.adminLastName} onChange={(value) => updateField("adminLastName", value)} />
            <Field label="Org Admin Email *" type="email" value={form.adminEmail} error={errors.adminEmail} onChange={(value) => updateField("adminEmail", value)} />
          </div>
        </div>}

        {!editingId && <div className="organizations-form-section">
          <h3>Initial Project (Optional)</h3>
          <p>Select a template to create the project and copy its controls during onboarding. The Org Admin can access it after completing password setup.</p>
          <div className="organizations-form-grid">
            <label className="organizations-field">
              <span>Project Template</span>
              <select
                value={form.initialTemplateId}
                onChange={(event) => {
                  updateField("initialTemplateId", event.target.value)
                  updateField("initialProjectName", "")
                  updateField("initialProjectDescription", "")
                }}
                disabled={templatesLoading}
              >
                <option value="">Create organization without a project</option>
                {activeTemplates.map((template) => (
                  <option key={template.id} value={template.id}>
                    {template.name} ({template.framework}) — {template.controlCount ?? 0} controls
                  </option>
                ))}
              </select>
              {templatesLoading && <span className="organizations-field-hint">Loading active templates...</span>}
              {templatesError && <span className="organizations-field-error">{templatesError}</span>}
              {!templatesLoading && !templatesError && activeTemplates.length === 0 && (
                <span className="organizations-field-hint">No active templates are available. You can still create the organization without a project.</span>
              )}
            </label>
            {form.initialTemplateId && (
              <>
                <Field
                  label="Project Name"
                  value={form.initialProjectName}
                  error={errors.initialProjectName}
                  hint={`${form.name.trim() || "Organization"} Compliance Audit will be used if left blank.`}
                  onChange={(value) => updateField("initialProjectName", value)}
                />
                <label className="organizations-field">
                  <span>Project Description</span>
                  <textarea
                    rows={3}
                    maxLength={2000}
                    value={form.initialProjectDescription}
                    onChange={(event) => updateField("initialProjectDescription", event.target.value)}
                  />
                  {errors.initialProjectDescription && (
                    <span className="organizations-field-error">{errors.initialProjectDescription}</span>
                  )}
                </label>
              </>
            )}
          </div>
        </div>}
      </Drawer>

      <AllotProjectModal
        open={!!allotOrg}
        organization={allotOrg}
        onClose={() => setAllotOrg(null)}
        onSuccess={(created) => {
          setOrganizations((current) => current.map((organization) =>
            organization.id === allotOrg?.id
              ? { ...organization, hasProject: true }
              : organization
          ))
          setToastMessage(
            `Project "${created.name}" assigned with ${created.totalControls ?? 0} inherited controls.`
          )
          setToastVisible(true)
        }}
      />

      <Toast visible={toastVisible} message={toastMessage} type={toastType} onClose={() => setToastVisible(false)} />
    </div>
  )
}

export function OrganizationProfileContent({ organizationId }) {
  const [organization, setOrganization] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    setError("")
    getOrganizationById(organizationId)
      .then((result) => {
        if (!cancelled) setOrganization(result)
      })
      .catch((requestError) => {
        if (!cancelled) {
          setError(getOrganizationErrorDetails(requestError, { id: organizationId }).message)
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })

    return () => {
      cancelled = true
    }
  }, [organizationId])

  if (loading) {
    return (
      <div className="organizations-content organizations-state">
        <LoadingSpinner label="Loading organization profile..." size="large" />
      </div>
    )
  }

  if (error || !organization) {
    return (
      <div className="organizations-content">
        <div className="organizations-profile-heading">
          <Link className="organizations-back-link" to="/isms/organizations">
            Back to Organizations
          </Link>
          <h2 className="tsc-title">Organization Profile</h2>
        </div>
        <div className="organizations-profile-error" role="alert">
          <strong>Unable to load organization</strong>
          <p>{error || "Organization not found."}</p>
        </div>
      </div>
    )
  }

  const name = organization.name ?? organization.organization?.name
  const status = String(organization.status ?? organization.organization?.status ?? "UNKNOWN").toUpperCase()
  const planType = organization.planType ?? organization.organization?.planType

  return (
    <div className="organizations-content organizations-profile">
      <div className="organizations-profile-heading">
        <Link className="organizations-back-link" to="/isms/organizations">
          Back to Organizations
        </Link>
        <div>
          <h2 className="tsc-title">{name || "Organization Profile"}</h2>
          <p className="organizations-subtitle">
            Organization #{organization.id} · {planType || "No plan"}
          </p>
        </div>
        <span className={`org-list-status org-list-status--${status.toLowerCase()}`}>
          {status}
        </span>
      </div>

      <div className="organizations-profile-grid">
        <section className="organizations-profile-card">
          <h3>Organization Details</h3>
          <Detail label="Name" value={name} />
          <Detail label="Organization ID" value={organization.id} />
          <Detail label="Plan Type" value={planType} />
          <Detail label="Status" value={status} />
          <Detail label="Created At" value={formatOrganizationDate(organization.createdAt ?? organization.organization?.createdAt)} />
          <Detail label="Updated At" value={formatOrganizationDate(organization.updatedAt ?? organization.organization?.updatedAt)} />
        </section>

        <section className="organizations-profile-card">
          <h3>Point of Contact</h3>
          <Detail label="Name" value={organization.contact?.name ?? organization.contactName} />
          <Detail label="Email" value={organization.contact?.email ?? organization.contactEmail} />
          <Detail label="Phone" value={organization.contact?.phone ?? organization.contactPhone} />
        </section>

        <section className="organizations-profile-card">
          <h3>Headquarters Address</h3>
          <Detail label="Address Line" value={organization.address?.addressLine ?? organization.addressLine} />
          <Detail label="City" value={organization.address?.city ?? organization.city} />
          <Detail label="State" value={organization.address?.state ?? organization.state} />
          <Detail label="Country" value={organization.address?.country ?? organization.country} />
          <Detail label="ZIP/PIN Code" value={organization.address?.zipPinCode ?? organization.zipPinCode} />
        </section>

        <section className="organizations-profile-card">
          <h3>Organization Admin</h3>
          <Detail
            label="Name"
            value={[
              organization.orgAdmin?.firstName ?? organization.admin?.firstName,
              organization.orgAdmin?.middleName ?? organization.admin?.middleName,
              organization.orgAdmin?.lastName ?? organization.admin?.lastName,
            ].filter(Boolean).join(" ")}
          />
          <Detail label="Email" value={organization.orgAdmin?.email ?? organization.admin?.email ?? organization.orgAdminEmail} />
          <Detail label="Role" value={organization.orgAdmin?.role ?? organization.admin?.role ?? "ORG_ADMIN"} />
        </section>

        <section className="organizations-profile-card">
          <h3>Organization Statistics</h3>
          <Detail label="Departments" value={organization.stats?.departments ?? organization.departmentCount ?? 0} />
          <Detail label="Users" value={organization.stats?.users ?? organization.userCount ?? 0} />
        </section>
      </div>
    </div>
  )
}

function Field({ label, value, onChange, error, type = "text", autoComplete, list, hint }) {
  const inputId = `organization-${label.toLocaleLowerCase().replace(/[^a-z0-9]+/g, "-")}`
  const errorId = `${inputId}-error`
  return (
    <label className="organizations-field" htmlFor={inputId}>
      <span>{label}</span>
      <input
        id={inputId}
        type={type}
        list={list}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        aria-invalid={!!error}
        aria-describedby={error ? errorId : undefined}
        autoComplete={autoComplete}
      />
      {hint && <small className="organizations-field-hint">{hint}</small>}
      {error && <small id={errorId} className="organizations-field-error" role="alert">{error}</small>}
    </label>
  )
}

function Detail({ label, value }) {
  return <div className="organizations-detail-row"><span>{label}</span><strong>{value || "—"}</strong></div>
}

function formatOrganizationDate(value) {
  if (!value) return "—"
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? "—" : date.toLocaleString()
}

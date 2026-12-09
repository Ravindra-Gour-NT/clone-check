import React, { useCallback, useEffect, useMemo, useState } from "react"
import { Link } from "react-router-dom"
import "../../assets/css/custom-css/trust-services.css"
import { Button } from "../../components/button/Button.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Table } from "../../components/table/Table.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import iconEye from "../../assets/icons/eye.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import { AllotProjectModal } from "../../components/allot-project-modal/AllotProjectModal.jsx"
import {
  createOrganization,
  getOrganizations,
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
import { sortByCreatedAtDescending } from "../../utils/sortByCreatedAtDescending.js"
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
  const [organizations, setOrganizations] = useState([])
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("ALL")
  const [formOpen, setFormOpen] = useState(false)
  const [editingId, setEditingId] = useState(null)
  const [detailsOpen, setDetailsOpen] = useState(false)
  const [selected, setSelected] = useState(null)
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
  const [allotOrg, setAllotOrg] = useState(null)
  const mockMode = organizationApiUsesMockData()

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

  const showToast = (message) => {
    setToastMessage(message)
    setToastVisible(true)
  }

  const loadData = useCallback(async ({ showLoading = true } = {}) => {
    if (showLoading) setLoading(true)
    try {
      const result = await getOrganizations({ page: 0, size: 10000 })
      setOrganizations(sortByCreatedAtDescending(result.content || []))
    } catch (error) {
      showToast(error?.response?.data?.message || error?.message || "Unable to load organizations.")
    } finally {
      if (showLoading) setLoading(false)
    }
  }, [])

  useEffect(() => { loadData() }, [loadData])

  const summary = useMemo(() => organizations.reduce((totals, org) => {
    totals.total += 1
    if (String(org.status || "").toUpperCase() === "INACTIVE") {
      totals.inactive += 1
    } else {
      totals.active += 1
    }
    return totals
  }, { total: 0, active: 0, inactive: 0 }), [organizations])

  const tableRows = useMemo(() => {
    const query = searchQuery.trim().toLowerCase()

    return organizations.filter((org) => {
      const status = String(org.status || "").toUpperCase()
      const matchesStatus = statusFilter === "ALL" || status === statusFilter
      const adminName = [
        org.orgAdmin?.firstName ?? org.admin?.firstName,
        org.orgAdmin?.middleName ?? org.admin?.middleName,
        org.orgAdmin?.lastName ?? org.admin?.lastName,
      ].filter(Boolean).join(" ")
      const searchableValues = [
        org.id,
        org.name ?? org.organization?.name,
        org.planType ?? org.organization?.planType,
        org.status,
        org.contact?.name ?? org.contactName,
        org.contact?.email ?? org.contactEmail,
        org.orgAdmin?.email ?? org.admin?.email ?? org.orgAdminEmail,
        adminName,
      ]
      const matchesSearch = !query || searchableValues.some((value) =>
        String(value ?? "").toLowerCase().includes(query)
      )

      return matchesStatus && matchesSearch
    })
  }, [organizations, searchQuery, statusFilter])

  const setOrganizationStatus = (id, status) => {
    setOrganizations((current) => current.map((org) =>
      String(org.id) === String(id) ? { ...org, status } : org
    ))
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
    if (!form.name.trim()) next.name = "Organization name is required."
    if (form.contactEmail.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.contactEmail.trim())) {
      next.contactEmail = "Enter a valid Point of contact email address."
    }
    if (!editingId && !form.adminFirstName.trim()) next.adminFirstName = "First name is required."
    if (!editingId && !form.adminLastName.trim()) next.adminLastName = "Last name is required."
    if (!editingId && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.adminEmail.trim())) next.adminEmail = "Enter a valid Org Admin email."
    setErrors(next)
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
        await createOrganization({
          ...basePayload,
          admin: {
            firstName: form.adminFirstName.trim(),
            middleName: form.adminMiddleName.trim(),
            lastName: form.adminLastName.trim(),
            email: form.adminEmail.trim(),
          },
        })
        showToast("Organization, POC, address, and initial Org Admin created.")
      }
      setFormOpen(false)
      setForm({ ...EMPTY_FORM })
      await loadData({ showLoading: false })
    } catch (error) {
      showToast(error?.response?.data?.message || error?.message || "Could not save organization.")
    } finally {
      setSubmitting(false)
    }
  }

  // const handleView = async (row) => {
  //   try {
  //     setSelected(await getOrganizationById(row.id))
  //     setDetailsOpen(true)
  //   } catch (error) {
  //     showToast(error?.response?.data?.message || error?.message || "Unable to load organization details.")
  //   }
  // }
  const showErrorDialog = async (title, message) => {
  if (typeof dialog.alert === "function") {
    await dialog.alert({ title, message })
  } else {
    await dialog.confirm({
      title,
      message,
      confirmText: "OK",
      hideCancel: true, // remove if your DialogProvider doesn't support this prop
    })
  }
}

const handleView = async (row) => {
  try {
    setSelected(await getOrganizationById(row.id))
    setDetailsOpen(true)
  } catch (error) {
    const { title, message } = getOrganizationErrorDetails(error, row)
    await showErrorDialog(title, message)
  }
}

  const handleStatusChange = async (row, isActive) => {
    const name = row.name ?? row.organization?.name ?? "this organization"
    const nextStatus = isActive ? "ACTIVE" : "INACTIVE"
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
      setOrganizationStatus(row.id, nextStatus)
    } catch (error) {
      showToast(error?.response?.data?.message || error?.message || `Could not ${isActive ? "activate" : "deactivate"} organization.`)
    }
  }

  const columns = [
    { id: "id", label: "ID" },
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
        <Button variant="primary" onClick={openCreate}>+ Add Organization</Button>
      </div>

      {mockMode && <div className="organizations-demo-note">Demo mode: changes are saved in this browser and are not sent to the backend.</div>}

      <div className="organizations-summary-grid organizations-summary-grid--three" aria-label="Organization summary">
        {summaryCards.map((card) => (
          <button key={card.key} type="button" className={`organizations-summary-card ${statusFilter === card.key ? "is-selected" : ""}`} onClick={() => setStatusFilter(card.key)} aria-pressed={statusFilter === card.key}>
            <span>{card.label}</span><strong>{card.value}</strong>
          </button>
        ))}
      </div>

      <div className="organizations-toolbar">
        <Searchbar placeholder="Search organizations" value={searchQuery} onChange={setSearchQuery} ariaLabel="Search organizations" />
        <label className="organizations-filter">Status
          <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
            <option value="ALL">All statuses</option><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option>
          </select>
        </label>
      </div>

      {loading ? (
        <div className="organizations-state">
          <LoadingSpinner label="Loading organizations..." size="large" />
        </div>
      ) : tableRows.length ? (
        <div className="organizations-table-wrap">
        <Table key={`${statusFilter}:${searchQuery}`} columns={columns} data={tableRows} getRowId={(row) => row.id} totalLabel="Organizations" itemsPerPage={10} renderActions={(row) => (
          <div className="organizations-row-actions">
            <Button variant="icon" icon={iconEye} aria-label={`View ${row.name ?? "organization"}`} title="View" onClick={() => handleView(row)} />
            <Button variant="icon" icon={iconPencil} aria-label={`Edit ${row.name ?? "organization"}`} title="Edit" onClick={() => openEdit(row)} />
            {String(row.status || "").toUpperCase() === "ACTIVE" && (
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setAllotOrg(row)}
                title="Allot Project Template"
              >
                Allot Project
              </Button>
            )}
          </div>
        )} />
        </div>
      ) : <div className="organizations-state"><strong>No organizations found.</strong><p>Try another search/status or add an organization.</p></div>}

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
            <Field label="Name" value={form.contactName} onChange={(value) => updateField("contactName", value)} />
            <Field label="Email" type="email" value={form.contactEmail} error={errors.contactEmail} onChange={(value) => updateField("contactEmail", value)} />
            <Field label="Phone" type="tel" value={form.contactPhone} onChange={(value) => updateField("contactPhone", value)} />
          </div>
        </div>

        <div className="organizations-form-section">
          <h3>Headquarters Address</h3>
          <div className="organizations-form-grid">
            <Field label="Address Line" value={form.addressLine} onChange={(value) => updateField("addressLine", value)} />
            <Field
              label="Country"
              list="organization-country-options"
              value={form.country}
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
              hint={statesLoading ? <LoadingSpinner size="small" label="Loading state/province suggestions..." /> : statesError}
              onChange={handleStateChange}
            />
            <datalist id="organization-state-options">
              {locationStates.map((state) => <option key={state} value={state} />)}
            </datalist>
            <Field
              label="City"
              list="organization-city-options"
              value={form.city}
              hint={citiesLoading ? <LoadingSpinner size="small" label="Loading city suggestions..." /> : citiesError}
              onChange={(value) => updateField("city", value)}
            />
            <datalist id="organization-city-options">
              {locationCities.map((city) => <option key={city} value={city} />)}
            </datalist>
            <Field label="ZIP/PIN Code" value={form.zipPinCode} onChange={(value) => updateField("zipPinCode", value)} />
          </div>
          {countriesError && (
            <button type="button" className="organizations-retry-button" onClick={loadLocationCountries}>
              Retry country suggestions
            </button>
          )}
        </div>

        {!editingId && <div className="organizations-form-section">
          <h3>Initial Org Admin Details</h3>
          <p>The Org Admin will receive an email link to set a password. The organization stays inactive until the Org Admin logs in.</p>
          <div className="organizations-form-grid">
            <Field label="First Name *" value={form.adminFirstName} error={errors.adminFirstName} onChange={(value) => updateField("adminFirstName", value)} />
            <Field label="Middle Name" value={form.adminMiddleName} onChange={(value) => updateField("adminMiddleName", value)} />
            <Field label="Last Name *" value={form.adminLastName} error={errors.adminLastName} onChange={(value) => updateField("adminLastName", value)} />
            <Field label="Org Admin Email *" type="email" value={form.adminEmail} error={errors.adminEmail} onChange={(value) => updateField("adminEmail", value)} />
          </div>
        </div>}
      </Drawer>

      <Drawer open={detailsOpen} onClose={() => setDetailsOpen(false)} title={selected?.name || "Organization Details"} panelClassName="drawer-panel--wide" footer={<Button variant="primary" onClick={() => setDetailsOpen(false)}>Close</Button>}>
        {selected && <div className="organizations-details">
      {/* <div className="organizations-details-top"><StatusBadge status={selected.status} /><span>{selected.planType || selected.organization?.planType || "—"} plan</span><span>Organization ID: {selected.id}</span></div> */}
          <section>
            <Detail label="Name" value={selected.name ?? selected.organization?.name} />
            <Detail label="Plan Type" value={selected.planType ?? selected.organization?.planType} />
            <Detail label="Created At" value={formatOrganizationDate(selected.createdAt ?? selected.organization?.createdAt)} />
            <Detail label="Updated At" value={formatOrganizationDate(selected.updatedAt ?? selected.organization?.updatedAt)} />
          </section>
          <section><h3>Organization Point of Contact Details</h3>
            <Detail label="Name" value={selected.contact?.name ?? selected.contactName} />
            <Detail label="Email" value={selected.contact?.email ?? selected.contactEmail} />
            <Detail label="Phone" value={selected.contact?.phone ?? selected.contactPhone} />
          </section>
          <section><h3>Headquarters Address</h3>
            <Detail label="Address Line" value={selected.address?.addressLine ?? selected.addressLine} />
            <Detail label="City" value={selected.address?.city ?? selected.city} />
            <Detail label="State" value={selected.address?.state ?? selected.state} />
            <Detail label="Country" value={selected.address?.country ?? selected.country} />
            <Detail label="ZIP/PIN Code" value={selected.address?.zipPinCode ?? selected.zipPinCode} />
          </section>
          <section><h3>Initial Org Admin</h3>
            <Detail label="Name" value={[selected.orgAdmin?.firstName ?? selected.admin?.firstName, selected.orgAdmin?.middleName ?? selected.admin?.middleName, selected.orgAdmin?.lastName ?? selected.admin?.lastName].filter(Boolean).join(" ")} />
            <Detail label="Email" value={selected.orgAdmin?.email ?? selected.admin?.email ?? selected.orgAdminEmail} />
            <Detail label="Role" value={selected.orgAdmin?.role ?? selected.admin?.role ?? "ORG_ADMIN"} />
            {/* <p className="organizations-password-note">Password is not displayed or retrieved after creation.</p> */}
          </section>
          <section><h3>Organization Statistics</h3>
            <Detail label="Departments" value={selected.stats?.departments ?? selected.departmentCount ?? 0} />
            <Detail label="Users" value={selected.stats?.users ?? selected.userCount ?? 0} />
          </section>
        </div>}
      </Drawer>

      <AllotProjectModal
        open={!!allotOrg}
        organization={allotOrg}
        onClose={() => setAllotOrg(null)}
        onSuccess={(created) => {
          setToastMessage(
            `Project "${created.name}" allotted with ${created.totalControls ?? 0} inherited controls!`
          )
          setToastVisible(true)
        }}
      />

      <Toast visible={toastVisible} message={toastMessage} onClose={() => setToastVisible(false)} />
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

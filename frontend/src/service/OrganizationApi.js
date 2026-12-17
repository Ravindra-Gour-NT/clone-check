
import api from "./service.js"
import { getCached, invalidatePrefix } from "./apiCache.js"

const CACHE_PREFIX_ORGS = "organizations"

const USE_MOCK_DATA =
  import.meta.env.VITE_USE_MOCK_ORGANIZATIONS === "true"

const STORAGE_KEY = "isms_mock_organizations_v1"

const SEED_ORGANIZATIONS = [
  {
    id: 101,
    name: "Acme Corp",
    planType: "ENTERPRISE",
    status: "ACTIVE",
    address: {
      addressLine: "100 Business Park",
      city: "Indore",
      state: "Madhya Pradesh",
      country: "India",
      zipPinCode: "452001",
    },
    contact: {
      name: "Jane Doe",
      email: "jane.doe@example.com",
      phone: "9876543210",
    },
    orgAdmin: {
      firstName: "Jane",
      middleName: "",
      lastName: "Doe",
      email: "admin@acme.example",
      role: "ORG_ADMIN",
    },
    userCount: 37,
    departmentCount: 4,
    createdAt: "2026-10-25T13:30:00Z",
    updatedAt: "2026-10-25T13:30:00Z",
  },
  {
    id: 102,
    name: "Northstar Ltd",
    planType: "STARTER",
    status: "ACTIVE",
    address: {
      addressLine: "22 MG Road",
      city: "Indore",
      state: "Madhya Pradesh",
      country: "India",
      zipPinCode: "452002",
    },
    contact: {
      name: "Alex Morgan",
      email: "alex@example.com",
      phone: "9876501234",
    },
    orgAdmin: {
      firstName: "Alex",
      middleName: "",
      lastName: "Morgan",
      email: "alex.admin@example.com",
      role: "ORG_ADMIN",
    },
    userCount: 12,
    departmentCount: 2,
    createdAt: "2026-10-18T09:15:00Z",
    updatedAt: "2026-10-24T15:45:00Z",
  },
]

const delay = (ms = 100) =>
  new Promise((resolve) => setTimeout(resolve, ms))

function unwrapResponse(data) {
  return data?.data !== undefined ? data.data : data
}

function normalizeStatus(status) {
  return String(status || "").toUpperCase() === "ACTIVE"
    ? "ACTIVE"
    : "INACTIVE"
}

function readMockOrganizations() {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)

    if (saved) {
      const parsed = JSON.parse(saved)

      if (Array.isArray(parsed)) {
        return parsed.map((org) => ({
          ...org,
          status: normalizeStatus(org.status),
        }))
      }
    }
  } catch (error) {
    console.warn("Could not read mock organizations:", error)
  }

  return SEED_ORGANIZATIONS.map((org) => ({ ...org }))
}

function writeMockOrganizations(organizations) {
  try {
    // Admin passwords are deliberately never stored in mock data.
    localStorage.setItem(
      STORAGE_KEY,
      JSON.stringify(organizations)
    )
  } catch (error) {
    console.warn("Could not save mock organizations:", error)
  }
}

function normalizePage(result, page, size) {
  if (Array.isArray(result)) {
    return {
      content: result,
      page,
      size,
      totalElements: result.length,
      totalPages: Math.max(1, Math.ceil(result.length / size)),
    }
  }

  return {
    content: result?.content ?? [],
    page: result?.page ?? page,
    size: result?.size ?? size,
    totalElements:
      result?.totalElements ?? result?.content?.length ?? 0,
    totalPages: result?.totalPages ?? 1,
  }
}

/**
 * READ: List/search/filter organizations.
 */
export async function getOrganizations(params = {}) {
  const page = Number(params.page ?? 0)
  const size = Number(params.size ?? 10)
  const search = String(params.search ?? "").trim()
  const status = params.status ?? "ALL"

  if (!USE_MOCK_DATA) {
    const key = `${CACHE_PREFIX_ORGS}_list:p${page}:s${size}:st${status}:q${search}`
    return getCached(key, async () => {
      const { data } = await api.get("/api/organizations", {
        params: {
          page,
          size,
          ...(search ? { search } : {}),
          ...(status !== "ALL" ? { status } : {}),
        },
      })

      return normalizePage(unwrapResponse(data), page, size)
    })
  }

  await delay()

  const query = search.toLowerCase()

  const filtered = readMockOrganizations().filter((org) => {
    const matchesStatus =
      status === "ALL" || normalizeStatus(org.status) === status

    const adminName = [
      org.orgAdmin?.firstName,
      org.orgAdmin?.middleName,
      org.orgAdmin?.lastName,
    ]
      .filter(Boolean)
      .join(" ")

    const searchable = [
      org.id,
      org.name,
      org.planType,
      org.status,
      org.contact?.name,
      org.contact?.email,
      org.address?.city,
      org.address?.country,
      org.orgAdmin?.email,
      adminName,
    ]

    const matchesSearch =
      !query ||
      searchable.some((value) =>
        String(value ?? "").toLowerCase().includes(query)
      )

    return matchesStatus && matchesSearch
  })

  const start = page * size

  return {
    content: filtered.slice(start, start + size),
    page,
    size,
    totalElements: filtered.length,
    totalPages: Math.max(1, Math.ceil(filtered.length / size)),
  }
}

export async function getOrganizationsPage(params = {}) {
  const page = Math.max(0, Number(params.page ?? 0))
  const size = Math.max(1, Math.min(100, Number(params.size ?? 10)))
  const search = String(params.search ?? "").trim()
  const status = params.status ?? "ALL"

  if (!USE_MOCK_DATA) {
    const key = `${CACHE_PREFIX_ORGS}_page:p${page}:s${size}:st${status}:q${search}`
    return getCached(key, async () => {
      const { data } = await api.get("/api/organizations/page", {
        params: {
          page,
          size,
          search,
          status,
        },
      })
      const result = unwrapResponse(data)
      return {
        ...normalizePage(result, page, size),
        organizationCount: Number(result?.organizationCount ?? 0),
        activeCount: Number(result?.activeCount ?? 0),
        inactiveCount: Number(result?.inactiveCount ?? 0),
      }
    })
  }

  await delay()
  const organizations = readMockOrganizations()
  const query = search.toLowerCase()
  const filtered = organizations.filter((org) => {
    const matchesStatus =
      status === "ALL" || normalizeStatus(org.status) === status
    const adminName = [
      org.orgAdmin?.firstName,
      org.orgAdmin?.middleName,
      org.orgAdmin?.lastName,
    ].filter(Boolean).join(" ")
    const searchable = [
      org.id,
      org.name,
      org.planType,
      org.status,
      org.contact?.name,
      org.contact?.email,
      org.address?.city,
      org.address?.country,
      org.orgAdmin?.email,
      adminName,
    ]
    return matchesStatus && (
      !query || searchable.some((value) =>
        String(value ?? "").toLowerCase().includes(query)
      )
    )
  })
  const start = page * size
  const summary = organizations.reduce((counts, org) => {
    counts.organizationCount += 1
    if (normalizeStatus(org.status) === "ACTIVE") counts.activeCount += 1
    else counts.inactiveCount += 1
    return counts
  }, { organizationCount: 0, activeCount: 0, inactiveCount: 0 })

  return {
    content: filtered.slice(start, start + size),
    page,
    size,
    totalElements: filtered.length,
    totalPages: Math.max(1, Math.ceil(filtered.length / size)),
    ...summary,
  }
}

/**
 * READ: Summary counts.
 */
export async function getOrganizationSummary() {
  const page = await getOrganizationsPage({ page: 0, size: 1 })
  return {
    total: page.organizationCount,
    active: page.activeCount,
    inactive: page.inactiveCount,
  }
}

/**
 * READ: Get a single organization by ID.
 */
export async function getOrganizationById(id) {
  if (!USE_MOCK_DATA) {
    return getCached(`${CACHE_PREFIX_ORGS}_id:${id}`, async () => {
      const { data } = await api.get(`/api/organizations/${id}`)
      return unwrapResponse(data)
    })
  }

  await delay()

  const org = readMockOrganizations().find(
    (item) => String(item.id) === String(id)
  )

  if (!org) {
    throw new Error("Organization not found.")
  }

  return {
    ...org,
    stats: {
      departments: org.departmentCount ?? 0,
      users: org.userCount ?? 0,
    },
  }
}

/**
 * CREATE: Create an organization, POC, address, and one initial Org Admin.
 *
 * Expected payload:
 * {
 *   organization: { name, planType },
 *   address: { addressLine, city, state, country, zipPinCode },
 *   contact: { name, email, phone },
 *   admin: { firstName, middleName, lastName, email },
 *   initialProject?: { templateId, name, description }
 * }
 */
export async function createOrganization(payload) {
  if (!USE_MOCK_DATA) {
    invalidatePrefix(CACHE_PREFIX_ORGS)
    const { data } = await api.post("/api/organizations/onboard", payload)
    return unwrapResponse(data)
  }

  await delay()

  const organization = payload?.organization
  const address = payload?.address ?? {}
  const contact = payload?.contact ?? {}
  const admin = payload?.admin

  const name = String(organization?.name ?? "").trim()
  const adminEmail = String(admin?.email ?? "").trim().toLowerCase()

  if (!name) {
    throw new Error("Organization name is required.")
  }

  if (!organization?.planType) {
    throw new Error("Plan type is required.")
  }

  if (!admin?.firstName?.trim()) {
    throw new Error("Org Admin first name is required.")
  }

  if (!admin?.lastName?.trim()) {
    throw new Error("Org Admin last name is required.")
  }

  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(adminEmail)) {
    throw new Error("Enter a valid Org Admin email.")
  }

  const organizations = readMockOrganizations()

  if (
    organizations.some(
      (org) => org.name.trim().toLowerCase() === name.toLowerCase()
    )
  ) {
    throw new Error("An organization with this name already exists.")
  }

  if (
    organizations.some(
      (org) => org.orgAdmin?.email?.trim().toLowerCase() === adminEmail
    )
  ) {
    throw new Error("An Org Admin with this email already exists.")
  }

  const id =
    Math.max(100, ...organizations.map((org) => Number(org.id) || 0)) + 1
  const now = new Date().toISOString()

  const created = {
    id,
    name,
    planType: organization.planType,
    status: "ACTIVE",

    address: {
      addressLine: String(address.addressLine ?? "").trim(),
      city: String(address.city ?? "").trim(),
      state: String(address.state ?? "").trim(),
      country: String(address.country ?? "").trim(),
      zipPinCode: String(address.zipPinCode ?? "").trim(),
    },

    contact: {
      name: String(contact.name ?? "").trim(),
      email: String(contact.email ?? "").trim(),
      phone: String(contact.phone ?? "").trim(),
    },

    orgAdmin: {
      firstName: admin.firstName.trim(),
      middleName: admin.middleName?.trim() ?? "",
      lastName: admin.lastName.trim(),
      email: adminEmail,
      role: "ORG_ADMIN",
      isActive: false,
    },

    userCount: 0,
    departmentCount: 0,
    allottedProject: payload.initialProject
      ? {
          id: `mock-project-${id}`,
          name: String(payload.initialProject.name ?? "").trim(),
          totalControls: 0,
        }
      : null,
    createdAt: now,
    updatedAt: now,
  }

  organizations.push(created)
  writeMockOrganizations(organizations)

  return created
}

/**
 * UPDATE: Update organization details.
 *
 * The mock implementation updates name, plan, address, and POC.
 * The real API payload must match your backend's update DTO.
 */
export async function updateOrganization(id, payload) {
  if (!USE_MOCK_DATA) {
    invalidatePrefix(CACHE_PREFIX_ORGS)
    const backendPayload = {
      name: payload.organization.name,
      planType: payload.organization.planType,
      address: payload.address,
      contact: payload.contact
    }
    const { data } = await api.put(
      `/api/organizations/${id}`,
      backendPayload
    )
    return unwrapResponse(data)
  }

  await delay()

  const organizations = readMockOrganizations()
  const index = organizations.findIndex(
    (org) => String(org.id) === String(id)
  )

  if (index === -1) {
    throw new Error("Organization not found.")
  }

  const current = organizations[index]
  const name = String(payload?.name ?? current.name).trim()

  if (!name) {
    throw new Error("Organization name is required.")
  }

  if (
    organizations.some(
      (org, i) =>
        i !== index &&
        org.name.trim().toLowerCase() === name.toLowerCase()
    )
  ) {
    throw new Error("An organization with this name already exists.")
  }

  organizations[index] = {
    ...current,
    name,
    planType: payload.planType ?? current.planType,
    address: payload.address
      ? { ...current.address, ...payload.address }
      : current.address,
    contact: payload.contact
      ? { ...current.contact, ...payload.contact }
      : current.contact,
    updatedAt: new Date().toISOString(),
  }

  writeMockOrganizations(organizations)

  return organizations[index]
}

/**
 * SOFT DELETE: Mark an organization INACTIVE.
 * The record is retained.
 */
export async function deactivateOrganization(id) {
  if (!USE_MOCK_DATA) {
    invalidatePrefix(CACHE_PREFIX_ORGS)
    const { data } = await api.patch(
      `/api/organizations/${id}/status`,
      '"INACTIVE"',
      { headers: { "Content-Type": "application/json" } }
    )
    return unwrapResponse(data)
  }

  await delay()

  const organizations = readMockOrganizations()

  const index = organizations.findIndex((org) => String(org.id) === String(id))

  organizations[index].status = "INACTIVE"

  writeMockOrganizations(organizations)

  return organizations[index]
}

export async function activateOrganization(id) {
  if (!USE_MOCK_DATA) {
    invalidatePrefix(CACHE_PREFIX_ORGS)
    const { data } = await api.patch(
      `/api/organizations/${id}/status`,
      '"ACTIVE"',
      { headers: { "Content-Type": "application/json" } }
    )
    return unwrapResponse(data)
  }

  // Mock logic
  await delay()

  const organizations = readMockOrganizations()

  const index = organizations.findIndex((org) => String(org.id) === String(id))

  organizations[index].status = "ACTIVE"

  writeMockOrganizations(organizations)

  return organizations[index]
}

export const organizationApiUsesMockData = () => USE_MOCK_DATA

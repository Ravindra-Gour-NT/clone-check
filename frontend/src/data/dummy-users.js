/**
 * Dummy users data — shape matches backend GET /api/v1/organizations/{orgId}/users
 * Each user matches the API response shape with enriched department objects { id, name }:
 * {
 *   userId, email, firstName, lastName, organizationId,
 *   status: "ACTIVE" | "INACTIVE",
 *   role: {
 *     roleName: string | string[],
 *     departments: Array<{ id: number, name: string }>,
 *     departmentId: number[]
 *   }
 * }
 *
 * 24 users spread across 6 departments for pagination + role-based filtering tests.
 * Use getDummyUsersPage() to simulate paginated, role-scoped, searchable backend responses.
 */

/** The raw flat list of all test users (mutable in dummy mode) */
export const DUMMY_USERS = [
  // ── IT (Dept 10) ────────────────────────────────────────────────────────────
  {
    userId: 1,
    email: "alice.johnson@infosys.com",
    firstName: "Alice",
    lastName: "Johnson",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "ORG_ADMIN",
      departmentId: [10],
      departments: [{ id: 10, name: "IT" }],
    },
  },
  {
    userId: 7,
    email: "grace.lee@infosys.com",
    firstName: "Grace",
    lastName: "Lee",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_HEAD",
      departmentId: [10],
      departments: [{ id: 10, name: "IT" }],
    },
  },
  {
    userId: 8,
    email: "jane.smith@infosys.com",
    firstName: "Jane",
    lastName: "Smith",
    organizationId: 10,
    status: "ACTIVE",
    roles: ["DEPT_HEAD", "ORG_INTERNAL_AUDITOR"],
    roleAssignments: [
      {
        roleName: "DEPT_HEAD",
        departments: [
          { id: 10, name: "IT" },
          { id: 11, name: "Resources (HR)" },
        ],
      },
      {
        roleName: "ORG_INTERNAL_AUDITOR",
        departments: [{ id: 10, name: "IT" }],
      },
    ],
    role: {
      roleName: ["DEPT_HEAD", "ORG_INTERNAL_AUDITOR"],
      departmentId: [10, 11],
      departments: [
        { id: 10, name: "IT" },
        { id: 11, name: "Resources (HR)" },
      ],
    },
  },
  {
    userId: 9,
    email: "kevin.white@infosys.com",
    firstName: "Kevin",
    lastName: "White",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [10],
      departments: [{ id: 10, name: "IT" }],
    },
  },
  {
    userId: 10,
    email: "laura.scott@infosys.com",
    firstName: "Laura",
    lastName: "Scott",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_INTERNAL_AUDITOR",
      departmentId: [10],
      departments: [{ id: 10, name: "IT" }],
    },
  },

  // ── Resources (HR) (Dept 11) ─────────────────────────────────────────────────
  {
    userId: 2,
    email: "bob.smith@infosys.com",
    firstName: "Bob",
    lastName: "Smith",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_HEAD",
      departmentId: [11],
      departments: [{ id: 11, name: "Resources (HR)" }],
    },
  },
  {
    userId: 3,
    email: "carol.williams@infosys.com",
    firstName: "Carol",
    lastName: "Williams",
    organizationId: 10,
    status: "INACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [11],
      departments: [{ id: 11, name: "Resources (HR)" }],
    },
  },
  {
    userId: 4,
    email: "dave.brown@infosys.com",
    firstName: "Dave",
    lastName: "Brown",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_INTERNAL_AUDITOR",
      departmentId: [11],
      departments: [{ id: 11, name: "Resources (HR)" }],
    },
  },
  {
    userId: 11,
    email: "mark.taylor@infosys.com",
    firstName: "Mark",
    lastName: "Taylor",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [11],
      departments: [{ id: 11, name: "Resources (HR)" }],
    },
  },
  {
    userId: 12,
    email: "nancy.king@infosys.com",
    firstName: "Nancy",
    lastName: "King",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [11],
      departments: [{ id: 11, name: "Resources (HR)" }],
    },
  },
  {
    userId: 13,
    email: "oscar.adams@infosys.com",
    firstName: "Oscar",
    lastName: "Adams",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_INTERNAL_AUDITOR",
      departmentId: [11],
      departments: [{ id: 11, name: "Resources (HR)" }],
    },
  },

  // ── Finance & Accounts (Dept 12) ──────────────────────────────────────────────
  {
    userId: 14,
    email: "paul.thomas@infosys.com",
    firstName: "Paul",
    lastName: "Thomas",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_HEAD",
      departmentId: [12],
      departments: [{ id: 12, name: "Finance & Accounts" }],
    },
  },
  {
    userId: 15,
    email: "quinn.evans@infosys.com",
    firstName: "Quinn",
    lastName: "Evans",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [12],
      departments: [{ id: 12, name: "Finance & Accounts" }],
    },
  },
  {
    userId: 16,
    email: "rachel.green@infosys.com",
    firstName: "Rachel",
    lastName: "Green",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_INTERNAL_AUDITOR",
      departmentId: [12],
      departments: [{ id: 12, name: "Finance & Accounts" }],
    },
  },

  // ── Sales (Dept 13) ───────────────────────────────────────────────────────────
  {
    userId: 17,
    email: "sam.wilson@infosys.com",
    firstName: "Sam",
    lastName: "Wilson",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_HEAD",
      departmentId: [13],
      departments: [{ id: 13, name: "Sales" }],
    },
  },
  {
    userId: 18,
    email: "tina.campbell@infosys.com",
    firstName: "Tina",
    lastName: "Campbell",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [13],
      departments: [{ id: 13, name: "Sales" }],
    },
  },
  {
    userId: 19,
    email: "uma.hall@infosys.com",
    firstName: "Uma",
    lastName: "Hall",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_INTERNAL_AUDITOR",
      departmentId: [13],
      departments: [{ id: 13, name: "Sales" }],
    },
  },

  // ── Marketing (Dept 14) ───────────────────────────────────────────────────────
  {
    userId: 5,
    email: "eva.davis@infosys.com",
    firstName: "Eva",
    lastName: "Davis",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "ORG_INTERNAL_AUDITOR",
      departmentId: [14],
      departments: [{ id: 14, name: "Marketing" }],
    },
  },
  {
    userId: 20,
    email: "victor.perez@infosys.com",
    firstName: "Victor",
    lastName: "Perez",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_HEAD",
      departmentId: [14],
      departments: [{ id: 14, name: "Marketing" }],
    },
  },
  {
    userId: 21,
    email: "wendy.baker@infosys.com",
    firstName: "Wendy",
    lastName: "Baker",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [14],
      departments: [{ id: 14, name: "Marketing" }],
    },
  },

  // ── Operations (Dept 15) ──────────────────────────────────────────────────────
  {
    userId: 6,
    email: "frank.miller@infosys.com",
    firstName: "Frank",
    lastName: "Miller",
    organizationId: 10,
    status: "INACTIVE",
    role: {
      roleName: "EXTERNAL_AUDITOR",
      departmentId: [15],
      departments: [{ id: 15, name: "Operations" }],
    },
  },
  {
    userId: 22,
    email: "xavier.reed@infosys.com",
    firstName: "Xavier",
    lastName: "Reed",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_HEAD",
      departmentId: [15],
      departments: [{ id: 15, name: "Operations" }],
    },
  },
  {
    userId: 23,
    email: "yara.morris@infosys.com",
    firstName: "Yara",
    lastName: "Morris",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "EVIDENCE_COLLECTOR",
      departmentId: [15],
      departments: [{ id: 15, name: "Operations" }],
    },
  },
  {
    userId: 24,
    email: "zack.bell@infosys.com",
    firstName: "Zack",
    lastName: "Bell",
    organizationId: 10,
    status: "ACTIVE",
    role: {
      roleName: "DEPT_INTERNAL_AUDITOR",
      departmentId: [15],
      departments: [{ id: 15, name: "Operations" }],
    },
  },
]

/**
 * Simulate a paginated, role-scoped, searchable backend response in dummy mode.
 * Returns the same shape as the real API:
 *   { content: User[], totalElements: number, totalPages: number, number: number }
 */
export function getDummyUsersPage({ page, pageSize, searchQuery, currentRole, myDeptIds, getDeptIds }) {
  // Role-based scoping: DEPT_HEAD sees only their departments
  let visible = DUMMY_USERS
  if (currentRole === "DEPT_HEAD") {
    const effectiveDeptIds = myDeptIds.length ? myDeptIds.map(Number) : [11]
    visible = DUMMY_USERS.filter((u) => {
      const uDepts = getDeptIds(u).map(Number)
      return uDepts.some((id) => effectiveDeptIds.includes(id))
    })
  }

  // Search filter
  const q = (searchQuery || "").trim().toLowerCase()
  const filtered = q
    ? visible.filter(
        (u) =>
          `${u.firstName} ${u.lastName}`.toLowerCase().includes(q) ||
          u.email.toLowerCase().includes(q)
      )
    : visible

  // Paginate (0-based page index)
  const apiPage = page - 1
  const start = apiPage * pageSize
  const content = filtered.slice(start, start + pageSize)

  return {
    content,
    totalElements: filtered.length,
    totalPages: Math.max(1, Math.ceil(filtered.length / pageSize)),
    number: apiPage,
  }
}

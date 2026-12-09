import { expect, type Page } from "@playwright/test"

export type TestRole =
  | "portalAdmin"
  | "orgAdmin"
  | "deptHead"
  | "evidenceCollector"
  | "orgInternalAuditor"
  | "externalAuditor"

type Credentials = {
  email: string
  password: string
}

const ROLE_ENV: Record<TestRole, { email: string; password: string }> = {
  portalAdmin: {
    email: "E2E_PORTAL_ADMIN_EMAIL",
    password: "E2E_PORTAL_ADMIN_PASSWORD",
  },
  orgAdmin: {
    email: "E2E_ORG_ADMIN_EMAIL",
    password: "E2E_ORG_ADMIN_PASSWORD",
  },
  deptHead: {
    email: "E2E_DEPT_HEAD_EMAIL",
    password: "E2E_DEPT_HEAD_PASSWORD",
  },
  evidenceCollector: {
    email: "E2E_EVIDENCE_COLLECTOR_EMAIL",
    password: "E2E_EVIDENCE_COLLECTOR_PASSWORD",
  },
  orgInternalAuditor: {
    email: "E2E_ORG_INTERNAL_AUDITOR_EMAIL",
    password: "E2E_ORG_INTERNAL_AUDITOR_PASSWORD",
  },
  externalAuditor: {
    email: "E2E_EXTERNAL_AUDITOR_EMAIL",
    password: "E2E_EXTERNAL_AUDITOR_PASSWORD",
  },
}

const ROLE_LANDING_PATH: Record<TestRole, string> = {
  portalAdmin: "/isms",
  orgAdmin: "/isms",
  deptHead: "/isms",
  evidenceCollector: "/isms/my-tasks",
  orgInternalAuditor: "/isms/review-queue",
  externalAuditor: "/isms/review-queue",
}

export function getRoleCredentials(role: TestRole): Credentials | null {
  const keys = ROLE_ENV[role]
  const email = process.env[keys.email]
  const password = process.env[keys.password]
  return email && password ? { email, password } : null
}

export function uniqueTimestampSuffix(): string {
  return process.env.E2E_RUN_ID || String(Date.now())
}

export function uniqueName(prefix: string): string {
  return `${prefix}-${uniqueTimestampSuffix()}`
}

export async function loginAs(page: Page, role: TestRole): Promise<void> {
  const credentials = getRoleCredentials(role)
  if (!credentials) {
    const keys = ROLE_ENV[role]
    throw new Error(
      `Missing ${role} credentials. Set ${keys.email} and ${keys.password} in the test environment.`
    )
  }

  await page.goto("/login")
  await page.getByPlaceholder("Email").fill(credentials.email)
  await page.getByPlaceholder("Password").fill(credentials.password)
  await page.getByRole("button", { name: "Login" }).click()
  await expect(page).toHaveURL(new RegExp(`${ROLE_LANDING_PATH[role]}$`))
}


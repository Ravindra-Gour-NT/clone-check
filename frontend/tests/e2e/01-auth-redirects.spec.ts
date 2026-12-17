import { test, expect } from "@playwright/test"
import {
  getRoleCredentials,
  loginAs,
  type TestRole,
} from "./helpers/auth"

const roleLandingPaths: Array<{ role: TestRole; path: string }> = [
  { role: "portalAdmin", path: "/isms" },
  { role: "orgAdmin", path: "/isms" },
  { role: "deptHead", path: "/isms" },
  { role: "evidenceCollector", path: "/isms/my-tasks" },
  { role: "orgInternalAuditor", path: "/isms/review-queue" },
  { role: "externalAuditor", path: "/isms/review-queue" },
]

test.describe("Authentication and redirects", () => {
  test("redirects unauthenticated project and task routes to login", async ({ page }) => {
    for (const route of ["/isms/projects", "/isms/my-tasks"]) {
      await page.goto(route)
      await expect(page).toHaveURL(/\/login$/)
      await expect(page.getByRole("heading", { name: "Login" })).toBeVisible()
    }
  })

  test("shows an error after invalid credentials", async ({ page }) => {
    await page.goto("/login")
    await page.getByPlaceholder("Email").fill(`invalid-${Date.now()}@example.invalid`)
    await page.getByPlaceholder("Password").fill("InvalidPassword123!")
    await page.getByRole("button", { name: "Login" }).click()
    await expect(page.getByRole("status").first()).toBeVisible()
  })

  test("validates malformed email on the forgot-password form", async ({ page }) => {
    await page.goto("/forget-password")
    await page.getByLabel("Registered Email").fill("not-an-email")
    await page.getByRole("button", { name: "Send Reset Link" }).click()
    await expect(page.getByText("Enter a valid email address")).toBeVisible()
  })

  test("shows confirmation after a valid forgot-password request", async ({ page }) => {
    await page.goto("/forget-password")
    await page.getByLabel("Registered Email").fill(`reset-${Date.now()}@example.invalid`)
    await page.getByRole("button", { name: "Send Reset Link" }).click()
    await expect(page.getByRole("heading", { name: "Check Your Email" })).toBeVisible()
  })

  for (const { role, path } of roleLandingPaths) {
    test(`valid login and DefaultRedirect for ${role}`, async ({ page }) => {
      test.skip(
        !getRoleCredentials(role),
        `Set credentials for ${role} to run this role's login and redirect check.`
      )
      await loginAs(page, role)
      await page.goto("/")
      await expect(page).toHaveURL(new RegExp(`${path.replaceAll("/", "\\/")}$`))
    })
  }
})

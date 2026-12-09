import { test, expect } from "@playwright/test"
import { getRoleCredentials, loginAs, uniqueName } from "./helpers/auth"

test.describe("Portal Admin organization, template, and project workflows", () => {
  test.beforeEach(async ({ page }) => {
    test.skip(!getRoleCredentials("portalAdmin"), "Set E2E_PORTAL_ADMIN_EMAIL and E2E_PORTAL_ADMIN_PASSWORD.")
    await loginAs(page, "portalAdmin")
  })

  test("creates, edits, views, activates, and allots a project to an organization", async ({ page }) => {
    const organizationName = uniqueName("E2E-Organization")
    const updatedOrganizationName = `${organizationName}-Updated`

    await page.goto("/isms/organizations")
    await page.getByRole("button", { name: /Add Organization/ }).click()
    const createDrawer = page.getByRole("dialog", { name: "Add Organization" })
    await createDrawer.getByLabel(/Organization Name/).fill(organizationName)
    await createDrawer.getByLabel(/Org Admin Email/).fill(`${organizationName.toLowerCase()}@example.invalid`)
    await createDrawer.getByLabel(/First Name/).fill("E2E")
    await createDrawer.getByLabel(/Last Name/).fill("Admin")
    const createResponsePromise = page.waitForResponse((response) =>
      response.request().method() === "POST" &&
      response.url().includes("/api/organizations/onboard") &&
      response.ok()
    )
    await createDrawer.getByRole("button", { name: "Create Organization" }).click()
    const createResponse = await createResponsePromise
    const responseBody = await createResponse.json()
    const createdOrganization =
      responseBody?.data?.organization ??
      responseBody?.data ??
      responseBody?.organization ??
      responseBody
    const organizationId = createdOrganization?.id
    expect(organizationId, "Organization creation response should include its ID.").toBeTruthy()

    let row = page.getByRole("row").filter({ hasText: organizationName })
    await expect(row).toBeVisible()
    await row.getByRole("button", { name: `Edit ${organizationName}` }).click()
    const editDrawer = page.getByRole("dialog", { name: "Edit Organization" })
    await editDrawer.getByLabel(/Organization Name/).fill(updatedOrganizationName)
    await editDrawer.getByRole("button", { name: "Save Changes" }).click()
    row = page.getByRole("row").filter({ hasText: updatedOrganizationName })
    await expect(row).toBeVisible()

    await page.goto(`/isms/organizations/${organizationId}`)
    await expect(page.getByRole("heading", { name: updatedOrganizationName })).toBeVisible()
    await expect(page.getByText("Organization ID")).toBeVisible()
    await page.getByRole("link", { name: "Back to Organizations" }).click()

    row = page.getByRole("row").filter({ hasText: updatedOrganizationName })
    await row.getByRole("switch", { name: `Activate ${updatedOrganizationName}` }).click()
    await page.getByRole("dialog", { name: "Confirm organization status change" })
      .getByRole("button", { name: "Confirm" }).click()
    await expect(row.getByText("Active")).toBeVisible()

    await row.getByRole("button", { name: "Allot Project" }).click()
    const allotDialog = page.getByRole("dialog", { name: new RegExp(`Allot Project — ${updatedOrganizationName}`) })
    await expect(allotDialog.getByLabel("Project Template *")).toBeVisible()
    await allotDialog.getByLabel("Project Name *").fill(uniqueName("E2E-Allotted-Project"))
    await allotDialog.getByRole("button", { name: "Allot Project" }).click()
    await expect(page.getByText(/allotted with \d+ inherited controls/i)).toBeVisible()
  })

  test("creates, edits, toggles, and persists a project template status", async ({ page }) => {
    const templateName = uniqueName("E2E-Template")
    await page.goto("/isms/project-templates")
    await page.getByRole("button", { name: "Add Project Template" }).click()

    const drawer = page.getByRole("dialog", { name: "Create Project Template" })
    await drawer.getByLabel("Template Name *").fill(templateName)
    await drawer.getByPlaceholder("Search controls by code or name...").click()
    await expect(drawer.getByRole("checkbox").first()).toBeVisible()
    await drawer.getByRole("checkbox").first().check()
    await drawer.getByRole("button", { name: "Create Template" }).click()

    let row = page.getByRole("row").filter({ hasText: templateName })
    await expect(row).toBeVisible()
    await row.getByRole("button", { name: `View or edit ${templateName}` }).click()
    const editDrawer = page.getByRole("dialog", { name: "Edit Project Template" })
    await editDrawer.getByLabel("Template description (optional)").fill("Updated by the Playwright E2E suite.")
    await editDrawer.getByRole("button", { name: "Save Changes" }).click()
    await expect(row).toBeVisible()

    await row.getByRole("switch", { name: `Deactivate ${templateName}` }).click()
    await page.getByRole("dialog", { name: new RegExp(`Confirm template deactivate.*${templateName}`, "i") })
      .getByRole("button", { name: "Deactivate" }).click()
    await expect(row.getByText("Inactive")).toBeVisible()
    await page.reload()
    row = page.getByRole("row").filter({ hasText: templateName })
    await expect(row.getByText("Inactive")).toBeVisible()

    await row.getByRole("switch", { name: `Activate ${templateName}` }).click()
    await page.getByRole("dialog", { name: new RegExp(`Confirm template activate.*${templateName}`, "i") })
      .getByRole("button", { name: "Activate" }).click()
    await expect(row.getByText("Active")).toBeVisible()
  })

  test("allots a project from Projects and edits its details", async ({ page }) => {
    const projectName = uniqueName("E2E-Project")
    const updatedName = `${projectName}-Updated`
    const orgName = `${uniqueName("E2E-Organization")}-Updated`

    await page.goto("/isms/projects")
    await page.getByRole("button", { name: "Assign Project" }).click()
    const drawer = page.getByRole("dialog", { name: "Assign Project" })
    await drawer.getByLabel("Organization").selectOption({ label: orgName })
    await drawer.getByLabel("Project template").selectOption({ index: 1 })
    await drawer.getByLabel("Project name").fill(projectName)
    await drawer.getByRole("button", { name: "Assign project" }).click()

    const row = page.getByRole("row").filter({ hasText: projectName })
    await expect(row).toBeVisible()
    await row.getByRole("button", { name: `Edit ${projectName}` }).click()
    const editDrawer = page.getByRole("dialog", { name: "Edit Project" })
    await editDrawer.getByLabel("Project name").fill(updatedName)
    await editDrawer.getByRole("button", { name: "Save changes" }).click()
    await expect(page.getByRole("row").filter({ hasText: updatedName })).toBeVisible()
  })
})

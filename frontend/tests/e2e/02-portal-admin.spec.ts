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

    const statusFilter = page.getByLabel("Status")
    await expect(statusFilter.locator("option")).toHaveCount(3)
    await statusFilter.selectOption("INACTIVE")
    await expect(row).toBeVisible()
    await statusFilter.selectOption("ACTIVE")
    await expect(row).toHaveCount(0)
    await statusFilter.selectOption("ALL")
    await expect(row).toBeVisible()

    const searchRequests: string[] = []
    page.on("request", (request) => {
      const requestUrl = new URL(request.url())
      if (
        requestUrl.pathname === "/api/organizations/page" &&
        requestUrl.searchParams.get("search")
      ) {
        searchRequests.push(requestUrl.searchParams.get("search") ?? "")
      }
    })
    const organizationSearch = page.getByRole("searchbox", { name: "Search organizations" })
    await organizationSearch.pressSequentially("E2E", { delay: 80 })
    await page.waitForTimeout(250)
    expect(searchRequests).toHaveLength(0)
    await expect.poll(() => searchRequests.length).toBe(1)
    expect(searchRequests[0]).toBe("E2E")
    await organizationSearch.fill("")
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
    await expect(allotDialog.getByRole("combobox", { name: /Project Template/ })).toBeVisible()
    await allotDialog.getByLabel("Project Name *").fill(uniqueName("E2E-Allotted-Project"))
    await allotDialog.getByRole("button", { name: "Allot Project" }).click()
    await expect(page.getByText(/allotted with \d+ inherited controls/i)).toBeVisible()
  })

  test("creates, edits, toggles, and persists a project template status", async ({ page }) => {
    const templateName = uniqueName("E2E-Template")
    await page.goto("/isms/project-templates")
    await page.getByRole("button", { name: "Add Project Template" }).click()

    const drawer = page.getByRole("dialog", { name: "Create Project Template" })
    await drawer.getByRole("button", { name: "Create Template" }).click()
    const requiredDetailsDialog = page.getByRole("dialog", { name: "Required details missing" })
    await expect(requiredDetailsDialog).toContainText("You need to fill in the details.")
    await requiredDetailsDialog.getByRole("button", { name: "OK" }).click()
    await drawer.getByLabel("Template Name *").fill(templateName)
    await expect(drawer.getByLabel("Version *")).toHaveValue("1.0")
    await drawer.getByLabel("Description *").fill("Template created by the Playwright E2E suite.")
    const controlsSearch = drawer.getByPlaceholder("Search controls by code or name...")
    await controlsSearch.click()
    const firstControl = drawer.getByRole("checkbox").first()
    await expect(firstControl).toBeVisible()
    const firstControlLabel = await firstControl.getAttribute("aria-label") ?? ""
    const controlName = firstControlLabel.split(" - ").slice(1).join(" - ")
    await controlsSearch.fill(controlName)
    await expect(drawer.getByRole("checkbox", { name: firstControlLabel })).toBeVisible()
    await drawer.getByRole("checkbox", { name: firstControlLabel }).check()
    await drawer.getByRole("button", { name: "Preview 1 selected controls" }).click()
    await expect(drawer.getByRole("region", { name: "Selected controls preview" })).toBeVisible()
    await drawer.getByRole("button", { name: "Preview 1 selected controls" }).click()
    await drawer.getByRole("button", { name: "Create Template" }).click()

    let row = page.getByRole("row").filter({ hasText: templateName })
    await expect(row).toBeVisible()
    await row.getByRole("button", { name: `View or edit ${templateName}` }).click()
    const editDrawer = page.getByRole("dialog", { name: "Edit Project Template" })
    await editDrawer.getByLabel("Description *").fill("Updated by the Playwright E2E suite.")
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

  test("offers All, Active, and Inactive filters on catalog pages", async ({ page }) => {
    const catalogPages = [
      { path: "/isms/trust-service-criteria", title: "Trust Services Criteria" },
      { path: "/isms/control-families", title: "Control Families" },
      { path: "/isms/project-templates", title: "Project Templates" },
    ]

    for (const catalogPage of catalogPages) {
      await page.goto(catalogPage.path)
      await expect(page.getByRole("heading", { name: catalogPage.title })).toBeVisible()

      const statusFilter = page.getByLabel("Filter by Status")
      await expect(statusFilter.locator("option")).toHaveText(["All", "Active", "Inactive"])
      for (const status of ["active", "inactive", "all"]) {
        await statusFilter.selectOption(status)
        await expect(statusFilter).toHaveValue(status)
      }
    }
  })

  test("allots a project from Projects and edits its details", async ({ page }) => {
    const projectName = uniqueName("E2E-Project")
    const updatedName = `${projectName}-Updated`

    await page.goto("/isms/projects")
    await page.getByRole("button", { name: "Assign Project" }).click()
    const drawer = page.getByRole("dialog", { name: "Assign Project" })
    const organizationSelect = drawer.getByRole("combobox", { name: /Organization/ })
    await expect(organizationSelect).toBeEnabled()
    await organizationSelect.focus()
    await drawer.getByRole("option").first().click()
    const templateSelect = drawer.getByRole("combobox", { name: /Project template/ })
    await expect(templateSelect).toBeEnabled()
    await templateSelect.focus()
    await drawer.getByRole("option").first().click()
    await drawer.getByLabel("Project Name").fill(projectName)
    await drawer.getByRole("button", { name: "Assign project" }).click()

    const row = page.getByRole("row").filter({ hasText: projectName })
    await expect(row).toBeVisible()
    const projectStatusFilter = page.getByLabel("Status")
    await expect(projectStatusFilter.locator("option")).toHaveCount(3)
    await projectStatusFilter.selectOption("INACTIVE")
    await expect(row).toHaveCount(0)
    await projectStatusFilter.selectOption("ACTIVE")
    await expect(row).toBeVisible()
    await projectStatusFilter.selectOption("ALL")
    await expect(row).toBeVisible()
    await row.getByRole("switch", { name: `Deactivate ${projectName}` }).click()
    const statusDialog = page.getByRole("dialog", { name: "Confirm project status change" })
    await statusDialog.getByRole("button", { name: "Cancel" }).click()
    await expect(row.getByText("Active")).toBeVisible()

    const projectUpdateRoute = /\/api\/v1\/organizations\/\d+\/projects\/\d+$/
    await page.route(projectUpdateRoute, async (route) => {
      if (route.request().method() === "PUT") {
        await route.fulfill({
          status: 500,
          contentType: "application/json",
          body: JSON.stringify({ message: "Simulated project update failure" }),
        })
      } else {
        await route.continue()
      }
    })
    await row.getByRole("switch", { name: `Deactivate ${projectName}` }).click()
    await page.getByRole("dialog", { name: "Confirm project status change" })
      .getByRole("button", { name: "Confirm" }).click()
    await expect(row.getByRole("switch", { name: `Deactivate ${projectName}` }))
      .toHaveAttribute("aria-checked", "true")
    await expect(page.getByRole("alert").filter({ hasText: "Simulated project update failure" }))
      .toBeVisible()
    await page.unroute(projectUpdateRoute)

    await row.getByRole("switch", { name: `Deactivate ${projectName}` }).click()
    await page.getByRole("dialog", { name: "Confirm project status change" })
      .getByRole("button", { name: "Confirm" }).click()
    await expect(row.getByText("Inactive")).toBeVisible()

    await row.getByRole("button", { name: `Edit ${projectName}` }).click()
    const editDrawer = page.getByRole("dialog", { name: "Edit Project" })
    await expect(editDrawer.getByLabel("Created At")).toHaveAttribute("readonly", "")
    await expect(editDrawer.getByText("Created By")).toHaveCount(0)
    await editDrawer.getByLabel("Project Name").fill(updatedName)
    await editDrawer.getByLabel("Project status").selectOption("ACTIVE")
    await editDrawer.getByRole("button", { name: "Save changes" }).click()
    const updatedRow = page.getByRole("row").filter({ hasText: updatedName })
    await expect(updatedRow).toBeVisible()
    await expect(updatedRow.getByText("Active")).toBeVisible()
  })
})

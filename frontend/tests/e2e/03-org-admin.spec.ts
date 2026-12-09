import { test, expect } from "@playwright/test"
import { getRoleCredentials, loginAs, uniqueName } from "./helpers/auth"

test.describe("Organization Admin workflows", () => {
  test.beforeEach(async ({ page }) => {
    test.skip(!getRoleCredentials("orgAdmin"), "Set E2E_ORG_ADMIN_EMAIL and E2E_ORG_ADMIN_PASSWORD.")
    await loginAs(page, "orgAdmin")
  })

  test("creates a custom project from the ISMS dashboard", async ({ page }) => {
    const projectName = uniqueName("E2E-Custom-Project")
    await page.goto("/isms")
    await expect(page.getByRole("heading", { name: /Dashboard$/ })).toBeVisible()
    await page.getByRole("button", { name: "New Custom Project" }).click()
    const dialog = page.getByRole("dialog", { name: "New Custom Project" })
    await dialog.getByLabel("Project Name *").fill(projectName)
    await dialog.getByRole("button", { name: "Create Custom Project" }).click()
    await expect(page.getByText(projectName)).toBeVisible()
  })

  test("switches projects, assigns a department, disables/re-enables, adds a control, and checks history", async ({ page }) => {
    await page.goto("/isms/project-scoping")
    const projectSelect = page.getByLabel("Project")
    await expect(projectSelect).toBeVisible()
    const projectOptions = await projectSelect.locator("option").allTextContents()
    if (projectOptions.length > 2) {
      await projectSelect.selectOption({ index: 2 })
      await expect(page.getByRole("heading", { name: "Project Scoping" })).toBeVisible()
      await projectSelect.selectOption({ index: 1 })
    }

    await expect(page.locator(".controls-table tbody tr").first()).toBeVisible()
    const assignableControl = page.locator('input[aria-label^="Select "]').first()
    await assignableControl.check()
    const departmentSelect = page.getByLabel(/Assign \d+ selected control\(s\) to/)
    await departmentSelect.selectOption({ index: 1 })
    await page.getByRole("button", { name: "Assign Department" }).click()
    await expect(page.getByRole("status").filter({ hasText: "control(s) assigned to department" })).toBeVisible()

    const disableButton = page.getByRole("button", { name: "Disable" }).first()
    await expect(disableButton).toBeVisible()
    const targetRow = disableButton.locator("xpath=ancestor::tr")
    const controlCode = (await targetRow.locator("td").nth(1).innerText()).trim()
    await disableButton.click()

    const disableDialog = page.getByRole("dialog", { name: new RegExp(`Disable ${controlCode}`) })
    const reason = disableDialog.getByLabel(/Comment/)
    await reason.fill("short")
    await expect(disableDialog.getByRole("button", { name: "Disable Control" })).toBeDisabled()
    await reason.fill("This control is not applicable to our organization.")
    await disableDialog.getByRole("button", { name: "Disable Control" }).click()
    const disabledRow = page.getByRole("row").filter({ hasText: controlCode })
    await expect(disabledRow.getByText("Disabled")).toBeVisible()
    await disabledRow.getByRole("button", { name: "Enable" }).click()
    await expect(page.getByRole("row").filter({ hasText: controlCode }).getByRole("button", { name: "Disable" })).toBeVisible()

    await page.getByRole("button", { name: "Add Supplemental Control" }).click()
    const addDialog = page.getByRole("dialog", { name: "Add Supplemental Control" })
    const controlSelect = addDialog.getByLabel("Control *")
    await expect(controlSelect.locator("option").nth(1)).toBeAttached()
    const supplementalLabel = await controlSelect.locator("option").nth(1).innerText()
    await controlSelect.selectOption({ index: 1 })
    await addDialog.getByRole("button", { name: "Add Control" }).click()
    await expect(page.getByText(/added to the project/)).toBeVisible()
    await expect(page.getByText(supplementalLabel.split(" — ")[0])).toBeVisible()

    await page.getByRole("row").filter({ hasText: controlCode }).getByRole("button", { name: "History" }).click()
    const historyDrawer = page.getByRole("dialog", { name: "Control history" })
    await expect(historyDrawer.getByRole("heading", { name: "Timeline" })).toBeVisible()
    await expect(historyDrawer.locator(".cw-timeline-item").first()).toBeVisible()
  })

  test("creates and edits a department, then verifies it after reload", async ({ page }) => {
    const departmentName = uniqueName("E2E-Department")
    const updatedName = `${departmentName}-Updated`
    await page.goto("/isms/departments")
    await page.getByRole("button", { name: /Add Department/ }).click()
    const drawer = page.getByRole("dialog", { name: "Create department" })
    await drawer.getByPlaceholder("e.g. Human Resources").fill(departmentName)
    await drawer.getByRole("button", { name: "Create department" }).click()

    await expect(page.getByRole("row").filter({ hasText: departmentName })).toBeVisible()
    await page.getByRole("button", { name: `Edit ${departmentName}` }).click()
    const editDrawer = page.getByRole("dialog", { name: "Rename department" })
    await editDrawer.getByPlaceholder("e.g. Human Resources").fill(updatedName)
    await editDrawer.getByRole("button", { name: "Save changes" }).click()
    await expect(page.getByRole("row").filter({ hasText: updatedName })).toBeVisible()
    await page.reload()
    await expect(page.getByRole("row").filter({ hasText: updatedName })).toBeVisible()
  })

  test("onboards a user and verifies the user persists after reload", async ({ page }) => {
    const firstName = uniqueName("E2E")
    const email = `${firstName.toLowerCase()}@example.invalid`
    await page.goto("/isms/users")
    await page.getByRole("button", { name: "+ Onboard User" }).click()
    const drawer = page.getByRole("dialog", { name: "Onboard New User" })
    await drawer.getByLabel(/First Name/).fill(firstName)
    await drawer.getByLabel(/Last Name/).fill("User")
    await drawer.getByLabel(/Email/).fill(email)
    await drawer.getByLabel("Role *").selectOption({ index: 1 })
    await drawer.getByLabel("Department *").selectOption({ index: 1 })
    await drawer.getByRole("button", { name: "Onboard User" }).click()

    await page.getByPlaceholder("Search by name or email").fill(email)
    await page.getByRole("button", { name: "Search" }).click()
    const userRow = page.getByRole("row").filter({ hasText: email })
    await expect(userRow).toBeVisible()
    await page.reload()
    await page.getByPlaceholder("Search by name or email").fill(email)
    await page.getByRole("button", { name: "Search" }).click()
    await expect(page.getByRole("row").filter({ hasText: email })).toBeVisible()

    await expect(userRow.getByRole("button", { name: /Edit/ })).toBeVisible()
  })
})

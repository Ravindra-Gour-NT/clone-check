import { test, expect } from "@playwright/test"
import { getRoleCredentials, loginAs } from "./helpers/auth"

test.describe("Department Head assignment and review workflows", () => {
  test.beforeEach(async ({ page }) => {
    test.skip(!getRoleCredentials("deptHead"), "Set E2E_DEPT_HEAD_EMAIL and E2E_DEPT_HEAD_PASSWORD.")
    await loginAs(page, "deptHead")
    await page.goto("/isms/review-queue")
  })

  test("assigns an unassigned control to an Evidence Collector", async ({ page }) => {
    await page.getByRole("tab", { name: "Assign Collector" }).click()
    const row = page.getByRole("row").filter({ has: page.getByText("Not assigned") }).first()
    await expect(row).toBeVisible()
    const controlCode = (await row.locator("td").first().innerText()).trim()
    await row.getByRole("button", { name: "Assign Collector" }).click()

    const dialog = page.getByRole("dialog", { name: new RegExp(`Assign Collector — ${controlCode}`) })
    await expect(dialog.getByLabel("Evidence collector *")).toBeVisible()
    const collectorSelect = dialog.getByLabel("Evidence collector *")
    await collectorSelect.selectOption({ index: 1 })
    const collectorName = await collectorSelect.locator("option:checked").innerText()
    await dialog.getByRole("button", { name: "Assign" }).click()

    await expect(page.getByRole("row").filter({ hasText: controlCode }).getByText(collectorName)).toBeVisible()
    await expect(page.getByRole("row").filter({ hasText: controlCode })).toHaveCount(0)
  })

  test("rejects submitted evidence only with a comment and accepts another control", async ({ page }) => {
    await page.getByRole("tab", { name: "Department Review" }).click()
    const rows = page.locator(".controls-table tbody tr")
    await expect(rows.nth(1)).toBeVisible()

    const rejectedRow = rows.nth(0)
    const rejectedCode = (await rejectedRow.locator("td").first().innerText()).trim()
    await rejectedRow.getByRole("button", { name: "Reject" }).click()
    const rejectDialog = page.getByRole("dialog", { name: new RegExp(`Reject evidence.*${rejectedCode}`) })
    const comment = rejectDialog.getByLabel(/Comment/)
    await expect(rejectDialog.getByRole("button", { name: "Reject" })).toBeDisabled()
    await comment.fill("no")
    await expect(rejectDialog.getByRole("button", { name: "Reject" })).toBeDisabled()
    await comment.fill("Evidence does not support the control.")
    await rejectDialog.getByRole("button", { name: "Reject" }).click()
    await expect(page.getByRole("row").filter({ hasText: rejectedCode })).toHaveCount(0)
    await expect(page.getByRole("status").filter({ hasText: /internal rejected/i })).toBeVisible()

    const acceptedRow = page.locator(".controls-table tbody tr").first()
    const acceptedCode = (await acceptedRow.locator("td").first().innerText()).trim()
    await acceptedRow.getByRole("button", { name: "Accept" }).click()
    const acceptDialog = page.getByRole("dialog", { name: new RegExp(`Accept evidence.*${acceptedCode}`) })
    await acceptDialog.getByRole("button", { name: "Accept" }).click()
    await expect(page.getByRole("row").filter({ hasText: acceptedCode })).toHaveCount(0)
    await expect(page.getByRole("status").filter({ hasText: /org review/i })).toBeVisible()
  })
})

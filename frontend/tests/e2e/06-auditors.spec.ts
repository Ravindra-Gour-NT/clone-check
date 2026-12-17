import { test, expect } from "@playwright/test"
import { getRoleCredentials, loginAs } from "./helpers/auth"

test.describe("Organization Internal Auditor and External Auditor workflows", () => {
  test("Org Internal Auditor rejects with a comment and accepts another item", async ({ page }) => {
    test.skip(
      !getRoleCredentials("orgInternalAuditor"),
      "Set E2E_ORG_INTERNAL_AUDITOR_EMAIL and E2E_ORG_INTERNAL_AUDITOR_PASSWORD."
    )
    await loginAs(page, "orgInternalAuditor")
    await page.goto("/isms/review-queue")
    await page.getByRole("tab", { name: "Org Review" }).click()
    const rows = page.locator(".controls-table tbody tr")
    await expect(rows.nth(1)).toBeVisible()

    const rejectRow = rows.nth(0)
    const rejectCode = (await rejectRow.locator("td").first().innerText()).trim()
    await rejectRow.getByRole("button", { name: "Reject" }).click()
    const rejectDialog = page.getByRole("dialog", { name: new RegExp(`Reject evidence.*${rejectCode}`) })
    const comment = rejectDialog.getByLabel(/Comment/)
    await expect(rejectDialog.getByRole("button", { name: "Reject" })).toBeDisabled()
    await comment.fill("Evidence needs clarification.")
    await rejectDialog.getByRole("button", { name: "Reject" }).click()
    await expect(page.getByRole("row").filter({ hasText: rejectCode })).toHaveCount(0)

    const acceptRow = page.locator(".controls-table tbody tr").first()
    const acceptCode = (await acceptRow.locator("td").first().innerText()).trim()
    await acceptRow.getByRole("button", { name: "Accept" }).click()
    const acceptDialog = page.getByRole("dialog", { name: new RegExp(`Accept evidence.*${acceptCode}`) })
    await acceptDialog.getByRole("button", { name: "Accept" }).click()
    await expect(page.getByRole("row").filter({ hasText: acceptCode })).toHaveCount(0)
    await expect(page.getByRole("status").filter({ hasText: /external review/i })).toBeVisible()
  })

  test("External Auditor starts review, previews evidence, logs a gap, and finalizes another item", async ({ page, context }) => {
    test.skip(
      !getRoleCredentials("externalAuditor"),
      "Set E2E_EXTERNAL_AUDITOR_EMAIL and E2E_EXTERNAL_AUDITOR_PASSWORD."
    )
    await loginAs(page, "externalAuditor")
    await page.goto("/isms/review-queue")
    await page.getByRole("tab", { name: "External Audit" }).click()
    const rows = page.locator(".controls-table tbody tr")
    await expect(rows.nth(1)).toBeVisible()

    const gapRow = rows.nth(0)
    const gapCode = (await gapRow.locator("td").first().innerText()).trim()
    await gapRow.getByRole("button", { name: "Start Review" }).click()
    await expect(page.getByRole("row").filter({ hasText: gapCode }).getByText("External review")).toBeVisible()

    await page.getByRole("row").filter({ hasText: gapCode }).getByRole("button", { name: "Evidence & History" }).click()
    const history = page.getByRole("dialog", { name: "Control history" })
    const evidenceFile = history.locator(".cw-evidence-details button").first()
    await expect(evidenceFile).toBeVisible()
    const fileResponsePromise = page.waitForResponse((response) =>
      response.url().includes("/evidence/") &&
      response.url().endsWith("/file")
    )
    const popupPromise = context.waitForEvent("page")
    await evidenceFile.click()
    const fileResponse = await fileResponsePromise
    expect(fileResponse.status()).toBe(200)
    const previewPage = await popupPromise
    await expect(previewPage).toHaveURL(/^blob:/)
    await expect(
      previewPage.locator('embed[type="application/pdf"], iframe[src^="blob:"], canvas').first()
    ).toBeVisible()
    await previewPage.close()
    await history.getByRole("button", { name: "Close" }).click()

    await page.getByRole("row").filter({ hasText: gapCode }).getByRole("button", { name: "Log Gap" }).click()
    const gapDialog = page.getByRole("dialog", { name: new RegExp(`Log a gap.*${gapCode}`) })
    await gapDialog.getByLabel(/Comment/).fill("The evidence does not meet the stated requirement.")
    await gapDialog.getByRole("button", { name: "Log Gap" }).click()
    await expect(page.getByRole("row").filter({ hasText: gapCode })).toHaveCount(0)

    const finalRow = page.locator(".controls-table tbody tr").first()
    const finalCode = (await finalRow.locator("td").first().innerText()).trim()
    const startReview = finalRow.getByRole("button", { name: "Start Review" })
    if (await startReview.isVisible()) {
      await startReview.click()
    }
    await page.getByRole("row").filter({ hasText: finalCode }).getByRole("button", { name: "Accept & Finalize" }).click()
    const finalizeDialog = page.getByRole("dialog", { name: new RegExp(`Accept and finalize.*${finalCode}`) })
    await finalizeDialog.getByRole("button", { name: "Accept & Finalize" }).click()
    await expect(page.getByRole("row").filter({ hasText: finalCode })).toHaveCount(0)
  })
})

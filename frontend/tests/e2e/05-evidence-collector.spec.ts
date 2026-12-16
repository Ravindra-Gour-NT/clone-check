import { fileURLToPath } from "node:url"
import { readFileSync } from "node:fs"
import { test, expect } from "@playwright/test"
import { getRoleCredentials, loginAs } from "./helpers/auth"

const fixturePath = fileURLToPath(new URL("./fixtures/sample-evidence.pdf", import.meta.url))

test.describe("Evidence Collector task lifecycle", () => {
  test.beforeEach(async ({ page }) => {
    test.skip(
      !getRoleCredentials("evidenceCollector"),
      "Set E2E_EVIDENCE_COLLECTOR_EMAIL and E2E_EVIDENCE_COLLECTOR_PASSWORD."
    )
    await loginAs(page, "evidenceCollector")
    await page.goto("/isms/my-tasks")
  })

  test("saves point-based evidence as a draft, self-reviews, and submits all files", async ({ page }) => {
    const taskRow = page.locator(".my-tasks-table tbody tr").first()
    await expect(taskRow).toBeVisible()
    const controlCode = (await taskRow.locator("td").first().innerText()).trim()
    const actionsButton = taskRow.getByRole("button", { name: `Actions for ${controlCode}` })
    await actionsButton.click()
    const actionsMenu = taskRow.getByRole("menu")
    await expect(actionsMenu.getByRole("menuitem")).toHaveCount(2)
    await expect(actionsMenu.getByRole("menuitem", { name: "History" })).toBeVisible()
    await actionsMenu.getByRole("menuitem", { name: "Upload Evidence" }).click()

    const drawer = page.getByRole("dialog", { name: new RegExp(`Manage Evidence — ${controlCode}`) })
    const pointRow = drawer.locator(".manage-evidence-table tbody tr").filter({ hasText: "Primary" }).first()
    await expect(pointRow).toBeVisible()
    const saveDraftButton = drawer.getByRole("button", { name: "Save as Draft" })
    await expect(saveDraftButton).toBeDisabled()
    await expect(drawer.getByRole("alert")).toHaveText("Primary evidence is required")
    await pointRow.locator("textarea").fill(
      "This evidence demonstrates the control implementation for the audit."
    )
    await pointRow.locator('input[type="file"]').setInputFiles(fixturePath)
    await expect(pointRow.getByText("sample-evidence.pdf")).toBeVisible()
    await expect(saveDraftButton).toBeEnabled()
    await saveDraftButton.click()

    await actionsButton.click()
    const updatedMenu = taskRow.getByRole("menu")
    await expect(updatedMenu.getByRole("menuitem")).toHaveCount(3)
    await expect(updatedMenu.getByRole("menuitem", { name: "Self Review" })).toBeVisible()
    await expect(updatedMenu.getByRole("menuitem", { name: "Upload Evidence" })).toBeVisible()
    await updatedMenu.getByRole("menuitem", { name: "Self Review" }).click()
    await expect(taskRow.getByText("Self review")).toBeVisible()

    await actionsButton.click()
    const selfReviewActions = taskRow.getByRole("menu")
    await expect(selfReviewActions.getByRole("menuitem", { name: "Upload Evidence" })).toBeVisible()
    await selfReviewActions.getByRole("menuitem", { name: "Upload Evidence" }).click()
    const additionalUploadDrawer = page.getByRole("dialog", { name: new RegExp(`Manage Evidence — ${controlCode}`) })
    const additionalPointRow = additionalUploadDrawer.locator(".manage-evidence-table tbody tr").first()
    await additionalPointRow.locator("textarea").fill(
      "Additional evidence further demonstrates the control implementation."
    )
    await additionalPointRow.locator('input[type="file"]').setInputFiles({
      name: "additional-evidence.pdf",
      mimeType: "application/pdf",
      buffer: readFileSync(fixturePath),
    })
    await additionalUploadDrawer.getByRole("button", { name: "Save as Draft" }).click()

    await actionsButton.click()
    await taskRow.getByRole("menuitem", { name: "Self Review" }).click()
    const reviewDrawer = page.getByRole("dialog", { name: new RegExp(`Self Review — ${controlCode}`) })
    await expect(reviewDrawer.getByTitle("sample-evidence.pdf preview")).toBeVisible()
    await expect(reviewDrawer.getByTitle("additional-evidence.pdf preview")).toBeVisible()
    const acknowledgement = reviewDrawer.getByLabel(
      "I have carefully read and reviewed all the evidence above before submitting it."
    )
    const submitButton = reviewDrawer.getByRole("button", { name: "Upload & Submit" })
    await expect(submitButton).toBeEnabled()
    await submitButton.click()
    await expect(reviewDrawer.getByRole("alert")).toHaveText(
      "Please check the box confirming that you have carefully reviewed all evidence before submitting."
    )
    await acknowledgement.check()
    await expect(submitButton).toBeEnabled()
    await expect(reviewDrawer.getByRole("alert")).toHaveCount(0)
    await acknowledgement.uncheck()
    await submitButton.click()
    await expect(reviewDrawer.getByRole("alert")).toBeVisible()
    await acknowledgement.check()
    await reviewDrawer.getByRole("button", { name: "Upload & Submit" }).click()
    await expect(page.getByText(`Evidence submitted for ${controlCode}`)).toBeVisible()
    await page.getByLabel("Show submitted / completed").check()
    await expect(page.getByRole("row").filter({ hasText: controlCode }).getByText("Submitted")).toBeVisible()

    const completedRow = page.getByRole("row").filter({ hasText: controlCode })
    await completedRow.getByRole("button", { name: `Actions for ${controlCode}` }).click()
    await completedRow.getByRole("menuitem", { name: "History" }).click()
    const history = page.getByRole("dialog", { name: "Control history" })
    await expect(history.getByRole("heading", { name: "Timeline" })).toBeVisible()
    expect(await history.locator(".cw-timeline-item").count()).toBeGreaterThanOrEqual(3)
    await expect(history.getByRole("button", { name: "sample-evidence.pdf" })).toBeVisible()
    await expect(history.getByText(/In progress/i)).toBeVisible()
    await expect(history.getByText(/Self review/i)).toBeVisible()
    await expect(history.getByText("Submitted")).toBeVisible()
  })
})

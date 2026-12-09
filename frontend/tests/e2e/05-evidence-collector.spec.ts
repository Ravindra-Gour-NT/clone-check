import { fileURLToPath } from "node:url"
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

  test("starts work, self-reviews, submits the sample PDF, and checks task history", async ({ page }) => {
    const taskRow = page.locator(".controls-table tbody tr")
      .filter({ has: page.getByRole("button", { name: "Start Work" }) })
      .first()
    await expect(taskRow).toBeVisible()
    const controlCode = (await taskRow.locator("td").first().innerText()).trim()

    await taskRow.getByRole("button", { name: "Start Work" }).click()
    await expect(taskRow.getByText("In progress")).toBeVisible()
    await taskRow.getByRole("button", { name: "Self Review" }).click()
    await expect(taskRow.getByText("Self review")).toBeVisible()
    await taskRow.getByRole("button", { name: "Upload & Submit" }).click()

    const drawer = page.getByRole("dialog", { name: new RegExp(`Submit Evidence — ${controlCode}`) })
    await drawer.getByLabel(/Evidence file/).setInputFiles(fixturePath)
    await drawer.getByLabel(/How does this evidence satisfy the control/).fill(
      "This evidence demonstrates the control implementation for the audit."
    )
    await drawer.getByRole("button", { name: "Upload & Submit" }).click()
    await expect(page.getByRole("row").filter({ hasText: controlCode }).getByText("Submitted")).toBeVisible()

    await page.getByRole("row").filter({ hasText: controlCode }).getByRole("button", { name: "History" }).click()
    const history = page.getByRole("dialog", { name: "Control history" })
    await expect(history.getByRole("heading", { name: "Timeline" })).toBeVisible()
    expect(await history.locator(".cw-timeline-item").count()).toBeGreaterThanOrEqual(3)
    await expect(history.getByRole("button", { name: "sample-evidence.pdf" })).toBeVisible()
    await expect(history.getByText(/In progress/i)).toBeVisible()
    await expect(history.getByText(/Self review/i)).toBeVisible()
    await expect(history.getByText("Submitted")).toBeVisible()
  })
})

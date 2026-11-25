import React, { useState, useMemo, useEffect, useCallback } from "react"
import { useSelector } from "react-redux"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import "../../pages/isms/isms-dashboard.css"
import "./review-queue-content.css"
import { Button } from "../../components/button/Button.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { DateDisplay } from "../../components/date-display/DateDisplay.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Modal } from "../../components/modal/Modal.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { getControls } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { getAllCriteria } from "../../service/trustCriteriaApi.js"
import { projectApi } from "../../service/projectApi.js"
import { projectScopingApi } from "../../service/projectScopingApi.js"
import { workflowApi } from "../../service/workflowApi.js"

const PAGE_SIZE = 10

function normalizeReviewItem(d) {
  const evidenceTotal = d.evidencePointCount ?? 0
  const evidenceWithFile = d.evidencePointsWithFileCount ?? 0
  return {
    id: d.id,
    controlCode: d.controlCode ?? null,
    title: d.controlStatement,
    familyId: d.controlFamilyId,
    tscId: d.trustServicesCriteriaId,
    isActive: d.isActive !== false,
    evidenceTotal,
    evidenceWithFile,
    updatedDate: d.updatedAt,
    // Proxy for PRD Step 9 ("In Review - External Auditor"): fully-uploaded, active controls.
    // The backend has no 12-step workflow status field yet, so "audit-ready" is approximated
    // the same way Dashboard.jsx computes "Evidence Completed".
    auditReady: d.isActive !== false && evidenceTotal > 0 && evidenceWithFile === evidenceTotal,
  }
}

/**
 * External Auditor "Review Queue" (PRD MVP2 §5.1): controls at Step 9, filtered to
 * "audit-ready" evidence awaiting external acceptance/rejection.
 *
 * Accept/Reject are LOCAL ONLY: there is no backend workflow-transition endpoint yet
 * (12-step FSM isn't implemented), so decisions here don't persist past a page refresh.
 */
function normalizeMvp2ReviewItem(pc) {
  return {
    id: pc.id,
    projectId: pc.projectId,
    projectControlId: pc.id,
    controlId: pc.controlLibraryId,
    controlCode: pc.controlCode ?? null,
    title: pc.controlName ?? pc.controlDescription ?? "Untitled",
    familyId: pc.category ?? pc.framework,
    tscId: pc.currentStatus,
    isActive: !pc.isDisabled,
    updatedDate: pc.updatedAt,
    currentStatus: pc.currentStatus,
    isMvp2: true,
    auditReady: ["SUBMITTED", "DEPT_REVIEW", "INTERNAL_ACCEPTED", "EXTERNAL_REVIEW"].includes(
      String(pc.currentStatus || "").toUpperCase()
    ),
  }
}

export function ReviewQueueContent() {
  const userObj = useSelector((state) => state.auth?.user)
  const orgId = userObj?.organizationId ?? userObj?.organization?.id ?? userObj?.data?.organizationId

  const [items, setItems] = useState([])
  const [familyLookup, setFamilyLookup] = useState({})
  const [tscLookup, setTscLookup] = useState({})
  const [loading, setLoading] = useState(true)
  const [searchQuery, setSearchQuery] = useState("")
  const [page, setPage] = useState(1)
  const [showReviewed, setShowReviewed] = useState(false)
  const [decisions, setDecisions] = useState({}) // { [controlId]: "accepted" | "rejected" }
  const [itemForEvidence, setItemForEvidence] = useState(null)
  const [rejectModalItem, setRejectModalItem] = useState(null)
  const [rejectComment, setRejectComment] = useState("")
  const [submitting, setSubmitting] = useState(false)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  const loadReviewQueue = useCallback(async () => {
    setLoading(true)
    try {
      const [familiesRes, criteriaRes, projectsPage] = await Promise.all([
        getAllControlFamilies().catch(() => null),
        getAllCriteria().catch(() => null),
        orgId ? projectApi.getOrgProjects(orgId, { page: 0, size: 50 }).catch(() => null) : Promise.resolve(null),
      ])
      if (Array.isArray(familiesRes)) {
        setFamilyLookup(Object.fromEntries(familiesRes.map((f) => [f.controlFamilyId ?? f.id, f.name])))
      }
      if (Array.isArray(criteriaRes)) {
        setTscLookup(Object.fromEntries(criteriaRes.map((c) => [c.trustServicesCriteriaId ?? c.id, c.name])))
      }

      const projList = Array.isArray(projectsPage?.content) ? projectsPage.content : []
      if (projList.length > 0) {
        const controlPages = await Promise.all(
          projList.map((p) =>
            projectScopingApi.getProjectControls(p.id, { includeDisabled: false, size: 100 }).catch(() => null)
          )
        )
        const mvp2Items = controlPages
          .flatMap((pg) => (Array.isArray(pg?.content) ? pg.content : []))
          .map(normalizeMvp2ReviewItem)
          .filter((i) => i.auditReady)
        setItems(mvp2Items)
        return
      }

      const controlsRes = await getControls()
      const list = Array.isArray(controlsRes)
        ? controlsRes.map(normalizeReviewItem).filter((i) => i.auditReady)
        : []
      setItems(list)
    } catch (err) {
      console.error("Failed to load review queue", err)
    } finally {
      setLoading(false)
    }
  }, [orgId])

  useEffect(() => {
    loadReviewQueue()
  }, [loadReviewQueue])

  const metrics = useMemo(() => {
    const decided = Object.values(decisions)
    return {
      awaiting: items.filter((i) => !decisions[i.id]).length,
      accepted: decided.filter((d) => d === "accepted").length,
      rejected: decided.filter((d) => d === "rejected").length,
    }
  }, [items, decisions])

  const filteredItems = useMemo(() => {
    let list = items.filter((i) => (showReviewed ? true : !decisions[i.id]))
    if (searchQuery.trim()) {
      const q = searchQuery.trim().toLowerCase()
      list = list.filter((i) => (i.title || "").toLowerCase().includes(q) || (i.controlCode || "").toLowerCase().includes(q))
    }
    return list
  }, [items, decisions, showReviewed, searchQuery])

  const totalCount = filteredItems.length
  const totalPages = Math.max(1, Math.ceil(totalCount / PAGE_SIZE))
  const safePage = Math.min(Math.max(1, page), totalPages)

  useEffect(() => {
    if (page !== safePage) setPage(safePage)
  }, [safePage, page])

  const paginatedItems = useMemo(
    () => filteredItems.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE),
    [filteredItems, safePage]
  )

  const handleDecision = async (item, decision) => {
    if (!item.isMvp2) {
      setDecisions((prev) => ({ ...prev, [item.id]: decision }))
      setToastMessage(`"${item.controlCode ?? item.title}" marked ${decision}.`)
      setToastVisible(true)
      return
    }

    if (decision === "rejected") {
      setRejectModalItem(item)
      setRejectComment("")
      return
    }

    try {
      const status = String(item.currentStatus || "").toUpperCase()
      if (status === "INTERNAL_ACCEPTED" || status === "EXTERNAL_REVIEW") {
        await workflowApi.acceptExternalReview(item.projectId, item.projectControlId, "Finalized via Review Queue")
      } else {
        await workflowApi.acceptDeptReview(item.projectId, item.projectControlId, "Accepted via Review Queue")
      }
      setDecisions((prev) => ({ ...prev, [item.id]: "accepted" }))
      setToastMessage(`"${item.controlCode ?? item.title}" accepted!`)
      setToastVisible(true)
      await loadReviewQueue()
    } catch (err) {
      setToastMessage(err.response?.data?.error?.message ?? err.response?.data?.message ?? "Review action failed")
      setToastVisible(true)
    }
  }

  const handleConfirmReject = async () => {
    if (!rejectModalItem || !rejectComment.trim()) return
    setSubmitting(true)
    try {
      const status = String(rejectModalItem.currentStatus || "").toUpperCase()
      if (status === "INTERNAL_ACCEPTED" || status === "EXTERNAL_REVIEW") {
        await workflowApi.gapExternalReview(
          rejectModalItem.projectId,
          rejectModalItem.projectControlId,
          rejectComment.trim()
        )
      } else {
        await workflowApi.rejectDeptReview(
          rejectModalItem.projectId,
          rejectModalItem.projectControlId,
          rejectComment.trim()
        )
      }
      setDecisions((prev) => ({ ...prev, [rejectModalItem.id]: "rejected" }))
      setToastMessage(`"${rejectModalItem.controlCode ?? rejectModalItem.title}" sent back for remediation.`)
      setToastVisible(true)
      setRejectModalItem(null)
      setRejectComment("")
      await loadReviewQueue()
    } catch (err) {
      setToastMessage(err.response?.data?.error?.message ?? err.response?.data?.message ?? "Reject action failed")
      setToastVisible(true)
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="tsc-content controls-content review-queue-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Review Queue</h2>
          <p className="tsc-subtitle">
            Controls with fully-uploaded, audit-ready evidence &mdash; the External Auditor's Step 9
            checkpoint. Accept moves toward Finalized; Reject sends evidence back for remediation.
          </p>
        </div>
        <div className="tsc-header-actions">
          <Searchbar
            placeholder="Search by title or control code"
            value={searchQuery}
            onChange={(value) => {
              setSearchQuery(value)
              setPage(1)
            }}
            ariaLabel="Search Review Queue"
          />
          <label className="scoping-toggle-label">
            <input type="checkbox" checked={showReviewed} onChange={(e) => setShowReviewed(e.target.checked)} />{" "}
            Show reviewed
          </label>
        </div>
      </div>

      <div className="review-queue-metrics">
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Awaiting Review</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.awaiting}</span>
          </div>
        </div>
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Accepted</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.accepted}</span>
          </div>
          <div className="isms-dashboard__metric-sub review-queue-note">Local only, this session</div>
        </div>
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Rejected</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.rejected}</span>
          </div>
          <div className="isms-dashboard__metric-sub review-queue-note">Local only, this session</div>
        </div>
      </div>

      {loading ? (
        <div className="isms-content-placeholder">Loading review queue...</div>
      ) : paginatedItems.length === 0 ? (
        <div className="isms-content-placeholder">
          {searchQuery ? "No controls match your search." : "No audit-ready controls waiting for review."}
        </div>
      ) : (
        <>
          <div className="controls-table-wrap">
            <table className="controls-table">
              <thead>
                <tr>
                  <th className="controls-table-th-id">Control Code</th>
                  <th className="controls-table-th-title">Title</th>
                  <th className="controls-table-th-family">Control Family</th>
                  <th className="controls-table-th-tsc">Trust Service Criteria</th>
                  <th className="controls-table-th-date">Last Updated</th>
                  <th className="controls-table-th-status">Decision</th>
                  <th className="controls-table-th-actions">Actions</th>
                </tr>
              </thead>
              <tbody>
                {paginatedItems.map((item) => {
                  const familyLabel = (familyLookup[item.familyId] ?? item.familyId) || "—"
                  const tscLabel = (tscLookup[item.tscId] ?? item.tscId) || "—"
                  const decision = decisions[item.id]
                  return (
                    <tr key={item.id}>
                      <td className="controls-table-td-id">{item.controlCode ?? item.id}</td>
                      <td className="controls-table-td-title">{item.title}</td>
                      <td className="controls-table-td-family">
                        <span className="controls-table-badge controls-table-badge--family" title={familyLabel}>
                          {familyLabel}
                        </span>
                      </td>
                      <td className="controls-table-td-tsc">
                        <span className="controls-table-badge controls-table-badge--tsc" title={tscLabel}>
                          {tscLabel}
                        </span>
                      </td>
                      <td className="controls-table-td-date">
                        <DateDisplay value={item.updatedDate} />
                      </td>
                      <td className="controls-table-td-status">
                        {decision ? (
                          <span className={`review-queue-decision-badge review-queue-decision-badge--${decision}`}>
                            {decision === "accepted" ? "Accepted" : "Rejected"}
                          </span>
                        ) : (
                          <span className="review-queue-decision-badge">Pending</span>
                        )}
                      </td>
                      <td className="controls-table-td-actions">
                        <div className="review-queue-actions-row">
                          <Button variant="secondary" onClick={() => setItemForEvidence(item)}>
                            View Evidence
                          </Button>
                          <Button variant="primary" onClick={() => handleDecision(item, "accepted")}>
                            Accept
                          </Button>
                          <Button variant="danger" onClick={() => handleDecision(item, "rejected")}>
                            Reject
                          </Button>
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          <Pagination
            totalLabel="Controls Awaiting Review"
            totalCount={totalCount}
            page={safePage}
            totalPages={totalPages}
            onPageChange={setPage}
          />
        </>
      )}

      <ManageEvidenceDrawer
        open={!!itemForEvidence}
        onClose={() => setItemForEvidence(null)}
        controlId={itemForEvidence?.controlId ?? itemForEvidence?.id}
        controlCode={itemForEvidence?.controlCode}
        projectId={itemForEvidence?.projectId ?? null}
        projectControlId={itemForEvidence?.projectControlId ?? null}
      />

      <Modal
        open={!!rejectModalItem}
        onClose={() => setRejectModalItem(null)}
        title={`Remediation Feedback — ${rejectModalItem?.controlCode ?? ""}`}
        footer={
          <>
            <Button variant="ghost" onClick={() => setRejectModalItem(null)} disabled={submitting}>
              Cancel
            </Button>
            <Button variant="danger" onClick={handleConfirmReject} disabled={submitting || !rejectComment.trim()}>
              {submitting ? "Submitting..." : "Confirm Reject / Gap"}
            </Button>
          </>
        }
      >
        <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
          <p style={{ margin: 0, fontSize: "0.875rem", color: "#475569" }}>
            Provide a mandatory explanation of what evidence is missing or needs remediation.
          </p>
          <textarea
            rows={4}
            value={rejectComment}
            onChange={(e) => setRejectComment(e.target.value)}
            placeholder="Describe the remediation required..."
            style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
          />
        </div>
      </Modal>

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />
    </div>
  )
}

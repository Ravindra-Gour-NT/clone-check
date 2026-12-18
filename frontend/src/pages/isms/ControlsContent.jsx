import React, { useState, useMemo, useEffect, useCallback } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { AddControlModal } from "../../components/add-control-modal/AddControlModal.jsx"
import { ControlsTable } from "../../components/controls-table/ControlsTable.jsx"
import { DeleteConfirmationModal } from "../../components/delete-confirmation-modal/DeleteConfirmationModal.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { getControls, createControl, updateControl, deleteControl } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { getAllCriteria } from "../../service/trustCriteriaApi.js"
import { getAllPolicies } from "../../service/policyApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"
import { sortByCreatedAtDescending } from "../../utils/sortByCreatedAtDescending.js"

const DELETE_FORM_EMPTY = { reasonForDeletion: "" }
const PAGE_SIZE = 10
const EMPTY_CONTROLS = []

function normalizeControlFromApi(d) {
  return {
    id: d.id,
    controlCode: d.controlCode ?? null,
    title: d.controlStatement ?? "",
    description: d.controlDefinition ?? d.description ?? "",
    familyId: d.controlFamilyId,
    tscId: d.trustServicesCriteriaId,
    policyId: d.policyId ?? null,
    organizationId: d.organizationId ?? null,
    sourceControlId: d.sourceControlId ?? null,
    projectNames: Array.isArray(d.projectNames) ? d.projectNames : [],
    createdByUserId: d.createdByUserId ?? null,
    createdByOrganizationId: d.createdByOrganizationId ?? null,
    workflowStatus: d.status || "NOT_STARTED",
    isActive: d.isActive !== false,
    createdDate: d.createdAt,
    updatedDate: d.updatedAt,
    evidencePointCount: d.evidencePointCount ?? 0,
    evidencePointsWithFileCount: d.evidencePointsWithFileCount ?? 0,
  }
}

function getErrorMessage(err, fallback) {
  return (
    err?.response?.data?.error?.message ||
    err?.response?.data?.authorizationErrorResponse?.message ||
    err?.response?.data?.message ||
    err?.message ||
    fallback
  )
}

export function ControlsContent() {
  const claims = getAuthClaims()
  const currentOrgId = claims.organizationId
  const currentUserId = claims.userId
  const parsedOrgId = Number(currentOrgId)
  const hasOrgClaim = Number.isFinite(parsedOrgId) && parsedOrgId > 0

  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isOrgAdmin = hasAnyRole(claims, "ORG_ADMIN") && !isPortalAdmin
  const isDepartmentHead =
    hasAnyRole(claims, "DEPT_HEAD") &&
    !hasAnyRole(claims, "ORG_ADMIN", "ADMIN", "PORTAL_ADMIN")
  const canCreateCatalog = hasAnyRole(
    claims,
    "ADMIN",
    "PORTAL_ADMIN",
    "ORG_ADMIN",
    "DEPT_HEAD"
  )

  const [controlsList, setControlsList] = useState(EMPTY_CONTROLS)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState("")
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("all") // "all" | "active" | "inactive"
  const [familyFilter, setFamilyFilter] = useState("all")
  const [editingControl, setEditingControl] = useState(null)
  const [controlForEvidence, setControlForEvidence] = useState(null)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
  const [toastType, setToastType] = useState("success")
  const [deleteDrawerOpen, setDeleteDrawerOpen] = useState(false)
  const [itemToDelete, setItemToDelete] = useState(null)
  const [deleteForm, setDeleteForm] = useState(DELETE_FORM_EMPTY)
  const [deleteFormErrors, setDeleteFormErrors] = useState({})
  const [page, setPage] = useState(1)
  const [addModalOpen, setAddModalOpen] = useState(false)
  const [apiFamilies, setApiFamilies] = useState([])
  const [apiCriteria, setApiCriteria] = useState([])
  const [apiPolicies, setApiPolicies] = useState([])
  const [catalogOptionsLoading, setCatalogOptionsLoading] = useState(true)

  const showToast = useCallback((message, type = "success") => {
    setToastMessage(String(message))
    setToastType(type)
    setToastVisible(true)
  }, [])

  const fetchData = useCallback(
    async (isCancelled = () => false) => {
      setLoading(true)
      setLoadError("")
      setCatalogOptionsLoading(true)

      try {
        const controlsRes = await getControls()
        if (isCancelled()) return
        if (!Array.isArray(controlsRes)) {
          throw new Error("The controls response was not a list.")
        }
        const sorted = sortByCreatedAtDescending(controlsRes).map(normalizeControlFromApi)
        setControlsList(sorted)
        setLoading(false)
      } catch (error) {
        if (!isCancelled()) {
          console.error("Failed to load controls", error)
          setLoadError(getErrorMessage(error, "Failed to load controls."))
          setLoading(false)
          setCatalogOptionsLoading(false)
        }
        return
      }

      try {
        const catalogResults = await Promise.allSettled([
          getAllControlFamilies(),
          getAllCriteria(),
          getAllPolicies(),
        ])
        if (isCancelled()) return

        const failures = []
        const readList = (result, label) => {
          if (result.status === "rejected") {
            failures.push(`${label}: ${getErrorMessage(result.reason, "request failed")}`)
            return []
          }
          if (!Array.isArray(result.value)) {
            failures.push(`${label}: unexpected response format`)
            return []
          }
          return result.value
        }

        const familiesRes = readList(catalogResults[0], "Control Families")
        const criteriaRes = readList(catalogResults[1], "Trust Service Criteria")
        const policiesRes = readList(catalogResults[2], "Policies")

        setApiFamilies(
          familiesRes.map((f) => ({
            id: f.controlFamilyId ?? f.id,
            title: f.name,
            policyId: f.policyId ?? null,
          }))
        )
        setApiCriteria(
          criteriaRes.map((c) => ({
            id: c.trustServicesCriteriaId ?? c.id,
            title: c.name,
            policyId: c.policyId ?? null,
          }))
        )
        setApiPolicies(
          policiesRes.map((p) => ({
            id: p.policyId ?? p.id,
            name: p.name,
            organizationId: p.organizationId ?? null,
            createdByUserId: p.createdByUserId ?? null,
          }))
        )

        if (failures.length) {
          showToast(`Catalog options failed to load: ${failures.join("; ")}`, "error")
        }
      } catch (err) {
        if (!isCancelled()) {
          console.error("Failed to load control catalog options", err)
          showToast("Control catalog options could not be loaded.", "error")
        }
      } finally {
        if (!isCancelled()) setCatalogOptionsLoading(false)
      }
    },
    [showToast]
  )

  useEffect(() => {
    let cancelled = false
    fetchData(() => cancelled)
    return () => {
      cancelled = true
    }
  }, [fetchData])

  const policiesForModal = useMemo(
    () =>
      apiPolicies.map((policy) => {
        const sameOrganization =
          hasOrgClaim && Number(policy.organizationId) === parsedOrgId
        const canSelect =
          isPortalAdmin ||
          (hasOrgClaim &&
            (!policy.organizationId ||
              (sameOrganization &&
                (!isDepartmentHead ||
                  Number(policy.createdByUserId) === Number(currentUserId)))))
        return {
          ...policy,
          canSelect,
          labelSuffix:
            !isPortalAdmin && !policy.organizationId
              ? " (assigned Policy; read-only)"
              : "",
        }
      }),
    [apiPolicies, hasOrgClaim, parsedOrgId, currentUserId, isPortalAdmin, isDepartmentHead]
  )

  const familiesForModal = useMemo(
    () =>
      apiFamilies.map((family) => ({
        ...family,
        policyName: apiPolicies.find((policy) => String(policy.id) === String(family.policyId))?.name,
      })),
    [apiFamilies, apiPolicies]
  )

  const criteriaForModal = useMemo(
    () =>
      apiCriteria.map((criterion) => ({
        ...criterion,
        policyName: apiPolicies.find((policy) => String(policy.id) === String(criterion.policyId))?.name,
      })),
    [apiCriteria, apiPolicies]
  )

  const isOwnedByCurrentOrg = (control) => {
    if (!hasOrgClaim) return false
    const policy = apiPolicies.find((item) => String(item.id) === String(control.policyId))
    return (
      (control.organizationId != null && Number(control.organizationId) === parsedOrgId) ||
      (policy?.organizationId != null && Number(policy.organizationId) === parsedOrgId) ||
      (control.createdByOrganizationId != null &&
        Number(control.createdByOrganizationId) === parsedOrgId)
    )
  }

  // Edit: Portal Admin edits portal controls; Org Admin edits org-owned controls,
  // org override copies, and assigned portal controls (backend creates an org copy on save).
  const canEditControl = (control) => {
    if (isPortalAdmin) return true
    if (isDepartmentHead) {
      return Number(control.createdByUserId) === Number(currentUserId)
    }
    if (isOrgAdmin) {
      if (
        control.organizationId != null &&
        hasOrgClaim &&
        Number(control.organizationId) !== parsedOrgId
      ) {
        return false
      }
      return true
    }
    return false
  }

  // Delete execution permission: Org Admin can only soft-delete org-owned controls or org copies.
  const canDeleteControl = (control) => {
    if (isPortalAdmin) return true
    if (isDepartmentHead) {
      return Number(control.createdByUserId) === Number(currentUserId)
    }
    if (isOrgAdmin) {
      if (isOwnedByCurrentOrg(control)) return true
      return !hasOrgClaim && (control.organizationId != null || control.sourceControlId != null)
    }
    return false
  }

  // Menu visibility: keep Delete visible (disabled with tooltip) for Org Admin on global portal controls.
  const canShowDeleteControl = (control) => {
    if (isPortalAdmin) return true
    if (isOrgAdmin) return canEditControl(control)
    if (isDepartmentHead) return canDeleteControl(control)
    return false
  }

  // Manage Evidence: available to Portal Admin (catalog) and Org Admin (project-scoped).
  const canManageControlEvidence = (control) => {
    if (isPortalAdmin) return true
    if (isOrgAdmin || isDepartmentHead) return canEditControl(control)
    return false
  }

  const getDeleteDisabledReason = (control) => {
    if (isOrgAdmin && !canDeleteControl(control)) {
      return "Global portal controls cannot be deleted by an Organization Admin. Edit the control to customize it for your organization."
    }
    return "You do not have permission to delete this control."
  }

  const familyLookup = useMemo(
    () => Object.fromEntries(apiFamilies.map((f) => [f.id, f.title])),
    [apiFamilies]
  )

  const tscLookup = useMemo(
    () => Object.fromEntries(apiCriteria.map((c) => [c.id, c.title])),
    [apiCriteria]
  )

  const policyLookup = useMemo(
    () => Object.fromEntries(apiPolicies.map((policy) => [policy.id, policy.name])),
    [apiPolicies]
  )

  const summaryStats = useMemo(() => {
    let active = 0
    let inactive = 0
    controlsList.forEach((c) => {
      if (c.isActive) active += 1
      else inactive += 1
    })
    return { total: controlsList.length, active, inactive }
  }, [controlsList])

  const filteredControls = useMemo(() => {
    const q = searchQuery.trim().toLowerCase()
    return controlsList.filter((c) => {
      if (statusFilter === "active" && !c.isActive) return false
      if (statusFilter === "inactive" && c.isActive) return false
      if (familyFilter !== "all" && String(c.familyId) !== String(familyFilter)) return false
      if (!q) return true
      const familyName = familyLookup[c.familyId] ?? ""
      const tscName = tscLookup[c.tscId] ?? ""
      const policyName = policyLookup[c.policyId] ?? ""
      const projectsText = (c.projectNames || []).join(" ")
      return [
        c.controlCode,
        c.title,
        c.description,
        familyName,
        tscName,
        policyName,
        projectsText,
      ].some((field) => String(field || "").toLowerCase().includes(q))
    })
  }, [controlsList, searchQuery, statusFilter, familyFilter, familyLookup, tscLookup, policyLookup])

  const hasActiveFilters =
    searchQuery.trim().length > 0 || statusFilter !== "all" || familyFilter !== "all"

  useEffect(() => {
    setPage(1)
  }, [searchQuery, statusFilter, familyFilter])

  const totalCount = filteredControls.length
  const totalPages = Math.max(1, Math.ceil(totalCount / PAGE_SIZE))
  const safePage = Math.min(Math.max(1, page), totalPages)

  useEffect(() => {
    if (page !== safePage) setPage(safePage)
  }, [safePage, page])

  const paginatedControls = useMemo(
    () => filteredControls.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE),
    [filteredControls, safePage]
  )

  const clearFilters = () => {
    setSearchQuery("")
    setStatusFilter("all")
    setFamilyFilter("all")
  }

  const openAddModal = () => {
    setAddModalOpen(true)
  }

  const handleAddControlSubmit = async (payload) => {
    if (!canCreateCatalog) return
    try {
      const created = await createControl(payload)
      const normalized = normalizeControlFromApi(created)
      setControlsList((prev) => sortByCreatedAtDescending([...prev, normalized]))
      showToast("Control added successfully.", "success")
      setAddModalOpen(false)
    } catch (err) {
      showToast(getErrorMessage(err, "Failed to add control."), "error")
    }
  }

  const openEditDrawer = (control) => {
    if (!canEditControl(control)) return
    setEditingControl(control)
  }

  const openManageEvidenceDrawer = (row) => {
    setControlForEvidence(row)
  }

  const refreshControlsAfterEvidence = async () => {
    try {
      const list = await getControls()
      if (Array.isArray(list)) {
        setControlsList(sortByCreatedAtDescending(list).map(normalizeControlFromApi))
      }
    } catch (_) {
      // keep current list
    }
  }

  const handleEditControlSubmit = async (payload) => {
    if (!editingControl?.id || !canEditControl(editingControl)) return
    try {
      const updated = await updateControl(editingControl.id, payload)
      const normalized = normalizeControlFromApi(updated)
      setControlsList((prev) =>
        prev.map((c) =>
          c.id === editingControl.id
            ? {
                ...normalized,
                projectNames: Array.isArray(updated.projectNames)
                  ? updated.projectNames
                  : c.projectNames,
              }
            : c
        )
      )
      showToast("Control updated successfully.", "success")
      setEditingControl(null)
    } catch (err) {
      showToast(getErrorMessage(err, "Failed to update control."), "error")
    }
  }

  const openDeleteDrawer = (row) => {
    if (!canDeleteControl(row)) return
    setItemToDelete(row)
    setDeleteForm(DELETE_FORM_EMPTY)
    setDeleteFormErrors({})
    setDeleteDrawerOpen(true)
  }

  const closeDeleteDrawer = () => {
    setDeleteDrawerOpen(false)
    setItemToDelete(null)
    setDeleteForm(DELETE_FORM_EMPTY)
    setDeleteFormErrors({})
  }

  const handleDeleteFormChange = (field, value) => {
    setDeleteForm((prev) => ({ ...prev, [field]: value }))
    if (deleteFormErrors[field]) setDeleteFormErrors((prev) => ({ ...prev, [field]: null }))
  }

  const canConfirmDelete = (deleteForm.reasonForDeletion || "").trim().length > 0

  const handleConfirmDelete = async () => {
    if (!itemToDelete || !canDeleteControl(itemToDelete)) return
    const err = {}
    if (!(deleteForm.reasonForDeletion || "").trim()) err.reasonForDeletion = "Required for audit"
    setDeleteFormErrors(err)
    if (Object.keys(err).length > 0) return
    try {
      await deleteControl(itemToDelete.id, { reason: deleteForm.reasonForDeletion.trim() })
      setControlsList((prev) => prev.filter((c) => c.id !== itemToDelete.id))
      closeDeleteDrawer()
      showToast("Control deleted.", "success")
    } catch (e) {
      showToast(getErrorMessage(e, "Failed to delete control."), "error")
    }
  }

  const isDeleteDisabled = (control) => !canDeleteControl(control)

  return (
    <div className="tsc-content controls-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Controls</h2>
          <p className="tsc-subtitle">
            Manage control details, mappings, and supporting evidence.
          </p>
        </div>
        <div className="tsc-header-actions">
          {canCreateCatalog && (
            <Button
              variant="primary"
              onClick={openAddModal}
              disabled={catalogOptionsLoading}
              title={catalogOptionsLoading ? "Loading control catalog options..." : undefined}
            >
              + Add Control
            </Button>
          )}
        </div>
      </div>

      {!loading && !loadError && controlsList.length > 0 && (
        <div className="controls-summary-bar" aria-label="Controls summary">
          <div className="controls-summary-card">
            <span className="controls-summary-card__label">Total Controls</span>
            <span className="controls-summary-card__value">{summaryStats.total}</span>
          </div>
          <div className="controls-summary-card">
            <span className="controls-summary-card__label">Active</span>
            <span className="controls-summary-card__value controls-summary-card__value--active">
              {summaryStats.active}
            </span>
          </div>
          <div className="controls-summary-card">
            <span className="controls-summary-card__label">Inactive</span>
            <span className="controls-summary-card__value controls-summary-card__value--inactive">
              {summaryStats.inactive}
            </span>
          </div>
        </div>
      )}

      {!loading && !loadError && (
        <div className="controls-toolbar">
          <Searchbar
            placeholder="Search code, title, family, project…"
            value={searchQuery}
            onChange={setSearchQuery}
            aria-label="Search Controls"
          />
          <div className="controls-toolbar__filters">
            {apiFamilies.length > 0 && (
              <select
                className="controls-status-filter"
                value={familyFilter}
                onChange={(e) => setFamilyFilter(e.target.value)}
                aria-label="Filter by Control Family"
              >
                <option value="all">All families</option>
                {apiFamilies.map((family) => (
                  <option key={family.id} value={family.id}>
                    {family.title}
                  </option>
                ))}
              </select>
            )}
            <select
              className="controls-status-filter"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              aria-label="Filter by Status"
            >
              <option value="all">All statuses</option>
              <option value="active">Active</option>
              <option value="inactive">Inactive</option>
            </select>
            {hasActiveFilters && (
              <button
                type="button"
                className="controls-clear-btn"
                onClick={clearFilters}
              >
                Clear filters
              </button>
            )}
          </div>
        </div>
      )}

      {loading ? (
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading controls..." size="large" />
        </div>
      ) : loadError ? (
        <div className="controls-error-state" role="alert">
          <strong>Unable to load controls</strong>
          <p>{loadError}</p>
          <button
            type="button"
            className="controls-clear-btn"
            onClick={() => fetchData()}
          >
            Retry
          </button>
        </div>
      ) : filteredControls.length === 0 ? (
        <div className="controls-empty-state" role="status" aria-live="polite">
          <strong>
            {hasActiveFilters
              ? "No matching controls found"
              : "No controls available yet"}
          </strong>
          <p>
            {hasActiveFilters
              ? "Try adjusting your search query or clearing active filters."
              : "Controls will appear here once they are created or assigned."}
          </p>
        </div>
      ) : (
        <>
          <div className="controls-results-meta">
            <span>
              Showing{" "}
              <strong>
                {(safePage - 1) * PAGE_SIZE + 1}–{Math.min(safePage * PAGE_SIZE, totalCount)}
              </strong>{" "}
              of <strong>{totalCount}</strong> control{totalCount === 1 ? "" : "s"}
            </span>
          </div>

          <ControlsTable
            data={paginatedControls}
            familyLookup={familyLookup}
            tscLookup={tscLookup}
            policyLookup={policyLookup}
            onEdit={openEditDrawer}
            onManageEvidence={openManageEvidenceDrawer}
            onDelete={openDeleteDrawer}
            isDeleteDisabled={isDeleteDisabled}
            deleteDisabledReason={getDeleteDisabledReason}
            canManageRow={canEditControl}
            canEditRow={canEditControl}
            canDeleteRow={canShowDeleteControl}
            canManageEvidenceRow={canManageControlEvidence}
          />

          <Pagination
            totalLabel="Controls"
            totalCount={totalCount}
            page={safePage}
            totalPages={totalPages}
            onPageChange={setPage}
          />
        </>
      )}

      {canCreateCatalog && (
        <AddControlModal
          open={addModalOpen}
          onClose={() => setAddModalOpen(false)}
          mode="add"
          families={familiesForModal}
          criteria={criteriaForModal}
          policies={policiesForModal}
          allowIndependentMappings
          onSubmit={handleAddControlSubmit}
          useDrawer={true}
        />
      )}

      {editingControl && canEditControl(editingControl) && (
        <AddControlModal
          open={!!editingControl}
          onClose={() => setEditingControl(null)}
          mode="edit"
          controlId={editingControl?.id}
          families={familiesForModal}
          criteria={criteriaForModal}
          policies={policiesForModal}
          allowIndependentMappings
          onSubmit={handleEditControlSubmit}
          useDrawer={true}
        />
      )}

      <ManageEvidenceDrawer
        open={!!controlForEvidence}
        onClose={() => setControlForEvidence(null)}
        controlId={controlForEvidence?.id}
        controlCode={controlForEvidence?.controlCode}
        onEvidenceUpdated={refreshControlsAfterEvidence}
        projectScoped={isOrgAdmin}
      />

      <DeleteConfirmationModal
        open={deleteDrawerOpen}
        onClose={closeDeleteDrawer}
        title={itemToDelete ? `Delete "${itemToDelete.title}"?` : "Delete Control"}
        description={
          itemToDelete
            ? `Deleting "${itemToDelete.title}" will permanently remove this control. This action cannot be undone.`
            : ""
        }
        reason={deleteForm.reasonForDeletion}
        onReasonChange={(value) => handleDeleteFormChange("reasonForDeletion", value)}
        reasonError={deleteFormErrors.reasonForDeletion}
        reasonInputId="control-delete-reason"
        onConfirm={handleConfirmDelete}
        confirmDisabled={!canConfirmDelete}
      />

      <Toast
        message={toastMessage}
        visible={toastVisible}
        onClose={() => setToastVisible(false)}
        type={toastType}
      />
    </div>
  )
}
import React, { useState, useMemo, useEffect } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { AddControlModal } from "../../components/add-control-modal/AddControlModal.jsx"
import { ControlsTable } from "../../components/controls-table/ControlsTable.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { getControls, createControl, updateControl, deleteControl } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { getAllCriteria } from "../../service/trustCriteriaApi.js"
import { getAllPolicies } from "../../service/policyApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"

const DELETE_FORM_EMPTY = { confirmName: "", reasonForDeletion: "" }
const PAGE_SIZE = 10

function normalizeControlFromApi(d) {
  return {
    id: d.id,
    controlCode: d.controlCode ?? null,
    title: d.controlStatement,
    familyId: d.controlFamilyId,
    tscId: d.trustServicesCriteriaId,
    policyId: d.policyId ?? null,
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

const EMPTY_CONTROLS = []

export function ControlsContent() {
  const claims = getAuthClaims()
  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isDepartmentHead =
    hasAnyRole(claims, "DEPT_HEAD") &&
    !hasAnyRole(claims, "ORG_ADMIN", "ADMIN", "PORTAL_ADMIN")
  const canCreateCatalog = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")
  const [controlsList, setControlsList] = useState(EMPTY_CONTROLS)
  const [statusByRow, setStatusByRow] = useState({})
  const [loading, setLoading] = useState(true)
  const [searchQuery, setSearchQuery] = useState("")
  const [statusFilter, setStatusFilter] = useState("all") // "all" | "active" | "inactive"
  const [editingControl, setEditingControl] = useState(null)
  const [controlForEvidence, setControlForEvidence] = useState(null)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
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

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    async function loadCatalogOptions() {
      try {
        const catalogResults = await Promise.allSettled([
          getAllControlFamilies(),
          getAllCriteria(),
          getAllPolicies(),
        ])
        if (cancelled) return

        const failures = []
        const readList = (result, label) => {
          if (result.status === "rejected") {
            failures.push(`${label}: ${result.reason?.response?.data?.message || result.reason?.message || "request failed"}`)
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
        setApiFamilies(familiesRes.map((f) => ({
          id: f.controlFamilyId ?? f.id,
          title: f.name,
          policyId: f.policyId ?? null,
        })))
        setApiCriteria(criteriaRes.map((c) => ({
          id: c.trustServicesCriteriaId ?? c.id,
          title: c.name,
          policyId: c.policyId ?? null,
        })))
        setApiPolicies(policiesRes.map((p) => ({
          id: p.policyId ?? p.id,
          name: p.name,
          organizationId: p.organizationId ?? null,
          createdByUserId: p.createdByUserId ?? null,
        })))
        if (failures.length) {
          setToastMessage(`Catalog options failed to load: ${failures.join("; ")}`)
          setToastVisible(true)
        }
      } catch (err) {
        if (!cancelled) {
          console.error("Failed to load control catalog options", err)
          setToastMessage("Control catalog options could not be loaded.")
          setToastVisible(true)
        }
      } finally {
        if (!cancelled) setCatalogOptionsLoading(false)
      }
    }

    async function loadControls() {
      try {
        const controlsRes = await getControls()
        if (cancelled) return
        if (!Array.isArray(controlsRes)) {
          throw new Error("The controls response was not a list.")
        }
        const list = controlsRes.map(normalizeControlFromApi)
        setControlsList(list)
        setStatusByRow(Object.fromEntries(list.map((control) => [
          control.id,
          control.isActive,
        ])))
        setLoading(false)
        void loadCatalogOptions()
      } catch (error) {
        if (!cancelled) {
          console.error("Failed to load controls", error)
          setToastMessage(error?.message || "Failed to load controls.")
          setToastVisible(true)
          setLoading(false)
          setCatalogOptionsLoading(false)
        }
      }
    }

    loadControls()
    return () => { cancelled = true }
  }, [])

  const policiesForModal = apiPolicies.map((policy) => {
    const sameOrganization = Boolean(claims.organizationId) &&
      Number(policy.organizationId) === Number(claims.organizationId)
    const canSelect = isPortalAdmin ||
      (Boolean(claims.organizationId) &&
        (!policy.organizationId ||
          (sameOrganization &&
            (!isDepartmentHead ||
              Number(policy.createdByUserId) === Number(claims.userId)))))
    return {
      ...policy,
      canSelect,
      labelSuffix: !isPortalAdmin && !policy.organizationId
        ? " (assigned Policy; read-only)"
        : "",
    }
  })
  const familiesForModal = apiFamilies.map((family) => ({
    ...family,
    policyName: apiPolicies.find((policy) => String(policy.id) === String(family.policyId))?.name,
  }))
  const criteriaForModal = apiCriteria.map((criterion) => ({
    ...criterion,
    policyName: apiPolicies.find((policy) => String(policy.id) === String(criterion.policyId))?.name,
  }))

  const canManageControl = (control) => {
    if (isPortalAdmin) return true
    const policy = apiPolicies.find((item) => String(item.id) === String(control.policyId))
    if (isDepartmentHead) {
      return Number(control.createdByUserId) === Number(claims.userId)
    }
    return (Boolean(policy?.organizationId) &&
        Number(policy.organizationId) === Number(claims.organizationId) ||
      Boolean(claims.organizationId) &&
        Number(control.createdByOrganizationId) === Number(claims.organizationId))
  }

  const familyLookup = useMemo(() => {
    const fromApi = Object.fromEntries(apiFamilies.map((f) => [f.id, f.title]))
    return fromApi
  }, [apiFamilies])
  const tscLookup = useMemo(() => {
    const fromApi = Object.fromEntries(apiCriteria.map((c) => [c.id, c.title]))
    return fromApi
  }, [apiCriteria])

  const filteredControls = useMemo(() => {
    let list = controlsList
    if (searchQuery.trim()) {
      const q = searchQuery.trim().toLowerCase()
      list = list.filter((c) => (c.title || "").toLowerCase().includes(q))
    }
    if (statusFilter === "active") list = list.filter((c) => statusByRow[c.id] === true)
    if (statusFilter === "inactive") list = list.filter((c) => statusByRow[c.id] === false)
    return list
  }, [controlsList, searchQuery, statusFilter, statusByRow])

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

  const openAddModal = () => {
    setAddModalOpen(true)
  }

  const handleAddControlSubmit = async (payload) => {
    if (!canCreateCatalog) return
    try {
      const created = await createControl(payload)
      const normalized = normalizeControlFromApi(created)
      setControlsList((prev) => [...prev, normalized])
      setStatusByRow((prev) => ({ ...prev, [normalized.id]: normalized.isActive}))
      setToastMessage("Control added successfully.")
      setToastVisible(true)
      setAddModalOpen(false)
    } catch (err) {
      const msg = err.response?.data?.message ?? err.message ?? "Failed to add control"
      setToastMessage(String(msg))
      setToastVisible(true)
    }
  }

  const openEditDrawer = (control) => {
    if (!canManageControl(control)) return
    setEditingControl(control)
  }

  const openManageEvidenceDrawer = (row) => {
    setControlForEvidence(row)
  }

  const refreshControlsAfterEvidence = async () => {
    try {
      const list = await getControls()
      if (Array.isArray(list)) {
        setControlsList(list.map(normalizeControlFromApi))
        setStatusByRow((prev) => {
          const next = { ...prev }
          list.forEach((c) => {
            next[c.id] = c.isActive
          })
          return next
        })
      }
    } catch (_) {
      // keep current list
    }
  }

  const handleEditControlSubmit = async (payload) => {
    if (!editingControl?.id || !canManageControl(editingControl)) return
    try {
      const updated = await updateControl(editingControl.id, payload)
      const normalized = normalizeControlFromApi(updated)
      setControlsList((prev) =>
        prev.map((c) => (c.id === editingControl.id ? normalized : c))
      )
      setStatusByRow((prev) => ({ ...prev, [normalized.id]: normalized.isActive}))
      setToastMessage("Control updated successfully.")
      setEditingControl(null)
    } catch (err) {
      const msg = err.response?.data?.message ?? err.message ?? "Failed to update control"
      setToastMessage(String(msg))
    }
    setToastVisible(true)
  }

  const openDeleteDrawer = (row) => {
    if (!canManageControl(row)) return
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

  const confirmValue = itemToDelete ? (itemToDelete.controlCode ?? String(itemToDelete.id ?? "")) : ""
  const deleteVerificationMatch =
    itemToDelete && (deleteForm.confirmName.trim() === confirmValue.trim())
  const deleteReasonFilled = (deleteForm.reasonForDeletion || "").trim().length > 0
  const canConfirmDelete = deleteVerificationMatch && deleteReasonFilled

  const handleConfirmDelete = async () => {
    if (!itemToDelete || !canManageControl(itemToDelete)) return
    const err = {}
    if (!(deleteForm.reasonForDeletion || "").trim()) err.reasonForDeletion = "Required for audit"
    if (deleteForm.confirmName.trim() !== confirmValue.trim())
      err.confirmName = "Control ID must match exactly"
    setDeleteFormErrors(err)
    if (Object.keys(err).length > 0) return
    try {
      await deleteControl(itemToDelete.id, { reason: (deleteForm.reasonForDeletion || "").trim() })
      setControlsList((prev) => prev.filter((c) => c.id !== itemToDelete.id))
      setStatusByRow((prev) => {
        const next = { ...prev }
        delete next[itemToDelete.id]
        return next
      })
      closeDeleteDrawer()
      setToastMessage("Control deleted.")
    } catch (e) {
      setToastMessage(e.response?.data?.message ?? e.message ?? "Failed to delete control")
    }
    setToastVisible(true)
  }

  const isDeleteDisabled = (control) => !canManageControl(control)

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
          <Searchbar
            placeholder="Search by Title"
            value={searchQuery}
            onChange={setSearchQuery}
            aria-label="Search Controls"
          />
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
          {canCreateCatalog && (
            <Button
              variant="primary"
              onClick={openAddModal}
              disabled={catalogOptionsLoading}
              title={catalogOptionsLoading ? "Loading control catalog options..." : undefined}
            >
              Add Control
            </Button>
          )}
        </div>
      </div>

      {loading ? (
        <div className="isms-content-placeholder">
          <LoadingSpinner label="Loading controls..." size="large" />
        </div>
      ) : filteredControls.length === 0 ? (
        <div className="controls-empty-state" role="status" aria-live="polite">
          <strong>
            {searchQuery.trim() || statusFilter !== "all"
              ? "No matching controls found"
              : "No controls available yet"}
          </strong>
          <p>
            {searchQuery.trim() || statusFilter !== "all"
              ? "Try changing the search text or status filter."
              : "Controls will appear here when they are available."}
          </p>
        </div>
      ) : (
        <>
          <ControlsTable
            data={paginatedControls}
            familyLookup={familyLookup}
            tscLookup={tscLookup}
            onEdit={openEditDrawer}
            onManageEvidence={openManageEvidenceDrawer}
            onDelete={openDeleteDrawer}
            isDeleteDisabled={isDeleteDisabled}
            canManageRow={canManageControl}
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

      {editingControl && canManageControl(editingControl) && (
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
      />

      <Drawer
        open={deleteDrawerOpen}
        onClose={closeDeleteDrawer}
        title="Delete Control"
        variant="danger"
        footer={
          <>
            <Button variant="ghost" onClick={closeDeleteDrawer}>
              Cancel
            </Button>
            <Button variant="danger" onClick={handleConfirmDelete} disabled={!canConfirmDelete}>
              Delete
            </Button>
          </>
        }
      >
        {itemToDelete && (
          <>
            <div className="drawer-danger-alert" role="alert">
              Deleting this Control will remove it permanently. This action cannot be undone.
            </div>

            <div className="drawer-field-group-label">Type the Control ID to confirm</div>
            <div className="drawer-field">
              <input
                type="text"
                id="control-delete-confirm"
                className={`drawer-input ${deleteFormErrors.confirmName ? "drawer-field--error" : ""}`}
                value={deleteForm.confirmName}
                onChange={(e) => handleDeleteFormChange("confirmName", e.target.value)}
                placeholder={itemToDelete.controlCode ? `e.g. ${itemToDelete.controlCode}` : "Type the Control ID exactly"}
                aria-invalid={!!deleteFormErrors.confirmName}
                aria-describedby={deleteFormErrors.confirmName ? "control-delete-confirm-error" : undefined}
              />
              {deleteFormErrors.confirmName && (
                <span id="control-delete-confirm-error" className="drawer-field-error">
                  {deleteFormErrors.confirmName}
                </span>
              )}
            </div>

            <div className={`drawer-field ${deleteForm.reasonForDeletion ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="control-delete-reason">
                Reason for Deletion <span className="modal-required">*</span>
              </label>
              <textarea
                id="control-delete-reason"
                className={`drawer-input drawer-textarea ${deleteFormErrors.reasonForDeletion ? "drawer-field--error" : ""}`}
                value={deleteForm.reasonForDeletion}
                onChange={(e) => handleDeleteFormChange("reasonForDeletion", e.target.value)}
                placeholder=" "
                rows={3}
                aria-required="true"
                aria-invalid={!!deleteFormErrors.reasonForDeletion}
                aria-describedby={deleteFormErrors.reasonForDeletion ? "control-delete-reason-error" : undefined}
              />
              {deleteFormErrors.reasonForDeletion && (
                <span id="control-delete-reason-error" className="drawer-field-error">
                  {deleteFormErrors.reasonForDeletion}
                </span>
              )}
            </div>
          </>
        )}
      </Drawer>

      <Toast
        message={toastMessage}
        visible={toastVisible}
        onClose={() => setToastVisible(false)}
        type={toastMessage.startsWith("Catalog options failed to load:") ? "error" : "success"}
      />
    </div>
  )
}

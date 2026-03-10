import React, { useState, useMemo, useEffect } from "react"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/controls.css"
import { Button } from "../../components/button/Button.jsx"
import { AddControlModal } from "../../components/add-control-modal/AddControlModal.jsx"
import { ControlsTable } from "../../components/controls-table/ControlsTable.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { Pagination } from "../../components/pagination/Pagination.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import familiesRef from "../../data/families_ref.json"
import criteriaRef from "../../data/criteria_ref.json"
import policiesRef from "../../data/policies_ref.json"
import { getControls, createControl, updateControl, deleteControl } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { getAllCriteria } from "../../service/trustCriteriaApi.js"
import { getAllPolicies } from "../../service/policyApi.js"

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

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    async function load() {
      try {
        const [controlsRes, familiesRes, criteriaRes, policiesRes] = await Promise.all([
          getControls().catch(() => null),
          getAllControlFamilies().catch(() => null),
          getAllCriteria().catch(() => null),
          getAllPolicies().catch(() => null),
        ])
        if (cancelled) return
        if (Array.isArray(controlsRes)) {
          const list = controlsRes.map(normalizeControlFromApi)
          setControlsList(list)
          setStatusByRow(Object.fromEntries(list.map((c) => [c.id, c.isActive])))
        }
        if (Array.isArray(familiesRes)) {
          setApiFamilies(familiesRes.map((f) => ({ id: f.controlFamilyId ?? f.id, title: f.name })))
        }
        if (Array.isArray(criteriaRes)) {
          setApiCriteria(criteriaRes.map((c) => ({ id: c.trustServicesCriteriaId ?? c.id, title: c.name })))
        }
        if (Array.isArray(policiesRes)) {
          setApiPolicies(policiesRes.map((p) => ({ id: p.policyId ?? p.id, name: p.name })))
        }
      } catch (_) {
        // keep initial state
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    load()
    return () => { cancelled = true }
  }, [])

  const familiesForModal = apiFamilies.length > 0 ? apiFamilies : familiesRef.map((f) => ({ id: f.id, title: f.title }))
  const criteriaForModal = apiCriteria.length > 0 ? apiCriteria : criteriaRef.map((c) => ({ id: c.id, title: c.title }))
  const policiesForModal = apiPolicies.length > 0 ? apiPolicies : policiesRef.map((p) => ({ id: p.id, name: p.name }))

  const familyLookup = useMemo(() => {
    const fromApi = Object.fromEntries(apiFamilies.map((f) => [f.id, f.title]))
    if (Object.keys(fromApi).length) return fromApi
    return Object.fromEntries(familiesRef.map((f) => [f.id, f.title]))
  }, [apiFamilies])
  const tscLookup = useMemo(() => {
    const fromApi = Object.fromEntries(apiCriteria.map((c) => [c.id, c.title]))
    if (Object.keys(fromApi).length) return fromApi
    return Object.fromEntries(criteriaRef.map((c) => [c.id, c.title]))
  }, [apiCriteria])

  const filteredControls = useMemo(() => {
    let list = controlsList
    if (searchQuery.trim()) {
      const q = searchQuery.trim().toLowerCase()
      list = list.filter((c) => (c.title || "").toLowerCase().includes(q))
    }
    if (statusFilter === "active") list = list.filter((c) => statusByRow[c.id] !== false)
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
    if (!editingControl?.id) return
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
    if (!itemToDelete) return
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

  /** Delete is allowed for all controls; drawer requires confirmation and reason. */
  const isDeleteDisabled = () => false

  return (
    <div className="tsc-content controls-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Controls</h2>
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
          <Button variant="primary" onClick={openAddModal}>
            Add Control
          </Button>
        </div>
      </div>

      <ControlsTable
        data={paginatedControls}
        familyLookup={familyLookup}
        tscLookup={tscLookup}
        onEdit={openEditDrawer}
        onManageEvidence={openManageEvidenceDrawer}
        onDelete={openDeleteDrawer}
        isDeleteDisabled={isDeleteDisabled}
      />

      <Pagination
        totalLabel="Controls"
        totalCount={totalCount}
        page={safePage}
        totalPages={totalPages}
        onPageChange={setPage}
      />

      <AddControlModal
        open={addModalOpen}
        onClose={() => setAddModalOpen(false)}
        mode="add"
        families={familiesForModal}
        criteria={criteriaForModal}
        policies={policiesForModal}
        onSubmit={handleAddControlSubmit}
        useDrawer={true}
      />

      <AddControlModal
        open={!!editingControl}
        onClose={() => setEditingControl(null)}
        mode="edit"
        controlId={editingControl?.id}
        families={familiesForModal}
        criteria={criteriaForModal}
        policies={policiesForModal}
        onSubmit={handleEditControlSubmit}
        useDrawer={true}
      />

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

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />
    </div>
  )
}

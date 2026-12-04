import React, { useState, useEffect } from "react"
import "../../assets/css/custom-css/trust-services.css"
import { Button } from "../../components/button/Button.jsx"
import { CreateEntityDrawer } from "../../components/create-entity-drawer/CreateEntityDrawer.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Table } from "../../components/table/Table.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import { getAllPolicies } from "../../service/policyApi.js"
import {getAllCriteria, createCriteria,updateCriteria,deleteCriteria} from "../../service/trustCriteriaApi.js";
import { validateTitle, validateDescription } from "../../utils/validations.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"

const COLUMNS = [
  { id: "id", label: "TS Criteria ID" },
  { id: "title", label: "Title" },
  { id: "description", label: "Description" },
  { id: "mappedControlCount", label: "Mapped Controls", type: "link", linkHref: (row) => `/isms/controls?criteria=${row.id}` },
  {
    id: "status",
    label: "Status",
    renderCell: (_, row) => (
        <span
            className={`controls-table-status-label controls-table-status-label--${
                row.status ? "active" : "inactive"
            }`}
        >
      {row.status ? "Active" : "Inactive"}
    </span>
    )
  },
  { id: "createdDate", label: "Created Date", type: "date" },
  { id: "lastUpdated", label: "Last Updated Date", type: "date" },
  { id: "_action", label: "Action", type: "action" },
]

const EDIT_FORM_EMPTY = { title: "", description: "", status: true, reasonForEdit: "" }
const DELETE_FORM_EMPTY = { confirmName: "", reasonForDeletion: "" }

export function TrustServiceCriteriaContent() {
  const claims = getAuthClaims()
  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isDepartmentHead =
    hasAnyRole(claims, "DEPT_HEAD") &&
    !hasAnyRole(claims, "ORG_ADMIN", "ADMIN", "PORTAL_ADMIN")
  const canCreateCatalog = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")
  const [criteriaList, setCriteriaList] = useState([])
  const [policies, setPolicies] = useState([])
  const [policyId, setPolicyId] = useState("")

  useEffect(() => {
    async function init() {
      try {
        const [criteria, policyList] = await Promise.all([
          getAllCriteria(),
          getAllPolicies(),
        ])
        setCriteriaList(criteria.map((item) => ({
          id: item.id,
          title: item.name,
          description: item.description,
          mappedControlCount: item.mappedControlCount ?? 0,
          createdDate: item.createdAt,
          lastUpdated: item.updatedAt,
          status: item.status === "ACTIVE",
          policyId: item.policyId,
          createdBy: item.createdBy ?? null,
        })))
        const accessiblePolicies = policyList.map((policy) => ({
          id: policy.policyId ?? policy.id,
          name: policy.name,
          organizationId: policy.organizationId ?? null,
          createdByUserId: policy.createdByUserId ?? null,
        }))
        setPolicies(accessiblePolicies)
        const creatablePolicy = accessiblePolicies.find((policy) =>
          canCreateInPolicy(policy)
        )
        if (creatablePolicy) {
          setPolicyId(String(creatablePolicy.id))
        }
      } catch (e) {
        console.error(e)
        setToastMessage("Error loading data!")
        setToastVisible(true)
      }
    }
    init()
  }, [])

  const loadCriteria = async () => {
    const res = await getAllCriteria()
    const formatted = res.map((item) => ({
      id: item.id,
      title: item.name,
      description: item.description,
      mappedControlCount: item.mappedControlCount ?? 0,
      createdDate: item.createdAt,
      lastUpdated: item.updatedAt,
      status: item.status === "ACTIVE",
      policyId: item.policyId,
      createdBy: item.createdBy ?? null,
    }))

    setCriteriaList(formatted)
  }
  const [createDrawerOpen, setCreateDrawerOpen] = useState(false)
  const [editDrawerOpen, setEditDrawerOpen] = useState(false)
  const [editingCriteria, setEditingCriteria] = useState(null)
  const [editForm, setEditForm] = useState(EDIT_FORM_EMPTY)
  const [editFormErrors, setEditFormErrors] = useState({})
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  const [deleteDrawerOpen, setDeleteDrawerOpen] = useState(false)
  const [itemToDelete, setItemToDelete] = useState(null)
  const [deleteForm, setDeleteForm] = useState(DELETE_FORM_EMPTY)
  const [deleteFormErrors, setDeleteFormErrors] = useState({})

  const [searchQuery, setSearchQuery] = useState("")
  const filteredCriteria = searchQuery.trim()
    ? criteriaList.filter(
        (row) =>
          (row.title || "").toLowerCase().includes(searchQuery.trim().toLowerCase()) ||
          (row.description || "").toLowerCase().includes(searchQuery.trim().toLowerCase())
      )
    : criteriaList

  const openCreateDrawer = () => setCreateDrawerOpen(true)
  const closeCreateDrawer = () => setCreateDrawerOpen(false)

  const canManageCriteria = (row) => {
    if (isPortalAdmin) return true
    const policy = policies.find((item) => Number(item.id) === Number(row.policyId))
    if (isDepartmentHead) {
      return Number(row.createdBy) === Number(claims.userId) &&
        Boolean(policy)
    }
    if (!policy?.organizationId) return false
    return Number(policy.organizationId) === Number(claims.organizationId)
  }
  const canCreateInPolicy = (policy) =>
    isPortalAdmin ||
    (Boolean(claims.organizationId) &&
      (!policy.organizationId ||
        (Number(policy.organizationId) === Number(claims.organizationId) &&
          (!isDepartmentHead ||
            Number(policy.createdByUserId) === Number(claims.userId)))))
  const creatablePolicies = policies.filter((policy) =>
    canCreateInPolicy(policy)
  )

  const handleCreateCriteria = async ({ name, description }) => {
    if (!canCreateCatalog || !creatablePolicies.some((policy) => String(policy.id) === String(policyId))) return
    try {
      await createCriteria({
        policyId: Number(policyId),
        name,
        description
      })
      await loadCriteria()

      setToastMessage("Trust Service Criteria created successfully.")
      setToastVisible(true)
    } catch (err) {
      setToastMessage("Operation failed")
      setToastVisible(true)
    }
  }

  const openEditDrawer = (row) => {
    if (!canManageCriteria(row)) return
    setEditingCriteria(row)
    setEditForm({
      title: row.title,
      description: row.description ?? "",
      status: row.status,
      reasonForEdit: "",
    })
    setEditFormErrors({})
    setEditDrawerOpen(true)
  }

  const closeEditDrawer = () => {
    setEditDrawerOpen(false)
    setEditingCriteria(null)
    setEditForm(EDIT_FORM_EMPTY)
    setEditFormErrors({})
  }

  const handleEditFormChange = (field, value) => {
    setEditForm((prev) => ({ ...prev, [field]: value }))
    if (editFormErrors[field]) setEditFormErrors((prev) => ({ ...prev, [field]: null }))
  }

  const validateEditForm = () => {
    const err = {}
    const titleError = validateTitle(editForm.title)
    if (titleError) err.title = titleError

    const descError = validateDescription(editForm.description)
    if (descError) err.description = descError
    if (!(editForm.reasonForEdit ?? "").trim()) err.reasonForEdit = "Required for audit"
    setEditFormErrors(err)
    return Object.keys(err).length === 0
  }

  const handleSaveEdit = async () => {
    if (!validateEditForm() || !editingCriteria || !canManageCriteria(editingCriteria)) return

    try {
      const newStatus = editForm.status
      await updateCriteria(editingCriteria.id, {
        policyId: editingCriteria.policyId,
        name: editForm.title.trim(),
        description: editForm.description.trim(),
        status: newStatus ? "ACTIVE" : "INACTIVE",
        reason: editForm.reasonForEdit.trim()
      })

      setCriteriaList(prev =>
          prev.map(c =>
              c.id === editingCriteria.id
                  ? { ...c, title: editForm.title.trim(), description: editForm.description.trim(), status: newStatus }
                  : c
          )
      )
      closeEditDrawer()

      setToastMessage("Trust Service Criteria updated successfully.")
      setToastVisible(true)

    } catch (err) {
      setToastMessage("Operation failed")
      setToastVisible(true)
    }
  }

  const mappedCount = editingCriteria?.mappedControlCount ?? 0

  const openDeleteDrawer = (row) => {
    if (!canManageCriteria(row)) return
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

  const deleteVerificationMatch = itemToDelete && (deleteForm.confirmName.trim() === (itemToDelete.title || "").trim())
  const deleteReasonFilled = (deleteForm.reasonForDeletion || "").trim().length > 0
  const canConfirmDelete = deleteVerificationMatch && deleteReasonFilled

  const validateDeleteForm = () => {
    const err = {}
    if (!(deleteForm.reasonForDeletion || "").trim()) err.reasonForDeletion = "Required for audit"
    if (!deleteVerificationMatch && (deleteForm.confirmName || "").trim()) err.confirmName = "Title must match exactly"
    setDeleteFormErrors(err)
    return Object.keys(err).length === 0
  }

  const handleConfirmDelete = async () => {
    if (!validateDeleteForm() || !itemToDelete || !canManageCriteria(itemToDelete)) return

    try {

      await deleteCriteria(itemToDelete.id, deleteForm.reasonForDeletion)

      await loadCriteria()

      closeDeleteDrawer()

      setToastMessage("Trust Service Criteria deleted successfully.")
      setToastVisible(true)

    } catch (err) {
      const msg =
          err?.response?.data?.message ||
          err?.response?.data?.error ||
          err?.response?.data?.reason ||
          "Operation failed"

      setToastMessage(msg)
      setToastVisible(true)
    }
  }

  return (
    <div className="tsc-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Trust Services Criteria</h2>
        </div>
        <div className="tsc-header-actions">
          <Searchbar
            placeholder="Search Trust Service Criteria"
            value={searchQuery}
            onChange={setSearchQuery}
            aria-label="Search Trust Service Criteria"
          />
          {canCreateCatalog && (
            <>
              <label className="cw-field">
                <span>Policy for new criteria</span>
                <select
                  value={policyId}
                  onChange={(event) => setPolicyId(event.target.value)}
                  disabled={creatablePolicies.length === 0}
                >
                  {creatablePolicies.length === 0 && <option value="">Create an organization policy first</option>}
                  {creatablePolicies.map((policy) => (
                    <option key={policy.id} value={policy.id}>{policy.name}</option>
                  ))}
                </select>
              </label>
              <Button
                variant="primary"
                onClick={openCreateDrawer}
                disabled={!creatablePolicies.some((policy) => String(policy.id) === String(policyId))}
              >
                Add New Criteria
              </Button>
            </>
          )}
        </div>
      </div>

      <Table
        columns={COLUMNS}
        data={filteredCriteria}
        getRowId={(r) => r.id}
        totalLabel="Trust Service Criteria"
        renderActions={(row) => (
          canManageCriteria(row) ? (
            <>
              <Button variant="icon" icon={iconPencil} aria-label="Edit" onClick={() => openEditDrawer(row)} />
              <Button variant="icon" icon={iconTrash} aria-label="Delete" onClick={() => openDeleteDrawer(row)} />
            </>
          ) : null
        )}
      />
      {canCreateCatalog && (
        <CreateEntityDrawer
          open={createDrawerOpen}
          onClose={closeCreateDrawer}
          title="Create New Trust Service Criteria"
          submitButtonLabel="Create Trust Service Criteria"
          existingNames={criteriaList.map((r) => r.title)}
          onSubmit={handleCreateCriteria}
          nameLabel="Name"
          descriptionLabel="Description"
        />
      )}

      <Drawer
        open={editDrawerOpen && canManageCriteria(editingCriteria)}
        onClose={closeEditDrawer}
        title="Edit Trust Service Criteria"
        footer={
          <>
            <Button variant="ghost" onClick={closeEditDrawer}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleSaveEdit}>
              Save Changes
            </Button>
          </>
        }
      >
        {editingCriteria && (
          <>
            {mappedCount > 0 && (
              <div className="drawer-warning" role="alert">
                This Criteria is mapped to {mappedCount} Control{mappedCount !== 1 ? "s" : ""}. Renaming may affect audit reports.
              </div>
            )}

            <div className="drawer-field-group-label">TS Criteria ID</div>
            <div className="drawer-field" style={{ marginBottom: "var(--space-20)" }}>
              <input
                type="text"
                className="drawer-input drawer-field-readonly"
                value={editingCriteria.id}
                readOnly
                aria-readonly="true"
              />
            </div>

            <div className={`drawer-field ${editForm.title ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="tsc-edit-title">
                Title
              </label>
              <input
                type="text"
                id="tsc-edit-title"
                className={`drawer-input ${editFormErrors.title ? "drawer-field--error" : ""}`}
                value={editForm.title}
                onChange={(e) => handleEditFormChange("title", e.target.value.replace(/[^a-zA-Z0-9 ._-]/g, ""))}
                placeholder=" "
                maxLength={200}
                aria-invalid={!!editFormErrors.title}
                aria-describedby={editFormErrors.title ? "tsc-edit-title-error" : undefined}
              />
              {editFormErrors.title && (
                <span id="tsc-edit-title-error" className="drawer-field-error">
                  {editFormErrors.title}
                </span>
              )}
            </div>

            <div className={`drawer-field ${editForm.description ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="tsc-edit-description">
                Description
              </label>
              <textarea
                id="tsc-edit-description"
                className={`drawer-input drawer-textarea ${editFormErrors.description ? "drawer-field--error" : ""}`}
                value={editForm.description}
                onChange={(e) => handleEditFormChange("description", e.target.value.replace(/[^a-zA-Z0-9 .,:;()_\-\n]/g, ""))}
                placeholder=" "
                maxLength={1000}
                rows={3}
                aria-invalid={!!editFormErrors.description}
                aria-describedby={editFormErrors.description ? "tsc-edit-desc-error" : undefined}
              />
              {editFormErrors.description && (
                <span id="tsc-edit-desc-error" className="drawer-field-error">
                  {editFormErrors.description}
                </span>
              )}
            </div>

            <div className="drawer-field-group-label">Status</div>
            <div className="drawer-status-row">
              <span
                className={`drawer-status-badge ${editForm.status ? "drawer-status-badge--active" : "drawer-status-badge--inactive"}`}
                aria-hidden
              >
                {editForm.status ? "Active" : "Inactive"}
              </span>
              <Toggle
                checked={editForm.status}
                onChange={(active) => handleEditFormChange("status", active)}
                variant="primary"
              />
            </div>

            <div className={`drawer-field ${editForm.reasonForEdit ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="tsc-edit-reason">
                Reason for Edit <span className="modal-required">*</span>
              </label>
              <textarea
                id="tsc-edit-reason"
                className={`drawer-input drawer-textarea ${editFormErrors.reasonForEdit ? "drawer-field--error" : ""}`}
                value={editForm.reasonForEdit}
                onChange={(e) => handleEditFormChange("reasonForEdit", e.target.value)}
                placeholder=" "
                rows={3}
                aria-required="true"
                aria-invalid={!!editFormErrors.reasonForEdit}
                aria-describedby={editFormErrors.reasonForEdit ? "tsc-edit-reason-error" : undefined}
              />
              {editFormErrors.reasonForEdit && (
                <span id="tsc-edit-reason-error" className="drawer-field-error">
                  {editFormErrors.reasonForEdit}
                </span>
              )}
            </div>
          </>
        )}
      </Drawer>

      <Drawer
        open={deleteDrawerOpen && canManageCriteria(itemToDelete)}
        onClose={closeDeleteDrawer}
        title="Delete Trust Service Criteria"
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
              {itemToDelete.mappedControlCount != null && itemToDelete.mappedControlCount > 0
                ? `Deleting this Criteria will unmap ${itemToDelete.mappedControlCount} Control${itemToDelete.mappedControlCount !== 1 ? "s" : ""}.`
                : "Deleting this Criteria will remove it permanently."}
            </div>

            <div className="drawer-field-group-label">Type TSC title to confirm</div>
            <div className="drawer-field">
              <input
                type="text"
                id="tsc-delete-confirm"
                className={`drawer-input ${deleteFormErrors.confirmName ? "drawer-field--error" : ""}`}
                value={deleteForm.confirmName}
                onChange={(e) => handleDeleteFormChange("confirmName", e.target.value)}
                placeholder="Type the title exactly"
                aria-invalid={!!deleteFormErrors.confirmName}
                aria-describedby={deleteFormErrors.confirmName ? "tsc-delete-confirm-error" : undefined}
              />
              {deleteFormErrors.confirmName && (
                <span id="tsc-delete-confirm-error" className="drawer-field-error">
                  {deleteFormErrors.confirmName}
                </span>
              )}
            </div>

            <div className={`drawer-field ${deleteForm.reasonForDeletion ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="tsc-delete-reason">
                Reason for Deletion <span className="modal-required">*</span>
              </label>
              <textarea
                id="tsc-delete-reason"
                className={`drawer-input drawer-textarea ${deleteFormErrors.reasonForDeletion ? "drawer-field--error" : ""}`}
                value={deleteForm.reasonForDeletion}
                onChange={(e) => handleDeleteFormChange("reasonForDeletion", e.target.value)}
                placeholder=" "
                rows={3}
                aria-required="true"
                aria-invalid={!!deleteFormErrors.reasonForDeletion}
                aria-describedby={deleteFormErrors.reasonForDeletion ? "tsc-delete-reason-error" : undefined}
              />
              {deleteFormErrors.reasonForDeletion && (
                <span id="tsc-delete-reason-error" className="drawer-field-error">
                  {deleteFormErrors.reasonForDeletion}
                </span>
              )}
            </div>
          </>
        )}
      </Drawer>

      <Toast
        visible={toastVisible}
        message={toastMessage}
        onClose={() => setToastVisible(false)}
        duration={3000}
      />
    </div>
  )
}

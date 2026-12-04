import React, {useEffect, useState } from "react"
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
import {
  getAllControlFamilies,
  createControlFamily,
  updateControlFamily,
  deleteControlFamily,
} from "../../service/ControlFamilyApi.js"
import {validateDescription, validateTitle} from "../../utils/validations.js"
import { getAllPolicies } from "../../service/policyApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"

const COLUMNS = [
  { id: "id", label: "ID" },
  { id: "title", label: "Family" },
  { id: "description", label: "Description" },
  { id: "mappedControlCount", label: "Mapped Controls", type: "link", linkHref: (row) => `/isms/controls?family=${row.id}` },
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

export function ControlFamiliesContent() {
  const claims = getAuthClaims()
  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isDepartmentHead =
    hasAnyRole(claims, "DEPT_HEAD") &&
    !hasAnyRole(claims, "ORG_ADMIN", "ADMIN", "PORTAL_ADMIN")
  const canCreateCatalog = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")
  const [familiesList, setFamiliesList] = useState([])
  const [policies, setPolicies] = useState([])
  const [policyId, setPolicyId] = useState("")
  const [createDrawerOpen, setCreateDrawerOpen] = useState(false)
  const [editDrawerOpen, setEditDrawerOpen] = useState(false)
  const [editingFamily, setEditingFamily] = useState(null)
  const [editForm, setEditForm] = useState(EDIT_FORM_EMPTY)
  const [editFormErrors, setEditFormErrors] = useState({})
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  const [deleteDrawerOpen, setDeleteDrawerOpen] = useState(false)
  const [itemToDelete, setItemToDelete] = useState(null)
  const [deleteForm, setDeleteForm] = useState(DELETE_FORM_EMPTY)
  const [deleteFormErrors, setDeleteFormErrors] = useState({})

  const [searchQuery, setSearchQuery] = useState("")
  const filteredFamilies = searchQuery.trim()
    ? familiesList.filter(
        (row) =>
          (row.title || "").toLowerCase().includes(searchQuery.trim().toLowerCase()) ||
          (row.description || "").toLowerCase().includes(searchQuery.trim().toLowerCase())
      )
    : familiesList

  const openCreateDrawer = () => setCreateDrawerOpen(true)
  const closeCreateDrawer = () => setCreateDrawerOpen(false)

  useEffect(() => {
    const fetchData = async () => {
      try {
        const [familyList, policyList] = await Promise.all([
          getAllControlFamilies(),
          getAllPolicies(),
        ])
        setFamiliesList(familyList.map((family) => ({
          id: family.controlFamilyId,
          title: family.name,
          description: family.description,
          mappedControlCount: family.mappedControlCount ?? 0,
          status: family.status === "ACTIVE",
          createdDate: family.createdAt,
          lastUpdated: family.updatedAt,
          policyId: family.policyId,
          createdBy: family.createdBy ?? null,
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
        if (creatablePolicy) setPolicyId(String(creatablePolicy.id))
      } catch (e) {
        console.error(e);
        setToastMessage("Error loading families!");
        setToastVisible(true);
      }
    };

    fetchData();
  }, []);

  const loadFamilies = async () => {
    const res = await getAllControlFamilies()

    const mapped = res.map(f => ({
      id: f.controlFamilyId,
      title: f.name,
      description: f.description,
      mappedControlCount: f.mappedControlCount ?? 0,
      status: f.status === "ACTIVE",
      createdDate: f.createdAt,
      lastUpdated: f.updatedAt,
      policyId: f.policyId,
      createdBy: f.createdBy ?? null,
    }))

    setFamiliesList(mapped)
  }

  const handleCreateFamily = async ({ name, description }) => {
    if (!canCreateCatalog || !creatablePolicies.some((policy) => String(policy.id) === String(policyId))) return
    try {
      await createControlFamily({
        policyId: Number(policyId),
        name,
        description,
      })
      await loadFamilies()
      setToastMessage("Control family created successfully.")
    } catch (error) {
      setToastMessage(error?.response?.data?.message || "Could not create control family.")
    }
    setToastVisible(true)
  }

  const canManageFamily = (row) => {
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

  const openEditDrawer = (row) => {
    if (!canManageFamily(row)) return
    setEditingFamily(row)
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
    setEditingFamily(null)
    setEditForm(EDIT_FORM_EMPTY)
    setEditFormErrors({})
  }

  const handleEditFormChange = (field, value) => {
    setEditForm((prev) => ({ ...prev, [field]: value }))
    if (editFormErrors[field]) setEditFormErrors((prev) => ({ ...prev, [field]: null }))
  }

  const validateEditForm = () => {
    const err = {}
    const titleTrim = (editForm.title || "").trim()
    const titleError = validateTitle(editForm.title)
    if (titleError) err.title = titleError
    else {
      const otherRows = familiesList.filter((r) => r.id !== editingFamily?.id)
      const isDuplicate = otherRows.some((r) => (r.title || "").trim().toLowerCase() === titleTrim.toLowerCase())
      if (isDuplicate) err.title = "Family name must be unique"
    }
    const descError = validateDescription(editForm.description)
    if (descError) err.description = descError
    if (!(editForm.reasonForEdit ?? "").trim()) err.reasonForEdit = "Required for audit"
    setEditFormErrors(err)
    return Object.keys(err).length === 0
  }

  const handleSaveEdit = async () => {
    if (!validateEditForm() || !editingFamily || !canManageFamily(editingFamily)) return
    try{
      const newStatus = editForm.status
      await updateControlFamily(editingFamily.id, {
        policyId: editingFamily.policyId,
        name: editForm.title.trim(),
        description: editForm.description.trim(),
        status: newStatus ? "ACTIVE" : "INACTIVE",
        reason: editForm.reasonForEdit
      })
      setFamiliesList(prev =>
          prev.map(f =>
              f.id === editingFamily.id
                  ? { ...f, title: editForm.title.trim(), description: editForm.description.trim(), status: newStatus }
                  : f
          )
      )
      closeEditDrawer()
      setToastMessage("Control family updated successfully.")
      setToastVisible(true)
      }
    catch {
      setToastMessage("Operation failed")
      setToastVisible(true)
    }
  }

  const mappedCount = editingFamily?.mappedControlCount ?? 0

  const openDeleteDrawer = (row) => {
    if (!canManageFamily(row)) return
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
    if (!deleteVerificationMatch && (deleteForm.confirmName || "").trim()) err.confirmName = "Name must match exactly"
    setDeleteFormErrors(err)
    return Object.keys(err).length === 0
  }

  const handleConfirmDelete = async () => {
    if (!canConfirmDelete || !itemToDelete || !canManageFamily(itemToDelete)) return
    if (!validateDeleteForm()) return
    try {
      await deleteControlFamily(itemToDelete.id, deleteForm.reasonForDeletion)
      await loadFamilies()
      closeDeleteDrawer()
      setToastMessage("Control family deleted successfully.")
    } catch(err){
      setToastMessage(err?.response?.data?.message || "Cannot delete family with assigned controls")
    }
    setToastVisible(true)
  }

  return (
    <div className="tsc-content">
      <div className="tsc-header-row">
        <div>
          <h2 className="tsc-title">Control Families</h2>
        </div>
        <div className="tsc-header-actions">
          <Searchbar
            placeholder="Search Control Families"
            value={searchQuery}
            onChange={setSearchQuery}
            aria-label="Search Control Families"
          />
          {canCreateCatalog && (
            <>
              <label className="cw-field">
                <span>Policy for new family</span>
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
                Add New Control Family
              </Button>
            </>
          )}
        </div>
      </div>

      <Table
        columns={COLUMNS}
        data={filteredFamilies}
        getRowId={(r) => r.id}
        totalLabel="Control Families"
        renderActions={(row) => (
          canManageFamily(row) ? (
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
          title="Create New Control Family"
          submitButtonLabel="Create Control Family"
          existingNames={familiesList.map((r) => r.title)}
          onSubmit={handleCreateFamily}
          nameLabel="Name"
          descriptionLabel="Description"
        />
      )}

      <Drawer
        open={editDrawerOpen && canManageFamily(editingFamily)}
        onClose={closeEditDrawer}
        title="Edit Control Family"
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
        {editingFamily && (
          <>
            {mappedCount > 0 && (
              <div className="drawer-warning" role="alert">
                This Family is mapped to {mappedCount} Control{mappedCount !== 1 ? "s" : ""}. Renaming may affect audit reports.
              </div>
            )}

            <div className="drawer-field-group-label">Control ID</div>
            <div className="drawer-field" style={{ marginBottom: "var(--space-20)" }}>
              <input
                type="text"
                className="drawer-input drawer-field-readonly"
                value={editingFamily.id}
                readOnly
                aria-readonly="true"
              />
            </div>

            <div className={`drawer-field ${editForm.title ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="edit-family-name">
                Family Name
              </label>
              <input
                type="text"
                id="edit-family-name"
                className={`drawer-input ${editFormErrors.title ? "drawer-field--error" : ""}`}
                value={editForm.title}
                onChange={(e) => handleEditFormChange("title", e.target.value.replace(/[^a-zA-Z0-9 .,:;()_\-\n]/g, ""))}
                placeholder=" "
                aria-invalid={!!editFormErrors.title}
                aria-describedby={editFormErrors.title ? "edit-title-error" : undefined}
              />
              {editFormErrors.title && (
                <span id="edit-title-error" className="drawer-field-error">
                  {editFormErrors.title}
                </span>
              )}
            </div>

            <div className={`drawer-field ${editForm.description ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="edit-description">
                Description
              </label>
              <textarea
                id="edit-description"
                className={`drawer-input drawer-textarea ${editFormErrors.description ? "drawer-field--error" : ""}`}
                value={editForm.description}
                onChange={(e) => handleEditFormChange("description", e.target.value)}
                placeholder=" "
                rows={3}
                maxLength={1000}
                aria-invalid={!!editFormErrors.description}
                aria-describedby={editFormErrors.description ? "edit-desc-error" : undefined}
              />
              {editFormErrors.description && (
                <span id="edit-desc-error" className="drawer-field-error">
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
              <label className="drawer-field-label" htmlFor="edit-reason">
                Reason for Edit <span className="modal-required">*</span>
              </label>
              <textarea
                id="edit-reason"
                className={`drawer-input drawer-textarea ${editFormErrors.reasonForEdit ? "drawer-field--error" : ""}`}
                value={editForm.reasonForEdit}
                onChange={(e) => handleEditFormChange("reasonForEdit", e.target.value)}
                placeholder=" "
                rows={3}
                aria-required="true"
                aria-invalid={!!editFormErrors.reasonForEdit}
                aria-describedby={editFormErrors.reasonForEdit ? "edit-reason-error" : undefined}
              />
              {editFormErrors.reasonForEdit && (
                <span id="edit-reason-error" className="drawer-field-error">
                  {editFormErrors.reasonForEdit}
                </span>
              )}
            </div>
          </>
        )}
      </Drawer>

      <Drawer
        open={deleteDrawerOpen && canManageFamily(itemToDelete)}
        onClose={closeDeleteDrawer}
        title="Delete Control Family"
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
                ? `Deleting this Family will unmap ${itemToDelete.mappedControlCount} Control${itemToDelete.mappedControlCount !== 1 ? "s" : ""}.`
                : "Deleting this Family will remove it permanently."}
            </div>

            <div className="drawer-field-group-label">Type the family name to confirm</div>
            <div className="drawer-field">
              <input
                type="text"
                id="cf-delete-confirm"
                className={`drawer-input ${deleteFormErrors.confirmName ? "drawer-field--error" : ""}`}
                value={deleteForm.confirmName}
                onChange={(e) => handleDeleteFormChange("confirmName", e.target.value)}
                placeholder="Type the family name exactly"
                aria-invalid={!!deleteFormErrors.confirmName}
                aria-describedby={deleteFormErrors.confirmName ? "cf-delete-confirm-error" : undefined}
              />
              {deleteFormErrors.confirmName && (
                <span id="cf-delete-confirm-error" className="drawer-field-error">
                  {deleteFormErrors.confirmName}
                </span>
              )}
            </div>

            <div className={`drawer-field ${deleteForm.reasonForDeletion ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="cf-delete-reason">
                Reason for Deletion <span className="modal-required">*</span>
              </label>
              <textarea
                id="cf-delete-reason"
                className={`drawer-input drawer-textarea ${deleteFormErrors.reasonForDeletion ? "drawer-field--error" : ""}`}
                value={deleteForm.reasonForDeletion}
                onChange={(e) => handleDeleteFormChange("reasonForDeletion", e.target.value)}
                placeholder=" "
                rows={3}
                aria-required="true"
                aria-invalid={!!deleteFormErrors.reasonForDeletion}
                aria-describedby={deleteFormErrors.reasonForDeletion ? "cf-delete-reason-error" : undefined}
              />
              {deleteFormErrors.reasonForDeletion && (
                <span id="cf-delete-reason-error" className="drawer-field-error">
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

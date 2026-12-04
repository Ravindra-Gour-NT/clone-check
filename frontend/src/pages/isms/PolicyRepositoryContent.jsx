import React, {useMemo, useState, useEffect } from "react"
import { Link } from "react-router-dom"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/policy-repository.css"
import { Button } from "../../components/button/Button.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { CreatePolicyDrawer } from "../../components/create-policy-drawer/CreatePolicyDrawer.jsx"
import { EditPolicyDrawer } from "../../components/edit-policy-drawer/EditPolicyDrawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { DateDisplay } from "../../components/date-display/DateDisplay.jsx"
import iconDocument from "../../assets/icons/document.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import {
    getAllPolicies,
    createPolicy,
    updatePolicy,
    togglePolicyStatus,
    deletePolicy,
    downloadPolicyFile,
    uploadPolicyFile
} from "../../service/policyApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"

export function PolicyRepositoryContent() {
  const dialog = useDialog()
  const claims = getAuthClaims()
  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isDepartmentHead =
    hasAnyRole(claims, "DEPT_HEAD") &&
    !hasAnyRole(claims, "ORG_ADMIN", "ADMIN", "PORTAL_ADMIN")
  const canCreateCatalog = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")
  const [policiesList, setPoliciesList] = useState([])
  const [searchQuery, setSearchQuery] = useState("")
  const [createDrawerOpen, setCreateDrawerOpen] = useState(false)
  const [editDrawerOpen, setEditDrawerOpen] = useState(false)
  const [editingPolicy, setEditingPolicy] = useState(null)
  const [deleteDrawerOpen, setDeleteDrawerOpen] = useState(false)
  const [policyToDelete, setPolicyToDelete] = useState(null)
  const [deleteForm, setDeleteForm] = useState({ confirmName: "", reasonForDeletion: "" })
  const [deleteFormErrors, setDeleteFormErrors] = useState({})
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

    const filteredPolicies = useMemo(() => {
        if (!searchQuery.trim()) return policiesList

        const q = searchQuery.trim().toLowerCase()

        return policiesList.filter(
            (p) =>
                (p.name || "").toLowerCase().includes(q) ||
                (p.description || "").toLowerCase().includes(q)
        )
    }, [policiesList, searchQuery])

  const openCreateDrawer = () => setCreateDrawerOpen(true)
  const closeCreateDrawer = () => setCreateDrawerOpen(false)

    useEffect(() => {
        const fetchPolicies = async () => {
            try {
                await loadPolicies();
            } catch (e) {
                console.error(e);
                setToastMessage("Error loading Policies!");
                setToastVisible(true);
            }
        };

        fetchPolicies();
    }, []);

    const loadPolicies = async () => {
      try {
          const policies = await getAllPolicies()
          const formatted = policies.map((p) => ({
              id: p.policyId ?? p.id,
              organizationId: p.organizationId ?? null,
              createdByUserId: p.createdByUserId ?? null,
              name: p.name,
              description: p.description,
              version:p.version ?? "v1.0",
              status: p.status,
              createdAt: p.createdAt,
              updatedAt: p.updatedAt,
              mappedControlCount: p.mappedControlCount ?? 0,
              filePath: p.filePath
          }))
          setPoliciesList(formatted)
      } catch {
          setToastMessage("Failed to load policies")
          setToastVisible(true)
      }
    }

  const handleCreatePolicy = async ({ name, description,version,file }) => {
      if (!canCreateCatalog) return
      try {
          const createdPolicy = await createPolicy({
              name,
              version: version || "v1.0",
              description
          })
          if(file){
              await uploadPolicyFile(createdPolicy.policyId,file)
          }

          await loadPolicies()
          setToastMessage("Policy created successfully.")
          setToastVisible(true)
      } catch (err) {
          setToastMessage("Operation failed")
          setToastVisible(true)
      }
  }

  const isPolicyActive = (policy) => policy.status === "ACTIVE"

  const handlePolicyDownload = async (policy) => {
    if (!policy.filePath) {
      await dialog.alert({
        title: "Document unavailable",
        message: "No document uploaded for this policy",
      })
      return
    }

    try {
      await downloadPolicyFile(policy.id)
    } catch (error) {
      console.error("Policy file download failed", error)
      const responseMessage =
        typeof error?.response?.data === "string"
          ? error.response.data
          : error?.response?.data?.message
      await dialog.alert({
        title: "Download failed",
        message:
          (typeof responseMessage === "string" && responseMessage) ||
          error?.message ||
          "Unable to download the policy document.",
      })
    }
  }

  const isDeleteDisabled = (policy) =>
    isPolicyActive(policy) && (policy.mappedControlCount ?? 0) > 0

  const openEditDrawer = (policy) => {
    if (!canManagePolicy(policy)) return
    setEditingPolicy(policy)
    setEditDrawerOpen(true)
  }
  const closeEditDrawer = () => {
    setEditDrawerOpen(false)
    setEditingPolicy(null)
  }

  const openDeleteDrawer = (policy) => {
    if (!canManagePolicy(policy)) return
    setPolicyToDelete(policy)
    setDeleteForm({ confirmName: "", reasonForDeletion: "" })
    setDeleteFormErrors({})
    setDeleteDrawerOpen(true)
  }

  const closeDeleteDrawer = () => {
    setDeleteDrawerOpen(false)
    setPolicyToDelete(null)
    setDeleteForm({ confirmName: "", reasonForDeletion: "" })
    setDeleteFormErrors({})
  }

  const handleDeleteFormChange = (field, value) => {
    setDeleteForm((prev) => ({ ...prev, [field]: value }))
    if (deleteFormErrors[field]) setDeleteFormErrors((prev) => ({ ...prev, [field]: null }))
  }

  const deleteVerificationMatch =
    policyToDelete && (deleteForm.confirmName.trim() === (policyToDelete.name || "").trim())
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
    if (!validateDeleteForm() || !policyToDelete || !canManagePolicy(policyToDelete)) return
    try {
      await deletePolicy(policyToDelete.id, deleteForm.reasonForDeletion?.trim() || "")
      await loadPolicies()
      closeDeleteDrawer()
      setToastMessage("Policy deleted successfully.")
      setToastVisible(true)
    } catch (err) {
      console.error(err)
      const message =
        err?.response?.data?.message ||
        err?.response?.data ||
        "Delete failed"
      setToastMessage(message)
      setToastVisible(true)
    }
  }

  // patch version
    const incrementVersion = (version) => {
        if (!version) return "v1.0"

        const clean = version.replace(/^v/, "")
        const parts = clean.split(".")

        if (parts.length === 2) {
            return `v${parts[0]}.${parts[1]}.1`
        }

        if (parts.length === 3) {
            parts[2] = parseInt(parts[2]) + 1
            return `v${parts.join(".")}`
        }
        return "v1.0"
    }

  const handleEditPolicy = async (updated) => {
    if (!editingPolicy || !canManagePolicy(editingPolicy)) return
      try {
        // version handling on each update or edit
          const newVersion = incrementVersion(editingPolicy.version)

          await updatePolicy(editingPolicy.id, {
              name: updated.name,
              version: newVersion,
              description: updated.description,
              status: updated.status ? "ACTIVE" : "INACTIVE"
          })
          await loadPolicies()
          setToastMessage("Policy updated successfully.")
          setToastVisible(true)
          closeEditDrawer()
      } catch (err) {
          setToastMessage("Operation failed")
          setToastVisible(true)
      }
  }
  const canManagePolicy = (policy) => {
    if (isPortalAdmin) return true
    if (!policy?.organizationId) return false
    return !isDepartmentHead ||
      Number(policy.createdByUserId) === Number(claims.userId)
  }

  return (
    <div className="tsc-content policy-repository">
      <div className="policy-repository-header">
        <div>
          <h2 className="tsc-title">Policy Repository</h2>
        </div>
        <div className="tsc-header-actions">
          <Searchbar
            placeholder="Search Policies"
            value={searchQuery}
            onChange={setSearchQuery}
            aria-label="Search Policies"
          />
          {canCreateCatalog && (
            <Button variant="primary" onClick={openCreateDrawer}>
              Add New Policy
            </Button>
          )}
        </div>
      </div>

      {canCreateCatalog && (
        <CreatePolicyDrawer
          open={createDrawerOpen}
          onClose={closeCreateDrawer}
          existingNames={policiesList.map((p) => p.name)}
          onSubmit={handleCreatePolicy}
        />
      )}

      {editingPolicy && canManagePolicy(editingPolicy) && (
        <EditPolicyDrawer
          open={editDrawerOpen}
          onClose={closeEditDrawer}
          policy={editingPolicy}
          existingNames={policiesList.map((p) => p.name)}
          onSubmit={handleEditPolicy}
        />
      )}

      <Drawer
        open={deleteDrawerOpen && canManagePolicy(policyToDelete)}
        onClose={closeDeleteDrawer}
        title="Delete Policy"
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
        {policyToDelete && (
          <>
            <div className="drawer-danger-alert" role="alert">
              {(policyToDelete.mappedControlCount ?? 0) > 0
                ? `This policy is Active and mapped to ${policyToDelete.mappedControlCount} Control${policyToDelete.mappedControlCount !== 1 ? "s" : ""}. Deleting will unmap it from ${policyToDelete.mappedControlCount !== 1 ? "controls" : "control"}.`
                : "Deleting this policy will remove it permanently."}
            </div>

            <div className="drawer-field-group-label">Type policy title to confirm</div>
            <div className="drawer-field">
              <input
                type="text"
                id="policy-delete-confirm"
                className={`drawer-input ${deleteFormErrors.confirmName ? "drawer-field--error" : ""}`}
                value={deleteForm.confirmName}
                onChange={(e) => handleDeleteFormChange("confirmName", e.target.value)}
                placeholder="Type the policy name exactly"
                aria-invalid={!!deleteFormErrors.confirmName}
                aria-describedby={deleteFormErrors.confirmName ? "policy-delete-confirm-error" : undefined}
              />
              {deleteFormErrors.confirmName && (
                <span id="policy-delete-confirm-error" className="drawer-field-error">
                  {deleteFormErrors.confirmName}
                </span>
              )}
            </div>

            <div className={`drawer-field ${deleteForm.reasonForDeletion ? "drawer-field--float" : ""}`}>
              <label className="drawer-field-label" htmlFor="policy-delete-reason">
                Reason for Deletion <span className="modal-required">*</span>
              </label>
              <textarea
                id="policy-delete-reason"
                className={`drawer-input drawer-textarea ${deleteFormErrors.reasonForDeletion ? "drawer-field--error" : ""}`}
                value={deleteForm.reasonForDeletion}
                onChange={(e) => handleDeleteFormChange("reasonForDeletion", e.target.value)}
                placeholder=" "
                rows={3}
                aria-required="true"
                aria-invalid={!!deleteFormErrors.reasonForDeletion}
                aria-describedby={deleteFormErrors.reasonForDeletion ? "policy-delete-reason-error" : undefined}
              />
              {deleteFormErrors.reasonForDeletion && (
                <span id="policy-delete-reason-error" className="drawer-field-error">
                  {deleteFormErrors.reasonForDeletion}
                </span>
              )}
            </div>
          </>
        )}
      </Drawer>

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />

      <div className="policy-repository-grid">
        {filteredPolicies.map((policy) => (
          <article key={policy.id} className="policy-card">
            <div className="policy-card-header">
                <img
                    src={iconDocument}
                    className="policy-card-icon"
                    onClick={() => handlePolicyDownload(policy)}
                    style={{ cursor: "pointer" }}
                    alt={"Doc"}
                />
                <h3 className="policy-card-title">{policy.name}</h3>
            </div>
            <p className="policy-card-description">{policy.description}</p>
            <p className="policy-card-date">
              {policy.createdAt ? (
                <DateDisplay value={policy.createdAt} prefix="Uploaded: " />
              ) : policy.updatedAt ? (
                <DateDisplay value={policy.updatedAt} prefix="Last updated: " />
              ) : (
                "—"
              )}
            </p>
            <div className="policy-card-mapped">
              <Link
                to={`/isms/controls?policy=${policy.id}`}
                className="policy-card-mapped-link"
              >
                Mapped Controls: {policy.mappedControlCount ?? 0}
              </Link>
            </div>
            <div className="policy-card-footer">
              <div className="policy-card-status">
                <span
                  className={`policy-card-status-label ${isPolicyActive(policy) ? "policy-card-status-label--active" : "policy-card-status-label--inactive"}`}
                >
                  {isPolicyActive(policy) ? "Active" : "Inactive"}
                </span>
              </div>
              <div className="policy-card-actions">
                {canManagePolicy(policy) && (
                  <>
                    <Button
                      variant="icon"
                      icon={iconPencil}
                      aria-label="Edit Policy"
                      onClick={() => openEditDrawer(policy)}
                    />
                    <Button
                      variant="icon"
                      icon={iconTrash}
                      aria-label="Delete Policy"
                      onClick={() => openDeleteDrawer(policy)}
                      title={isDeleteDisabled(policy) ? "Cannot delete: policy is Active and mapped to controls." : "Delete policy"}
                    />
                  </>
                )}
              </div>
            </div>
          </article>
        ))}
      </div>
    </div>
  )
}

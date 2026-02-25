import React, { useState } from "react"
import { Link } from "react-router-dom"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/policy-repository.css"
import { Button } from "../../components/button/Button.jsx"
import { CreatePolicyDrawer } from "../../components/create-policy-drawer/CreatePolicyDrawer.jsx"
import { EditPolicyDrawer } from "../../components/edit-policy-drawer/EditPolicyDrawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import { formatDate } from "../../utility/formatDate.js"
import iconDocument from "../../assets/icons/document.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import iconTrash from "../../assets/icons/trash.svg"
import initialPolicies from "../../data/policies.json"

export function PolicyRepositoryContent() {
  const [policiesList, setPoliciesList] = useState(initialPolicies)
  const [searchQuery, setSearchQuery] = useState("")
  const [createDrawerOpen, setCreateDrawerOpen] = useState(false)
  const [editDrawerOpen, setEditDrawerOpen] = useState(false)
  const [editingPolicy, setEditingPolicy] = useState(null)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")

  const filteredPolicies = searchQuery.trim()
    ? policiesList.filter(
        (p) =>
          (p.name || "").toLowerCase().includes(searchQuery.trim().toLowerCase()) ||
          (p.description || "").toLowerCase().includes(searchQuery.trim().toLowerCase())
      )
    : policiesList

  const openCreateDrawer = () => setCreateDrawerOpen(true)
  const closeCreateDrawer = () => setCreateDrawerOpen(false)

  const handleCreatePolicy = ({ name, description, status }) => {
    const now = formatDate(new Date())
    const nums = policiesList
      .map((p) => {
        const m = String(p.id).match(/^P(\d+)$/i)
        return m ? parseInt(m[1], 10) : 0
      })
      .filter((n) => n > 0)
    const nextNum = nums.length ? Math.max(...nums) + 1 : 1
    const nextId = `P${nextNum}`
    const newPolicy = {
      id: nextId,
      name,
      description,
      status: status ? "Active" : "Inactive",
      uploadedDate: now,
      mappedControlCount: 0,
    }
    setPoliciesList((prev) => [...prev, newPolicy])
    setToastMessage("Policy created successfully.")
    setToastVisible(true)
  }

  const getDateLabel = (policy) => {
    if (policy.uploadedDate) return `Uploaded: ${policy.uploadedDate}`
    if (policy.lastUpdated) return `Last Updated: ${policy.lastUpdated}`
    return ""
  }

  const isPolicyActive = (policy) =>
    policy.status === "Active" || policy.status === "Required"

  const setPolicyStatus = (id, active) => {
    setPoliciesList((prev) =>
      prev.map((p) => (p.id === id ? { ...p, status: active ? "Active" : "Inactive" } : p))
    )
  }

  const isDeleteDisabled = (policy) =>
    isPolicyActive(policy) && (policy.mappedControlCount ?? 0) > 0

  const openEditDrawer = (policy) => {
    setEditingPolicy(policy)
    setEditDrawerOpen(true)
  }
  const closeEditDrawer = () => {
    setEditDrawerOpen(false)
    setEditingPolicy(null)
  }

  const handleEditPolicy = (updated) => {
    if (!editingPolicy) return
    setPoliciesList((prev) =>
      prev.map((p) =>
        p.id === editingPolicy.id
          ? {
              ...p,
              name: updated.name,
              description: updated.description,
              status: updated.status ? "Active" : "Inactive",
              lastUpdated: formatDate(new Date()),
            }
          : p
      )
    )
    setToastMessage("Policy updated successfully.")
    setToastVisible(true)
    closeEditDrawer()
  }

  return (
    <div className="tsc-content policy-repository">
      <div className="policy-repository-header">
        <div>
          <h2 className="tsc-title">Policy Repository</h2>
        </div>
        <div className="tsc-header-actions">
          <Searchbar
            placeholder="Search policies"
            value={searchQuery}
            onChange={setSearchQuery}
            aria-label="Search policies"
          />
          <Button variant="primary" onClick={openCreateDrawer}>
            Add New Policy
          </Button>
        </div>
      </div>

      <CreatePolicyDrawer
        open={createDrawerOpen}
        onClose={closeCreateDrawer}
        existingNames={policiesList.map((p) => p.name)}
        onSubmit={handleCreatePolicy}
      />

      <EditPolicyDrawer
        open={editDrawerOpen}
        onClose={closeEditDrawer}
        policy={editingPolicy}
        existingNames={policiesList.map((p) => p.name)}
        onSubmit={handleEditPolicy}
      />

      <Toast message={toastMessage} visible={toastVisible} onClose={() => setToastVisible(false)} />

      <div className="policy-repository-grid">
        {filteredPolicies.map((policy) => (
          <article key={policy.id} className="policy-card">
            <div className="policy-card-header">
              <img src={iconDocument} alt="" className="policy-card-icon" aria-hidden="true" />
              <h3 className="policy-card-title">{policy.name}</h3>
            </div>
            <p className="policy-card-description">{policy.description}</p>
            <p className="policy-card-date">{getDateLabel(policy)}</p>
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
                <Toggle
                  checked={isPolicyActive(policy)}
                  onChange={(active) => setPolicyStatus(policy.id, active)}
                  variant="primary"
                  aria-label={isPolicyActive(policy) ? "Set policy inactive" : "Set policy active"}
                />
              </div>
              <div className="policy-card-actions">
                <Button
                  variant="icon"
                  icon={iconPencil}
                  aria-label="Edit policy"
                  onClick={() => openEditDrawer(policy)}
                />
                <Button
                  variant="icon"
                  icon={iconTrash}
                  aria-label="Delete policy"
                  onClick={() => {}}
                  disabled={isDeleteDisabled(policy)}
                  title={isDeleteDisabled(policy) ? "Cannot delete: policy is Active and mapped to controls." : undefined}
                />
              </div>
            </div>
          </article>
        ))}
      </div>
    </div>
  )
}

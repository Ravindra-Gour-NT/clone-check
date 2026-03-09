import React, { useState, useEffect } from "react"
import { Link } from "react-router-dom"
import "../../assets/css/custom-css/trust-services.css"
import "../../assets/css/custom-css/policy-repository.css"
import { Button } from "../../components/button/Button.jsx"
import { CreatePolicyDrawer } from "../../components/create-policy-drawer/CreatePolicyDrawer.jsx"
import { EditPolicyDrawer } from "../../components/edit-policy-drawer/EditPolicyDrawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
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

export function PolicyRepositoryContent() {
  const [policiesList, setPoliciesList] = useState([])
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
              id: p.policyId,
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
    const setPolicyStatus = async (id, active) => {
        try {
            await togglePolicyStatus(id, active ? "ACTIVE" : "INACTIVE")
            await loadPolicies()
        } catch (err) {
            setToastMessage("Operation failed")
            setToastVisible(true)
        }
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
    if (!editingPolicy) return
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
    const deletePolicyHandler = async (id) => {
        try {
            await deletePolicy(id)
            await loadPolicies()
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
                <img
                    src={iconDocument}
                    className="policy-card-icon"
                    onClick={() => {
                        if (!policy.filePath) {
                            alert("No document uploaded for this policy")
                            return
                        }
                        downloadPolicyFile(policy.id)
                    }}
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
                <Toggle
                  checked={isPolicyActive(policy)}
                  onChange={(active) => setPolicyStatus(policy.id, active)}
                  variant="primary"
                  aria-label={isPolicyActive(policy) ? "Set policy INACTIVE" : "Set policy ACTIVE"}
                />
              </div>
              <div className="policy-card-actions">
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
                  onClick={() => deletePolicyHandler(policy.id)}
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

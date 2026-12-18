
// import React, { useCallback, useEffect, useMemo, useState } from "react"
// import { useSelector } from "react-redux"
// import { Button } from "../../components/button/Button.jsx"
// import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
// import { useDialog } from "../../components/dialog/DialogProvider.jsx"
// import { Drawer } from "../../components/drawer/Drawer.jsx"
// import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
// import { Table } from "../../components/table/Table.jsx"
// import { Toast } from "../../components/toast/Toast.jsx"
// import { Toggle } from "../../components/toggle/Toggle.jsx"
// import iconEye from "../../assets/icons/eye.svg"
// import iconPencil from "../../assets/icons/pencil.svg"
// import {
//   createDepartment,
//   getDepartments,
//   getDepartmentById,
//   getApiErrorMessage,
//   renameDepartment,
//   updateDepartmentStatus,
// } from "../../service/departmentApi.js"
// import { sortByCreatedAtDescending } from "../../utils/sortByCreatedAtDescending.js"
// import "./departments-content.css"

// const EMPTY_FORM = { name: "" }

// function normalizeRole(roleValue) {
//   if (typeof roleValue === "string") {
//     return roleValue.trim().toUpperCase().replace(/^ROLE_/, "")
//   }

//   return String(
//     roleValue?.roleName ??
//     roleValue?.name ??
//     roleValue?.authority ??
//     ""
//   ).trim().toUpperCase().replace(/^ROLE_/, "")
// }

// function StatusPill({ active }) {
//   const label =
//     active === null || active === undefined
//       ? "Global default"
//       : active
//         ? "Active"
//         : "Inactive"

//   const className =
//     active === null || active === undefined
//       ? "dept-status dept-status--global"
//       : `dept-status ${
//           active
//             ? "dept-status--active"
//             : "dept-status--inactive"
//         }`

//   return <span className={className}>{label}</span>
// }

// function Field({
//   label,
//   value,
//   onChange,
//   error,
//   placeholder = "",
//   maxLength = 255,
// }) {
//   return (
//     <label className="departments-field">
//       <span>{label}</span>

//       <input
//         value={value}
//         onChange={(event) => onChange(event.target.value)}
//         placeholder={placeholder}
//         maxLength={maxLength}
//       />

//       {error ? (
//         <small className="departments-field-error">
//           {error}
//         </small>
//       ) : null}
//     </label>
//   )
// }

// export function DepartmentsContent() {
//   const dialog = useDialog()
//   const { role, userObj } = useSelector(
//     (state) => state.user || {}
//   )

//   const currentRole = normalizeRole(
//     role ?? userObj?.role ?? userObj?.data?.role
//   )

//   const isPortalAdmin = [
//     "ADMIN",
//     "PORTAL_ADMIN",
//   ].includes(currentRole)

//   const isOrgAdmin = currentRole === "ORG_ADMIN"

//   const [departments, setDepartments] = useState([])
//   const [loading, setLoading] = useState(true)
//   const [saving, setSaving] = useState(false)

//   const [search, setSearch] = useState("")
//   const [filter, setFilter] = useState("ALL")

//   const [formOpen, setFormOpen] = useState(false)
//   const [detailsOpen, setDetailsOpen] = useState(false)

//   const [editingId, setEditingId] = useState(null)
//   const [selected, setSelected] = useState(null)

//   const [form, setForm] = useState(EMPTY_FORM)

//   const [formError, setFormError] = useState("")
//   const [fieldError, setFieldError] = useState("")
//   const [pageError, setPageError] = useState("")
//   const [toast, setToast] = useState("")

//   const showToast = useCallback((message) => {
//     setToast(message)
//   }, [])

//   const loadDepartments = useCallback(
//     async ({ showLoading = true } = {}) => {
//       if (showLoading) {
//         setLoading(true)
//       }

//       setPageError("")

//       try {
//         const result = await getDepartments()
//         setDepartments(sortByCreatedAtDescending(result))
//       } catch (error) {
//         setPageError(
//           getApiErrorMessage(
//             error,
//             "Unable to load departments."
//           )
//         )
//       } finally {
//         if (showLoading) {
//           setLoading(false)
//         }
//       }
//     },
//     []
//   )

//   useEffect(() => {
//     loadDepartments()
//   }, [loadDepartments])

//   const rows = useMemo(() => {
//     return departments
//       .map((department) => ({
//         ...department,
//         scopeLabel: department.global
//           ? "Global catalog"
//           : "This organization",
//         headUserName:
//           department.headUserName || "Not assigned",
//         status: department.active,
//       }))
//       .filter((department) => {
//         const query = search.trim().toLowerCase()

//         const matchesSearch =
//           !query ||
//           [
//             department.name,
//             department.scopeLabel,
//             department.headUserName,
//           ].some((value) =>
//             String(value || "")
//               .toLowerCase()
//               .includes(query)
//           )

//         const matchesFilter =
//           filter === "ALL" ||
//           (
//             filter === "ACTIVE" &&
//             department.active !== false
//           ) ||
//           (
//             filter === "INACTIVE" &&
//             department.active === false
//           )

//         return matchesSearch && matchesFilter
//       })
//   }, [departments, search, filter])

//   const counts = useMemo(() => ({
//     total: departments.length,

//     active: departments.filter(
//       (item) => item.active !== false
//     ).length,

//     inactive: departments.filter(
//       (item) => item.active === false
//     ).length,
//   }), [departments])

//   const openCreate = () => {
//     setEditingId(null)
//     setForm(EMPTY_FORM)
//     setFormError("")
//     setFieldError("")
//     setFormOpen(true)
//   }

//   const openEdit = async (row) => {
//     setFormError("")
//     setFieldError("")

//     try {
//       const department = await getDepartmentById(row.id)

//       setEditingId(row.id)

//       setForm({
//         name: department?.name || row.name || "",
//       })

//       setFormOpen(true)
//     } catch (error) {
//       setPageError(
//         getApiErrorMessage(
//           error,
//           "Unable to load department details."
//         )
//       )
//     }
//   }

//   const openDetails = async (row) => {
//     try {
//       const department = await getDepartmentById(row.id)

//       setSelected(department)
//       setDetailsOpen(true)
//     } catch (error) {
//       setPageError(
//         getApiErrorMessage(
//           error,
//           "Unable to load department details."
//         )
//       )
//     }
//   }

//   const handleSave = async () => {
//     const name = form.name.trim()

//     if (!name) {
//       setFieldError("Department name is required.")
//       return
//     }

//     setFieldError("")
//     setFormError("")
//     setSaving(true)

//     try {
//       if (editingId) {
//         await renameDepartment(editingId, { name })

//         showToast("Department renamed successfully.")
//       } else {
//         await createDepartment({ name })

//         showToast(
//           isPortalAdmin
//             ? "Global department created and made available to existing organizations."
//             : "Department created successfully for your organization."
//         )
//       }

//       setFormOpen(false)
//       setForm(EMPTY_FORM)

//       await loadDepartments({ showLoading: false })
//     } catch (error) {
//       setFormError(
//         getApiErrorMessage(
//           error,
//           "Unable to save department."
//         )
//       )
//     } finally {
//       setSaving(false)
//     }
//   }

//   const handleStatusChange = async (row, isActive) => {
//     const action = isActive
//       ? "activate"
//       : "deactivate"

//     const confirmed = await dialog.confirm({
//       title: "Confirm department status change",
//       message: `Are you sure you want to ${action} ${row.name}?`,
//     })
//     if (!confirmed) {
//       return
//     }

//     try {
//       await updateDepartmentStatus(row.id, isActive)

//       showToast(
//         `Department ${
//           isActive ? "activated" : "deactivated"
//         }.`
//       )

//       await loadDepartments({ showLoading: false })
//     } catch (error) {
//       setPageError(
//         getApiErrorMessage(
//           error,
//           "Unable to update department status."
//         )
//       )
//     }
//   }

//   const columns = [
//     { id: "name", label: "Department" },
//     { id: "scopeLabel", label: "Availability" },
//     { id: "headUserName", label: "Department head" },
//     {
//       id: "status",
//       label: "Status",
//       renderCell: (_, row) => {
//         if (!isOrgAdmin || row.active == null) {
//           return <StatusPill active={row.active} />
//         }

//         return (
//           <div className="departments-status-control">
//             <Toggle
//               checked={row.active}
//               onChange={(active) =>
//                 handleStatusChange(row, active)
//               }
//               ariaLabel={`${row.active ? "Deactivate" : "Activate"} ${row.name}`}
//             />
//             <span className={row.active ? "departments-status-label is-active" : "departments-status-label"}>
//               {row.active ? "Active" : "Inactive"}
//             </span>
//           </div>
//         )
//       },
//     },
//     {
//       id: "_actions",
//       label: "Actions",
//       type: "action",
//     },
//   ]

//   const summaryCards = [
//     {
//       key: "ALL",
//       label: "Total departments",
//       value: counts.total,
//     },
//     {
//       key: "ACTIVE",
//       label: "Active / available",
//       value: counts.active,
//     },
//     {
//       key: "INACTIVE",
//       label: "Inactive",
//       value: counts.inactive,
//     },
//   ]

//   if (!isPortalAdmin && !isOrgAdmin) {
//     return (
//       <div className="departments-content">
//         <div
//           className="departments-error"
//           role="alert"
//         >
//           You don't have permission to manage departments.
//         </div>
//       </div>
//     )
//   }

//   return (
//     <div className="departments-content">

//       <div className="departments-heading-row">
//         <div>
//           <h2 className="departments-title">Departments</h2>
//           {isOrgAdmin && (
//             <p className="departments-subtitle">
//               Manage departments configured for your organization.
//             </p>
//           )}
//         </div>

//         <Button
//           variant="primary"
//           onClick={openCreate}
//         >
//           + Add Department
//         </Button>
//       </div>

//       {/* Context information */}
//       {isOrgAdmin && (
//         <div
//           className="departments-info"
//           role="note"
//         >
//           You can add organization-specific departments
//           and activate or deactivate assigned departments.
//           Global defaults are managed by the Portal Admin.
//         </div>
//       )}

//       {/* Error message */}
//       {pageError ? (
//         <div
//           className="departments-error"
//           role="alert"
//         >
//           {pageError}

//           <button
//             type="button"
//             onClick={() => setPageError("")}
//           >
//             Dismiss
//           </button>
//         </div>
//       ) : null}

//       {/* Summary cards */}
//       <div className="departments-summary-grid">
//         {summaryCards.map((card) => (
//           <button
//             key={card.key}
//             type="button"
//             className={`departments-summary-card ${
//               filter === card.key ? "is-selected" : ""
//             }`}
//             onClick={() => setFilter(card.key)}
//           >
//             <span>{card.label}</span>
//             <strong>{card.value}</strong>
//           </button>
//         ))}
//       </div>

//       {/* Search and filters */}
//       <div className="departments-toolbar">
//         <Searchbar
//           value={search}
//           onChange={setSearch}
//           placeholder="Search departments..."
//           ariaLabel="Search departments"
//         />

//         <label className="departments-filter">
//           Status

//           <select
//             value={filter}
//             onChange={(event) =>
//               setFilter(event.target.value)
//             }
//           >
//             <option value="ALL">All</option>
//             <option value="ACTIVE">
//               Active / available
//             </option>
//             <option value="INACTIVE">
//               Inactive
//             </option>
//           </select>
//         </label>

//         <Button
//           variant="secondary"
//           onClick={loadDepartments}
//           disabled={loading}
//         >
//           Refresh
//         </Button>
//       </div>

//       {/* Department table */}
//       {loading && departments.length === 0 ? (
//         <div className="departments-state">
//           <LoadingSpinner label="Loading departments..." size="large" />
//         </div>
//       ) : rows.length === 0 ? (
//         <div className="departments-state">
//           No departments found. Try changing your
//           search or add a department.
//         </div>
//       ) : (
//         <Table
//           columns={columns}
//           data={rows}
//           getRowId={(row) => row.id}
//           totalLabel="Departments"
//           itemsPerPage={10}
//           renderActions={(row) => (
//             <div className="departments-row-actions">

//               <Button
//                 variant="icon"
//                 icon={iconEye}
//                 aria-label={`View ${row.name}`}
//                 title="View"
//                 onClick={() => openDetails(row)}
//               />

//               {(
//                 isPortalAdmin ||
//                 (isOrgAdmin && !row.global)
//               ) ? (
//                 <Button
//                   variant="icon"
//                   icon={iconPencil}
//                   aria-label={`Edit ${row.name}`}
//                   title="Edit"
//                   onClick={() => openEdit(row)}
//                 />
//               ) : null}

//             </div>
//           )}
//         />
//       )}

//       {/* Create / Rename drawer */}
//       <Drawer
//         open={formOpen}
//         onClose={() =>
//           !saving && setFormOpen(false)
//         }
//         title={
//           editingId
//             ? "Rename department"
//             : "Create department"
//         }
//         panelClassName="drawer-panel--wide"
//         footer={
//           <>
//             <Button
//               variant="secondary"
//               onClick={() => setFormOpen(false)}
//               disabled={saving}
//             >
//               Cancel
//             </Button>

//             <Button
//               variant="primary"
//               onClick={handleSave}
//               loading={saving}
//             >
//               {editingId ? "Save changes" : "Create department"}
//             </Button>
//           </>
//         }
//       >
//         <div className="departments-form-section">
//           <h3>
//             {isPortalAdmin
//               ? "Global department"
//               : "Organization department"}
//           </h3>

//           <p>
//             {isPortalAdmin
//               ? "This entry becomes a reusable default for organizations."
//               : "This department will belong to your organization only."}
//           </p>

//           <Field
//             label="Department name *"
//             value={form.name}
//             onChange={(value) => {
//               setForm({ name: value })
//               setFieldError("")
//               setFormError("")
//             }}
//             error={fieldError}
//             placeholder="e.g. Human Resources"
//           />

//           {formError ? (
//             <div
//               className="departments-error departments-error--inline"
//               role="alert"
//             >
//               {formError}
//             </div>
//           ) : null}
//         </div>
//       </Drawer>

//       {/* Department details drawer */}
//       <Drawer
//         open={detailsOpen}
//         onClose={() => setDetailsOpen(false)}
//         title="Department details"
//         panelClassName="drawer-panel--wide"
//       >
//         {selected ? (
//           <div className="departments-details">

//             <div className="departments-details-top">
//               <StatusPill active={selected.active} />

//               <span>
//                 {selected.global
//                   ? "Global catalog department"
//                   : "Organization-specific department"}
//               </span>
//             </div>

//             <section>
//               <h3>Department information</h3>

//               <div className="departments-detail-row">
//                 <span>Name</span>
//                 <strong>{selected.name || "—"}</strong>
//               </div>

//               <div className="departments-detail-row">
//                 <span>Department ID</span>
//                 <strong>{selected.id ?? "—"}</strong>
//               </div>

//               <div className="departments-detail-row">
//                 <span>Organization</span>
//                 <strong>
//                   {selected.organizationName ||
//                     (selected.global ? "Global" : "—")}
//                 </strong>
//               </div>

//               <div className="departments-detail-row">
//                 <span>Department head</span>
//                 <strong>
//                   {selected.headUserName || "Not assigned"}
//                 </strong>
//               </div>

//               <div className="departments-detail-row">
//                 <span>Created</span>
//                 <strong>
//                   {selected.createdAt
//                     ? new Date(
//                         selected.createdAt
//                       ).toLocaleString()
//                     : "—"}
//                 </strong>
//               </div>

//               <div className="departments-detail-row">
//                 <span>Last updated</span>
//                 <strong>
//                   {selected.updatedAt
//                     ? new Date(
//                         selected.updatedAt
//                       ).toLocaleString()
//                     : "—"}
//                 </strong>
//               </div>
//             </section>

//             <div className="departments-info departments-info--compact">
//               User responsibility assignments
//               (department head, departmental internal
//               auditor, and evidence collector) are not
//               yet exposed by the supplied
//               DepartmentController. They should be
//               enabled after the backend assignment
//               endpoints and user lookup API are added.
//             </div>

//           </div>
//         ) : (
//           <div className="departments-state">
//             <LoadingSpinner label="Loading department details..." size="large" />
//           </div>
//         )}
//       </Drawer>

//       <Toast
//         visible={Boolean(toast)}
//         message={toast}
//         onClose={() => setToast("")}
//       />

//     </div>
//   )
// }

// export default DepartmentsContent




import React, { useCallback, useEffect, useMemo, useState } from "react"
import { useSelector } from "react-redux"
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Searchbar } from "../../components/searchbar/Searchbar.jsx"
import { Table } from "../../components/table/Table.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import iconEye from "../../assets/icons/eye.svg"
import iconPencil from "../../assets/icons/pencil.svg"
import {
  createDepartment,
  getDepartments,
  getDepartmentById,
  getApiErrorMessage,
  renameDepartment,
  updateDepartmentStatus,
} from "../../service/departmentApi.js"
import { sortByCreatedAtDescending } from "../../utils/sortByCreatedAtDescending.js"
import "./departments-content.css"

const EMPTY_FORM = { name: "" }

function normalizeRole(roleValue) {
  if (typeof roleValue === "string") {
    return roleValue.trim().toUpperCase().replace(/^ROLE_/, "")
  }

  return String(
    roleValue?.roleName ??
    roleValue?.name ??
    roleValue?.authority ??
    ""
  ).trim().toUpperCase().replace(/^ROLE_/, "")
}

function StatusPill({ active }) {
  const label =
    active === null || active === undefined
      ? "Global default"
      : active
        ? "Active"
        : "Inactive"

  const className =
    active === null || active === undefined
      ? "dept-status dept-status--global"
      : `dept-status ${
          active
            ? "dept-status--active"
            : "dept-status--inactive"
        }`

  return <span className={className}>{label}</span>
}

function Field({
  label,
  value,
  onChange,
  error,
  placeholder = "",
  maxLength = 255,
}) {
  return (
    <label className="departments-field">
      <span>{label}</span>

      <input
        value={value}
        onChange={(event) => onChange(event.target.value)}
        placeholder={placeholder}
        maxLength={maxLength}
      />

      {error ? (
        <small className="departments-field-error">
          {error}
        </small>
      ) : null}
    </label>
  )
}

export function DepartmentsContent() {
  const dialog = useDialog()
  const { role, userObj } = useSelector(
    (state) => state.user || {}
  )

  const currentRole = normalizeRole(
    role ?? userObj?.role ?? userObj?.data?.role
  )

  const isPortalAdmin = [
    "ADMIN",
    "PORTAL_ADMIN",
  ].includes(currentRole)

  const isOrgAdmin = currentRole === "ORG_ADMIN"

  const [departments, setDepartments] = useState([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)

  const [search, setSearch] = useState("")
  const [filter, setFilter] = useState("ALL")

  const [formOpen, setFormOpen] = useState(false)
  const [detailsOpen, setDetailsOpen] = useState(false)

  const [editingId, setEditingId] = useState(null)
  const [selected, setSelected] = useState(null)

  const [form, setForm] = useState(EMPTY_FORM)

  const [formError, setFormError] = useState("")
  const [fieldError, setFieldError] = useState("")
  const [pageError, setPageError] = useState("")
  const [toast, setToast] = useState("")

  const showToast = useCallback((message) => {
    setToast(message)
  }, [])

  const loadDepartments = useCallback(
    async ({ showLoading = true } = {}) => {
      if (showLoading) {
        setLoading(true)
      }

      setPageError("")

      try {
        const result = await getDepartments()
        setDepartments(sortByCreatedAtDescending(result))
      } catch (error) {
        setPageError(
          getApiErrorMessage(
            error,
            "Unable to load departments."
          )
        )
      } finally {
        if (showLoading) {
          setLoading(false)
        }
      }
    },
    []
  )

  useEffect(() => {
    loadDepartments()
  }, [loadDepartments])

  const rows = useMemo(() => {
    return departments
      .map((department) => ({
        ...department,
        scopeLabel: department.global
          ? "Global catalog"
          : isPortalAdmin
            ? department.organizationName ||
              department.organization?.name ||
              "Organization-scoped"
            : "This organization",
        headUserName:
          department.headUserName || "Not assigned",
        status: department.active,
      }))
      .filter((department) => {
        const query = search.trim().toLowerCase()

        const matchesSearch =
          !query ||
          [
            department.name,
            department.scopeLabel,
            department.headUserName,
          ].some((value) =>
            String(value || "")
              .toLowerCase()
              .includes(query)
          )

        const matchesFilter =
          filter === "ALL" ||
          (
            filter === "ACTIVE" &&
            department.active !== false
          ) ||
          (
            filter === "INACTIVE" &&
            department.active === false
          )

        return matchesSearch && matchesFilter
      })
  }, [departments, search, filter])

  const counts = useMemo(() => ({
    total: departments.length,

    active: departments.filter(
      (item) => item.active !== false
    ).length,

    inactive: departments.filter(
      (item) => item.active === false
    ).length,
  }), [departments])

  const openCreate = () => {
    setEditingId(null)
    setForm(EMPTY_FORM)
    setFormError("")
    setFieldError("")
    setFormOpen(true)
  }

  const openEdit = async (row) => {
    setFormError("")
    setFieldError("")

    try {
      const department = await getDepartmentById(row.id)

      setEditingId(row.id)

      setForm({
        name: department?.name || row.name || "",
      })

      setFormOpen(true)
    } catch (error) {
      setPageError(
        getApiErrorMessage(
          error,
          "Unable to load department details."
        )
      )
    }
  }

  const openDetails = async (row) => {
    try {
      const department = await getDepartmentById(row.id)

      setSelected(department)
      setDetailsOpen(true)
    } catch (error) {
      setPageError(
        getApiErrorMessage(
          error,
          "Unable to load department details."
        )
      )
    }
  }

  const handleSave = async () => {
    const name = form.name.trim()

    if (!name) {
      setFieldError("Department name is required.")
      return
    }

    setFieldError("")
    setFormError("")
    setSaving(true)

    try {
      if (editingId) {
        await renameDepartment(editingId, { name })

        showToast("Department renamed successfully.")
      } else {
        await createDepartment({ name })

        showToast(
          isPortalAdmin
            ? "Global department created and made available to existing organizations."
            : "Department created successfully for your organization."
        )
      }

      setFormOpen(false)
      setForm(EMPTY_FORM)

      await loadDepartments({ showLoading: false })
    } catch (error) {
      setFormError(
        getApiErrorMessage(
          error,
          "Unable to save department."
        )
      )
    } finally {
      setSaving(false)
    }
  }

  const handleStatusChange = async (row, isActive) => {
    const action = isActive
      ? "activate"
      : "deactivate"

    const confirmed = await dialog.confirm({
      title: "Confirm department status change",
      message: `Are you sure you want to ${action} ${row.name}?`,
    })
    if (!confirmed) {
      return
    }

    try {
      await updateDepartmentStatus(row.id, isActive)

      showToast(
        `Department ${
          isActive ? "activated" : "deactivated"
        }.`
      )

      await loadDepartments({ showLoading: false })
    } catch (error) {
      setPageError(
        getApiErrorMessage(
          error,
          "Unable to update department status."
        )
      )
    }
  }

  const columns = [
    { id: "name", label: "Department" },
    { id: "scopeLabel", label: "Availability" },
    { id: "headUserName", label: "Department head" },
    {
      id: "status",
      label: "Status",
      renderCell: (_, row) => {
        if (!isOrgAdmin || row.active == null) {
          return <StatusPill active={row.active} />
        }

        return (
          <div className="departments-status-control">
            <Toggle
              checked={row.active}
              onChange={(active) =>
                handleStatusChange(row, active)
              }
              ariaLabel={`${row.active ? "Deactivate" : "Activate"} ${row.name}`}
            />
            <span className={row.active ? "departments-status-label is-active" : "departments-status-label"}>
              {row.active ? "Active" : "Inactive"}
            </span>
          </div>
        )
      },
    },
    {
      id: "_actions",
      label: "Actions",
      type: "action",
    },
  ]

  const summaryCards = [
    {
      key: "ALL",
      label: "Total departments",
      value: counts.total,
    },
    {
      key: "ACTIVE",
      label: "Active / available",
      value: counts.active,
    },
    {
      key: "INACTIVE",
      label: "Inactive",
      value: counts.inactive,
    },
  ]

  if (!isPortalAdmin && !isOrgAdmin) {
    return (
      <div className="departments-content">
        <div
          className="departments-error"
          role="alert"
        >
          You don’t have permission to manage departments.
        </div>
      </div>
    )
  }

  return (
    <div className="departments-content">

      <div className="departments-heading-row">
        <div>
          <h2 className="departments-title">Departments</h2>
          {isOrgAdmin && (
            <p className="departments-subtitle">
              Manage departments configured for your organization.
            </p>
          )}
        </div>

        <Button
          variant="primary"
          onClick={openCreate}
        >
          + Add Department
        </Button>
      </div>

      {/* Context information */}
      {isOrgAdmin && (
        <div
          className="departments-info"
          role="note"
        >
          You can add organization-specific departments
          and activate or deactivate assigned departments.
          Global defaults are managed by the Portal Admin.
        </div>
      )}

      {/* Error message */}
      {pageError ? (
        <div
          className="departments-error"
          role="alert"
        >
          {pageError}

          <button
            type="button"
            onClick={() => setPageError("")}
          >
            Dismiss
          </button>
        </div>
      ) : null}

      {/* Summary cards */}
      <div className="departments-summary-grid">
        {summaryCards.map((card) => (
          <button
            key={card.key}
            type="button"
            className={`departments-summary-card ${
              filter === card.key ? "is-selected" : ""
            }`}
            onClick={() => setFilter(card.key)}
          >
            <span>{card.label}</span>
            <strong>{card.value}</strong>
          </button>
        ))}
      </div>

      {/* Search and filters */}
      <div className="departments-toolbar">
        <Searchbar
          value={search}
          onChange={setSearch}
          placeholder="Search departments..."
          ariaLabel="Search departments"
        />

        <label className="departments-filter">
          Status

          <select
            value={filter}
            onChange={(event) =>
              setFilter(event.target.value)
            }
          >
            <option value="ALL">All</option>
            <option value="ACTIVE">
              Active / available
            </option>
            <option value="INACTIVE">
              Inactive
            </option>
          </select>
        </label>

        <Button
          variant="secondary"
          onClick={loadDepartments}
          disabled={loading}
        >
          Refresh
        </Button>
      </div>

      {/* Department table */}
      {loading && departments.length === 0 ? (
        <div className="departments-state">
          <LoadingSpinner label="Loading departments..." size="large" />
        </div>
      ) : rows.length === 0 ? (
        <div className="departments-state">
          No departments found. Try changing your
          search or add a department.
        </div>
      ) : (
        <Table
          columns={columns}
          data={rows}
          getRowId={(row) => row.id}
          totalLabel="Departments"
          itemsPerPage={10}
          renderActions={(row) => (
            <div className="departments-row-actions">

              <Button
                variant="icon"
                icon={iconEye}
                aria-label={`View ${row.name}`}
                title="View"
                onClick={() => openDetails(row)}
              />

              {(
                isPortalAdmin ||
                (isOrgAdmin && !row.global)
              ) ? (
                <Button
                  variant="icon"
                  icon={iconPencil}
                  aria-label={`Edit ${row.name}`}
                  title="Edit"
                  onClick={() => openEdit(row)}
                />
              ) : null}

            </div>
          )}
        />
      )}

      {/* Create / Rename drawer */}
      <Drawer
        open={formOpen}
        onClose={() =>
          !saving && setFormOpen(false)
        }
        title={
          editingId
            ? "Rename department"
            : "Create department"
        }
        panelClassName="drawer-panel--wide"
        footer={
          <>
            <Button
              variant="secondary"
              onClick={() => setFormOpen(false)}
              disabled={saving}
            >
              Cancel
            </Button>

            <Button
              variant="primary"
              onClick={handleSave}
              loading={saving}
            >
              {editingId ? "Save changes" : "Create department"}
            </Button>
          </>
        }
      >
        <div className="departments-form-section">
          <h3>
            {isPortalAdmin
              ? "Global department"
              : "Organization department"}
          </h3>

          <p>
            {isPortalAdmin
              ? "This entry becomes a reusable default for organizations."
              : "This department will belong to your organization only."}
          </p>

          <Field
            label="Department name *"
            value={form.name}
            onChange={(value) => {
              setForm({ name: value })
              setFieldError("")
              setFormError("")
            }}
            error={fieldError}
            placeholder="e.g. Human Resources"
          />

          {formError ? (
            <div
              className="departments-error departments-error--inline"
              role="alert"
            >
              {formError}
            </div>
          ) : null}
        </div>
      </Drawer>

      {/* Department details drawer */}
      <Drawer
        open={detailsOpen}
        onClose={() => setDetailsOpen(false)}
        title="Department details"
        panelClassName="drawer-panel--wide"
      >
        {selected ? (
          <div className="departments-details">

            <div className="departments-details-top">
              <StatusPill active={selected.active} />

              <span>
                {selected.global
                  ? "Global catalog department"
                  : "Organization-specific department"}
              </span>
            </div>

            <section>
              <h3>Department information</h3>

              <div className="departments-detail-row">
                <span>Name</span>
                <strong>{selected.name || "—"}</strong>
              </div>

              <div className="departments-detail-row">
                <span>Organization</span>
                <strong>
                  {selected.organizationName ||
                    (selected.global ? "Global" : "—")}
                </strong>
              </div>

              <div className="departments-detail-row">
                <span>Department head</span>
                <strong>
                  {selected.headUserName || "Not assigned"}
                </strong>
              </div>

              <div className="departments-detail-row">
                <span>Created</span>
                <strong>
                  {selected.createdAt
                    ? new Date(
                        selected.createdAt
                      ).toLocaleString()
                    : "—"}
                </strong>
              </div>

              <div className="departments-detail-row">
                <span>Last updated</span>
                <strong>
                  {selected.updatedAt
                    ? new Date(
                        selected.updatedAt
                      ).toLocaleString()
                    : "—"}
                </strong>
              </div>
            </section>

          </div>
        ) : (
          <div className="departments-state">
            <LoadingSpinner label="Loading department details..." size="large" />
          </div>
        )}
      </Drawer>

      <Toast
        visible={Boolean(toast)}
        message={toast}
        onClose={() => setToast("")}
      />

    </div>
  )
}

export default DepartmentsContent
import React, { useMemo, useState, useEffect } from "react"
import { useNavigate } from "react-router-dom"
import { useSelector } from "react-redux"
import { getControls } from "../../service/controlApi.js"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js"
import { getAllCriteria } from "../../service/trustCriteriaApi.js";
import { getAllPolicies } from "../../service/policyApi.js";
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { Toast } from "../../components/toast/Toast.jsx"
import { CustomProjectModal } from "../../components/custom-project-modal/CustomProjectModal.jsx"
import "./isms-dashboard.css"

function getResponseList(response, resourceName) {
  let value = response

  while (value && !Array.isArray(value) && typeof value === "object") {
    if (value.success === false) {
      throw new Error(
        value.message || value.error?.message || `Failed to load ${resourceName}.`
      )
    }
    if (value.data === undefined || value.data === value) break
    value = value.data
  }

  if (!Array.isArray(value)) {
    throw new Error(`The ${resourceName} response was not a list.`)
  }

  return value
}

function BarChartIcon() {
  return (
    <svg className="isms-dashboard__metric-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden>
      <path d="M3 18v-6h4v6H3zM9 18V9h4v9H9zM15 18V3h4v15h-4z" />
    </svg>
  )
}

function DocumentStackIcon() {
  return (
    <svg className="isms-dashboard__metric-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden>
      <path d="M14 2H6a2 2 0 00-2 2v16a2 2 0 002 2h12a2 2 0 002-2V8l-6-6z" />
      <path d="M14 2v6h6M16 13H8M16 17H8M10 9H8" />
    </svg>
  )
}

function SearchIcon() {
  return (
    <svg className="isms-dashboard__banner-search-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden>
      <circle cx="11" cy="11" r="8" />
      <path d="M21 21l-4.35-4.35" />
    </svg>
  )
}

function DocumentActivityIcon() {
  return (
    <svg className="isms-dashboard__activity-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden>
      <path d="M14 2H6a2 2 0 00-2 2v16a2 2 0 002 2h12a2 2 0 002-2V8l-6-6z" />
      <path d="M14 2v6h6M16 13H8M16 17H8M10 9H8" />
    </svg>
  )
}

function WarningIcon() {
  return (
    <svg className="isms-dashboard__warnings-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden>
      <path d="M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z" />
      <path d="M12 9v4M12 17h.01" />
    </svg>
  )
}

export function ISMSDashboardContent({ organizationName }) {
  const { userObj, role } = useSelector((state) => state.user || {})
  const rawRole = String(
    (typeof role === "string" ? role : role?.roleName) ??
    (typeof userObj?.role === "string" ? userObj.role : userObj?.role?.roleName) ??
    userObj?.roleName ??
    userObj?.data?.role ??
    ""
  ).trim().toUpperCase().replace(/^ROLE_/, "")
  const orgId =
    userObj?.organizationId ??
    userObj?.organization?.id ??
    userObj?.data?.organizationId ??
    userObj?.data?.organization?.id
  const isOrgAdmin = rawRole === "ORG_ADMIN" && !!orgId

  const [customModalOpen, setCustomModalOpen] = useState(false)
  const [toastVisible, setToastVisible] = useState(false)
  const [toastMessage, setToastMessage] = useState("")
  const [controlsData, setControlsData] = useState([])
  const [criteriaRef, setCriteriaRef] = useState([])
  const [policiesRef, setPoliciesRef] = useState([])
  const [familiesRef, setFamiliesRef] = useState([])
  const [dashboardLoading, setDashboardLoading] = useState(true)
  const [dashboardError, setDashboardError] = useState("")
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false

    const loadDashboardData = async () => {
      setDashboardLoading(true)
      setDashboardError("")

      try {
        const [controls, criteria, policies, families] = await Promise.all([
          getControls(),
          getAllCriteria(),
          getAllPolicies(),
          getAllControlFamilies()
        ])

        if (cancelled) return

        setControlsData(getResponseList(controls, "controls"))
        setCriteriaRef(getResponseList(criteria, "trust service criteria"))
        setPoliciesRef(getResponseList(policies, "policies"))
        setFamiliesRef(getResponseList(families, "control families"))
      } catch (e) {
        console.error("Dashboard load error:", e)
        if (!cancelled) {
          setDashboardError(
            e?.response?.data?.message ??
            e?.response?.data?.error?.message ??
            e?.message ??
            "Unable to load dashboard data."
          )
        }
      } finally {
        if (!cancelled) setDashboardLoading(false)
      }
    }

    loadDashboardData()

    return () => {
      cancelled = true
    }
  }, [reloadKey])

  const tscLookupFromRef = useMemo(() => {
    return Object.fromEntries((criteriaRef || []).map((c) => [c.trustServicesCriteriaId ?? c.id, c.name ?? c.title]))
  }, [criteriaRef])

  const navigate = useNavigate()
  const [searchQuery, setSearchQuery] = useState("")

  const metrics = useMemo(() => {
    const controls = controlsData || []
    const families = familiesRef || []
    const criteria = criteriaRef || []
    const policies = policiesRef || []
    const active = controls.filter((c) => c.isActive !== false).length
    const inactive = controls.length - active
    return {
      totalControls: controls.length,
      activeControls: active,
      inactiveControls: inactive,
      totalFamilies: families.length,
      totalTSCs: criteria.length,
      totalPolicies: policies.length,
    }
  }, [controlsData, criteriaRef, familiesRef, policiesRef])

  const familyLookup = useMemo(() => {
    const list = familiesRef || []
    return Object.fromEntries(list.map((f) => [f.controlFamilyId ?? f.id, f.name ?? f.title]))
  }, [familiesRef])

  const distributionByFamily = useMemo(() => {
    const controls = controlsData || []
    const byFamily = {}
    controls.forEach((c) => {
      const fid = c.controlFamilyId ?? c.familyId ?? "_none"
      if (!byFamily[fid]) byFamily[fid] = 0
      byFamily[fid] += 1
    })
    const total = controls.length || 1
    const entries = Object.entries(byFamily)
      .filter(([id]) => id !== "_none")
      .map(([id, count]) => ({
        id,
        title: familyLookup[id] ?? id,
        count,
        pct: Math.round((count / total) * 100),
      }))
      .sort((a, b) => b.count - a.count)
      .slice(0, 6)
    const maxCount = Math.max(...entries.map((e) => e.count), 1)
    return entries.map((e) => ({ ...e, barPct: (e.count / maxCount) * 100 }))
  }, [controlsData, familyLookup])

  const controlStatusDonut = useMemo(() => {
    const controls = controlsData || []
    const active = controls.filter((c) => c.isActive !== false).length
    const inactive = controls.length - active
    const total = controls.length || 1
    return {
      active,
      inactive,
      activePct: (active / total) * 100,
      inactivePct: (inactive / total) * 100,
    }
  }, [controlsData])

  const warnings = useMemo(() => {
    const controls = controlsData || []
    const list = []
    const activeNoPolicy = controls.filter((c) => c.isActive !== false && (c.policyId == null || c.policyId === "")).length
    if (activeNoPolicy > 0) {
      list.push(`${activeNoPolicy} Active Control${activeNoPolicy !== 1 ? "s" : ""} have no mapped Policy`)
    }
    const tscWithControls = {}
    controls.forEach((c) => {
      if (c.isActive !== false && (c.trustServicesCriteriaId ?? c.tscId)) tscWithControls[c.trustServicesCriteriaId ?? c.tscId] = true
    })
    const allTscIds = (criteriaRef || []).map((c) => c.trustServicesCriteriaId ?? c.id)
    allTscIds.forEach((tscId) => {
      if (!tscWithControls[tscId]) {
        const title = tscLookupFromRef[tscId] ?? (criteriaRef || []).find((c) => (c.trustServicesCriteriaId ?? c.id) === tscId)?.name ?? tscId
        list.push(`TSC "${title}" has no Active Controls`)
      }
    })
    return list
  }, [controlsData, criteriaRef, tscLookupFromRef])

  const activityList = []

  const handleSearchSubmit = (e) => {
    e.preventDefault()
    const q = (searchQuery || "").trim().toLowerCase()
    if (!q) return
    const controls = controlsData || []
    const match = controls.find(
      (c) =>
        String(c.id ?? "").toLowerCase().includes(q) ||
        (c.controlCode || "").toLowerCase().includes(q)
    )
    if (match) {
      navigate(`/isms/controls/${match.id}`)
      return
    }
    const policies = policiesRef || []
    const policyMatch = policies.find(
      (p) =>
        (p.name || "").toLowerCase().includes(q) ||
        String(p.policyId ?? p.id ?? "").toLowerCase().includes(q)
    )
    if (policyMatch) {
      navigate("/isms/policy-repository")
      return
    }
    navigate("/isms/controls")
  }

  const radius = 42
  const circumference = 2 * Math.PI * radius
  const activeStroke = (controlStatusDonut.activePct / 100) * circumference
  const inactiveStroke = circumference - activeStroke

  return (
    <div className="isms-dashboard">
      <div className="isms-dashboard__banner">
        <h2 className="isms-dashboard__banner-title">
          {organizationName
            ? `${organizationName} Dashboard`
            : "ISMS Admin Dashboard"}
        </h2>
        <form className="isms-dashboard__banner-search-wrap" onSubmit={handleSearchSubmit}>
          <SearchIcon />
          <input
            type="search"
            className="isms-dashboard__banner-search"
            placeholder="Jump to Control ID, Policy..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            aria-label="Jump to Control ID or Policy"
          />
        </form>
        {isOrgAdmin && (
          <Button variant="primary" onClick={() => setCustomModalOpen(true)}>
            New Custom Project
          </Button>
        )}
      </div>

      {dashboardLoading ? (
        <div className="isms-dashboard__load-state">
          <LoadingSpinner label="Loading dashboard data..." size="large" />
        </div>
      ) : dashboardError ? (
        <div className="isms-dashboard__load-state isms-dashboard__load-state--error" role="alert">
          <p>{dashboardError}</p>
          <Button onClick={() => setReloadKey((key) => key + 1)}>
            Retry
          </Button>
        </div>
      ) : (
      <>
      <div className="isms-dashboard__metrics">
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Total Controls</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalControls}</span>
            <BarChartIcon />
          </div>
          <div className="isms-dashboard__metric-sub">
            Active: {metrics.activeControls} / Inactive: {metrics.inactiveControls}
          </div>
        </div>
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Control Families</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalFamilies}</span>
          </div>
          <div className="isms-dashboard__metric-sub">Total Families</div>
        </div>
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Trust service criteria</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalTSCs}</span>
          </div>
          <div className="isms-dashboard__metric-sub">Total TSCs</div>
        </div>
        <div className="isms-dashboard__card">
          <div className="isms-dashboard__metric-title">Policies</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalPolicies}</span>
            <DocumentStackIcon />
          </div>
          <div className="isms-dashboard__metric-sub">Total Policies</div>
        </div>
      </div>

      <div className="isms-dashboard__charts">
        <div className="isms-dashboard__card">
          <h3 className="isms-dashboard__chart-title">Control Distribution by Family</h3>
          <div className="isms-dashboard__bar-chart">
            {distributionByFamily.length === 0 ? (
              <p className="isms-dashboard__metric-sub">No control distribution data</p>
            ) : (
              distributionByFamily.map((row) => (
                <div key={row.id} className="isms-dashboard__bar-row">
                  <span className="isms-dashboard__bar-label">
                    {row.title} ({row.count})
                  </span>
                  <div className="isms-dashboard__bar-track">
                    <div
                      className="isms-dashboard__bar-fill"
                      style={{ width: `${row.barPct}%` }}
                      role="presentation"
                    />
                  </div>
                  <span className="isms-dashboard__bar-pct">{row.pct}%</span>
                </div>
              ))
            )}
          </div>
        </div>
        <div className="isms-dashboard__card">
          <h3 className="isms-dashboard__chart-title">Control Status</h3>
          <div className="isms-dashboard__donut-wrap">
            <svg className="isms-dashboard__donut-svg" viewBox="0 0 100 100" aria-hidden>
              <circle
                cx="50"
                cy="50"
                r={radius}
                fill="none"
                stroke="var(--color-secondary-05)"
                strokeWidth="12"
              />
              <circle
                cx="50"
                cy="50"
                r={radius}
                fill="none"
                stroke="var(--color-primary-100)"
                strokeWidth="12"
                strokeDasharray={`${activeStroke} ${inactiveStroke}`}
                strokeDashoffset="0"
                transform="rotate(-90 50 50)"
              />
              <circle
                cx="50"
                cy="50"
                r={radius}
                fill="none"
                stroke="var(--color-border-muted)"
                strokeWidth="12"
                strokeDasharray={`${inactiveStroke} ${circumference}`}
                strokeDashoffset={-activeStroke}
                transform="rotate(-90 50 50)"
              />
            </svg>
            <div className="isms-dashboard__donut-legend">
              <span className="isms-dashboard__donut-legend-item">
                <span className="isms-dashboard__donut-legend-dot isms-dashboard__donut-legend-dot--active" aria-hidden />
                Active ({controlStatusDonut.active})
              </span>
              <span className="isms-dashboard__donut-legend-item">
                <span className="isms-dashboard__donut-legend-dot isms-dashboard__donut-legend-dot--inactive" aria-hidden />
                Inactive ({controlStatusDonut.inactive})
              </span>
            </div>
          </div>
        </div>
      </div>

      <div className="isms-dashboard__bottom">
        <div className="isms-dashboard__card">
          <h3 className="isms-dashboard__chart-title">Recent Global Activity</h3>
          <ul className="isms-dashboard__activity-list">
            {activityList.length === 0 ? (
              <li className="isms-dashboard__activity-item">
                <DocumentActivityIcon />
                <span className="isms-dashboard__activity-text">No recent activity</span>
              </li>
            ) : (
              activityList.map((item) => (
                <li key={item.id} className="isms-dashboard__activity-item">
                  <DocumentActivityIcon />
                  <span className="isms-dashboard__activity-text">{item.action}</span>
                  <span className="isms-dashboard__activity-time">{item.timeAgo}</span>
                </li>
              ))
            )}
          </ul>
        </div>
        <div className="isms-dashboard__card isms-dashboard__card--warnings">
          <h3 className="isms-dashboard__chart-title">Global Warnings</h3>
          <div className="isms-dashboard__warnings-header">
            <WarningIcon />
          </div>
          <ul className="isms-dashboard__warnings-list">
            {warnings.length === 0 ? (
              <li>No warnings</li>
            ) : (
              warnings.map((msg, i) => <li key={i}>{msg}</li>)
            )}
          </ul>
        </div>
      </div>
      </>
      )}

      <CustomProjectModal
        open={customModalOpen}
        organizationId={orgId}
        onClose={() => setCustomModalOpen(false)}
        onSuccess={(created) => {
          setToastMessage(`Custom project "${created.name}" created!`)
          setToastVisible(true)
        }}
      />
      <Toast visible={toastVisible} message={toastMessage} onClose={() => setToastVisible(false)} />
    </div>
  )
}

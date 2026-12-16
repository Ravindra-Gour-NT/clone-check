import React, { useState, useEffect } from "react"
import { Link, useNavigate } from "react-router-dom"
import { getDashboardSummary, searchDashboard } from "../../service/dashboardApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"
import { Button } from "../../components/button/Button.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import "./isms-dashboard.css"

const EMPTY_DASHBOARD_SUMMARY = {
  metrics: {
    totalControls: 0,
    activeControls: 0,
    inactiveControls: 0,
    totalFamilies: 0,
    totalTscs: 0,
    totalPolicies: 0,
    evidenceCompleted: 0,
  },
  familyDistribution: [],
  warnings: [],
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
  const isOrgAdmin = hasAnyRole(getAuthClaims(), "ORG_ADMIN")
  const [dashboardSummary, setDashboardSummary] = useState(EMPTY_DASHBOARD_SUMMARY)
  const [dashboardLoading, setDashboardLoading] = useState(true)
  const [dashboardError, setDashboardError] = useState("")
  const [searchError, setSearchError] = useState("")
  const [searchLoading, setSearchLoading] = useState(false)
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false

    const loadDashboardData = async () => {
      setDashboardLoading(true)
      setDashboardError("")

      try {
        const summary = await getDashboardSummary()
        if (cancelled) return

        setDashboardSummary({
          ...EMPTY_DASHBOARD_SUMMARY,
          ...summary,
          metrics: {
            ...EMPTY_DASHBOARD_SUMMARY.metrics,
            ...summary?.metrics,
          },
          familyDistribution: summary?.familyDistribution ?? [],
          warnings: summary?.warnings ?? [],
        })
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

  const navigate = useNavigate()
  const [searchQuery, setSearchQuery] = useState("")
  const metrics = dashboardSummary.metrics
  const distributionByFamily = dashboardSummary.familyDistribution.map((family) => ({
    ...family,
    pct: family.percentage,
    barPct:
      (family.count /
        Math.max(...dashboardSummary.familyDistribution.map((item) => item.count), 1)) *
      100,
  }))
  const warnings = dashboardSummary.warnings
  const controlStatusDonut = {
    active: metrics.activeControls,
    inactive: metrics.inactiveControls,
    activePct:
      (metrics.activeControls / Math.max(metrics.totalControls, 1)) * 100,
    inactivePct:
      (metrics.inactiveControls / Math.max(metrics.totalControls, 1)) * 100,
  }

  const activityList = []

  const handleSearchSubmit = async (e) => {
    e.preventDefault()
    const query = searchQuery.trim()
    if (!query || searchLoading) return
    setSearchError("")
    setSearchLoading(true)
    try {
      const result = await searchDashboard(query)
      navigate(result?.found && result.path ? result.path : "/isms/controls")
    } catch (error) {
      console.error("Dashboard search failed", error)
      setSearchError(error?.message || "Search is temporarily unavailable.")
    } finally {
      setSearchLoading(false)
    }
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
        <form
          className="isms-dashboard__banner-search-wrap"
          onSubmit={handleSearchSubmit}
          aria-busy={searchLoading}
        >
          <SearchIcon />
          <input
            type="search"
            className="isms-dashboard__banner-search"
            placeholder="Jump to Control ID, Policy..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            aria-label="Jump to Control ID or Policy"
          />
          {searchError && (
            <span className="isms-dashboard__search-error" role="status">
              {searchError}
            </span>
          )}
        </form>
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
      <div className={`isms-dashboard__metrics${isOrgAdmin ? " isms-dashboard__metrics--org-admin" : ""}`}>
        <Link to="/isms/controls" className="isms-dashboard__card isms-dashboard__metric-card">
          <div className="isms-dashboard__metric-title">Total Controls</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalControls}</span>
            <BarChartIcon />
          </div>
        </Link>
        <Link to="/isms/control-families" className="isms-dashboard__card isms-dashboard__metric-card">
          <div className="isms-dashboard__metric-title">Control Families</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalFamilies}</span>
          </div>
          <div className="isms-dashboard__metric-sub">Total Families</div>
        </Link>
        <Link to="/isms/trust-service-criteria" className="isms-dashboard__card isms-dashboard__metric-card">
          <div className="isms-dashboard__metric-title">Trust service criteria</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalTscs}</span>
          </div>
          <div className="isms-dashboard__metric-sub">Total TSCs</div>
        </Link>
        <Link to="/isms/policy-repository" className="isms-dashboard__card isms-dashboard__metric-card">
          <div className="isms-dashboard__metric-title">Policies</div>
          <div className="isms-dashboard__metric-value">
            <span className="isms-dashboard__metric-number">{metrics.totalPolicies}</span>
            <DocumentStackIcon />
          </div>
          <div className="isms-dashboard__metric-sub">Total Policies</div>
        </Link>
        {isOrgAdmin && (
          <Link to="/isms/controls" className="isms-dashboard__card isms-dashboard__metric-card">
            <div className="isms-dashboard__metric-title">Evidence Completed</div>
            <div className="isms-dashboard__metric-value">
              <span className="isms-dashboard__metric-number">{metrics.evidenceCompleted}</span>
              <DocumentStackIcon />
            </div>
            <div className="isms-dashboard__metric-sub">Controls with all evidence attached</div>
          </Link>
        )}
      </div>

      <div className="isms-dashboard__charts">
        <div className="isms-dashboard__card isms-dashboard__panel-card">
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
        <div className="isms-dashboard__card isms-dashboard__panel-card">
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
        <div className="isms-dashboard__card isms-dashboard__panel-card">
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
        <div className="isms-dashboard__card isms-dashboard__card--warnings isms-dashboard__panel-card">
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

    </div>
  )
}

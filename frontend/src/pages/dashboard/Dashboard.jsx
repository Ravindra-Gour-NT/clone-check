import React, { useEffect, useState } from "react"
import { useSelector } from "react-redux"
import Header from "../../components/Header.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { getDashboardSummary } from "../../service/dashboardApi.js"
import "../../assets/css/custom-css/Dashboard.css"

function Dashboard() {
  const { userObj } = useSelector((state) => state.user || {})
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [stats, setStats] = useState({
    totalControls: 0,
    activeControls: 0,
    inactiveControls: 0,
  })
  const organizationName =
    userObj?.organizationName ??
    userObj?.organization?.name ??
    userObj?.data?.organizationName ??
    userObj?.data?.organization?.name
  const dashboardTitle = organizationName
    ? `${organizationName} Dashboard`
    : null

  useEffect(() => {
    loadDashboard()
  }, [])

  const loadDashboard = async () => {
    setLoading(true)
    setError("")
    try {
      const summary = await getDashboardSummary()
      setStats(summary.metrics)
    } catch (err) {
      console.error("Failed to load dashboard", err)
      setError(
        err?.response?.data?.message ||
        "Unable to load dashboard data. Please try again."
      )
    } finally {
      setLoading(false)
    }
  }

  return (
      <div className="dashboard-page">
        <Header />

        <main className="dashboard-content">

          <section className="dashboard-welcome">
            {dashboardTitle && <h1>{dashboardTitle}</h1>}
            <p>Overview of your Information Security Management System</p>
          </section>

          {loading ? (
              <div className="dashboard-loading">
                <LoadingSpinner label="Loading dashboard..." size="large" />
              </div>
          ) : error ? (
              <div className="dashboard-error" role="alert">
                <p>{error}</p>
                <button type="button" onClick={loadDashboard}>Retry</button>
              </div>
          ) : (
              <section className="dashboard-metrics">

                <article className="metric-card">
                  <h2>Total Controls</h2>
                  <p>{stats.totalControls}</p>
                </article>

                <article className="metric-card">
                  <h2>Active Controls</h2>
                  <p>{stats.activeControls}</p>
                </article>

                <article className="metric-card">
                  <h2>Inactive Controls</h2>
                  <p>{stats.inactiveControls}</p>
                </article>

              </section>
          )}

        </main>
      </div>
  )
}

export default Dashboard
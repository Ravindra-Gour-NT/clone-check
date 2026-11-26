import React, { useEffect, useState } from "react"
import { useSelector } from "react-redux"
import Header from "../../components/Header.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { getControls } from "../../service/controlApi.js"
import "../../assets/css/custom-css/Dashboard.css"

function Dashboard() {
  const { userObj } = useSelector((state) => state.user || {})
  const [loading, setLoading] = useState(true)
  const [stats, setStats] = useState({
    totalControls: 0,
    activeControls: 0,
    inactiveControls: 0,
    evidenceCompleted: 0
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
    try {
      const controls = await getControls()

      const totalControls = controls.length

      const activeControls = controls.filter(c => c.isActive === true).length
      const inactiveControls = controls.filter(c => c.isActive === false).length

      const evidenceCompleted = controls.filter(
          c => c.evidencePointCount > 0 &&
              c.evidencePointsWithFileCount === c.evidencePointCount
      ).length

      setStats({
        totalControls,
        activeControls,
        inactiveControls,
        evidenceCompleted
      })

    } catch (err) {
      console.error("Failed to load dashboard", err)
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

                <article className="metric-card">
                  <h2>Evidence Completed</h2>
                  <p>{stats.evidenceCompleted}</p>
                </article>

              </section>
          )}

        </main>
      </div>
  )
}

export default Dashboard
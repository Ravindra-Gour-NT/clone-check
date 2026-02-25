import React from "react"
import Header from "../../components/Header.jsx"
import "../../assets/css/custom-css/Dashboard.css"

function Dashboard() {
  return (
    <div className="dashboard-page">
      <Header />

      <main className="dashboard-content">
        <section className="dashboard-welcome">
          <h1>Dashboard</h1>
          <p>Welcome to ISMS. This is the base dashboard scaffold.</p>
        </section>

        <section className="dashboard-metrics">
          <article className="metric-card">
            <h2>Total Assets</h2>
            <p>124</p>
          </article>
          <article className="metric-card">
            <h2>Assigned</h2>
            <p>98</p>
          </article>
          <article className="metric-card">
            <h2>Available</h2>
            <p>26</p>
          </article>
        </section>
      </main>
    </div>
  )
}

export default Dashboard

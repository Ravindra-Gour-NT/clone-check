import React, { useState, useEffect, useMemo, useRef } from "react"
import { useParams, useNavigate } from "react-router-dom"
import { Button } from "../../components/button/Button.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { Toggle } from "../../components/toggle/Toggle.jsx"
import initialControls from "../../data/controls.json"
import controlOverviewsData from "../../data/control_overviews.json"
import familiesRef from "../../data/families_ref.json"
import criteriaRef from "../../data/criteria_ref.json"
import "./control-detail-view.css"

const SECTION_KEYS = [
  "simpleDefinition",
  "purpose",
  "keyComponents",
  "implementationExamples",
  "evidence",
  "faq",
  "relationshipToOther",
  "actionableSteps",
  "pitfalls",
]

function keyToSectionId(key) {
  return key.replace(/([A-Z])/g, "-$1").toLowerCase().replace(/^-/, "")
}

export function ControlDetailView({ controlId: controlIdProp, onStatusChange, statusByRow = {} }) {
  const { controlId: controlIdParam } = useParams()
  const controlId = controlIdProp ?? controlIdParam
  const navigate = useNavigate()
  const overviews = controlOverviewsData || {}
  const ui = overviews.ui || {}
  const defaultOverview = overviews.default || {}
  const overview = useMemo(
    () => overviews[controlId] || defaultOverview,
    [overviews, controlId, defaultOverview]
  )
  const sectionLabels = overview.sectionLabels || defaultOverview.sectionLabels || {}
  const sections = overview.sections || defaultOverview.sections || {}

  const sectionIds = useMemo(
    () => SECTION_KEYS.map((k) => keyToSectionId(k)),
    []
  )
  const [expandedSections, setExpandedSections] = useState(() =>
    Object.fromEntries(sectionIds.map((id) => [id, true]))
  )
  const [evidencesDrawerOpen, setEvidencesDrawerOpen] = useState(false)
  const [actionableChecked, setActionableChecked] = useState({})
  const [attachedEvidence, setAttachedEvidence] = useState([])
  const [showBackToTop, setShowBackToTop] = useState(false)
  const [localActive, setLocalActive] = useState(true)
  const evidenceFileInputRef = useRef(null)

  const control = useMemo(
    () => (initialControls || []).find((c) => c.id === controlId) || null,
    [controlId]
  )

  const familyLookup = useMemo(
    () => Object.fromEntries((familiesRef || []).map((f) => [f.id, f.title])),
    []
  )
  const tscLookup = useMemo(
    () => Object.fromEntries((criteriaRef || []).map((c) => [c.id, c.title])),
    []
  )

  const familyLabel = control ? (familyLookup[control.familyId] ?? control.familyId) || "—" : "—"
  const tscLabel = control ? (tscLookup[control.tscId] ?? control.tscId) || "—" : "—"
  const hasSharedStatus = control && control.id in statusByRow
  const isActive = control
    ? hasSharedStatus
      ? statusByRow[control.id] !== false
      : localActive
    : true

  useEffect(() => {
    if (control && !hasSharedStatus) setLocalActive(control.status !== false)
  }, [control?.id, hasSharedStatus])

  useEffect(() => {
    const onScroll = () => setShowBackToTop(window.scrollY > 400)
    window.addEventListener("scroll", onScroll, { passive: true })
    return () => window.removeEventListener("scroll", onScroll)
  }, [])

  const toggleSection = (id) => {
    setExpandedSections((prev) => ({ ...prev, [id]: !prev[id] }))
  }

  const scrollToSection = (id) => {
    const el = document.getElementById(id)
    if (el) {
      el.scrollIntoView({ behavior: "smooth", block: "start" })
      setExpandedSections((prev) => ({ ...prev, [id]: true }))
    }
  }

  const toggleActionable = (index) => {
    setActionableChecked((prev) => ({ ...prev, [index]: !prev[index] }))
  }

  const handleClose = () => navigate("/isms/controls")
  const handleBackToTop = () => window.scrollTo({ top: 0, behavior: "smooth" })
  const handleStatusChange = () => {
    if (!control) return
    if (hasSharedStatus && onStatusChange) onStatusChange(control.id, !isActive)
    else setLocalActive(!isActive)
  }

  const renderParagraphs = (text) => {
    if (!text || typeof text !== "string") return null
    return text.split(/\n\n+/).map((para, i) => (
      <p key={i}>{para.trim()}</p>
    ))
  }

  if (!control) {
    return (
      <div className="control-detail-view control-detail-view--not-found">
        <p>{ui.controlNotFound}</p>
        <Button variant="ghost" onClick={() => navigate("/isms/controls")}>
          {ui.backToControls}
        </Button>
      </div>
    )
  }

  const evidencePrimary = sections.evidencePrimary || []
  const evidenceSupplementary = sections.evidenceSupplementary || []
  const actionableSteps = sections.actionableSteps || []
  const faq = sections.faq || []
  const pitfalls = sections.pitfalls || []

  return (
    <div className="control-detail-view">
      <div className="control-detail-view__back-bar">
        <button
          type="button"
          className="control-detail-view__back-btn"
          onClick={handleClose}
          aria-label="Back to Controls"
        >
          <svg className="control-detail-view__back-arrow" viewBox="0 0 24 24" aria-hidden>
            <path fill="currentColor" d="M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z" />
          </svg>
          <span>Back</span>
        </button>
      </div>
      <div className="control-detail-view__header">
        <div className="control-detail-view__header-left">
          <h1 className="control-detail-view__control-id">{control.id}</h1>
          <div className="control-detail-view__badges">
            <span className="control-detail-view__badge control-detail-view__badge--family" title={familyLabel}>
              {familyLabel}
            </span>
            <span className="control-detail-view__badge control-detail-view__badge--tsc" title={tscLabel}>
              {tscLabel}
            </span>
          </div>
          <div className="control-detail-view__status-row">
            <span
              className={`control-detail-view__status-badge ${isActive ? "control-detail-view__status-badge--active" : "control-detail-view__status-badge--inactive"}`}
              aria-hidden
            >
              {isActive ? "Active" : "Inactive"}
            </span>
            <Toggle checked={isActive} onChange={handleStatusChange} variant="primary" />
          </div>
        </div>
        <Button
          variant="primary"
          className="control-detail-view__header-evidences-btn"
          onClick={() => setEvidencesDrawerOpen(true)}
        >
          Evidences
        </Button>
      </div>

      <div className="control-detail-view__layout">
        <aside className="control-detail-view__toc" aria-label="Table of contents">
          <nav className="control-detail-view__toc-nav">
            <div className="control-detail-view__toc-title">{ui.onThisPage}</div>
            <ul className="control-detail-view__toc-list">
              {SECTION_KEYS.map((key) => {
                const id = keyToSectionId(key)
                const label = sectionLabels[key] || key
                return (
                  <li key={id}>
                    <button
                      type="button"
                      className="control-detail-view__toc-link"
                      onClick={() => scrollToSection(id)}
                    >
                      {label}
                    </button>
                  </li>
                )
              })}
            </ul>
          </nav>
        </aside>

        <main className="control-detail-view__content">
          {SECTION_KEYS.map((key) => {
            const id = keyToSectionId(key)
            const label = sectionLabels[key] || key
            const isExpanded = expandedSections[id] !== false
            const isCallout = key === "purpose" || key === "pitfalls"
            return (
              <section
                key={id}
                id={id}
                className={`control-detail-view__section ${isCallout ? "control-detail-view__section--callout" : ""}`}
              >
                <button
                  type="button"
                  id={`${id}-trigger`}
                  className="control-detail-view__accordion-trigger"
                  onClick={() => toggleSection(id)}
                  aria-expanded={isExpanded}
                  aria-controls={`${id}-panel`}
                >
                  <span className="control-detail-view__accordion-title">{label}</span>
                  <span className="control-detail-view__accordion-icon" aria-hidden>
                    {isExpanded ? "−" : "+"}
                  </span>
                </button>
                <div
                  id={`${id}-panel`}
                  className={`control-detail-view__accordion-panel ${isExpanded ? "control-detail-view__accordion-panel--open" : ""}`}
                  role="region"
                  aria-labelledby={`${id}-trigger`}
                >
                  {key === "simpleDefinition" && (
                    <div className="control-detail-view__prose">
                      <h2 className="control-detail-view__prose-heading">{control.title}</h2>
                      {overview.appliesTo && <p className="control-detail-view__applies-to">{overview.appliesTo}</p>}
                      {sections.simpleDefinition && (
                        <div className="control-detail-view__prose-body">
                          {renderParagraphs(sections.simpleDefinition)}
                        </div>
                      )}
                    </div>
                  )}
                  {(key === "purpose" || key === "keyComponents" || key === "implementationExamples" || key === "relationshipToOther") && sections[key] && (
                    <div className="control-detail-view__prose">
                      <div className="control-detail-view__prose-body">{renderParagraphs(sections[key])}</div>
                    </div>
                  )}
                  {key === "evidence" && (
                    <div className="control-detail-view__evidence">
                      <div className="control-detail-view__evidence-card control-detail-view__evidence-card--primary">
                        <h3 className="control-detail-view__evidence-card-title">
                          {ui.primaryEvidence}
                        </h3>
                        {evidencePrimary.length > 0 ? (
                          <ul>
                            {evidencePrimary.map((item, idx) => (
                              <li key={idx}>{item}</li>
                            ))}
                          </ul>
                        ) : (
                          <p className="control-detail-view__prose-body">{sections.evidence || ""}</p>
                        )}
                      </div>
                      <div className="control-detail-view__evidence-card control-detail-view__evidence-card--supplementary">
                        <h3 className="control-detail-view__evidence-card-title">
                          {ui.supplementaryEvidence}
                        </h3>
                        {evidenceSupplementary.length > 0 ? (
                          <ul>
                            {evidenceSupplementary.map((item, idx) => (
                              <li key={idx}>{item}</li>
                            ))}
                          </ul>
                        ) : null}
                      </div>
                    </div>
                  )}
                  {key === "faq" && faq.length > 0 && (
                    <dl className="control-detail-view__faq">
                      {faq.map((item, idx) => (
                        <React.Fragment key={idx}>
                          <dt className="control-detail-view__faq-q">{item.question}</dt>
                          <dd className="control-detail-view__faq-a">{item.answer}</dd>
                        </React.Fragment>
                      ))}
                    </dl>
                  )}
                  {key === "actionableSteps" && actionableSteps.length > 0 && (
                    <ul className="control-detail-view__checklist" role="list">
                      {actionableSteps.map((step, index) => (
                        <li key={index} className="control-detail-view__checklist-item">
                          <button
                            type="button"
                            className={`control-detail-view__checklist-checkbox ${actionableChecked[index] ? "control-detail-view__checklist-checkbox--checked" : ""}`}
                            onClick={() => toggleActionable(index)}
                            aria-pressed={actionableChecked[index] || false}
                            aria-label={`Mark step ${index + 1} as ${actionableChecked[index] ? "incomplete" : "complete"}`}
                          >
                            {actionableChecked[index] ? (
                              <svg className="control-detail-view__checkmark" viewBox="0 0 24 24" aria-hidden>
                                <path fill="currentColor" d="M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z" />
                              </svg>
                            ) : null}
                          </button>
                          <span className="control-detail-view__checklist-label">{step}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                  {key === "pitfalls" && (
                    <div className="control-detail-view__prose">
                      {Array.isArray(pitfalls) && pitfalls.length > 0 ? (
                        <ul className="control-detail-view__pitfalls-list">
                          {pitfalls.map((item, idx) => (
                            <li key={idx}>{item}</li>
                          ))}
                        </ul>
                      ) : (
                        <div className="control-detail-view__prose-body">{renderParagraphs(pitfalls)}</div>
                      )}
                    </div>
                  )}
                </div>
              </section>
            )
          })}
        </main>
      </div>

      <Drawer
        open={evidencesDrawerOpen}
        onClose={() => setEvidencesDrawerOpen(false)}
        title="Evidences"
      >
        <input
          ref={evidenceFileInputRef}
          type="file"
          className="control-detail-view__file-input"
          accept=".pdf,.doc,.docx,.xls,.xlsx,.png,.jpg,.jpeg"
          multiple
          aria-label="Attach evidence files"
          onChange={(e) => {
            const files = e.target.files
            if (files?.length) {
              setAttachedEvidence((prev) => [
                ...prev,
                ...Array.from(files).map((file, i) => ({
                  id: `${Date.now()}-${i}-${file.name}`,
                  name: file.name,
                })),
              ])
            }
            e.target.value = ""
          }}
        />
        {attachedEvidence.length > 0 ? (
          <ul className="control-detail-view__attached-list">
            {attachedEvidence.map((item) => (
              <li key={item.id} className="control-detail-view__attached-item">
                <span className="control-detail-view__attached-name">{item.name}</span>
                <button
                  type="button"
                  className="control-detail-view__attached-remove"
                  onClick={() => setAttachedEvidence((prev) => prev.filter((f) => f.id !== item.id))}
                  aria-label={`Remove ${item.name}`}
                >
                  Remove
                </button>
              </li>
            ))}
          </ul>
        ) : (
          <p className="control-detail-view__attached-empty">No evidence files attached yet.</p>
        )}
        <button
          type="button"
          className="control-detail-view__attach-evidence"
          onClick={() => evidenceFileInputRef.current?.click()}
        >
          Attach evidence
        </button>
      </Drawer>

      {showBackToTop && (
        <Button
          variant="primary"
          className="control-detail-view__back-to-top"
          onClick={handleBackToTop}
          aria-label="Back to top"
        >
          Back to top
        </Button>
      )}
    </div>
  )
}

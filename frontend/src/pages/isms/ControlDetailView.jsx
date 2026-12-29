import React, { useState, useEffect, useMemo, useRef } from "react"
import { useParams, useNavigate } from "react-router-dom"
import { Button } from "../../components/button/Button.jsx"
import { DateDisplay } from "../../components/date-display/DateDisplay.jsx"
import { useDialog } from "../../components/dialog/DialogProvider.jsx"
import { Drawer } from "../../components/drawer/Drawer.jsx"
import { LoadingSpinner } from "../../components/loading-spinner/LoadingSpinner.jsx"
import { ManageEvidenceDrawer } from "../../components/manage-evidence-drawer/ManageEvidenceDrawer.jsx"
import { getControlById, attachEvidenceFile, getEvidenceFileBlobUrl, deleteEvidenceFile } from "../../service/controlApi.js"
import { getAuthClaims, hasAnyRole } from "../../utils/authClaims.js"
import iconEye from "../../assets/icons/eye.svg"
import { getAllControlFamilies } from "../../service/ControlFamilyApi.js";
import { getAllCriteria } from "../../service/trustCriteriaApi.js";
import "./control-detail-view.css"

const SECTION_KEYS = [
  "simpleDefinition",
  "departments",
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

/**
 * Parse FAQ string from control doc format: "Q: question text\nA: answer text" or "Q. ... A. ...".
 * Returns array of { question, answer } for display with Q/A labels.
 */
function parseFaqFromString(str) {
  if (!str || typeof str !== "string") return []
  const trimmed = str.trim()
  if (!trimmed) return []
  const pairs = []
  const qBlockRegex = /(?:^|\n)\s*Q\s*[.:]?\s*/im
  const aBlockRegex = /(?:^|\n)\s*A\s*[.:]?\s*/im
  const blocks = trimmed.split(qBlockRegex).map((b) => b.trim()).filter(Boolean)
  for (const block of blocks) {
    const aIndex = block.search(aBlockRegex)
    if (aIndex === -1) continue
    const question = block.slice(0, aIndex).trim()
    const afterA = block.slice(aIndex).replace(/^\s*A\s*[.:]?\s*/im, "").trim()
    const answer = afterA.split(/\n\s*Q\s*[.:]?\s*/im)[0].trim()
    if (question || answer) pairs.push({ question: question || "—", answer: answer || "—" })
  }
  return pairs
}

/**
 * Split evidenceExamples string into primary and supplementary by "Supplementary Evidence" heading.
 * Returns { primary: string, supplementary: string }. Strips markdown-style ** headings for display.
 */
function parseEvidenceExamples(evidenceExamples) {
  if (!evidenceExamples || typeof evidenceExamples !== "string") return { primary: "", supplementary: "" }
  const trimmed = evidenceExamples.trim()
  if (!trimmed) return { primary: "", supplementary: "" }
  // Match "Supplementary Evidence" or "**Supplementary Evidence**" (case-insensitive), with optional colon
  const supplementaryRegex = /(\n|\r\n)\s*\*?\*?Supplementary Evidence\*?\*?\s*:?\s*/i
  const idx = trimmed.search(supplementaryRegex)
  if (idx === -1) return { primary: trimmed, supplementary: "" }
  const primary = trimmed.slice(0, idx).replace(/^\s*\*?\*?Primary Evidence\*?\*?\s*:?\s*/i, "").trim()
  const after = trimmed.slice(idx).replace(supplementaryRegex, "").trim()
  return { primary, supplementary: after }
}

function buildSectionsFromApi(apiControl) {
  if (!apiControl) return {}
  const points = apiControl.evidencePoints || []
  const typeUpper = (e) => String(e?.type ?? "").trim().toUpperCase()
  const primary = points
      .filter((e) => e?.description != null)
      .filter((e) => typeUpper(e) !== "SUPPLEMENTARY")
      .map((e) => (e.description || "").trim())
      .filter(Boolean)
  const supplementary = points
      .filter((e) => e?.description != null)
      .filter((e) => typeUpper(e) === "SUPPLEMENTARY")
      .map((e) => (e.description || "").trim())
      .filter(Boolean)
  const evidenceExamplesRaw = apiControl.evidenceExamples || ""
  const parsedEvidence = parseEvidenceExamples(evidenceExamplesRaw)
  const checklistStr = apiControl.checklist || ""
  const actionableSteps = checklistStr ? checklistStr.split(/\n+/).map((s) => s.trim()).filter(Boolean) : []
  const pitfallsStr = apiControl.pitfalls || ""
  const pitfallsList = pitfallsStr && pitfallsStr.includes("\n") ? pitfallsStr.split(/\n+/).map((s) => s.trim()).filter(Boolean) : (pitfallsStr ? [pitfallsStr] : [])
  const faqRaw = apiControl.faq
  const faq = !faqRaw ? [] : typeof faqRaw === "string" ? parseFaqFromString(faqRaw) : (Array.isArray(faqRaw) ? faqRaw : [])
  return {
    simpleDefinition: apiControl.controlStatement || "",
    purpose: apiControl.controlPurpose || "",
    keyComponents: apiControl.keyComponents || "",
    implementationExamples: apiControl.implementation || "",
    evidence: evidenceExamplesRaw,
    evidencePrimary: primary.length > 0 ? primary : null,
    evidenceSupplementary: supplementary.length > 0 ? supplementary : [],
    evidencePrimaryParsed: parsedEvidence.primary || null,
    evidenceSupplementaryParsed: parsedEvidence.supplementary || null,
    relationshipToOther: apiControl.relationshipToOtherControls || "",
    actionableSteps,
    pitfalls: pitfallsList.length > 0 ? pitfallsList : pitfallsStr,
    faq,
  }
}

export function ControlDetailView({ controlId: controlIdProp, onStatusChange, statusByRow = {} }) {
  const { controlId: controlIdParam } = useParams()
  const controlId = controlIdProp ?? controlIdParam
  const navigate = useNavigate()
  const dialog = useDialog()
  const claims = getAuthClaims()
  const isPortalAdmin = hasAnyRole(claims, "ADMIN", "PORTAL_ADMIN")
  const isOrgAdmin = hasAnyRole(claims, "ORG_ADMIN") && !isPortalAdmin
  const isDepartmentHead =
    hasAnyRole(claims, "DEPT_HEAD") && !isPortalAdmin && !isOrgAdmin
  const canManageEvidence = isPortalAdmin || isOrgAdmin || isDepartmentHead
  const ui = {
    controlNotFound: "Control not found",
    backToControls: "Back to Controls",
    onThisPage: "On this page",
    primaryEvidence: "Primary Evidence",
    supplementaryEvidence: "Supplementary Evidence"
  }

  const sectionLabels = {
    simpleDefinition: "Simple Definition",
    departments: "Departments",
    purpose: "Purpose",
    keyComponents: "Key Components",
    implementationExamples: "Implementation Examples",
    evidence: "Evidence",
    faq: "FAQ",
    relationshipToOther: "Relationship To Other Controls",
    actionableSteps: "Actionable Steps",
    pitfalls: "Common Pitfalls"
  }
  const sectionIds = useMemo(
      () => SECTION_KEYS.map((k) => keyToSectionId(k)),
      []
  )
  const [control, setControl] = useState(null)
  const [loading, setLoading] = useState(true)
  const [expandedSections, setExpandedSections] = useState(() =>
      Object.fromEntries(sectionIds.map((id) => [id, true]))
  )
  const [evidencesDrawerOpen, setEvidencesDrawerOpen] = useState(false)
  const [actionableChecked, setActionableChecked] = useState({})
  const [pendingEvidenceId, setPendingEvidenceId] = useState(null)
  const [uploadingEvidenceId, setUploadingEvidenceId] = useState(null)
  const [removingFileId, setRemovingFileId] = useState(null)
  const [downloadingFileId, setDownloadingFileId] = useState(null)
  const [viewerOpen, setViewerOpen] = useState(false)
  const [viewerUrl, setViewerUrl] = useState(null)
  const [viewerEvidence, setViewerEvidence] = useState(null)
  const [showBackToTop, setShowBackToTop] = useState(false)
  const [localActive, setLocalActive] = useState(true)
  const evidenceFileInputRef = useRef(null)
  const sectionsFromApi = useMemo(() => buildSectionsFromApi(control), [control])
  const sections = useMemo(() => {
    return {
      simpleDefinition: sectionsFromApi.simpleDefinition || "",
      purpose: sectionsFromApi.purpose || "",
      keyComponents: sectionsFromApi.keyComponents || "",
      implementationExamples: sectionsFromApi.implementationExamples || "",
      evidence: sectionsFromApi.evidence || "",
      evidencePrimary: sectionsFromApi.evidencePrimary ?? [],
      evidenceSupplementary: sectionsFromApi.evidenceSupplementary ?? [],
      evidencePrimaryParsed: sectionsFromApi.evidencePrimaryParsed ?? null,
      evidenceSupplementaryParsed: sectionsFromApi.evidenceSupplementaryParsed ?? null,
      relationshipToOther: sectionsFromApi.relationshipToOther || "",
      actionableSteps: sectionsFromApi.actionableSteps ?? [],
      pitfalls: sectionsFromApi.pitfalls ?? [],
      faq: sectionsFromApi.faq ?? [],
    }
  }, [sectionsFromApi])

  const [familiesRef, setFamiliesRef] = useState([])
  const [criteriaRef, setCriteriaRef] = useState([])

  const familyLookup = useMemo(
      () => Object.fromEntries(
          (familiesRef || []).map((f) => [
            f.controlFamilyId ?? f.id,
            f.name ?? f.title
          ])
      ), [familiesRef]
  )
  const tscLookup = useMemo(
      () => {
        return Object.fromEntries((criteriaRef || []).map((c) => [c.trustServicesCriteriaId?? c.id, c.name ?? c.title]))
      },
      [criteriaRef]
  )
  useEffect(() => {
    let cancelled = false

    const loadRefs = async () => {
      try {
        const [families, criteria] = await Promise.all([
          getAllControlFamilies(),
          getAllCriteria()
        ])

        if (cancelled) return

        setFamiliesRef(families?.data ?? families ?? [])
        setCriteriaRef(criteria?.data ?? criteria ?? [])
      } catch (e) {
        console.error("Reference load failed", e)
      }
    }

    loadRefs()

    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    if (!controlId) {
      setControl(null)
      setLoading(false)
      return
    }
    let cancelled = false
    setLoading(true)
    getControlById(controlId)
        .then((data) => {
          if (cancelled) return
          setControl({
            id: data.id,
            controlCode: data.controlCode,
            title: data.controlStatement,
            familyId: data.controlFamilyId,
            tscId: data.trustServicesCriteriaId,
            policyId: data.policyId,
            isActive: data.isActive !== false,
            ...data,
          })
          setLocalActive(data.isActive !== false)
        })
        .catch(() => {
          if (!cancelled) setControl(null)
        })
        .finally(() => {
          if (!cancelled) setLoading(false)
        })
    return () => { cancelled = true }
  }, [controlId])

  const familyLabel = control ? (control.controlFamilyName ?? familyLookup[control.familyId] ?? control.familyId) || "—" : "—"
  const tscLabel = control ? (control.trustServicesCriteriaName ?? tscLookup[control.tscId] ?? control.tscId) || "—" : "—"
  const hasSharedStatus = control && control.id in statusByRow
  const isActive = control
      ? hasSharedStatus
          ? statusByRow[control.id] !== false
          : localActive
      : true

  useEffect(() => {
    if (control && !hasSharedStatus) setLocalActive(control.isActive !== false)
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

  const closeViewer = () => {
    if (viewerUrl) {
      URL.revokeObjectURL(viewerUrl)
    }
    setViewerUrl(null)
    setViewerEvidence(null)
    setViewerOpen(false)
  }

  const renderParagraphs = (text) => {
    if (!text || typeof text !== "string") return null
    return text.split(/\n\n+/).map((para, i) => (
        <p key={i}>{para.trim()}</p>
    ))
  }

  /** Build flat list of { text, nested } from lines; nested = line had leading whitespace. */
  const parsePointerLines = (str) => {
    return str
        .split(/\n/)
        .map((line) => ({ text: line.trim(), nested: /^\s+/.test(line) && line.trim().length > 0 }))
        .filter((x) => x.text.length > 0)
  }

  /** Build tree: [{ text, children: [] }]. Nested = line had leading whitespace, OR line follows a parent line (ends with : and no period). */
  const buildPointerTree = (lines) => {
    const items = []
    for (let i = 0; i < lines.length; i++) {
      const { text, nested } = lines[i]
      const prev = items[items.length - 1]
      const prevIsParent = prev && !prev.text.includes(".") && prev.text.trim().endsWith(":")
      const treatAsNested = nested || (prevIsParent && items.length > 0)
      if (treatAsNested && items.length > 0) {
        const last = items[items.length - 1]
        if (!last.children) last.children = []
        last.children.push(text)
      } else {
        items.push({ text, children: null })
      }
    }
    return items
  }

  /** Evidence as plain list: one bullet per line, no formatting. */
  const evidenceLinesToList = (text) => {
    if (!text || typeof text !== "string") return []
    return text.split(/\n/).map((l) => l.trim()).filter(Boolean)
  }

  /** Render as intro paragraph(s) + bullet list (with optional nested inner bullets). Lines with leading spaces become inner bullets. */
  const renderWithPointers = (text) => {
    if (!text || typeof text !== "string") return null
    const blocks = text.split(/\n\n+/).map((b) => b.trim()).filter(Boolean)
    if (blocks.length === 0) return null
    let intro = ""
    let lines = []
    if (blocks.length === 1) {
      lines = parsePointerLines(blocks[0])
    } else {
      intro = blocks[0]
      const rest = blocks.slice(1).join("\n\n")
      lines = parsePointerLines(rest || "")
    }
    const items = buildPointerTree(lines)
    if (items.length === 0) return intro ? renderParagraphs(intro) : null
    return (
        <>
          {intro ? renderParagraphs(intro) : null}
          <ul className="control-detail-view__pointers">
            {items.map((item, i) => (
                <li key={i}>
                  {item.text}
                  {item.children && item.children.length > 0 && (
                      <ul className="control-detail-view__pointers control-detail-view__pointers--nested">
                        {item.children.map((child, j) => (
                            <li key={j}>{child}</li>
                        ))}
                      </ul>
                  )}
                </li>
            ))}
          </ul>
        </>
    )
  }

  const reloadControl = async (id) => {
    const data = await getControlById(id)
    setControl({
      id: data.id,
      controlCode: data.controlCode,
      title: data.controlStatement,
      familyId: data.controlFamilyId,
      tscId: data.trustServicesCriteriaId,
      policyId: data.policyId,
      isActive: data.isActive !== false,
      ...data,
    })
    setLocalActive(data.isActive !== false)
  }
  
  const handleDeleteEvidenceFile = async (evidenceId, fileId) => {
    if (!control?.id) return
    try {
      setRemovingFileId(fileId)
      await deleteEvidenceFile(control.id, evidenceId, fileId)
      await reloadControl(control.id)
    } catch (err) {
      console.error("Failed to delete evidence file", err)
    } finally {
      setRemovingFileId(null)
    }
  }

  const handleViewEvidenceFile = async (evidenceId, fileId) => {
    if (!control?.id) return
    try {
      setDownloadingFileId(fileId ?? evidenceId)
      const url = await getEvidenceFileBlobUrl(control.id, evidenceId, fileId)
      if (viewerUrl) {
        URL.revokeObjectURL(viewerUrl)
      }
      const ev = (control.evidencePoints || []).find((e) => e.id === evidenceId) || null
      setViewerEvidence(ev)
      setViewerUrl(url)
      setViewerOpen(true)
    } catch (err) {
      console.error("Failed to open evidence file", err)
    } finally {
      setDownloadingFileId(null)
    }
  }

  const getFileDisplayName = (att) => {
    if (att?.fileName && String(att.fileName).trim()) return att.fileName.trim()
    if (!att?.storageKey || typeof att.storageKey !== "string") return "File"
    const parts = String(att.storageKey).replace(/\\/g, "/").split("/")
    const full = parts[parts.length - 1] || ""
    const idx = full.indexOf("_")
    return idx > 0 ? full.slice(idx + 1) : full || "File"
  }

  if (loading) {
    return (
        <div className="control-detail-view control-detail-view--loading">
          <LoadingSpinner label="Loading control..." size="large" />
        </div>
    )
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
            <h1 className="control-detail-view__control-id">{control.controlCode ?? control.id}</h1>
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
                aria-label={`Status: ${isActive ? "Active" : "Inactive"}`}
            >
              {isActive ? "Active" : "Inactive"}
            </span>
            </div>
            <div className="control-detail-view__audit-meta" aria-label="Control dates">
              <div className="control-detail-view__audit-meta-item">
                <span className="control-detail-view__audit-meta-label">Created</span>
                <DateDisplay value={control.createdAt} />
              </div>
              <div className="control-detail-view__audit-meta-item">
                <span className="control-detail-view__audit-meta-label">Last updated</span>
                <DateDisplay value={control.updatedAt} />
              </div>
            </div>
          </div>
          {canManageEvidence && (
            <Button
                variant="primary"
                className="control-detail-view__header-evidences-btn"
                onClick={() => setEvidencesDrawerOpen(true)}
            >
              Evidences
            </Button>
          )}
        </div>

        <div className="control-detail-view__layout">
          <aside className="control-detail-view__toc" aria-label="Table of Contents">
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
                      {key === "simpleDefinition" && sections.simpleDefinition && (
                          <div className="control-detail-view__prose">
                            <div className="control-detail-view__prose-body">
                              {renderParagraphs(sections.simpleDefinition)}
                            </div>
                          </div>
                      )}
                      {key === "departments" && (
                        Array.isArray(control.departmentAssignments) && control.departmentAssignments.length > 0 ? (
                          <ul className="control-detail-view__department-list">
                            {control.departmentAssignments.map((assignment, index) => (
                              <li
                                key={`${assignment.organizationName}-${assignment.projectName}-${assignment.departmentName}-${index}`}
                                className="control-detail-view__department-item"
                              >
                                <strong>{assignment.departmentName}</strong>
                                <span>
                                  {assignment.projectName}
                                  {assignment.organizationName
                                    ? ` · ${assignment.organizationName}`
                                    : ""}
                                </span>
                              </li>
                            ))}
                          </ul>
                        ) : (
                          <p className="control-detail-view__departments-empty">
                            This control is not currently assigned to a department in any active project.
                          </p>
                        )
                      )}
                      {key === "purpose" && sections.purpose && (
                          <div className="control-detail-view__prose">
                            <div className="control-detail-view__prose-body">{renderWithPointers(sections.purpose)}</div>
                          </div>
                      )}
                      {key === "keyComponents" && sections.keyComponents && (
                          <div className="control-detail-view__prose">
                            <div className="control-detail-view__prose-body">{renderWithPointers(sections.keyComponents)}</div>
                          </div>
                      )}
                      {key === "implementationExamples" && sections.implementationExamples && (
                          <div className="control-detail-view__prose">
                            <div className="control-detail-view__prose-body">{renderWithPointers(sections.implementationExamples)}</div>
                          </div>
                      )}
                      {key === "relationshipToOther" && sections.relationshipToOther && (
                          <div className="control-detail-view__prose">
                            <div className="control-detail-view__prose-body">{renderWithPointers(sections.relationshipToOther)}</div>
                          </div>
                      )}
                      {key === "evidence" && (
                          <div className="control-detail-view__evidence">
                            <div className="control-detail-view__evidence-card control-detail-view__evidence-card--primary">
                              <h3 className="control-detail-view__evidence-card-title">
                                {ui.primaryEvidence}
                              </h3>
                              {evidencePrimary.length > 0 ? (
                                  <ul className="control-detail-view__pointers">
                                    {evidencePrimary.map((item, idx) => (
                                        <li key={idx}>{item}</li>
                                    ))}
                                  </ul>
                              ) : (() => {
                                const lines = evidenceLinesToList(sections.evidencePrimaryParsed || sections.evidence)
                                return lines.length > 0 ? (
                                    <ul className="control-detail-view__pointers">
                                      {lines.map((line, idx) => (
                                          <li key={idx}>{line}</li>
                                      ))}
                                    </ul>
                                ) : null
                              })()}
                            </div>
                            <div className="control-detail-view__evidence-card control-detail-view__evidence-card--supplementary">
                              <h3 className="control-detail-view__evidence-card-title">
                                {ui.supplementaryEvidence}
                              </h3>
                              {evidenceSupplementary.length > 0 ? (
                                  <ul className="control-detail-view__pointers">
                                    {evidenceSupplementary.map((item, idx) => (
                                        <li key={idx}>{item}</li>
                                    ))}
                                  </ul>
                              ) : (() => {
                                const lines = evidenceLinesToList(sections.evidenceSupplementaryParsed)
                                return lines.length > 0 ? (
                                    <ul className="control-detail-view__pointers">
                                      {lines.map((line, idx) => (
                                          <li key={idx}>{line}</li>
                                      ))}
                                    </ul>
                                ) : null
                              })()}
                            </div>
                          </div>
                      )}
                      {key === "faq" && faq.length > 0 && (
                          <dl className="control-detail-view__faq">
                            {faq.map((item, idx) => (
                                <React.Fragment key={idx}>
                                  <dt className="control-detail-view__faq-q">
                                    <span className="control-detail-view__faq-label" aria-hidden>Q</span>
                                    {item.question}
                                  </dt>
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
                                <div className="control-detail-view__prose-body">{renderWithPointers(typeof pitfalls === "string" ? pitfalls : "")}</div>
                            )}
                          </div>
                      )}
                    </div>
                  </section>
              )
            })}
          </main>
        </div>

        {isDepartmentHead && !control.projectNames?.length && (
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
              onChange={async (e) => {
                const fileInput = e.currentTarget
                const files = Array.from(fileInput.files ?? [])
                if (!files?.length) return
                try {
                  const evidencePoints = control?.evidencePoints || []

                  if (!evidencePoints.length) {
                    await dialog.alert({
                      title: "Evidence unavailable",
                      message: "No evidence points available for this control.",
                    })
                    return
                  }
                  const evidenceId = pendingEvidenceId || evidencePoints[0].id
                  setUploadingEvidenceId(evidenceId)
                  for (const file of files) {
                    const comment = await dialog.prompt({
                      title: "Add evidence comment",
                      message: "Enter comment for this evidence",
                      inputLabel: "Comment",
                    })

                    if (comment === null) {
                      return
                    }

                    if (!comment.trim()) {
                      await dialog.alert({
                        title: "Comment required",
                        message: "Comment is required",
                      })
                      return
                    }

                    await attachEvidenceFile(control.id, evidenceId, file, comment)
                  }
                  await reloadControl(control.id)
                } catch (error) {
                  console.error("Evidence upload failed", error)
                } finally {
                  setUploadingEvidenceId(null)
                  fileInput.value = ""
                }
              }}
          />
          {control?.evidencePoints && control.evidencePoints.length > 0 ? (
              <ul className="control-detail-view__attached-list">
                {control.evidencePoints.map((ev) => {
                  const attachments = Array.isArray(ev.attachments) ? ev.attachments : []
                  const isUploading = uploadingEvidenceId === ev.id
                  return (
                      <li key={ev.id} className="control-detail-view__attached-item">
                        <div className="control-detail-view__attached-info">
                    <span className="control-detail-view__attached-name">
                      {ev.description || "Evidence"}
                    </span>
                          <span className="control-detail-view__attached-meta">
                      {ev.type || "PRIMARY"}
                            {attachments.length > 0 ? ` • ${attachments.length} file(s)` : " • No file"}
                    </span>
                        </div>
                        <div className="control-detail-view__attached-nested">
                          {attachments.map((att) => {
                            const isDownloading = downloadingFileId === att.id
                            const isRemoving = removingFileId === att.id
                            const isBusy = isDownloading || isRemoving
                            return (
                                <div key={att.id} className="control-detail-view__attached-file-row">
                                  <span className="control-detail-view__attached-file-name">{getFileDisplayName(att)}</span>
                                  <span className="control-detail-view__attached-file-comment">{att.comment || "—"}</span>
                                  <DateDisplay value={att.createdAt} emptyLabel="—" className="control-detail-view__attached-file-date" />
                                  <div className="control-detail-view__attached-file-actions">
                                    <Button
                                        variant="icon"
                                        icon={isDownloading ? undefined : iconEye}
                                        loading={isDownloading}
                                        aria-label="View"
                                        title="View"
                                        className="control-detail-view__attached-action-btn"
                                        onClick={() => handleViewEvidenceFile(ev.id, att.id)}
                                        disabled={isBusy}
                                    />
                                    <button
                                        type="button"
                                        className="control-detail-view__attached-remove"
                                        onClick={() => handleDeleteEvidenceFile(ev.id, att.id)}
                                        disabled={isBusy}
                                        aria-busy={isRemoving || undefined}
                                    >
                                      {isRemoving && <LoadingSpinner size="small" />}
                                      {isRemoving ? "Removing…" : "Remove"}
                                    </button>
                                  </div>
                                </div>
                            )
                          })}
                          <div className="control-detail-view__attached-attach-row">
                            <button
                                type="button"
                                className="control-detail-view__attach-evidence"
                                onClick={() => {
                                  setPendingEvidenceId(ev.id)
                                  evidenceFileInputRef.current?.click()
                                }}
                                disabled={isUploading}
                                aria-busy={isUploading || undefined}
                            >
                              {isUploading && <LoadingSpinner size="small" />}
                              {isUploading ? "Uploading…" : "Attach file"}
                            </button>
                          </div>
                        </div>
                      </li>
                  )
                })}
              </ul>
          ) : (
              <p className="control-detail-view__attached-empty">No evidence points defined for this control.</p>
          )}
        </Drawer>
        )}

        {(isOrgAdmin || (isDepartmentHead && Boolean(control.projectNames?.length))) && (
          <ManageEvidenceDrawer
            open={evidencesDrawerOpen}
            onClose={() => setEvidencesDrawerOpen(false)}
            controlId={control.id}
            controlCode={control.controlCode ?? control.id}
            projectScoped={Boolean(control.projectNames?.length)}
          />
        )}

        {isPortalAdmin && (
          <ManageEvidenceDrawer
            open={evidencesDrawerOpen}
            onClose={() => setEvidencesDrawerOpen(false)}
            controlId={control.id}
            controlCode={control.controlCode ?? control.id}
          />
        )}

        <Drawer
            open={viewerOpen}
            onClose={closeViewer}
            title={viewerEvidence?.description || "Evidence file"}
        >
          {viewerUrl ? (
              <div className="control-detail-view__file-viewer">
                <embed
                    key={viewerUrl}
                    src={viewerUrl}
                    type="application/pdf"
                    title="Evidence PDF"
                    className="control-detail-view__file-viewer-frame"
                />
              </div>
          ) : (
              <p>No file to display.</p>
          )}
        </Drawer>

        {showBackToTop && (
            <Button
                variant="primary"
                className="control-detail-view__back-to-top"
                onClick={handleBackToTop}
                aria-label="Back to Top"
            >
              Back to top
            </Button>
        )}
      </div>
  )
}
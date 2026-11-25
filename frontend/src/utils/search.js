/**
 * Search helpers: case-insensitive, whitespace-tolerant text matching.
 */

/** Lowercase, collapse repeated spaces and trim: "  Access   CONTROL " -> "access control" */
export const normalizeSearchText = (text) =>
  String(text ?? "").toLowerCase().replace(/\s+/g, " ").trim()

/** Keep only letters and digits: "CC 6.1" / "cc-6.1" -> "cc61" (for comparing codes) */
export const normalizeCode = (text) => normalizeSearchText(text).replace(/[^a-z0-9]/g, "")

/**
 * True when every word of the query appears in at least one of the fields
 * (any order, any case). An empty query matches everything.
 */
export const matchesSearch = (query, fields) => {
  const words = normalizeSearchText(query).split(" ").filter(Boolean)
  if (words.length === 0) return true

  const normalizedFields = fields.map(normalizeSearchText)
  return words.every((word) => normalizedFields.some((field) => field.includes(word)))
}

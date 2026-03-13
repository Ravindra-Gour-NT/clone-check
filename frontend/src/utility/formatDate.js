/**
 * Pad number to two digits.
 * @param {number} n
 * @returns {string}
 */
function pad2(n) {
  return String(n).padStart(2, "0")
}

/**
 * Returns a date as YYYY-MM-DD (local date).
 * @param {string|Date|number} date
 * @returns {string}
 */
export function formatDate(date) {
  if (!date) return ""
  const d = new Date(date)
  if (Number.isNaN(d.getTime())) return ""
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
}

/**
 * Returns a date as YYYY-MM-DD HH:mm (local date and time, 24h).
 * Same format everywhere in the UI.
 * @param {string|Date|number} date
 * @returns {string}
 */
export function formatDateTime(date) {
  if (!date) return ""
  const d = new Date(date)
  if (Number.isNaN(d.getTime())) return ""
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`
}
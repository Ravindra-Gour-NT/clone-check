/**
 * Returns a date as YYYY-MM-DD (local date, using ISO date part).
 * @param {Date} date
 * @returns {string}
 */
export function formatDate(date) {
  if (!date) return ""

  const d = new Date(date)
  return d.toISOString().slice(0, 10)
}
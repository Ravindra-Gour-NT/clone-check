/**
 * Returns a date as YYYY-MM-DD (local date, using ISO date part).
 * @param {Date} date
 * @returns {string}
 */
export function formatDate(date) {
  return date.toISOString().slice(0, 10)
}

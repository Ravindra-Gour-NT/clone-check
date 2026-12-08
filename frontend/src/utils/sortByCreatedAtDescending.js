export function sortByCreatedAtDescending(items) {
  return [...items].sort((a, b) => {
    const dateA = Date.parse(a?.createdAt ?? a?.organization?.createdAt ?? "")
    const dateB = Date.parse(b?.createdAt ?? b?.organization?.createdAt ?? "")
    const hasDateA = Number.isFinite(dateA)
    const hasDateB = Number.isFinite(dateB)

    if (hasDateA !== hasDateB) {
      return hasDateA ? -1 : 1
    }

    if (hasDateA && dateA !== dateB) {
      return dateB - dateA
    }

    const idA = Number(a?.id)
    const idB = Number(b?.id)

    if (Number.isFinite(idA) && Number.isFinite(idB) && idA !== idB) {
      return idB - idA
    }

    return 0
  })
}

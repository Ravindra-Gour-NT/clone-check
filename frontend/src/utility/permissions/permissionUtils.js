/**
 * Filter navigation items by user permission list.
 * @param {Array<{ key: string, permission?: string }>} navConfig
 * @param {string[]} userPermissions
 * @returns {Array} Filtered nav items (returns all when permissions not used yet)
 */
export function filterNavigationByPermission(navConfig, userPermissions) {
  if (!Array.isArray(navConfig)) return []
  if (!userPermissions?.length) return navConfig
  return navConfig.filter(
    (item) => !item.permission || userPermissions.includes(item.permission)
  )
}

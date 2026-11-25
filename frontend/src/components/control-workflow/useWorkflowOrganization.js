import { useEffect, useState } from "react"
import { getOrganizations } from "../../service/OrganizationApi.js"
import { getAuthClaims } from "../../utils/authClaims.js"

/**
 * Organization the workflow screens work in. Org users use their own organization (from the JWT);
 * Portal Admins have none, so they pick one from the organization list.
 *
 * @returns {{ claims: object, orgId: number|null, setOrgId: Function, organizations: object[], needsPicker: boolean }}
 */
export function useWorkflowOrganization() {
  const [claims] = useState(() => getAuthClaims())
  const needsPicker = !claims.organizationId
  const [orgId, setOrgId] = useState(claims.organizationId)
  const [organizations, setOrganizations] = useState([])

  useEffect(() => {
    if (!needsPicker) return
    let cancelled = false
    getOrganizations({ status: "ALL", size: 200 })
      .then((page) => {
        if (cancelled) return
        const list = page?.content ?? []
        setOrganizations(list)
        if (list.length > 0) setOrgId((current) => current ?? list[0].id)
      })
      .catch(() => !cancelled && setOrganizations([]))
    return () => {
      cancelled = true
    }
  }, [needsPicker])

  return { claims, orgId, setOrgId, organizations, needsPicker }
}

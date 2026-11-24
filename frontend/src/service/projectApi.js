import api from "./service.js"

export async function getProjects({ page = 0, size = 20, organizationId } = {}) {
  const { data } = await api.get("/api/projects", {
    params: {
      page,
      size,
      ...(organizationId == null ? {} : { organizationId }),
    },
  })
  return data
}

export async function getProject(id) {
  const { data } = await api.get(`/api/projects/${id}`)
  return data
}

export async function createProject(project) {
  const { data } = await api.post("/api/projects", project)
  return data
}

export async function updateProject(id, { name, status }) {
  const { data } = await api.put(`/api/projects/${id}`, { name, status })
  return data
}

export async function deleteProject(id) {
  await api.delete(`/api/projects/${id}`)
}

export async function getProjectControls(projectId) {
  const { data } = await api.get(`/api/projects/${projectId}/controls`)
  return data
}

export async function updateProjectControlScope(projectId, projectControlId, { isDisabled, reason }) {
  const { data } = await api.patch(
    `/api/projects/${projectId}/controls/${projectControlId}/scope`,
    { isDisabled, reason },
  )
  return data
}

export async function addProjectControl(projectId, { controlId, reason }) {
  const { data } = await api.post(`/api/projects/${projectId}/controls`, { controlId, reason })
  return data
}

export async function assignProjectControlDepartment(projectId, projectControlId, departmentId) {
  const { data } = await api.put(
    `/api/projects/${projectId}/controls/${projectControlId}/department`,
    { departmentId },
  )
  return data
}
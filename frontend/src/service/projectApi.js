import api from "./service.js"

export async function getProjects() {
  const { data } = await api.get("/api/projects")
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

export async function updateProject(id, project) {
  const { data } = await api.put(`/api/projects/${id}`, project)
  return data
}

export async function deleteProject(id) {
  await api.delete(`/api/projects/${id}`)
}
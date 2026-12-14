import api from "./service.js"

const evidencePointsPath = (projectId, projectControlId) =>
  `/api/v1/project-control-evidence/projects/${projectId}/controls/${projectControlId}/evidence-points`

export async function getEvidenceProjectsForControl(controlId) {
  const { data } = await api.get(`/api/v1/project-control-evidence/controls/${controlId}/projects`)
  return data
}

export async function getProjectControlEvidencePoints(projectId, projectControlId) {
  const { data } = await api.get(evidencePointsPath(projectId, projectControlId))
  return data
}

export async function attachProjectControlEvidenceFile(
  projectId,
  projectControlId,
  evidenceId,
  file,
  comment
) {
  const formData = new FormData()
  formData.append("file", file)
  formData.append("comment", comment)
  await api.post(
    `${evidencePointsPath(projectId, projectControlId)}/${evidenceId}/files`,
    formData,
    { headers: { "Content-Type": "multipart/form-data" } }
  )
}

export async function getProjectControlEvidenceFileBlobUrl(
  projectId,
  projectControlId,
  evidenceId,
  fileId
) {
  const response = await api.get(
    `${evidencePointsPath(projectId, projectControlId)}/${evidenceId}/files/${fileId}`,
    { responseType: "blob" }
  )
  const contentType = response.headers?.["content-type"] || response.data?.type || "application/pdf"
  return URL.createObjectURL(new Blob([response.data], { type: contentType.split(";")[0] }))
}

export async function deleteProjectControlEvidenceFile(
  projectId,
  projectControlId,
  evidenceId,
  fileId
) {
  await api.delete(
    `${evidencePointsPath(projectId, projectControlId)}/${evidenceId}/files/${fileId}`
  )
}

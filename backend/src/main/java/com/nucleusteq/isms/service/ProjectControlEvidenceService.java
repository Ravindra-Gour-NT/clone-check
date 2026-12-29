package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ProjectEvidenceFileDto;
import com.nucleusteq.isms.dto.ProjectEvidencePointDto;
import com.nucleusteq.isms.dto.ProjectEvidenceProjectOptionDto;
import com.nucleusteq.isms.enums.EvidenceStatus;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ControlEvidence;
import com.nucleusteq.isms.model.Evidence;
import com.nucleusteq.isms.model.ProjectControl;
import com.nucleusteq.isms.model.ProjectControlEvidenceFile;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.ControlEvidenceRepository;
import com.nucleusteq.isms.repository.ControlRepository;
import com.nucleusteq.isms.repository.EvidenceRepository;
import com.nucleusteq.isms.repository.ProjectControlEvidenceFileRepository;
import com.nucleusteq.isms.repository.ProjectControlRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.utils.AuditConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectControlEvidenceService {

    private final AuthorizationService authorizationService;
    private final OrganizationCatalogScopeService catalogScope;
    private final ProjectControlRepository projectControlRepository;
    private final ProjectControlEvidenceFileRepository projectEvidenceFileRepository;
    private final EvidenceRepository evidenceRepository;
    private final ControlRepository controlRepository;
    private final ControlEvidenceRepository controlEvidenceRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<ProjectEvidenceProjectOptionDto> getProjectOptions(Long controlId) {
        authorizationService.validateAnyRole(UserRoleType.ORG_ADMIN, UserRoleType.DEPT_HEAD);
        Control control = controlRepository.findByIdWithAssociations(controlId)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));
        if (!catalogScope.canViewControl(control)) {
            throw new AccessDeniedException("You cannot access this control");
        }

        Long organizationId = authorizationService.getCurrentContext().getOrganizationId();
        if (organizationId == null) {
            throw new AccessDeniedException("Your account is not associated with an organization");
        }
        boolean orgAdmin = authorizationService.getCurrentContext().hasRole(UserRoleType.ORG_ADMIN);
        java.util.Set<Long> deptIds = authorizationService.getCurrentContext().getDepartmentIds();
        return projectControlRepository.findEvidenceProjectOptions(
                        organizationId, control.getControlCode())
                .stream()
                .filter(pc -> orgAdmin || (pc.getAssignedDept() != null
                        && deptIds != null
                        && deptIds.contains(pc.getAssignedDept().getId())))
                .map(projectControl -> new ProjectEvidenceProjectOptionDto(
                        projectControl.getProject().getId(),
                        projectControl.getProject().getName(),
                        projectControl.getId(),
                        projectControl.getCurrentStatus(),
                        isFinalized(projectControl)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProjectEvidencePointDto> getEvidencePoints(
            Long projectId,
            Long projectControlId
    ) {
        ScopedControl scoped = loadScopedControl(projectId, projectControlId, false);
        List<Evidence> submittedWorkflowEvidence = evidenceRepository
                .findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
                        scoped.projectControl().getId(), EvidenceStatus.SUBMITTED);
        return controlEvidenceRepository
                .findByControlControlIdOrderByTypeAscSortOrderAsc(scoped.control().getControlId())
                .stream()
                .map(point -> new ProjectEvidencePointDto(
                        point.getId(),
                        point.getType() != null ? point.getType().name() : null,
                        point.getDescription(),
                        point.getSortOrder(),
                        getAttachments(scoped.projectControl().getId(), point, submittedWorkflowEvidence)))
                .toList();
    }

    @Transactional
    public ProjectEvidenceFileDto attachFile(
            Long projectId,
            Long projectControlId,
            Long evidenceId,
            MultipartFile file,
            String comment
    ) throws IOException {
        ScopedControl scoped = loadScopedControl(projectId, projectControlId, true);
        ensureNotFinalized(scoped.projectControl());
        ControlEvidence evidence = loadEvidencePoint(scoped.control(), evidenceId);
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Comment is required for evidence upload");
        }

        User actor = userRepository.findById(authorizationService.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
        String storageKey = fileStorageService.saveProjectEvidenceFile(
                file,
                scoped.projectControl().getOrganization().getId(),
                projectId,
                projectControlId,
                evidenceId);
        try {
            ProjectControlEvidenceFile attachment = new ProjectControlEvidenceFile();
            attachment.setProjectControl(scoped.projectControl());
            attachment.setControlEvidence(evidence);
            attachment.setStorageKey(storageKey);
            attachment.setFileName(safeFileName(file));
            attachment.setContentType(file.getContentType());
            attachment.setComment(comment.trim());
            attachment.setUploadedBy(actor);
            attachment = projectEvidenceFileRepository.save(attachment);
            auditService.record(
                    AuditConstants.ENTITY_PROJECT_CONTROL_EVIDENCE_FILE,
                    attachment.getId(),
                    scoped.projectControl().getOrganization().getId(),
                    AuditConstants.ACTION_UPLOAD,
                    comment.trim(),
                    null,
                    AuditService.values(
                            "projectId", projectId,
                            "projectControlId", projectControlId,
                            "evidencePointId", evidenceId,
                            "fileName", attachment.getFileName(),
                            "contentType", attachment.getContentType(),
                            "sizeBytes", file.getSize()));
            return toDto(attachment);
        } catch (RuntimeException exception) {
            fileStorageService.deleteEvidenceFile(storageKey);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public ProjectControlEvidenceFile getFile(
            Long projectId,
            Long projectControlId,
            Long evidenceId,
            Long fileId
    ) {
        ScopedControl scoped = loadScopedControl(projectId, projectControlId, false);
        ControlEvidence evidence = loadEvidencePoint(scoped.control(), evidenceId);
        return projectEvidenceFileRepository
                .findByIdAndProjectControlIdAndControlEvidenceIdIn(
                        fileId, projectControlId, evidenceIdsFor(evidence))
                .orElseThrow(() -> new ResourceNotFoundException("Evidence file not found"));
    }

    @Transactional
    public void deleteFile(
            Long projectId,
            Long projectControlId,
            Long evidenceId,
            Long fileId
    ) {
        ScopedControl scoped = loadScopedControl(projectId, projectControlId, true);
        ensureNotFinalized(scoped.projectControl());
        ControlEvidence evidence = loadEvidencePoint(scoped.control(), evidenceId);
        ProjectControlEvidenceFile attachment = projectEvidenceFileRepository
                .findByIdAndProjectControlIdAndControlEvidenceIdIn(
                        fileId, projectControlId, evidenceIdsFor(evidence))
                .orElseThrow(() -> new ResourceNotFoundException("Evidence file not found"));
        auditService.record(
                AuditConstants.ENTITY_PROJECT_CONTROL_EVIDENCE_FILE,
                attachment.getId(),
                scoped.projectControl().getOrganization().getId(),
                AuditConstants.ACTION_DELETE,
                "Project control evidence attachment removed",
                AuditService.values(
                        "fileName", attachment.getFileName(),
                        "projectId", projectId,
                        "projectControlId", projectControlId),
                null);
        fileStorageService.deleteEvidenceFile(attachment.getStorageKey());
        projectEvidenceFileRepository.delete(attachment);
    }

    public Resource getFileResource(String storageKey) throws IOException {
        return fileStorageService.getEvidenceFileResource(storageKey);
    }

    private List<ProjectEvidenceFileDto> getAttachments(
            Long projectControlId,
            ControlEvidence evidence,
            List<Evidence> submittedWorkflowEvidence
    ) {
        List<Long> matchingIds = evidenceIdsFor(evidence);
        List<ProjectEvidenceFileDto> adminFiles = projectEvidenceFileRepository
                .findByProjectControlIdAndControlEvidenceIdInOrderByCreatedAtDesc(
                        projectControlId, matchingIds)
                .stream()
                .map(this::toDto)
                .toList();
        List<ProjectEvidenceFileDto> workflowFiles = submittedWorkflowEvidence.stream()
                .filter(item -> item.getEvidencePoint() != null
                        && matchingIds.contains(item.getEvidencePoint().getId()))
                .map(this::toWorkflowDto)
                .toList();
        List<ProjectEvidenceFileDto> combined = new java.util.ArrayList<>(adminFiles.size() + workflowFiles.size());
        combined.addAll(adminFiles);
        combined.addAll(workflowFiles);
        combined.sort(java.util.Comparator.comparing(
                ProjectEvidenceFileDto::getCreatedAt,
                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())));
        return combined;
    }

    private List<Long> evidenceIdsFor(ControlEvidence evidence) {
        if (evidence.getSourceEvidence() == null) {
            return List.of(evidence.getId());
        }
        return List.of(evidence.getId(), evidence.getSourceEvidence().getId());
    }

    private ScopedControl loadScopedControl(Long projectId, Long projectControlId, boolean writeAccess) {
        if (writeAccess) {
            requireOrganizationAdmin();
        } else {
            authorizationService.validateAnyRole(UserRoleType.ORG_ADMIN, UserRoleType.DEPT_HEAD);
        }
        ProjectControl projectControl = projectControlRepository
                .findByIdAndProjectId(projectControlId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project control not found"));
        authorizationService.validateOrganizationAccess(projectControl.getOrganization().getId());
        if (!writeAccess && !authorizationService.getCurrentContext().hasRole(UserRoleType.ORG_ADMIN)) {
            if (projectControl.getAssignedDept() == null) {
                throw new AccessDeniedException("You cannot access evidence for this control");
            }
            authorizationService.validateDepartmentAccess(projectControl.getAssignedDept().getId());
        }
        if (writeAccess && "ARCHIVED".equalsIgnoreCase(projectControl.getProject().getStatus())) {
            throw new AccessDeniedException("Archived project evidence cannot be managed");
        }
        Control control = controlRepository.findByControlCodeAndOrganization_Id(
                        projectControl.getControlLibrary().getCode(),
                        projectControl.getOrganization().getId())
                .or(() -> controlRepository.findByControlCodeAndOrganizationIsNull(
                        projectControl.getControlLibrary().getCode()))
                .orElseThrow(() -> new ResourceNotFoundException("Control not found for project control"));
        return new ScopedControl(projectControl, control);
    }

    private boolean isFinalized(ProjectControl projectControl) {
        return ProjectControlStatus.FINALIZED.name().equalsIgnoreCase(projectControl.getCurrentStatus());
    }

    private void ensureNotFinalized(ProjectControl projectControl) {
        if (isFinalized(projectControl)) {
            throw new IllegalArgumentException(
                    "Control is FINALIZED and locked; evidence cannot be added or removed");
        }
    }

    private ControlEvidence loadEvidencePoint(Control control, Long evidenceId) {
        ControlEvidence evidence = controlEvidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence point not found"));
        if (evidence.getControl() == null
                || !evidence.getControl().getControlId().equals(control.getControlId())) {
            throw new ResourceNotFoundException("Evidence point does not belong to this project control");
        }
        return evidence;
    }

    private void requireOrganizationAdmin() {
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);
    }

    private String safeFileName(MultipartFile file) {
        String fileName = file.getOriginalFilename();
        if (fileName != null) {
            int lastSeparator = Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\'));
            fileName = fileName.substring(lastSeparator + 1).trim();
        }
        if (fileName == null || fileName.isBlank()) {
            return "attachment";
        }
        if (fileName.length() > 255) {
            throw new IllegalArgumentException("File name must not exceed 255 characters");
        }
        return fileName;
    }

    private ProjectEvidenceFileDto toDto(ProjectControlEvidenceFile attachment) {
        return new ProjectEvidenceFileDto(
                attachment.getId(),
                attachment.getFileName(),
                attachment.getContentType(),
                attachment.getComment(),
                attachment.getCreatedAt(),
                "ADMIN");
    }

    private ProjectEvidenceFileDto toWorkflowDto(Evidence evidence) {
        String fileName = evidence.getFileName() == null ? "" : evidence.getFileName().toLowerCase(java.util.Locale.ROOT);
        String contentType = fileName.endsWith(".pdf") ? "application/pdf"
                : fileName.endsWith(".png") ? "image/png"
                : (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) ? "image/jpeg"
                : "application/octet-stream";
        return new ProjectEvidenceFileDto(
                evidence.getId(),
                evidence.getFileName(),
                contentType,
                evidence.getDescription(),
                evidence.getUploadedAt(),
                "WORKFLOW");
    }

    private record ScopedControl(ProjectControl projectControl, Control control) {
    }
}

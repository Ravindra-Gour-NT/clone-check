package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.workflow.*;
import com.nucleusteq.isms.enums.EvidenceStatus;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.enums.WorkflowQueueStage;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ControlEvidence;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.utils.AuditConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Milestone 4: 12-Step FSM Workflow Engine (BE-2).
 *
 * <pre>
 * ALLOCATED_DEPT -> ALLOCATED_COLLECTOR -> IN_PROGRESS -> SELF_REVIEW -> SUBMITTED
 *   -> (dept accept) DEPT_ACCEPTED (project gate) ORG_REVIEW -> INTERNAL_ACCEPTED
 *   -> (external start) EXTERNAL_REVIEW -> (external accept) EXTERNAL_ACCEPTED -> FINALIZED (system)
 * Rejections: dept/org reject -> INTERNAL_REJECTED -> IN_PROGRESS on collector rework start;
 * external gap -> DEPT_REVIEW (comment required)
 * </pre>
 * Enforces allowed state transitions, role/assignment checks, FINALIZED lock,
 * mandatory rejection/gap comments, evidence persistence, and immutable audit history.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkflowFsmService {

    /** Project-control evidence is PDF/JPG/PNG, max 5 MB. */
    static final long MAX_EVIDENCE_BYTES = 5L * 1024 * 1024;
    /**
     * Storage slot used for project-control evidence keys ({projectControlId}/0/{uuid}_{name});
     * MVP-1 control evidence ids start at 1, so keys never clash.
     */
    private static final long PROJECT_EVIDENCE_SLOT = 0L;

    private final ProjectControlRepository projectControlRepository;
    private final CollectorAssignmentRepository collectorAssignmentRepository;
    private final EvidenceRepository evidenceRepository;
    private final ControlRepository controlRepository;
    private final ControlEvidenceRepository controlEvidenceRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final UserRoleMappingRepository userRoleMappingRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final AuthorizationService authorizationService;
    private final ProjectControlHelper helper;
    private final FileStorageService fileStorageService;
    private final GoogleDriveFileService googleDriveFileService;
    private final AuditService auditService;
    private final EmailService emailService;

    /**
     * Stores an evidence file as a draft for the assigned collector to self-review.
     */
    @Transactional
    public EvidenceUploadResponse uploadEvidenceFile(
            Long projectId, Long controlId, Long evidencePointId, MultipartFile file, String comment) {
        authorizationService.validateAnyRole(
                UserRoleType.EVIDENCE_COLLECTOR);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        helper.ensureNotFinalized(pc);
        helper.ensureNotDisabled(pc);
        User actor = helper.loadCurrentUser();
        if (!authorizationService.getCurrentContext().hasRole(UserRoleType.EVIDENCE_COLLECTOR)
                || pc.getAssignedUser() == null
                || !pc.getAssignedUser().getUserId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Only the assigned evidence collector can upload evidence");
        }
        if (!Set.of(
                ProjectControlStatus.ALLOCATED_COLLECTOR.name(),
                ProjectControlStatus.IN_PROGRESS.name(),
                ProjectControlStatus.SELF_REVIEW.name(),
                ProjectControlStatus.INTERNAL_REJECTED.name()).contains(pc.getCurrentStatus())) {
            throw new IllegalArgumentException(
                    "Evidence can only be uploaded before self-review (current: "
                            + pc.getCurrentStatus() + ")");
        }
        if (comment == null || comment.trim().length() < 5 || comment.trim().length() > 1000) {
            throw new IllegalArgumentException("Evidence comment must be between 5 and 1000 characters");
        }
        ControlEvidence evidencePoint = loadEvidencePoint(pc, evidencePointId);
        if (evidencePoint == null) {
            throw new ResourceNotFoundException("Evidence point not found for this control");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Evidence file is required");
        }
        if (file.getSize() > MAX_EVIDENCE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "File size exceeds 5MB limit");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().trim();
        int separator = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        name = name.substring(separator + 1);
        String extension = name.contains(".")
                ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)
                : "";
        String contentType = file.getContentType();
        boolean supportedType = switch (extension) {
            case "pdf" -> contentType == null || contentType.equalsIgnoreCase("application/pdf")
                    || contentType.equalsIgnoreCase("application/octet-stream");
            case "jpg", "jpeg" -> contentType == null || contentType.equalsIgnoreCase("image/jpeg")
                    || contentType.equalsIgnoreCase("application/octet-stream");
            case "png" -> contentType == null || contentType.equalsIgnoreCase("image/png")
                    || contentType.equalsIgnoreCase("application/octet-stream");
            default -> false;
        };
        if (!supportedType) {
            throw new IllegalArgumentException("Only PDF, JPG, and PNG files are accepted");
        }
        if (name.isBlank() || name.length() > 255) {
            throw new IllegalArgumentException("Evidence filename must be between 1 and 255 characters");
        }

        String key = null;
        try {
            key = fileStorageService.saveEvidenceFile(file, pc.getId(), PROJECT_EVIDENCE_SLOT);
            Evidence draft = Evidence.builder()
                    .projectControl(pc)
                    .organization(pc.getOrganization())
                    .evidencePoint(evidencePoint)
                    .evidenceStatus(EvidenceStatus.DRAFT)
                    .build();
            draft.setFileUrl(key);
            draft.setFileName(name);
            draft.setDescription(comment.trim());
            draft.setUploadedBy(actor);
            Evidence savedDraft = evidenceRepository.save(draft);
            auditService.record(
                    AuditConstants.ENTITY_EVIDENCE,
                    savedDraft.getId(),
                    pc.getOrganization().getId(),
                    "EVIDENCE_DRAFT_UPLOADED",
                    comment.trim(),
                    null,
                    AuditService.values(
                            "projectControlId", pc.getId(),
                            "evidencePointId", evidencePoint.getId(),
                            "evidenceType", evidencePoint.getType().name(),
                            "fileName", name,
                            "sizeBytes", file.getSize(),
                            "evidenceStatus", EvidenceStatus.DRAFT.name()
                    )
            );
            log.info("Stored evidence file for project control id={} key={}", pc.getId(), key);
            return EvidenceUploadResponse.builder()
                    .evidenceId(savedDraft.getId())
                    .evidencePointId(evidencePoint.getId())
                    .evidenceType(evidencePoint.getType().name())
                    .fileUrl(key)
                    .fileName(name)
                    .sizeBytes(file.getSize())
                    .build();
        } catch (IOException e) {
            if (key != null) {
                fileStorageService.deleteEvidenceFile(key);
            }
            throw new IllegalStateException("Could not store evidence file", e);
        } catch (RuntimeException e) {
            if (key != null) {
                fileStorageService.deleteEvidenceFile(key);
            }
            throw e;
        }
    }

    /**
     * Imports a file selected via Google Drive Picker into the collector's draft evidence.
     * Reuses the same validation, storage, and audit pipeline as computer uploads.
     */
    @Transactional
    public EvidenceUploadResponse importEvidenceFromDrive(
            Long projectId, Long controlId, GoogleDriveImportRequest request) {
        MultipartFile file = googleDriveFileService.fetchAsMultipartFile(
                request.getFileId(),
                request.getAccessToken(),
                MAX_EVIDENCE_BYTES);
        EvidenceUploadResponse uploaded = uploadEvidenceFile(
                projectId,
                controlId,
                request.getEvidencePointId(),
                file,
                request.getComment());
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        auditService.record(
                AuditConstants.ENTITY_EVIDENCE,
                uploaded.getEvidenceId(),
                pc.getOrganization().getId(),
                "EVIDENCE_DRIVE_IMPORTED",
                request.getComment().trim(),
                null,
                AuditService.values(
                        "projectControlId", pc.getId(),
                        "evidencePointId", uploaded.getEvidencePointId(),
                        "driveFileId", request.getFileId(),
                        "fileName", uploaded.getFileName(),
                        "source", "GOOGLE_DRIVE"
                )
        );
        return uploaded;
    }

    private ControlEvidence loadEvidencePoint(ProjectControl pc, Long evidencePointId) {
        Control sourceControl = controlRepository.findByControlCode(pc.getControlLibrary().getCode())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No evidence points are configured for control " + pc.getControlLibrary().getCode()));
        return controlEvidenceRepository.findById(evidencePointId)
                .filter(point -> point.getControl() != null
                        && sourceControl.getControlId().equals(point.getControl().getControlId()))
                .orElse(null);
    }

    private void requirePrimaryDraftEvidence(Long controlId) {
        boolean hasPrimaryDraft = evidenceRepository
                .findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
                        controlId, EvidenceStatus.DRAFT)
                .stream()
                .anyMatch(evidence -> evidence.getEvidencePoint() != null
                        && ControlEvidence.EvidenceType.PRIMARY.equals(evidence.getEvidencePoint().getType()));
        if (!hasPrimaryDraft) {
            throw new IllegalArgumentException("Primary evidence is required");
        }
    }

    /** Loads a stored evidence file after checking it belongs to the control the caller can access. */
    @Transactional(readOnly = true)
    public Evidence loadEvidenceForDownload(Long projectId, Long controlId, Long evidenceId) {
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        authorizationService.validateAnyRole(
                UserRoleType.EVIDENCE_COLLECTOR, UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR, UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.EXTERNAL_AUDITOR, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        validateCollectorOwnershipIfCollectorOnly(pc, helper.loadCurrentUser());
        validateDeptScopeIfDeptScoped(pc);
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .filter(e -> e.getProjectControl() != null && controlId.equals(e.getProjectControl().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + evidenceId));
        if (evidence.getEvidenceStatus() == EvidenceStatus.DRAFT
                && (!authorizationService.getCurrentContext().hasRole(UserRoleType.EVIDENCE_COLLECTOR)
                || pc.getAssignedUser() == null
                || !pc.getAssignedUser().getUserId().equals(helper.loadCurrentUser().getUserId()))) {
            throw new AccessDeniedException("Only the assigned evidence collector can view a draft evidence file");
        }
        return evidence;
    }

    /** Deletes a draft evidence file uploaded by the assigned collector before submission. */
    @Transactional
    public void deleteDraftEvidence(Long projectId, Long controlId, Long evidenceId) {
        authorizationService.validateRole(UserRoleType.EVIDENCE_COLLECTOR);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        helper.ensureNotFinalized(pc);
        helper.ensureNotDisabled(pc);
        User actor = helper.loadCurrentUser();
        if (pc.getAssignedUser() == null
                || !pc.getAssignedUser().getUserId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Only the assigned evidence collector can delete draft evidence");
        }
        if (!Set.of(
                ProjectControlStatus.ALLOCATED_COLLECTOR.name(),
                ProjectControlStatus.IN_PROGRESS.name(),
                ProjectControlStatus.SELF_REVIEW.name(),
                ProjectControlStatus.INTERNAL_REJECTED.name()).contains(pc.getCurrentStatus())) {
            throw new IllegalArgumentException(
                    "Draft evidence can only be deleted before submission (current: "
                            + pc.getCurrentStatus() + ")");
        }
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .filter(e -> e.getProjectControl() != null && controlId.equals(e.getProjectControl().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + evidenceId));
        if (evidence.getEvidenceStatus() != EvidenceStatus.DRAFT) {
            throw new IllegalArgumentException("Only draft evidence can be deleted");
        }
        String fileUrl = evidence.getFileUrl();
        String fileName = evidence.getFileName();
        auditService.record(
                AuditConstants.ENTITY_EVIDENCE,
                evidence.getId(),
                pc.getOrganization().getId(),
                AuditConstants.ACTION_DELETE,
                "Draft evidence file deleted by collector",
                AuditService.values(
                        "projectControlId", pc.getId(),
                        "fileName", fileName,
                        "evidenceStatus", EvidenceStatus.DRAFT.name()
                ),
                null
        );
        evidenceRepository.delete(evidence);
        if (fileUrl != null && !fileUrl.isBlank()) {
            try {
                fileStorageService.deleteEvidenceFile(fileUrl);
            } catch (RuntimeException e) {
                log.warn("Deleted draft evidence id={} from DB, but storage cleanup failed for key={}",
                        evidenceId, fileUrl, e);
            }
        }
        log.info("Deleted draft evidence id={} for project control id={}", evidenceId, pc.getId());
    }

    public Resource loadEvidenceFile(Evidence evidence) {
        try {
            return fileStorageService.getEvidenceFileResource(evidence.getFileUrl());
        } catch (IOException e) {
            throw new ResourceNotFoundException("Evidence file not found");
        }
    }

    @Transactional
    public ProjectControlDto assignCollector(Long projectId, Long controlId, CollectorAssignRequest request) {
        authorizationService.validateAnyRole(UserRoleType.DEPT_HEAD, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        helper.ensureNotFinalized(pc);
        helper.ensureNotDisabled(pc);

        validateDeptScopeIfDeptScoped(pc);
        if (pc.getAssignedDept() == null) {
            throw new IllegalArgumentException(
                    "Assign this control to a department before assigning a collector");
        }

        User collector = userRepository.findById(request.getCollectorUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Collector user not found with id: " + request.getCollectorUserId()));

        if (!Boolean.TRUE.equals(collector.getIsActive())) {
            throw new IllegalArgumentException("Cannot assign an inactive user as collector");
        }
        if (collector.getOrganization() == null
                || !collector.getOrganization().getId().equals(pc.getOrganization().getId())) {
            throw new IllegalArgumentException("Collector user does not belong to this project's organization");
        }
        validateCollectorRoleInDepartment(collector, pc);

        String current = pc.getCurrentStatus();
        if (!Set.of(ProjectControlStatus.ALLOCATED_DEPT.name(), ProjectControlStatus.ALLOCATED_COLLECTOR.name())
                .contains(current)) {
            throw new IllegalArgumentException(
                    "Collector can only be assigned when status is ALLOCATED_DEPT or ALLOCATED_COLLECTOR (current: " + current + ")");
        }

        User actor = helper.loadCurrentUser();
        Long previousCollectorId = pc.getAssignedUser() != null
                ? pc.getAssignedUser().getUserId()
                : null;
        pc.setAssignedUser(collector);
        if (request.getDueDate() != null) {
            pc.setDueDate(request.getDueDate());
        }
        pc.setCurrentStatus(ProjectControlStatus.ALLOCATED_COLLECTOR.name());
        pc = projectControlRepository.save(pc);

        var existingAssignment = collectorAssignmentRepository
                .findFirstByProjectControlIdOrderByAssignedAtDescIdDesc(pc.getId());
        CollectorAssignment assignment;
        if (existingAssignment.isPresent()) {
            assignment = existingAssignment.get();
        } else {
            assignment = CollectorAssignment.builder()
                    .projectControl(pc)
                    .build();
        }
        assignment.setUser(collector);
        assignment.setAssignedBy(actor);
        collectorAssignmentRepository.save(assignment);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_CONTROL,
                pc.getId(),
                pc.getOrganization().getId(),
                "COLLECTOR_ASSIGNED",
                request.getComment(),
                AuditService.values(
                        "assignedUserId", previousCollectorId,
                        "status", current
                ),
                AuditService.values(
                        "assignedUserId", collector.getUserId(),
                        "dueDate", pc.getDueDate(),
                        "status", pc.getCurrentStatus()
                )
        );

        String comment = (request.getComment() != null && !request.getComment().isBlank())
                ? request.getComment().trim()
                : "Assigned to collector: " + collector.getFullName();
        helper.recordStatusHistory(pc, current, ProjectControlStatus.ALLOCATED_COLLECTOR.name(), actor, comment);

        log.info("Assigned collector userId={} to controlId={} in projectId={}", collector.getUserId(), controlId, projectId);
        scheduleWorkflowUpdate(
                List.of(collector),
                pc,
                actor,
                "ISMS - Control Assigned to You (" + pc.getControlLibrary().getCode() + ")",
                "Control Assigned",
                "You have been assigned to collect and submit evidence for this control."
                        + (pc.getDueDate() != null ? " Due date: " + pc.getDueDate() + "." : ""),
                ProjectControlStatus.ALLOCATED_COLLECTOR.name(),
                request.getComment(),
                "Open My Tasks",
                "/isms/my-tasks"
        );
        return helper.mapToDto(pc);
    }

    @Transactional
    public ProjectControlDto startProgress(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateRole(UserRoleType.EVIDENCE_COLLECTOR);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        User actor = helper.loadCurrentUser();
        boolean rework = ProjectControlStatus.INTERNAL_REJECTED.name().equals(pc.getCurrentStatus());
        if (rework) {
            AuthorizationContext context = authorizationService.getCurrentContext();
            if (!context.hasAnyRole(UserRoleType.EVIDENCE_COLLECTOR)
                    || pc.getAssignedUser() == null
                    || !pc.getAssignedUser().getUserId().equals(actor.getUserId())) {
                throw new AccessDeniedException("Only the assigned evidence collector can start rework");
            }
        } else {
            validateCollectorOwnershipIfCollectorOnly(pc, actor);
        }
        requirePrimaryDraftEvidence(controlId);

        return transitionState(
                pc,
                Set.of(
                        ProjectControlStatus.ALLOCATED_COLLECTOR.name(),
                        ProjectControlStatus.INTERNAL_REJECTED.name()
                ),
                ProjectControlStatus.IN_PROGRESS,
                actor,
                request != null ? request.getComment() : null,
                false,
                rework ? "Collector started rework after internal rejection" : "Work started on control"
        );
    }

    @Transactional
    public ProjectControlDto moveToSelfReview(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateRole(UserRoleType.EVIDENCE_COLLECTOR);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        User actor = helper.loadCurrentUser();
        validateCollectorOwnershipIfCollectorOnly(pc, actor);
        requirePrimaryDraftEvidence(controlId);

        return transitionState(
                pc,
                Set.of(ProjectControlStatus.IN_PROGRESS.name()),
                ProjectControlStatus.SELF_REVIEW,
                actor,
                request != null ? request.getComment() : null,
                false,
                "Moved to collector self-review"
        );
    }

    @Transactional
    public ProjectControlDto submitEvidence(Long projectId, Long controlId, EvidenceSubmitRequest request) {
        authorizationService.validateRole(UserRoleType.EVIDENCE_COLLECTOR);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        helper.ensureNotFinalized(pc);
        helper.ensureNotDisabled(pc);

        User actor = helper.loadCurrentUser();
        validateCollectorOwnershipIfCollectorOnly(pc, actor);

        if (!ProjectControlStatus.SELF_REVIEW.name().equals(pc.getCurrentStatus())) {
            throw new IllegalArgumentException(
                    "Evidence can only be confirmed from SELF_REVIEW (current: " + pc.getCurrentStatus() + ")");
        }

        List<Evidence> drafts = evidenceRepository.findByProjectControlIdAndEvidenceStatus(
                controlId, EvidenceStatus.DRAFT);
        if (drafts.isEmpty()) {
            throw new ResourceNotFoundException("No evidence drafts are available to submit");
        }
        if (drafts.stream().noneMatch(evidence -> evidence.getEvidencePoint() != null
                && ControlEvidence.EvidenceType.PRIMARY.equals(evidence.getEvidencePoint().getType()))) {
            throw new IllegalArgumentException("Primary evidence is required");
        }
        for (Evidence evidence : drafts) {
            evidence.setEvidenceStatus(EvidenceStatus.SUBMITTED);
            evidenceRepository.save(evidence);
            auditService.record(
                    AuditConstants.ENTITY_EVIDENCE,
                    evidence.getId(),
                    pc.getOrganization().getId(),
                    AuditConstants.ACTION_SUBMIT,
                    request.getComment(),
                    null,
                    AuditService.values(
                            "projectControlId", pc.getId(),
                            "evidencePointId", evidence.getEvidencePoint() != null
                                    ? evidence.getEvidencePoint().getId() : null,
                            "fileName", evidence.getFileName(),
                            "description", evidence.getDescription(),
                            "uploadedByUserId", evidence.getUploadedBy().getUserId(),
                            "evidenceStatus", EvidenceStatus.SUBMITTED.name()
                    )
            );
        }

        String auditComment = (request.getComment() != null && !request.getComment().isBlank())
                ? request.getComment().trim()
                : "Evidence confirmed after self-review (" + drafts.size() + " file(s))";

        ProjectControlDto result = transitionState(
                pc,
                Set.of(ProjectControlStatus.SELF_REVIEW.name()),
                ProjectControlStatus.SUBMITTED,
                actor,
                auditComment,
                false,
                "Evidence submitted"
        );
        User deptHead = findActiveDeptHead(pc);
        if (deptHead != null) {
            scheduleWorkflowUpdate(
                    List.of(deptHead),
                    pc,
                    actor,
                    "ISMS - Evidence Submitted for Review (" + pc.getControlLibrary().getCode() + ")",
                    "Evidence Submitted",
                    "Evidence has been submitted for your department review.",
                    ProjectControlStatus.SUBMITTED.name(),
                    auditComment,
                    "Open Review Queue",
                    "/isms/review-queue"
            );
        }
        return result;
    }

    @Transactional
    public ProjectControlDto deptReviewAccept(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR,
                UserRoleType.ORG_ADMIN,
                UserRoleType.PORTAL_ADMIN
        );
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateDeptScopeIfDeptScoped(pc);
        User actor = helper.loadCurrentUser();

        String acceptComment = request != null ? request.getComment() : null;
        ProjectControlDto accepted = transitionState(
                pc,
                Set.of(ProjectControlStatus.SUBMITTED.name(), ProjectControlStatus.DEPT_REVIEW.name()),
                ProjectControlStatus.ORG_REVIEW,
                actor,
                acceptComment,
                false,
                "Accepted by department review; sent to org-level internal review"
        );
        if (!Boolean.TRUE.equals(pc.getProject().getDepartmentReviewComplete())) {
            releaseOrgReviewWhenAllDepartmentsComplete(pc.getProject(), actor);
        }
        scheduleWorkflowUpdate(
                collectorList(pc),
                pc,
                actor,
                "ISMS - Evidence Accepted by Department (" + pc.getControlLibrary().getCode() + ")",
                "Department Accepted",
                "Your submitted evidence has been accepted by department review and moved to Org Review.",
                ProjectControlStatus.ORG_REVIEW.name(),
                acceptComment,
                "Open My Tasks",
                "/isms/my-tasks"
        );
        scheduleWorkflowUpdate(
                findActiveOrgUsersByRoles(pc.getOrganization().getId(),
                        UserRoleType.ORG_INTERNAL_AUDITOR, UserRoleType.ORG_ADMIN),
                pc,
                actor,
                "ISMS - Control Ready for Org Review (" + pc.getControlLibrary().getCode() + ")",
                "Ready for Org Review",
                "A control has been accepted by department review and is now ready for Org Review.",
                ProjectControlStatus.ORG_REVIEW.name(),
                acceptComment,
                "Open Review Queue",
                "/isms/review-queue"
        );
        return accepted;
    }

    @Transactional
    public ProjectControlDto orgReviewAccept(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.ORG_INTERNAL_AUDITOR, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateOrgReviewGate(pc);
        User actor = helper.loadCurrentUser();

        String acceptComment = request != null ? request.getComment() : null;
        ProjectControlDto accepted = transitionState(
                pc,
                Set.of(ProjectControlStatus.ORG_REVIEW.name(), ProjectControlStatus.DEPT_ACCEPTED.name()),
                ProjectControlStatus.INTERNAL_ACCEPTED,
                actor,
                acceptComment,
                false,
                "Accepted by org-level internal review"
        );
        scheduleWorkflowUpdate(
                findActiveOrgUsersByRoles(pc.getOrganization().getId(), UserRoleType.EXTERNAL_AUDITOR),
                pc,
                actor,
                "ISMS - Control Ready for External Audit (" + pc.getControlLibrary().getCode() + ")",
                "Ready for External Audit",
                "A control has passed org-level internal review and is ready for external audit.",
                ProjectControlStatus.INTERNAL_ACCEPTED.name(),
                acceptComment,
                "Open Review Queue",
                "/isms/review-queue"
        );
        scheduleWorkflowUpdate(
                deptHeadAndCollector(pc),
                pc,
                actor,
                "ISMS - Control Accepted by Org Review (" + pc.getControlLibrary().getCode() + ")",
                "Org Review Accepted",
                "This control has been accepted by org-level internal review and moved to External Audit.",
                ProjectControlStatus.INTERNAL_ACCEPTED.name(),
                acceptComment,
                "Open Review Queue",
                "/isms/review-queue"
        );
        return accepted;
    }

    @Transactional
    public ProjectControlDto orgReviewReject(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.ORG_INTERNAL_AUDITOR, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateOrgReviewGate(pc);
        User actor = helper.loadCurrentUser();
        String rejectComment = request != null ? request.getComment() : null;

        ProjectControlDto rejected = transitionState(
                pc,
                Set.of(ProjectControlStatus.ORG_REVIEW.name(), ProjectControlStatus.DEPT_ACCEPTED.name()),
                ProjectControlStatus.INTERNAL_REJECTED,
                actor,
                rejectComment,
                true,
                null
        );
        scheduleWorkflowUpdate(
                deptHeadAndCollector(pc),
                pc,
                actor,
                "ISMS - Control Rejected by Org Review (" + pc.getControlLibrary().getCode() + ")",
                "Org Review Rejected",
                "This control was rejected during org-level internal review. Rework is required before resubmission.",
                ProjectControlStatus.INTERNAL_REJECTED.name(),
                rejectComment,
                "Open My Tasks",
                "/isms/my-tasks"
        );
        return rejected;
    }

    @Transactional
    public ProjectControlDto startExternalReview(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(UserRoleType.EXTERNAL_AUDITOR, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateOrgReviewGate(pc);
        User actor = helper.loadCurrentUser();
        String comment = request != null ? request.getComment() : null;

        ProjectControlDto started = transitionState(
                pc,
                Set.of(ProjectControlStatus.INTERNAL_ACCEPTED.name()),
                ProjectControlStatus.EXTERNAL_REVIEW,
                actor,
                comment,
                false,
                "External review started"
        );
        List<User> recipients = new java.util.ArrayList<>(
                findActiveOrgUsersByRoles(pc.getOrganization().getId(), UserRoleType.ORG_ADMIN));
        User deptHead = findActiveDeptHead(pc);
        if (deptHead != null) {
            recipients.add(deptHead);
        }
        scheduleWorkflowUpdate(
                recipients,
                pc,
                actor,
                "ISMS - External Review Started (" + pc.getControlLibrary().getCode() + ")",
                "External Review Started",
                "An external auditor has started reviewing this control.",
                ProjectControlStatus.EXTERNAL_REVIEW.name(),
                comment,
                "Open Review Queue",
                "/isms/review-queue"
        );
        return started;
    }

    @Transactional
    public ProjectControlDto deptReviewReject(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR,
                UserRoleType.ORG_ADMIN,
                UserRoleType.PORTAL_ADMIN
        );
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateDeptScopeIfDeptScoped(pc);
        User actor = helper.loadCurrentUser();
        String rejectionReason = request != null ? request.getComment() : null;

        ProjectControlDto rejected = transitionState(
                pc,
                Set.of(ProjectControlStatus.SUBMITTED.name(), ProjectControlStatus.DEPT_REVIEW.name()),
                ProjectControlStatus.INTERNAL_REJECTED,
                actor,
                rejectionReason,
                true,
                null
        );
        scheduleCollectorRejectionNotification(pc, actor, rejectionReason.trim());
        return rejected;
    }

    @Transactional
    public ProjectControlDto externalReviewAccept(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(UserRoleType.EXTERNAL_AUDITOR, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateOrgReviewGate(pc);
        User actor = helper.loadCurrentUser();

        String acceptComment = request != null ? request.getComment() : null;
        transitionState(
                pc,
                Set.of(ProjectControlStatus.EXTERNAL_REVIEW.name()),
                ProjectControlStatus.EXTERNAL_ACCEPTED,
                actor,
                acceptComment,
                false,
                "Accepted by external auditor"
        );
        // Step 12: the system locks the accepted control for the audit period
        ProjectControlDto finalized = transitionState(
                pc,
                Set.of(ProjectControlStatus.EXTERNAL_ACCEPTED.name()),
                ProjectControlStatus.FINALIZED,
                actor,
                null,
                false,
                "Finalized and locked after external acceptance"
        );
        List<User> recipients = new java.util.ArrayList<>(deptHeadAndCollector(pc));
        recipients.addAll(findActiveOrgUsersByRoles(pc.getOrganization().getId(), UserRoleType.ORG_ADMIN));
        scheduleWorkflowUpdate(
                recipients,
                pc,
                actor,
                "ISMS - Control Finalized & Locked (" + pc.getControlLibrary().getCode() + ")",
                "Control Finalized & Locked",
                "This control has been accepted by the external auditor and is now finalized and locked for the audit period.",
                ProjectControlStatus.FINALIZED.name(),
                acceptComment,
                "View Completed Controls",
                "/isms/review-queue"
        );
        return finalized;
    }

    @Transactional
    public ProjectControlDto externalReviewGap(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(UserRoleType.EXTERNAL_AUDITOR, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateOrgReviewGate(pc);
        User actor = helper.loadCurrentUser();
        String gapComment = request != null ? request.getComment() : null;

        ProjectControlDto reverted = transitionState(
                pc,
                Set.of(ProjectControlStatus.EXTERNAL_REVIEW.name()),
                ProjectControlStatus.DEPT_REVIEW,
                actor,
                gapComment,
                true,
                null
        );
        scheduleWorkflowUpdate(
                deptHeadAndCollector(pc),
                pc,
                actor,
                "ISMS - External Audit Gap Logged (" + pc.getControlLibrary().getCode() + ")",
                "Audit Gap Logged",
                "An external auditor logged a gap and returned this control to Department Review.",
                ProjectControlStatus.DEPT_REVIEW.name(),
                gapComment,
                "Open Review Queue",
                "/isms/review-queue"
        );
        return reverted;
    }

    @Transactional(readOnly = true)
    public List<ProjectControlDto> getMyTasks() {
        authorizationService.validateRole(UserRoleType.EVIDENCE_COLLECTOR);
        Long currentUserId = authorizationService.getCurrentUserId();
        return helper.mapToDtos(projectControlRepository.findActiveTasksByAssignedUserId(currentUserId));
    }

    /**
     * Controls waiting at a workflow stage in the caller's organization. Department-scoped stages are
     * limited to the caller's departments unless the caller is an Org Admin / Portal Admin.
     *
     * @param organizationId required for Portal Admin (no own organization); ignored for others
     */
    @Transactional(readOnly = true)
    public List<ProjectControlDto> getQueue(WorkflowQueueStage stage, Long organizationId) {
        AuthorizationContext ctx = authorizationService.getCurrentContext();
        validateQueueRole(stage, ctx);

        Long orgId = ctx.hasRole(UserRoleType.PORTAL_ADMIN) ? organizationId : ctx.getOrganizationId();
        if (orgId == null) {
            throw new IllegalArgumentException("organizationId is required");
        }

        Set<String> statuses = stage.getStatuses().stream().map(Enum::name).collect(Collectors.toSet());
        boolean orgWide = isOrgWideForStage(stage, ctx);

        List<ProjectControl> controls;
        if (orgWide) {
            controls = projectControlRepository.findQueue(orgId, statuses);
        } else {
            Set<Long> deptIds = ctx.getDepartmentIds();
            if (deptIds == null || deptIds.isEmpty()) {
                return List.of();
            }
            controls = projectControlRepository.findQueueForDepartments(orgId, statuses, deptIds);
        }

        List<ProjectControl> visibleControls = controls.stream()
                // assignment needs a department first (allotment leaves it empty)
                .filter(pc -> stage != WorkflowQueueStage.ASSIGNMENT || pc.getAssignedDept() != null)
                .toList();
        return helper.mapToDtos(visibleControls);
    }

    /**
     * Counts of controls currently waiting in each workflow queue stage the caller can access.
     *
     * @param organizationId required for Portal Admin (no own organization); ignored for others
     */
    @Transactional(readOnly = true)
    public Map<String, Long> getQueueCounts(Long organizationId) {
        AuthorizationContext ctx = authorizationService.getCurrentContext();
        Long orgId = ctx.hasRole(UserRoleType.PORTAL_ADMIN) ? organizationId : ctx.getOrganizationId();
        if (orgId == null) {
            throw new IllegalArgumentException("organizationId is required");
        }

        Map<String, Long> counts = new java.util.LinkedHashMap<>();
        for (WorkflowQueueStage stage : WorkflowQueueStage.values()) {
            if (!canViewQueue(stage, ctx)) {
                continue;
            }
            Set<String> statuses = stage.getStatuses().stream().map(Enum::name).collect(Collectors.toSet());
            boolean orgWide = isOrgWideForStage(stage, ctx);

            List<ProjectControl> controls;
            if (orgWide) {
                controls = projectControlRepository.findQueue(orgId, statuses);
            } else {
                Set<Long> deptIds = ctx.getDepartmentIds();
                controls = (deptIds == null || deptIds.isEmpty())
                        ? List.of()
                        : projectControlRepository.findQueueForDepartments(orgId, statuses, deptIds);
            }
            long count = controls.stream()
                    .filter(pc -> stage != WorkflowQueueStage.ASSIGNMENT || pc.getAssignedDept() != null)
                    .count();
            counts.put(stage.name(), count);
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public List<StatusHistoryDto> getControlTimeline(Long projectId, Long controlId) {
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateCollectorOwnershipIfCollectorOnly(pc, helper.loadCurrentUser());
        return statusHistoryRepository.findByProjectControlIdOrderByChangedAtDesc(controlId)
                .stream()
                .map(h -> StatusHistoryDto.builder()
                        .id(h.getId())
                        .projectControlId(controlId)
                        .fromStatus(h.getFromStatus())
                        .toStatus(h.getToStatus())
                        .changedByUserId(h.getChangedBy().getUserId())
                        .changedByUserName(h.getChangedBy().getFullName())
                        .changedAt(h.getChangedAt())
                        .comment(h.getComment())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EvidenceDto> getControlEvidence(Long projectId, Long controlId) {
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        authorizationService.validateAnyRole(
                UserRoleType.EVIDENCE_COLLECTOR, UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR, UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.EXTERNAL_AUDITOR, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        validateCollectorOwnershipIfCollectorOnly(pc, helper.loadCurrentUser());
        validateDeptScopeIfDeptScoped(pc);
        return evidenceRepository.findByProjectControlIdAndEvidenceStatusOrderByUploadedAtDesc(
                        controlId, EvidenceStatus.SUBMITTED)
                .stream()
                .map(this::mapEvidenceDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EvidencePointDto> getEvidencePoints(Long projectId, Long controlId) {
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        AuthorizationContext context = authorizationService.getCurrentContext();
        boolean collector = context.hasRole(UserRoleType.EVIDENCE_COLLECTOR);
        authorizationService.validateAnyRole(
                UserRoleType.EVIDENCE_COLLECTOR, UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR, UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.EXTERNAL_AUDITOR, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        validateCollectorOwnershipIfCollectorOnly(pc, helper.loadCurrentUser());
        validateDeptScopeIfDeptScoped(pc);

        Control sourceControl = controlRepository.findByControlCode(pc.getControlLibrary().getCode())
                .orElse(null);
        if (sourceControl == null) {
            return List.of();
        }
        List<ControlEvidence> points =
                controlEvidenceRepository.findByControlControlIdOrderByTypeAscSortOrderAsc(sourceControl.getControlId());
        EvidenceStatus visibleStatus = collector ? EvidenceStatus.DRAFT : EvidenceStatus.SUBMITTED;
        List<Evidence> evidence = evidenceRepository
                .findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
                        controlId, visibleStatus);
        Map<Long, List<EvidenceDto>> filesByPoint = evidence.stream()
                .filter(item -> item.getEvidencePoint() != null)
                .collect(Collectors.groupingBy(
                        item -> item.getEvidencePoint().getId(),
                        java.util.LinkedHashMap::new,
                        Collectors.mapping(this::mapEvidenceDto, Collectors.toList())));
        return points.stream()
                .map(point -> EvidencePointDto.builder()
                        .id(point.getId())
                        .type(point.getType().name())
                        .description(point.getDescription())
                        .files(filesByPoint.getOrDefault(point.getId(), List.of()))
                        .build())
                .toList();
    }

    private EvidenceDto mapEvidenceDto(Evidence evidence) {
        ControlEvidence point = evidence.getEvidencePoint();
        return EvidenceDto.builder()
                .id(evidence.getId())
                .projectControlId(evidence.getProjectControl().getId())
                .evidencePointId(point != null ? point.getId() : null)
                .evidenceType(point != null ? point.getType().name() : null)
                .evidencePointDescription(point != null ? point.getDescription() : null)
                .fileUrl(evidence.getFileUrl())
                .fileName(evidence.getFileName())
                .description(evidence.getDescription())
                .contentType(contentTypeFor(evidence.getFileName()))
                .uploadedByUserId(evidence.getUploadedBy().getUserId())
                .uploadedByUserName(evidence.getUploadedBy().getFullName())
                .uploadedAt(evidence.getUploadedAt())
                .build();
    }

    private String contentTypeFor(String fileName) {
        if (fileName == null) return "application/octet-stream";
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".pdf")) return "application/pdf";
        if (lowerName.endsWith(".png")) return "image/png";
        if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) return "image/jpeg";
        return "application/octet-stream";
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SHARED FSM ENGINE & GUARDS
    // ─────────────────────────────────────────────────────────────────────────

    private void scheduleDepartmentHeadNotification(ProjectControl submittedControl) {
        ProjectControl pc = submittedControl;
        if (pc.getOrganization() == null
                || pc.getAssignedDept() == null
                || pc.getProject() == null
                || pc.getControlLibrary() == null
                || pc.getProject().getId() == null
                || pc.getAssignedDept().getId() == null) {
            log.error("Cannot notify department head: required submission details are missing for controlId={}",
                    pc.getId());
            return;
        }

        List<ProjectControl> departmentControls = projectControlRepository
                .findActiveControlsByProjectAndDepartment(
                        pc.getProject().getId(), pc.getAssignedDept().getId());
        Set<String> readyStatuses = Set.of(
                ProjectControlStatus.SUBMITTED.name(),
                ProjectControlStatus.DEPT_REVIEW.name(),
                ProjectControlStatus.DEPT_ACCEPTED.name(),
                ProjectControlStatus.ORG_REVIEW.name(),
                ProjectControlStatus.INTERNAL_ACCEPTED.name(),
                ProjectControlStatus.EXTERNAL_REVIEW.name(),
                ProjectControlStatus.EXTERNAL_ACCEPTED.name(),
                ProjectControlStatus.FINALIZED.name());
        if (departmentControls.isEmpty()
                || departmentControls.stream().anyMatch(control -> !readyStatuses.contains(control.getCurrentStatus()))) {
            return;
        }

        List<String> submittedControls = departmentControls.stream()
                .filter(control -> Set.of(
                        ProjectControlStatus.SUBMITTED.name(),
                        ProjectControlStatus.DEPT_REVIEW.name()).contains(control.getCurrentStatus()))
                .map(control -> control.getControlLibrary().getCode()
                        + " - " + control.getControlLibrary().getName()
                        + " (Collector: "
                        + (control.getAssignedUser() == null ? "Unassigned" : control.getAssignedUser().getFullName())
                        + ")")
                .toList();
        if (submittedControls.isEmpty()) {
            return;
        }

        OrganizationDepartment organizationDepartment = organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(
                        pc.getAssignedDept().getId(),
                        pc.getOrganization().getId())
                .orElse(null);
        User departmentHead = organizationDepartment == null ? null : organizationDepartment.getHeadUser();
        if (departmentHead == null
                || !Boolean.TRUE.equals(departmentHead.getIsActive())
                || departmentHead.getEmail() == null
                || departmentHead.getEmail().isBlank()) {
            log.warn("Evidence submitted for controlId={} but no active department head with email is assigned",
                    pc.getId());
            return;
        }

        String recipientEmail = departmentHead.getEmail();
        String recipientFirstName = departmentHead.getFirstName();
        String projectName = pc.getProject().getName();
        String departmentName = pc.getAssignedDept().getName();
        Long projectId = pc.getProject().getId();
        Long departmentId = pc.getAssignedDept().getId();
        Runnable dispatch = () -> {
            try {
                emailService.sendEvidenceSubmittedEmail(
                        recipientEmail,
                        recipientFirstName,
                        projectName,
                        departmentName,
                        submittedControls
                );
            } catch (RuntimeException e) {
                log.error("Department evidence batch committed for projectId={}, departmentId={}, but notification to {} failed",
                        projectId, departmentId, recipientEmail, e);
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private void scheduleCollectorRejectionNotification(ProjectControl pc, User reviewer, String reason) {
        User collector = pc.getAssignedUser();
        if (collector == null
                || pc.getProject() == null
                || pc.getAssignedDept() == null
                || pc.getControlLibrary() == null) {
            log.error("Cannot notify evidence collector: rejection details are missing for controlId={}",
                    pc.getId());
            return;
        }
        if (!Boolean.TRUE.equals(collector.getIsActive())
                || collector.getEmail() == null
                || collector.getEmail().isBlank()) {
            log.warn("ControlId={} was rejected but the assigned collector has no active account with an email",
                    pc.getId());
            return;
        }

        Runnable dispatch = () -> {
            try {
                emailService.sendEvidenceRejectedEmail(
                        collector.getEmail(),
                        collector.getFirstName(),
                        pc.getProject().getName(),
                        pc.getAssignedDept().getName(),
                        pc.getControlLibrary().getCode(),
                        pc.getControlLibrary().getName(),
                        reviewer.getFullName(),
                        reason
                );
            } catch (RuntimeException e) {
                log.error("Evidence rejection committed for controlId={}, but notification to {} failed",
                        pc.getId(), collector.getEmail(), e);
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private boolean releaseOrgReviewWhenAllDepartmentsComplete(Project project, User actor) {
        List<ProjectControl> assignedControls = projectControlRepository
                .findActiveDepartmentAssignedControlsByProjectId(project.getId());
        Set<String> departmentApprovedStatuses = Set.of(
                ProjectControlStatus.DEPT_ACCEPTED.name(),
                ProjectControlStatus.ORG_REVIEW.name(),
                ProjectControlStatus.INTERNAL_ACCEPTED.name(),
                ProjectControlStatus.EXTERNAL_REVIEW.name(),
                ProjectControlStatus.EXTERNAL_ACCEPTED.name(),
                ProjectControlStatus.FINALIZED.name());
        if (assignedControls.isEmpty()
                || assignedControls.stream().anyMatch(
                        control -> !departmentApprovedStatuses.contains(control.getCurrentStatus()))) {
            return false;
        }

        project.setDepartmentReviewComplete(true);
        for (ProjectControl control : assignedControls) {
            if (ProjectControlStatus.DEPT_ACCEPTED.name().equals(control.getCurrentStatus())) {
                transitionState(
                        control,
                        Set.of(ProjectControlStatus.DEPT_ACCEPTED.name()),
                        ProjectControlStatus.ORG_REVIEW,
                        actor,
                        null,
                        false,
                        "Org review released after all assigned departments completed internal review"
                );
            }
        }
        scheduleOrganizationReviewReadyNotification(project, assignedControls);
        return true;
    }

    private void scheduleOrganizationReviewReadyNotification(
            Project project,
            List<ProjectControl> assignedControls) {
        Long organizationId = project.getOrganization() == null ? null : project.getOrganization().getId();
        if (organizationId == null) {
            log.error("Cannot notify organization admins: organization is missing for projectId={}", project.getId());
            return;
        }

        Long projectId = project.getId();
        Set<String> notifiedEmails = new java.util.HashSet<>();
        List<User> recipients = userRoleMappingRepository
                .findByOrganization_IdAndRole_Name(organizationId, UserRoleType.ORG_ADMIN.name())
                .stream()
                .map(UserRoleMapping::getUser)
                .filter(user -> Boolean.TRUE.equals(user.getIsActive())
                        && user.getEmail() != null
                        && !user.getEmail().isBlank())
                .filter(user -> notifiedEmails.add(user.getEmail().toLowerCase(Locale.ROOT)))
                .toList();
        if (recipients.isEmpty()) {
            log.warn("Department reviews completed for projectId={} but no active Org Admin with email is assigned",
                    projectId);
            return;
        }

        String projectName = project.getName();
        int departmentCount = (int) assignedControls.stream()
                .map(control -> control.getAssignedDept().getId())
                .distinct()
                .count();
        int controlCount = assignedControls.size();
        Runnable dispatch = () -> recipients.forEach(recipient -> {
            try {
                emailService.sendDepartmentReviewCompleteEmail(
                        recipient.getEmail(),
                        recipient.getFirstName(),
                        projectName,
                        departmentCount,
                        controlCount
                );
            } catch (RuntimeException e) {
                log.error("Department reviews completed for projectId={}, but notification to {} failed",
                        projectId, recipient.getEmail(), e);
            }
        });

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private void scheduleCollectorAcceptanceNotification(ProjectControl pc, User reviewer, boolean orgReviewReleased) {
        User collector = pc.getAssignedUser();
        if (collector == null
                || pc.getProject() == null
                || pc.getAssignedDept() == null
                || pc.getControlLibrary() == null) {
            log.error("Cannot notify evidence collector: acceptance details are missing for controlId={}",
                    pc.getId());
            return;
        }
        if (!Boolean.TRUE.equals(collector.getIsActive())
                || collector.getEmail() == null
                || collector.getEmail().isBlank()) {
            log.warn("ControlId={} was accepted but the assigned collector has no active account with an email",
                    pc.getId());
            return;
        }

        Runnable dispatch = () -> {
            try {
                emailService.sendEvidenceAcceptedEmail(
                        collector.getEmail(),
                        collector.getFirstName(),
                        pc.getProject().getName(),
                        pc.getAssignedDept().getName(),
                        pc.getControlLibrary().getCode(),
                        pc.getControlLibrary().getName(),
                        reviewer.getFullName(),
                        orgReviewReleased
                );
            } catch (RuntimeException e) {
                log.error("Evidence acceptance committed for controlId={}, but notification to {} failed",
                        pc.getId(), collector.getEmail(), e);
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private ProjectControlDto transitionState(
            ProjectControl pc,
            Set<String> allowedFromStatuses,
            ProjectControlStatus targetStatus,
            User actor,
            String rawComment,
            boolean requireComment,
            String defaultComment
    ) {
        helper.ensureNotFinalized(pc);
        helper.ensureNotDisabled(pc);

        String currentStatus = pc.getCurrentStatus();
        if (!allowedFromStatuses.contains(currentStatus)) {
            throw new IllegalArgumentException(
                    "Invalid state transition from " + currentStatus + " to " + targetStatus.name());
        }

        String comment = (rawComment != null && !rawComment.isBlank()) ? rawComment.trim() : null;
        if (requireComment && comment == null) {
            throw new IllegalArgumentException("A comment explaining the reason is required for this transition");
        }
        if (comment == null) {
            comment = defaultComment;
        }

        pc.setCurrentStatus(targetStatus.name());
        pc = projectControlRepository.save(pc);
        helper.recordStatusHistory(pc, currentStatus, targetStatus.name(), actor, comment);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_CONTROL,
                pc.getId(),
                pc.getOrganization().getId(),
                "STATUS_TRANSITION",
                comment,
                AuditService.values("status", currentStatus),
                AuditService.values("status", targetStatus.name())
        );

        log.info("FSM transition controlId={}: {} -> {} by userId={}",
                pc.getId(), currentStatus, targetStatus.name(), actor.getUserId());
        return helper.mapToDto(pc);
    }

    private boolean isOrgWideForStage(WorkflowQueueStage stage, AuthorizationContext ctx) {
        if (!stage.isDepartmentScoped()) {
            return true;
        }
        if (ctx.hasAnyRole(UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN)) {
            return true;
        }
        return stage == WorkflowQueueStage.COMPLETED
                && ctx.hasAnyRole(UserRoleType.ORG_INTERNAL_AUDITOR, UserRoleType.EXTERNAL_AUDITOR);
    }

    private boolean canViewQueue(WorkflowQueueStage stage, AuthorizationContext ctx) {
        UserRoleType[] allowed = switch (stage) {
            case ASSIGNMENT -> new UserRoleType[]{
                    UserRoleType.DEPT_HEAD, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN};
            case DEPT_REVIEW -> new UserRoleType[]{
                    UserRoleType.DEPT_HEAD, UserRoleType.DEPT_INTERNAL_AUDITOR,
                    UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN};
            case ORG_REVIEW -> new UserRoleType[]{
                    UserRoleType.ORG_INTERNAL_AUDITOR, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN};
            case EXTERNAL_REVIEW -> new UserRoleType[]{
                    UserRoleType.EXTERNAL_AUDITOR, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN};
            case COMPLETED -> new UserRoleType[]{
                    UserRoleType.DEPT_HEAD, UserRoleType.DEPT_INTERNAL_AUDITOR,
                    UserRoleType.ORG_INTERNAL_AUDITOR, UserRoleType.EXTERNAL_AUDITOR,
                    UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN};
        };
        return ctx.hasAnyRole(allowed);
    }

    private void validateQueueRole(WorkflowQueueStage stage, AuthorizationContext ctx) {
        if (!canViewQueue(stage, ctx)) {
            throw new AccessDeniedException("You do not have access to the " + stage.name() + " queue");
        }
    }

    private void validateOrgReviewGate(ProjectControl control) {
        if (control.getProject() == null) {
            throw new IllegalArgumentException("Project context is missing for this control");
        }
    }

    /** Edge cases #31/#32: the collector must hold EVIDENCE_COLLECTOR in the control's department. */
    private void validateCollectorRoleInDepartment(User collector, ProjectControl pc) {
        Long deptId = pc.getAssignedDept().getId();
        boolean isCollectorInDept = userRoleMappingRepository
                .findByUser_UserIdAndOrganization_Id(collector.getUserId(), pc.getOrganization().getId())
                .stream()
                .anyMatch(m -> m.getRole() != null
                        && UserRoleType.EVIDENCE_COLLECTOR.name().equalsIgnoreCase(m.getRole().getName())
                        && m.getDepartment() != null
                        && deptId.equals(m.getDepartment().getId()));
        if (!isCollectorInDept) {
            throw new IllegalArgumentException("User must have the EVIDENCE_COLLECTOR role in department '"
                    + pc.getAssignedDept().getName() + "'");
        }
    }

    private List<User> collectorList(ProjectControl pc) {
        return pc.getAssignedUser() == null ? List.of() : List.of(pc.getAssignedUser());
    }

    private List<User> deptHeadAndCollector(ProjectControl pc) {
        List<User> recipients = new java.util.ArrayList<>();
        User deptHead = findActiveDeptHead(pc);
        if (deptHead != null) {
            recipients.add(deptHead);
        }
        if (pc.getAssignedUser() != null) {
            recipients.add(pc.getAssignedUser());
        }
        return recipients;
    }

    private User findActiveDeptHead(ProjectControl pc) {
        if (pc.getAssignedDept() == null || pc.getOrganization() == null) {
            return null;
        }
        OrganizationDepartment orgDept = organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(
                        pc.getAssignedDept().getId(),
                        pc.getOrganization().getId())
                .orElse(null);
        User head = orgDept == null ? null : orgDept.getHeadUser();
        if (head == null
                || !Boolean.TRUE.equals(head.getIsActive())
                || head.getEmail() == null
                || head.getEmail().isBlank()) {
            return null;
        }
        return head;
    }

    private List<User> findActiveOrgUsersByRoles(Long organizationId, UserRoleType... roles) {
        if (organizationId == null || roles == null || roles.length == 0) {
            return List.of();
        }
        List<User> recipients = new java.util.ArrayList<>();
        for (UserRoleType role : roles) {
            List<UserRoleMapping> mappings = userRoleMappingRepository
                    .findByOrganization_IdAndRole_Name(organizationId, role.name());
            for (UserRoleMapping mapping : mappings) {
                User user = mapping.getUser();
                if (user != null && Boolean.TRUE.equals(user.getIsActive())
                        && user.getEmail() != null && !user.getEmail().isBlank()) {
                    recipients.add(user);
                }
            }
        }
        return recipients;
    }

    private void scheduleWorkflowUpdate(
            List<User> recipients,
            ProjectControl pc,
            User actor,
            String subject,
            String heading,
            String summaryText,
            String statusLabel,
            String comment,
            String actionLabel,
            String actionPath
    ) {
        if (recipients == null || recipients.isEmpty()
                || pc == null || pc.getProject() == null || pc.getControlLibrary() == null) {
            return;
        }
        Set<String> seenEmails = new java.util.HashSet<>();
        List<User> uniqueRecipients = recipients.stream()
                .filter(u -> u != null
                        && Boolean.TRUE.equals(u.getIsActive())
                        && u.getEmail() != null
                        && !u.getEmail().isBlank())
                .filter(u -> seenEmails.add(u.getEmail().trim().toLowerCase(Locale.ROOT)))
                .toList();
        if (uniqueRecipients.isEmpty()) {
            return;
        }
        String projectName = pc.getProject().getName();
        String departmentName = pc.getAssignedDept() != null ? pc.getAssignedDept().getName() : "—";
        String controlCode = pc.getControlLibrary().getCode();
        String controlName = pc.getControlLibrary().getName();
        String actorName = actor != null ? actor.getFullName() : "System";

        Runnable dispatch = () -> uniqueRecipients.forEach(recipient -> {
            try {
                emailService.sendControlWorkflowNotificationEmail(
                        recipient.getEmail().trim(),
                        recipient.getFirstName(),
                        subject,
                        heading,
                        summaryText,
                        projectName,
                        departmentName,
                        controlCode,
                        controlName,
                        statusLabel,
                        actorName,
                        comment,
                        actionLabel,
                        actionPath
                );
            } catch (RuntimeException e) {
                log.error("Failed to dispatch '{}' notification for control {} to {}",
                        heading, controlCode, recipient.getEmail(), e);
            }
        });
        dispatchAfterCommit(dispatch);
    }

    private void dispatchAfterCommit(Runnable dispatch) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private void validateCollectorOwnershipIfCollectorOnly(ProjectControl pc, User actor) {
        AuthorizationContext ctx = authorizationService.getCurrentContext();
        if (ctx.hasAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN,
                UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR,
                UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.EXTERNAL_AUDITOR)) {
            return;
        }
        if (pc.getAssignedUser() == null || !pc.getAssignedUser().getUserId().equals(actor.getUserId())) {
            throw new AccessDeniedException("You can only perform actions on controls assigned to you");
        }
    }

    private void validateDeptScopeIfDeptScoped(ProjectControl pc) {
        AuthorizationContext ctx = authorizationService.getCurrentContext();
        if (ctx.hasAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN,
                UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.EXTERNAL_AUDITOR)) {
            return;
        }
        if (pc.getAssignedDept() != null) {
            authorizationService.validateDepartmentAccess(pc.getAssignedDept().getId());
        }
    }
}

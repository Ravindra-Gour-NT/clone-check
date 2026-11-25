package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.workflow.*;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import com.nucleusteq.isms.security.AuthorizationContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Milestone 4: 12-Step FSM Workflow Engine (BE-2).
 * Enforces allowed state transitions, role/assignment checks, FINALIZED lock,
 * mandatory rejection/gap comments, evidence persistence, and immutable audit history.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkflowFsmService {

    private final ProjectControlRepository projectControlRepository;
    private final CollectorAssignmentRepository collectorAssignmentRepository;
    private final EvidenceRepository evidenceRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final ProjectControlHelper helper;

    @Transactional
    public ProjectControlDto assignCollector(Long projectId, Long controlId, CollectorAssignRequest request) {
        authorizationService.validateAnyRole(UserRoleType.DEPT_HEAD, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        helper.ensureNotFinalized(pc);
        helper.ensureNotDisabled(pc);

        validateDeptScopeIfDeptScoped(pc);

        User collector = userRepository.findById(request.getCollectorUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Collector user not found with id: " + request.getCollectorUserId()));

        if (!Boolean.TRUE.equals(collector.getIsActive())) {
            throw new IllegalArgumentException("Cannot assign an inactive user as collector");
        }
        if (collector.getOrganization() == null
                || !collector.getOrganization().getId().equals(pc.getOrganization().getId())) {
            throw new IllegalArgumentException("Collector user does not belong to this project's organization");
        }

        String current = pc.getCurrentStatus();
        if (!Set.of(ProjectControlStatus.ALLOCATED_DEPT.name(), ProjectControlStatus.ALLOCATED_COLLECTOR.name())
                .contains(current)) {
            throw new IllegalArgumentException(
                    "Collector can only be assigned when status is ALLOCATED_DEPT or ALLOCATED_COLLECTOR (current: " + current + ")");
        }

        User actor = helper.loadCurrentUser();
        pc.setAssignedUser(collector);
        if (request.getDueDate() != null) {
            pc.setDueDate(request.getDueDate());
        }
        pc.setCurrentStatus(ProjectControlStatus.ALLOCATED_COLLECTOR.name());
        pc = projectControlRepository.save(pc);

        collectorAssignmentRepository.save(CollectorAssignment.builder()
                .projectControl(pc)
                .user(collector)
                .assignedBy(actor)
                .build());

        String comment = (request.getComment() != null && !request.getComment().isBlank())
                ? request.getComment().trim()
                : "Assigned to collector: " + collector.getFullName();
        helper.recordStatusHistory(pc, current, ProjectControlStatus.ALLOCATED_COLLECTOR.name(), actor, comment);

        log.info("Assigned collector userId={} to controlId={} in projectId={}", collector.getUserId(), controlId, projectId);
        return helper.mapToDto(pc);
    }

    @Transactional
    public ProjectControlDto startProgress(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.EVIDENCE_COLLECTOR, UserRoleType.DEPT_HEAD, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        User actor = helper.loadCurrentUser();
        validateCollectorOwnershipIfCollectorOnly(pc, actor);

        return transitionState(
                pc,
                Set.of(ProjectControlStatus.ALLOCATED_COLLECTOR.name()),
                ProjectControlStatus.IN_PROGRESS,
                actor,
                request != null ? request.getComment() : null,
                false,
                "Work started on control"
        );
    }

    @Transactional
    public ProjectControlDto moveToSelfReview(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.EVIDENCE_COLLECTOR, UserRoleType.DEPT_HEAD, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        User actor = helper.loadCurrentUser();
        validateCollectorOwnershipIfCollectorOnly(pc, actor);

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
        authorizationService.validateAnyRole(
                UserRoleType.EVIDENCE_COLLECTOR, UserRoleType.DEPT_HEAD, UserRoleType.ORG_ADMIN, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        helper.ensureNotFinalized(pc);
        helper.ensureNotDisabled(pc);

        User actor = helper.loadCurrentUser();
        validateCollectorOwnershipIfCollectorOnly(pc, actor);

        Set<String> allowedFrom = Set.of(
                ProjectControlStatus.IN_PROGRESS.name(),
                ProjectControlStatus.SELF_REVIEW.name(),
                ProjectControlStatus.INTERNAL_REJECTED.name()
        );
        if (!allowedFrom.contains(pc.getCurrentStatus())) {
            throw new IllegalArgumentException(
                    "Invalid state transition from " + pc.getCurrentStatus() + " to SUBMITTED");
        }

        Evidence evidence = Evidence.builder()
                .projectControl(pc)
                .organization(pc.getOrganization())
                .fileUrl(request.getFileUrl().trim())
                .fileName(request.getFileName().trim())
                .description(request.getDescription().trim())
                .uploadedBy(actor)
                .build();
        evidenceRepository.save(evidence);

        String auditComment = (request.getComment() != null && !request.getComment().isBlank())
                ? request.getComment().trim()
                : "Evidence submitted: " + evidence.getFileName();

        return transitionState(
                pc,
                allowedFrom,
                ProjectControlStatus.SUBMITTED,
                actor,
                auditComment,
                false,
                "Evidence submitted"
        );
    }

    @Transactional
    public ProjectControlDto deptReviewAccept(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR,
                UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.ORG_ADMIN,
                UserRoleType.PORTAL_ADMIN
        );
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateDeptScopeIfDeptScoped(pc);
        User actor = helper.loadCurrentUser();

        return transitionState(
                pc,
                Set.of(ProjectControlStatus.SUBMITTED.name(), ProjectControlStatus.DEPT_REVIEW.name()),
                ProjectControlStatus.INTERNAL_ACCEPTED,
                actor,
                request != null ? request.getComment() : null,
                false,
                "Accepted by department/internal review"
        );
    }

    @Transactional
    public ProjectControlDto deptReviewReject(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(
                UserRoleType.DEPT_HEAD,
                UserRoleType.DEPT_INTERNAL_AUDITOR,
                UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.ORG_ADMIN,
                UserRoleType.PORTAL_ADMIN
        );
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        validateDeptScopeIfDeptScoped(pc);
        User actor = helper.loadCurrentUser();

        return transitionState(
                pc,
                Set.of(ProjectControlStatus.SUBMITTED.name(), ProjectControlStatus.DEPT_REVIEW.name()),
                ProjectControlStatus.IN_PROGRESS,
                actor,
                request != null ? request.getComment() : null,
                true,
                null
        );
    }

    @Transactional
    public ProjectControlDto externalReviewAccept(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(UserRoleType.EXTERNAL_AUDITOR, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        User actor = helper.loadCurrentUser();

        return transitionState(
                pc,
                Set.of(ProjectControlStatus.INTERNAL_ACCEPTED.name(), ProjectControlStatus.EXTERNAL_REVIEW.name()),
                ProjectControlStatus.FINALIZED,
                actor,
                request != null ? request.getComment() : null,
                false,
                "Finalized and locked by external auditor"
        );
    }

    @Transactional
    public ProjectControlDto externalReviewGap(Long projectId, Long controlId, StatusTransitionRequest request) {
        authorizationService.validateAnyRole(UserRoleType.EXTERNAL_AUDITOR, UserRoleType.PORTAL_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);
        User actor = helper.loadCurrentUser();

        return transitionState(
                pc,
                Set.of(ProjectControlStatus.INTERNAL_ACCEPTED.name(), ProjectControlStatus.EXTERNAL_REVIEW.name()),
                ProjectControlStatus.DEPT_REVIEW,
                actor,
                request != null ? request.getComment() : null,
                true,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<ProjectControlDto> getMyTasks() {
        Long currentUserId = authorizationService.getCurrentUserId();
        return projectControlRepository.findActiveTasksByAssignedUserId(currentUserId)
                .stream()
                .map(helper::mapToDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StatusHistoryDto> getControlTimeline(Long projectId, Long controlId) {
        helper.loadControlAndValidateAccess(projectId, controlId);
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
        helper.loadControlAndValidateAccess(projectId, controlId);
        return evidenceRepository.findByProjectControlIdOrderByUploadedAtDesc(controlId)
                .stream()
                .map(e -> EvidenceDto.builder()
                        .id(e.getId())
                        .projectControlId(controlId)
                        .fileUrl(e.getFileUrl())
                        .fileName(e.getFileName())
                        .description(e.getDescription())
                        .uploadedByUserId(e.getUploadedBy().getUserId())
                        .uploadedByUserName(e.getUploadedBy().getFullName())
                        .uploadedAt(e.getUploadedAt())
                        .build())
                .toList();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SHARED FSM ENGINE & GUARDS
    // ─────────────────────────────────────────────────────────────────────────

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

        log.info("FSM transition controlId={}: {} -> {} by userId={}",
                pc.getId(), currentStatus, targetStatus.name(), actor.getUserId());
        return helper.mapToDto(pc);
    }

    private void validateCollectorOwnershipIfCollectorOnly(ProjectControl pc, User actor) {
        AuthorizationContext ctx = authorizationService.getCurrentContext();
        if (ctx.hasAnyRole(UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN, UserRoleType.DEPT_HEAD)) {
            return;
        }
        if (pc.getAssignedUser() == null || !pc.getAssignedUser().getUserId().equals(actor.getUserId())) {
            throw new AccessDeniedException("You can only perform actions on controls assigned to you");
        }
    }

    private void validateDeptScopeIfDeptScoped(ProjectControl pc) {
        AuthorizationContext ctx = authorizationService.getCurrentContext();
        if (ctx.hasAnyRole(UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN, UserRoleType.ORG_INTERNAL_AUDITOR)) {
            return;
        }
        if (pc.getAssignedDept() != null) {
            authorizationService.validateDepartmentAccess(pc.getAssignedDept().getId());
        }
    }
}

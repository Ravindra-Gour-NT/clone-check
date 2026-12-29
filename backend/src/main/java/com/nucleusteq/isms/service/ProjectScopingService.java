package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.*;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import com.nucleusteq.isms.utils.AuditConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Milestone 3: Project Scoping Engine (BE-2).
 * Handles listing scoped controls, disabling/enabling controls with mandatory audit justification,
 * adding supplemental controls, and bulk department assignment.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectScopingService {

    /** A control can be scoped out only before evidence work starts (edge case #17). */
    private static final java.util.Set<String> DISABLEABLE_STATUSES = java.util.Set.of(
            ProjectControlStatus.ALLOCATED_DEPT.name(),
            ProjectControlStatus.ALLOCATED_COLLECTOR.name());

    private final ProjectControlRepository projectControlRepository;
    private final ControlsLibraryRepository controlsLibraryRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final ControlAssignmentRepository controlAssignmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final AuthorizationService authorizationService;
    private final ProjectControlHelper helper;
    private final OrganizationCatalogScopeService catalogScope;
    private final AuditService auditService;
    private final EmailService emailService;

    @Transactional(readOnly = true)
    public Page<ProjectControlDto> getProjectControls(
            Long projectId,
            boolean includeDisabled,
            String status,
            Long deptId,
            int page,
            int size
    ) {
        authorizationService.validateAnyRole(
                UserRoleType.ORG_ADMIN,
                UserRoleType.DEPT_INTERNAL_AUDITOR,
                UserRoleType.ORG_INTERNAL_AUDITOR,
                UserRoleType.EXTERNAL_AUDITOR
        );
        helper.loadProjectAndValidateAccess(projectId);

        String normalizedStatus = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : null;
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.ASC, "id"));

        Page<ProjectControl> controls;
        if (catalogScope.isDepartmentHeadOnly()) {
            Set<Long> departmentIds =
                    authorizationService.getCurrentContext().getDepartmentIds();
            if (deptId != null && (departmentIds == null || !departmentIds.contains(deptId))) {
                throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                        "You cannot access controls assigned to another department");
            }
            if (departmentIds == null || departmentIds.isEmpty()) {
                return new PageImpl<>(List.of(), pageable, 0);
            }
            controls = projectControlRepository.findFilteredByProjectAndDepartments(
                    projectId,
                    departmentIds,
                    includeDisabled,
                    normalizedStatus,
                    deptId,
                    pageable);
        } else {
            controls = projectControlRepository.findFilteredByProjectId(
                    projectId, includeDisabled, normalizedStatus, deptId, pageable);
        }
        return new PageImpl<>(
                helper.mapToDtos(controls.getContent()),
                controls.getPageable(),
                controls.getTotalElements()
        );
    }

    @Transactional
    public ProjectControlDto disableControl(Long projectId, Long controlId, ControlScopingRequest request) {
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);

        helper.ensureNotFinalized(pc);
        // Edge case #15: idempotent (e.g. double click) -> return current state
        if (Boolean.TRUE.equals(pc.getIsDisabled())) {
            return helper.mapToDto(pc);
        }
        // Edge case #17: once evidence work has started the control must finish or be rejected first
        if (!DISABLEABLE_STATUSES.contains(pc.getCurrentStatus())) {
            throw new IllegalArgumentException(
                    "Cannot disable a control that is already in workflow (status: " + pc.getCurrentStatus() + ")");
        }

        User actor = helper.loadCurrentUser();
        String previousStatus = pc.getCurrentStatus();
        String trimmedReason = request.getReason().trim();

        pc.setIsDisabled(true);
        pc.setDisableReason(trimmedReason);
        pc.setCurrentStatus(ProjectControlStatus.DISABLED.name());
        pc = projectControlRepository.save(pc);

        helper.recordStatusHistory(pc, previousStatus, ProjectControlStatus.DISABLED.name(), actor, trimmedReason);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_CONTROL,
                pc.getId(),
                pc.getOrganization().getId(),
                AuditConstants.ACTION_STATUS_CHANGE,
                trimmedReason,
                AuditService.values("status", previousStatus, "disabled", false),
                AuditService.values("status", ProjectControlStatus.DISABLED.name(), "disabled", true)
        );
        log.info("Disabled control id={} in project id={} by user id={}", controlId, projectId, actor.getUserId());

        return helper.mapToDto(pc);
    }

    @Transactional
    public ProjectControlDto enableControl(Long projectId, Long controlId, String comment) {
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);
        ProjectControl pc = helper.loadControlAndValidateAccess(projectId, controlId);

        // Edge case #16: idempotent -> return current state
        if (!Boolean.TRUE.equals(pc.getIsDisabled())) {
            return helper.mapToDto(pc);
        }

        User actor = helper.loadCurrentUser();
        String restoredStatus = resolvePreviousActiveStatus(pc.getId());

        pc.setIsDisabled(false);
        pc.setDisableReason(null);
        pc.setCurrentStatus(restoredStatus);
        pc = projectControlRepository.save(pc);

        String auditComment = (comment != null && !comment.isBlank())
                ? comment.trim()
                : "Control re-enabled during scoping";
        helper.recordStatusHistory(pc, ProjectControlStatus.DISABLED.name(), restoredStatus, actor, auditComment);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_CONTROL,
                pc.getId(),
                pc.getOrganization().getId(),
                AuditConstants.ACTION_STATUS_CHANGE,
                auditComment,
                AuditService.values("status", ProjectControlStatus.DISABLED.name(), "disabled", true),
                AuditService.values("status", restoredStatus, "disabled", false)
        );
        log.info("Enabled control id={} in project id={} (restored to {})", controlId, projectId, restoredStatus);

        return helper.mapToDto(pc);
    }

    @Transactional
    public ProjectControlDto addSupplementalControl(Long projectId, SupplementalControlRequest request) {
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);
        Project project = helper.loadProjectAndValidateAccess(projectId);
        Long orgId = project.getOrganization().getId();

        ControlsLibrary controlLib = controlsLibraryRepository.findById(request.getControlLibraryId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Control library entry not found with id: " + request.getControlLibraryId()));

        if (!catalogScope.canUseLibraryControl(controlLib)) {
            throw new ResourceNotFoundException(
                    "Control library entry not accessible to organization id: " + orgId);
        }

        if (projectControlRepository.existsByProjectIdAndControlLibraryId(projectId, controlLib.getId())) {
            throw new DuplicateResourceException(
                    "Control '" + controlLib.getCode() + "' is already present in this project");
        }

        Department dept = null;
        if (request.getDepartmentId() != null) {
            dept = loadActiveOrgDepartment(orgId, request.getDepartmentId());
        }

        User actor = helper.loadCurrentUser();
        ProjectControl pc = ProjectControl.builder()
                .project(project)
                .controlLibrary(controlLib)
                .organization(project.getOrganization())
                .policy(controlLib.getPolicy())
                .assignedDept(dept)
                .dueDate(request.getDueDate())
                .priority(request.getPriority() != null ? request.getPriority() : "MEDIUM")
                .currentStatus(ProjectControlStatus.ALLOCATED_DEPT.name())
                .isDisabled(false)
                .build();
        pc = projectControlRepository.save(pc);

        if (dept != null) {
            controlAssignmentRepository.save(ControlAssignment.builder()
                    .projectControl(pc)
                    .department(dept)
                    .assignedBy(actor)
                    .build());
        }

        helper.recordStatusHistory(
                pc,
                null,
                ProjectControlStatus.ALLOCATED_DEPT.name(),
                actor,
                "Supplemental control added to project"
        );
        auditService.record(
                AuditConstants.ENTITY_PROJECT_CONTROL,
                pc.getId(),
                orgId,
                AuditConstants.ACTION_CREATE,
                "Supplemental control added to project",
                null,
                AuditService.values(
                        "projectId", projectId,
                        "controlLibraryId", controlLib.getId(),
                        "departmentId", dept != null ? dept.getId() : null,
                        "policyId", pc.getPolicy() != null ? pc.getPolicy().getPolicyId() : null,
                        "status", pc.getCurrentStatus()
                )
        );
        log.info("Added supplemental control {} to project id={}", controlLib.getCode(), projectId);
        if (dept != null) {
            scheduleDepartmentAssignmentNotification(project, orgId, dept, actor, List.of(pc));
        }

        return helper.mapToDto(pc);
    }

    @Transactional
    public List<ProjectControlDto> bulkAssignDepartment(Long projectId, BulkDepartmentAssignRequest request) {
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);
        Project project = helper.loadProjectAndValidateAccess(projectId);
        Long orgId = project.getOrganization().getId();

        Department department = loadActiveOrgDepartment(orgId, request.getDepartmentId());
        User actor = helper.loadCurrentUser();

        List<Long> requestedIds = request.getProjectControlIds().stream().distinct().toList();
        List<ProjectControl> controls = projectControlRepository.findByIdInAndProjectId(requestedIds, projectId);
        if (controls.size() != requestedIds.size()) {
            throw new ResourceNotFoundException("One or more project controls were not found in project: " + projectId);
        }

        List<ControlAssignment> assignments = new ArrayList<>(controls.size());
        for (ProjectControl pc : controls) {
            helper.ensureNotFinalized(pc);
            helper.ensureNotDisabled(pc);

            Long oldDepartmentId = pc.getAssignedDept() != null ? pc.getAssignedDept().getId() : null;
            pc.setAssignedDept(department);
            if (request.getDueDate() != null) {
                pc.setDueDate(request.getDueDate());
            }

            assignments.add(ControlAssignment.builder()
                    .projectControl(pc)
                    .department(department)
                    .assignedBy(actor)
                    .build());

            helper.recordStatusHistory(
                    pc,
                    pc.getCurrentStatus(),
                    pc.getCurrentStatus(),
                    actor,
                    "Assigned to department: " + department.getName()
            );
            auditService.record(
                    AuditConstants.ENTITY_PROJECT_CONTROL,
                    pc.getId(),
                    orgId,
                    AuditConstants.ACTION_ASSIGN,
                    "Assigned to department: " + department.getName(),
                    AuditService.values("departmentId", oldDepartmentId),
                    AuditService.values(
                            "departmentId", department.getId(),
                            "dueDate", pc.getDueDate()
                    )
            );
        }

        projectControlRepository.saveAll(controls);
        controlAssignmentRepository.saveAll(assignments);
        log.info("Bulk assigned {} controls in project id={} to department id={}",
                controls.size(), projectId, department.getId());
        scheduleDepartmentAssignmentNotification(project, orgId, department, actor, controls);

        return controls.stream().map(helper::mapToDto).toList();
    }

    private void scheduleDepartmentAssignmentNotification(
            Project project,
            Long orgId,
            Department department,
            User actor,
            List<ProjectControl> controls
    ) {
        OrganizationDepartment orgDept = organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(department.getId(), orgId)
                .orElse(null);
        User deptHead = orgDept == null ? null : orgDept.getHeadUser();
        if (deptHead == null
                || !Boolean.TRUE.equals(deptHead.getIsActive())
                || deptHead.getEmail() == null
                || deptHead.getEmail().isBlank()) {
            log.warn("Controls assigned to departmentId={} in projectId={} but no active department head with email is configured",
                    department.getId(), project.getId());
            return;
        }
        String recipientEmail = deptHead.getEmail();
        String recipientFirstName = deptHead.getFirstName();
        String projectName = project.getName();
        String departmentName = department.getName();
        String actorName = actor != null ? actor.getFullName() : "Org Admin";

        List<Runnable> dispatches = new ArrayList<>(controls.size());
        for (ProjectControl pc : controls) {
            String controlCode = pc.getControlLibrary().getCode();
            String controlName = pc.getControlLibrary().getName();
            String status = pc.getCurrentStatus();
            dispatches.add(() -> {
                try {
                    emailService.sendControlWorkflowNotificationEmail(
                            recipientEmail,
                            recipientFirstName,
                            "ISMS - Control Assigned to " + departmentName + " (" + controlCode + ")",
                            "Control Assigned to Department",
                            "A control has been assigned to your department. Please assign an evidence collector to begin work.",
                            projectName,
                            departmentName,
                            controlCode,
                            controlName,
                            status,
                            actorName,
                            null,
                            "Open Review Queue",
                            "/isms/review-queue"
                    );
                } catch (RuntimeException e) {
                    log.error("Failed to send department assignment email for control {} to {}", controlCode, recipientEmail, e);
                }
            });
        }
        Runnable dispatchAll = () -> dispatches.forEach(Runnable::run);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchAll.run();
                }
            });
        } else {
            dispatchAll.run();
        }
    }

    private Department loadActiveOrgDepartment(Long orgId, Long deptId) {
        OrganizationDepartment orgDept = organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(deptId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Department id " + deptId + " is not linked to organization id " + orgId));
        if (!Boolean.TRUE.equals(orgDept.getIsActive())) {
            throw new IllegalArgumentException("Department '" + orgDept.getDepartment().getName() + "' is inactive for this organization");
        }
        return orgDept.getDepartment();
    }

    private String resolvePreviousActiveStatus(Long projectControlId) {
        return statusHistoryRepository.findByProjectControlIdOrderByChangedAtDesc(projectControlId).stream()
                .filter(h -> ProjectControlStatus.DISABLED.name().equalsIgnoreCase(h.getToStatus()))
                .map(StatusHistory::getFromStatus)
                .filter(s -> s != null && !ProjectControlStatus.DISABLED.name().equalsIgnoreCase(s))
                .findFirst()
                .orElse(ProjectControlStatus.ALLOCATED_DEPT.name());
    }
}

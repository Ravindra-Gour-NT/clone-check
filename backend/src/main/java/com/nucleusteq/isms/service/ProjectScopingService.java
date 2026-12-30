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
    private final UserRoleMappingRepository userRoleMappingRepository;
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

        List<Long> targetDeptIds = resolveDepartmentIds(request.getDepartmentId(), request.getDepartmentIds());
        User actor = helper.loadCurrentUser();
        String priority = request.getPriority() != null ? request.getPriority() : "MEDIUM";

        List<ProjectControl> existing = projectControlRepository
                .findAllByProjectIdAndControlLibraryId(projectId, controlLib.getId());

        if (targetDeptIds.isEmpty()) {
            if (!existing.isEmpty()) {
                throw new DuplicateResourceException(
                        "Control '" + controlLib.getCode() + "' is already present in this project");
            }
            ProjectControl pc = createProjectControlRow(project, controlLib, null, actor, request.getDueDate(), priority);
            return helper.mapToDto(pc);
        }

        ProjectControl firstResult = null;
        ProjectControl reusableUnassigned = existing.stream()
                .filter(pc -> pc.getAssignedDept() == null)
                .findFirst()
                .orElse(null);

        for (Long deptId : targetDeptIds) {
            Department dept = loadActiveOrgDepartment(orgId, deptId);
            ProjectControl alreadyForDept = existing.stream()
                    .filter(pc -> pc.getAssignedDept() != null && deptId.equals(pc.getAssignedDept().getId()))
                    .findFirst()
                    .orElse(null);
            if (alreadyForDept != null) {
                if (firstResult == null) {
                    firstResult = alreadyForDept;
                }
                continue;
            }

            ProjectControl pc;
            if (reusableUnassigned != null) {
                pc = reusableUnassigned;
                reusableUnassigned = null;
                pc.setAssignedDept(dept);
                if (request.getDueDate() != null) {
                    pc.setDueDate(request.getDueDate());
                }
                pc.setIsDisabled(false);
                pc.setDisableReason(null);
                pc.setCurrentStatus(ProjectControlStatus.ALLOCATED_DEPT.name());
                pc = projectControlRepository.save(pc);
                controlAssignmentRepository.save(ControlAssignment.builder()
                        .projectControl(pc)
                        .department(dept)
                        .assignedBy(actor)
                        .build());
                helper.recordStatusHistory(
                        pc,
                        ProjectControlStatus.ALLOCATED_DEPT.name(),
                        ProjectControlStatus.ALLOCATED_DEPT.name(),
                        actor,
                        "Assigned to department: " + dept.getName());
            } else {
                pc = createProjectControlRow(project, controlLib, dept, actor, request.getDueDate(), priority);
            }
            scheduleDepartmentAssignmentNotification(project, orgId, dept, actor, List.of(pc));
            if (firstResult == null) {
                firstResult = pc;
            }
        }

        log.info("Added/updated supplemental control {} in project id={} for {} department(s)",
                controlLib.getCode(), projectId, targetDeptIds.size());
        return helper.mapToDto(firstResult);
    }

    /**
     * Option B multi-department sync: ensures one independent ProjectControl row exists
     * for each selected department. Unchecked departments are disabled only if still
     * in ALLOCATED_DEPT or ALLOCATED_COLLECTOR (in-flight/finalized work is preserved).
     */
    @Transactional
    public List<ProjectControlDto> syncControlDepartments(
            Long projectId,
            Long controlLibraryId,
            List<Long> rawDepartmentIds
    ) {
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);
        Project project = helper.loadProjectAndValidateAccess(projectId);
        Long orgId = project.getOrganization().getId();

        ControlsLibrary controlLib = controlsLibraryRepository.findById(controlLibraryId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Control library entry not found with id: " + controlLibraryId));
        if (!catalogScope.canUseLibraryControl(controlLib)) {
            throw new ResourceNotFoundException(
                    "Control library entry not accessible to organization id: " + orgId);
        }

        List<Long> targetDeptIds = rawDepartmentIds == null
                ? List.of()
                : rawDepartmentIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        Set<Long> targetSet = new java.util.HashSet<>(targetDeptIds);
        User actor = helper.loadCurrentUser();

        List<ProjectControl> existing = new ArrayList<>(
                projectControlRepository.findAllByProjectIdAndControlLibraryId(projectId, controlLibraryId));
        ProjectControl reusableUnassigned = existing.stream()
                .filter(pc -> pc.getAssignedDept() == null)
                .findFirst()
                .orElse(null);

        // 1. Add / re-enable selected departments
        for (Long deptId : targetDeptIds) {
            Department dept = loadActiveOrgDepartment(orgId, deptId);
            ProjectControl matching = existing.stream()
                    .filter(pc -> pc.getAssignedDept() != null && deptId.equals(pc.getAssignedDept().getId()))
                    .findFirst()
                    .orElse(null);
            if (matching != null) {
                if (Boolean.TRUE.equals(matching.getIsDisabled())) {
                    matching.setIsDisabled(false);
                    matching.setDisableReason(null);
                    matching.setCurrentStatus(resolvePreviousActiveStatus(matching.getId()));
                    projectControlRepository.save(matching);
                    helper.recordStatusHistory(matching, ProjectControlStatus.DISABLED.name(),
                            matching.getCurrentStatus(), actor, "Re-enabled department assignment: " + dept.getName());
                }
                continue;
            }
            ProjectControl created;
            if (reusableUnassigned != null) {
                created = reusableUnassigned;
                reusableUnassigned = null;
                created.setAssignedDept(dept);
                created.setIsDisabled(false);
                created.setDisableReason(null);
                created.setCurrentStatus(ProjectControlStatus.ALLOCATED_DEPT.name());
                created = projectControlRepository.save(created);
                controlAssignmentRepository.save(ControlAssignment.builder()
                        .projectControl(created).department(dept).assignedBy(actor).build());
                helper.recordStatusHistory(created, ProjectControlStatus.ALLOCATED_DEPT.name(),
                        ProjectControlStatus.ALLOCATED_DEPT.name(), actor, "Assigned to department: " + dept.getName());
            } else {
                created = createProjectControlRow(project, controlLib, dept, actor, null, "MEDIUM");
                existing.add(created);
            }
            scheduleDepartmentAssignmentNotification(project, orgId, dept, actor, List.of(created));
        }

        // 2. Disable unchecked departments if still before evidence work starts
        for (ProjectControl pc : existing) {
            if (pc.getAssignedDept() == null) {
                continue;
            }
            Long existingDeptId = pc.getAssignedDept().getId();
            if (!targetSet.contains(existingDeptId) && !Boolean.TRUE.equals(pc.getIsDisabled())) {
                if (!DISABLEABLE_STATUSES.contains(pc.getCurrentStatus())) {
                    throw new IllegalArgumentException(
                            "Cannot remove department '" + pc.getAssignedDept().getName()
                                    + "' from " + controlLib.getCode()
                                    + " because workflow is already in status: " + pc.getCurrentStatus());
                }
                String prev = pc.getCurrentStatus();
                pc.setIsDisabled(true);
                pc.setDisableReason("Department removed during multi-department scoping edit");
                pc.setCurrentStatus(ProjectControlStatus.DISABLED.name());
                projectControlRepository.save(pc);
                helper.recordStatusHistory(pc, prev, ProjectControlStatus.DISABLED.name(), actor,
                        "Department removed during scoping edit");
            }
        }

        List<ProjectControl> updated = projectControlRepository
                .findAllByProjectIdAndControlLibraryId(projectId, controlLibraryId);
        return helper.mapToDtos(updated);
    }

    private ProjectControl createProjectControlRow(
            Project project,
            ControlsLibrary controlLib,
            Department dept,
            User actor,
            java.time.LocalDate dueDate,
            String priority
    ) {
        ProjectControl pc = ProjectControl.builder()
                .project(project)
                .controlLibrary(controlLib)
                .organization(project.getOrganization())
                .policy(controlLib.getPolicy())
                .assignedDept(dept)
                .dueDate(dueDate)
                .priority(priority != null ? priority : "MEDIUM")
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
                dept != null
                        ? "Control added to project and assigned to department: " + dept.getName()
                        : "Supplemental control added to project"
        );
        auditService.record(
                AuditConstants.ENTITY_PROJECT_CONTROL,
                pc.getId(),
                project.getOrganization().getId(),
                AuditConstants.ACTION_CREATE,
                "Supplemental control added to project",
                null,
                AuditService.values(
                        "projectId", project.getId(),
                        "controlLibraryId", controlLib.getId(),
                        "departmentId", dept != null ? dept.getId() : null,
                        "policyId", pc.getPolicy() != null ? pc.getPolicy().getPolicyId() : null,
                        "status", pc.getCurrentStatus()
                )
        );
        return pc;
    }

    private List<Long> resolveDepartmentIds(Long singleDeptId, List<Long> deptIds) {
        java.util.LinkedHashSet<Long> resolved = new java.util.LinkedHashSet<>();
        if (deptIds != null) {
            for (Long id : deptIds) {
                if (id != null) {
                    resolved.add(id);
                }
            }
        }
        if (singleDeptId != null) {
            resolved.add(singleDeptId);
        }
        return new ArrayList<>(resolved);
    }

    @Transactional
    public List<ProjectControlDto> bulkAssignDepartment(Long projectId, BulkDepartmentAssignRequest request) {
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);
        Project project = helper.loadProjectAndValidateAccess(projectId);
        Long orgId = project.getOrganization().getId();

        List<Long> deptIds = resolveDepartmentIds(request.getDepartmentId(), request.getDepartmentIds());
        if (deptIds.isEmpty()) {
            throw new IllegalArgumentException("At least one department ID is required");
        }
        List<Department> departments = deptIds.stream()
                .map(id -> loadActiveOrgDepartment(orgId, id))
                .toList();
        User actor = helper.loadCurrentUser();

        List<Long> requestedIds = request.getProjectControlIds().stream().distinct().toList();
        List<ProjectControl> controls = projectControlRepository.findByIdInAndProjectId(requestedIds, projectId);
        if (controls.size() != requestedIds.size()) {
            throw new ResourceNotFoundException("One or more project controls were not found in project: " + projectId);
        }

        List<ProjectControl> affected = new ArrayList<>();
        for (ProjectControl pc : controls) {
            helper.ensureNotFinalized(pc);
            helper.ensureNotDisabled(pc);

            Department firstDept = departments.get(0);
            Long oldDepartmentId = pc.getAssignedDept() != null ? pc.getAssignedDept().getId() : null;
            boolean alreadyAssignedToFirst = projectControlRepository
                    .existsByProjectIdAndControlLibraryIdAndAssignedDeptId(
                            projectId, pc.getControlLibrary().getId(), firstDept.getId());
            if (!alreadyAssignedToFirst || firstDept.getId().equals(oldDepartmentId)) {
                pc.setAssignedDept(firstDept);
                if (request.getDueDate() != null) {
                    pc.setDueDate(request.getDueDate());
                }
                projectControlRepository.save(pc);
                controlAssignmentRepository.save(ControlAssignment.builder()
                        .projectControl(pc).department(firstDept).assignedBy(actor).build());
                helper.recordStatusHistory(pc, pc.getCurrentStatus(), pc.getCurrentStatus(), actor,
                        "Assigned to department: " + firstDept.getName());
                affected.add(pc);
                scheduleDepartmentAssignmentNotification(project, orgId, firstDept, actor, List.of(pc));
            }

            // Option B: clone independent rows for additional departments
            for (int i = 1; i < departments.size(); i++) {
                Department extraDept = departments.get(i);
                boolean exists = projectControlRepository
                        .existsByProjectIdAndControlLibraryIdAndAssignedDeptId(
                                projectId, pc.getControlLibrary().getId(), extraDept.getId());
                if (!exists) {
                    ProjectControl cloned = createProjectControlRow(
                            project, pc.getControlLibrary(), extraDept, actor,
                            request.getDueDate() != null ? request.getDueDate() : pc.getDueDate(),
                            pc.getPriority());
                    affected.add(cloned);
                    scheduleDepartmentAssignmentNotification(project, orgId, extraDept, actor, List.of(cloned));
                }
            }
        }

        log.info("Bulk assigned {} controls in project id={} across {} department(s)",
                controls.size(), projectId, departments.size());
        return helper.mapToDtos(affected);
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
        List<User> recipients = new ArrayList<>();
        if (deptHead != null
                && Boolean.TRUE.equals(deptHead.getIsActive())
                && deptHead.getEmail() != null
                && !deptHead.getEmail().isBlank()) {
            recipients.add(deptHead);
        } else {
            // BUG-19 fix: fallback to active DEPT_HEAD users mapped to this department
            userRoleMappingRepository
                    .findByOrganization_IdAndRole_Name(orgId, UserRoleType.DEPT_HEAD.name())
                    .stream()
                    .filter(m -> m.getDepartment() != null && department.getId().equals(m.getDepartment().getId()))
                    .map(UserRoleMapping::getUser)
                    .filter(u -> u != null
                            && Boolean.TRUE.equals(u.getIsActive())
                            && u.getEmail() != null
                            && !u.getEmail().isBlank())
                    .forEach(recipients::add);
        }
        if (recipients.isEmpty()) {
            log.warn("Controls assigned to departmentId={} in projectId={} but no active department head with email is configured",
                    department.getId(), project.getId());
            return;
        }
        String projectName = project.getName();
        String departmentName = department.getName();
        String actorName = actor != null ? actor.getFullName() : "Org Admin";

        Set<String> seen = new java.util.HashSet<>();
        List<User> uniqueRecipients = recipients.stream()
                .filter(u -> seen.add(u.getEmail().trim().toLowerCase(java.util.Locale.ROOT)))
                .toList();

        List<Runnable> dispatches = new ArrayList<>();
        for (User recipient : uniqueRecipients) {
            String recipientEmail = recipient.getEmail().trim();
            String recipientFirstName = recipient.getFirstName();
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

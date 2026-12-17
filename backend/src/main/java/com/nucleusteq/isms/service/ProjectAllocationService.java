package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectResponse;
import com.nucleusteq.isms.dto.project.ProjectUpdateRequest;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.ProjectStatus;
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
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Core project allocation service (BE-1 responsibility).
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Allot a project template to an organization (deep-clone template controls → project_controls)</li>
 *   <li>Create a custom (template-free) project for Org Admin</li>
 *   <li>List/get/update/delete projects with proper role guards</li>
 * </ul>
 *
 * <p>All state-changing methods are {@code @Transactional} to ensure atomicity.
 * If the deep-clone fails mid-way (e.g. DB error) the whole allotment rolls back.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectAllocationService {

    private final ProjectRepository projectRepository;
    private final OrganizationRepository organizationRepository;
    private final ProjectTemplateRepository projectTemplateRepository;
    private final TemplateControlRepository templateControlRepository;
    private final ProjectControlRepository projectControlRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    // ─────────────────────────────────────────────────────────────────────────
    // 1. ALLOT — Portal Admin deep-clones a template into an organization project
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Allot a project template to an organization.
     * <p>
     * Flow:
     * <ol>
     *   <li>Portal Admin only</li>
     *   <li>Validate organization exists and is ACTIVE</li>
     *   <li>Validate template exists and is active</li>
     *   <li>Guard against duplicate project name within the same org</li>
     *   <li>Create the Project entity</li>
     *   <li>Fetch all TemplateControls for the template</li>
     *   <li>Deep-clone each TemplateControl → ProjectControl (status = ALLOCATED_DEPT)</li>
     *   <li>Return summary response with control counts</li>
     * </ol>
     *
     * @param orgId   target organization id
     * @param request allotment request (templateId, name, description)
     * @return created project with control counts
     */
    @Transactional
    public ProjectResponse allotProject(Long orgId, ProjectAllotRequest request) {
        log.info("Allotting template {} to organization {} with name '{}'",
                request.getTemplateId(), orgId, request.getName());

        // 1. RBAC
        authorizationService.validateRole(UserRoleType.PORTAL_ADMIN);
        authorizationService.validateOrganizationAccess(orgId);

        // 2. Load and validate organization
        Organization organization = loadActiveOrganization(orgId);

        // 3. Load and validate template
        ProjectTemplate template = projectTemplateRepository.findById(request.getTemplateId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Project template not found with id: " + request.getTemplateId()));

        if (!Boolean.TRUE.equals(template.getIsActive())) {
            throw new IllegalArgumentException(
                    "Cannot allot an inactive template. Template id: " + request.getTemplateId());
        }

        // 4. Duplicate name check within the same organization
        String trimmedName = request.getName().trim();
        if (projectRepository.existsByOrganizationIdAndName(orgId, trimmedName)) {
            throw new DuplicateResourceException(
                    "A project named '" + trimmedName + "' already exists for this organization");
        }

        // 5. Load current user
        Long currentUserId = authorizationService.getCurrentUserId();
        User creator = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found: " + currentUserId));

        // 6. Create Project
        Project project = Project.builder()
                .organization(organization)
                .template(template)
                .name(trimmedName)
                .description(request.getDescription())
                .status("ACTIVE")
                .createdBy(creator)
                .build();
        project = projectRepository.save(project);
        log.info("Created project id={} '{}' for org id={}", project.getId(), project.getName(), orgId);

        // 7. Deep-clone template controls → project_controls
        List<TemplateControl> templateControls = templateControlRepository.findByTemplateId(template.getId());

        if (templateControls.isEmpty()) {
            log.warn("Template id={} has no controls. Project created without controls.", template.getId());
        }

        List<ProjectControl> projectControls = new ArrayList<>(templateControls.size());
        for (TemplateControl tc : templateControls) {
            ControlsLibrary lib = tc.getControlLibrary();
            ProjectControl pc = ProjectControl.builder()
                    .project(project)
                    .controlLibrary(lib)
                    .organization(organization)
                    .policy(lib != null ? lib.getPolicy() : null)
                    .currentStatus("ALLOCATED_DEPT")
                    .isDisabled(false)
                    .build();
            projectControls.add(pc);
        }
        projectControlRepository.saveAll(projectControls);
        auditService.record(
                AuditConstants.ENTITY_PROJECT,
                project.getId(),
                orgId,
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "name", project.getName(),
                        "templateId", template.getId(),
                        "controlCount", projectControls.size()
                )
        );
        for (ProjectControl projectControl : projectControls) {
            auditService.record(
                    AuditConstants.ENTITY_PROJECT_CONTROL,
                    projectControl.getId(),
                    orgId,
                    AuditConstants.ACTION_CREATE,
                    null,
                    null,
                    AuditService.values(
                            "projectId", project.getId(),
                            "controlLibraryId", projectControl.getControlLibrary().getId(),
                            "status", projectControl.getCurrentStatus()
                    )
            );
        }

        log.info("Deep-cloned {} controls for project id={}", projectControls.size(), project.getId());

        // 8. Build response
        return buildResponse(project, projectControls.size(), projectControls.size(), 0);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. CUSTOM PROJECT — Org Admin creates a template-free project
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Create a custom project for an organization (no template).
     * Controls are added later via the scoping endpoints (BE-2).
     *
     * @param orgId   target organization id (must match current user's org)
     * @param request custom project details (name, description, targetFramework)
     * @return created project (totalControls = 0 at this point)
     */
    @Transactional
    public ProjectResponse createCustomProject(Long orgId, CustomProjectCreateRequest request) {
        log.info("Creating custom project '{}' for organization {}", request.getName(), orgId);

        // 1. RBAC — Org Admin or Portal Admin can create custom projects
        authorizationService.validateAnyRole(UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN);
        authorizationService.validateOrganizationAccess(orgId);

        // 2. Load and validate organization
        Organization organization = loadActiveOrganization(orgId);

        // 3. Duplicate name check
        String trimmedName = request.getName().trim();
        if (projectRepository.existsByOrganizationIdAndName(orgId, trimmedName)) {
            throw new DuplicateResourceException(
                    "A project named '" + trimmedName + "' already exists for this organization");
        }

        // 4. Load current user
        Long currentUserId = authorizationService.getCurrentUserId();
        User creator = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found: " + currentUserId));

        // 5. Create Project (no template, no controls yet)
        Project project = Project.builder()
                .organization(organization)
                .template(null)   // custom — no template
                .name(trimmedName)
                .description(request.getDescription())
                .targetFramework(request.getTargetFramework().trim().toUpperCase())
                .status("ACTIVE")
                .createdBy(creator)
                .build();
        project = projectRepository.save(project);
        auditService.record(
                AuditConstants.ENTITY_PROJECT,
                project.getId(),
                orgId,
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "name", project.getName(),
                        "targetFramework", project.getTargetFramework(),
                        "custom", true
                )
        );
        log.info("Created custom project id={} '{}' for org id={}", project.getId(), project.getName(), orgId);

        return buildResponse(project, 0, 0, 0);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. READ
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Paginated list of projects for an organization.
     * Portal Admin can pass any orgId; Org Admin is restricted to their own org.
     */
    @Transactional(readOnly = true)
    public Page<ProjectResponse> getOrgProjects(Long orgId, int page, int size) {
        authorizationService.validateAnyRole(UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN);
        authorizationService.validateOrganizationAccess(orgId);

        // Validate org exists (don't expose which orgs exist via 404 vs empty list to non-portal)
        if (!organizationRepository.existsById(orgId)) {
            throw new ResourceNotFoundException("Organization not found with id: " + orgId);
        }

        PageRequest pageable = PageRequest.of(page, Math.min(size, 50), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Project> projects = projectRepository.findByOrganizationId(orgId, pageable);

        // Use stream to avoid N+1: countByProjectId is a single aggregation query per project
        return projects.map(p -> {
            long total = projectControlRepository.countByProjectId(p.getId());
            long disabled = projectControlRepository.countByProjectIdAndIsDisabled(p.getId(), true);
            return buildResponse(p, (int) total, (int) (total - disabled), (int) disabled);
        });
    }

    /**
     * Get a single project by id. Validates org access.
     */
    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long orgId, Long projectId) {
        authorizationService.validateAnyRole(UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN);
        authorizationService.validateOrganizationAccess(orgId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        // Extra guard: ensure the project actually belongs to the requested org
        if (!project.getOrganization().getId().equals(orgId)) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }

        long total = projectControlRepository.countByProjectId(projectId);
        long disabled = projectControlRepository.countByProjectIdAndIsDisabled(projectId, true);
        return buildResponse(project, (int) total, (int) (total - disabled), (int) disabled);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. UPDATE
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Update project name, description, or status.
     * Portal Admin or the Org Admin of the owning org.
     */
    @Transactional
    public ProjectResponse updateProject(Long orgId, Long projectId, ProjectUpdateRequest request) {
        authorizationService.validateAnyRole(UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN);
        authorizationService.validateOrganizationAccess(orgId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        if (!project.getOrganization().getId().equals(orgId)) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }

        // Guard duplicate name within org (skip if name unchanged)
        String newName = request.getName().trim();
        if (!project.getName().equalsIgnoreCase(newName)
                && projectRepository.existsByOrganizationIdAndName(orgId, newName)) {
            throw new DuplicateResourceException(
                    "A project named '" + newName + "' already exists for this organization");
        }

        String oldName = project.getName();
        String oldDescription = project.getDescription();
        String oldStatus = project.getStatus();
        project.setName(newName);
        if (request.getDescription() != null) {
            project.setDescription(request.getDescription());
        }
        project.setStatus(ProjectStatus.fromStoredValue(
                request.getStatus() != null ? request.getStatus() : project.getStatus()
        ).name());

        project = projectRepository.save(project);
        auditService.record(
                AuditConstants.ENTITY_PROJECT,
                project.getId(),
                orgId,
                AuditConstants.ACTION_UPDATE,
                null,
                AuditService.values(
                        "name", oldName,
                        "description", oldDescription,
                        "status", oldStatus
                ),
                AuditService.values(
                        "name", project.getName(),
                        "description", project.getDescription(),
                        "status", project.getStatus()
                )
        );
        log.info("Updated project id={} for org id={}", projectId, orgId);

        long total = projectControlRepository.countByProjectId(projectId);
        long disabled = projectControlRepository.countByProjectIdAndIsDisabled(projectId, true);
        return buildResponse(project, (int) total, (int) (total - disabled), (int) disabled);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5. DELETE (soft — archives project)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Archive (soft-delete) a project. Only Portal Admin can archive a project.
     * This sets status = INACTIVE but does NOT delete any project_controls.
     */
    @Transactional
    public void archiveProject(Long orgId, Long projectId) {
        authorizationService.validateRole(UserRoleType.PORTAL_ADMIN);
        authorizationService.validateOrganizationAccess(orgId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        if (!project.getOrganization().getId().equals(orgId)) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }

        String previousStatus = project.getStatus();
        project.setStatus(ProjectStatus.INACTIVE.name());
        projectRepository.save(project);
        auditService.record(
                AuditConstants.ENTITY_PROJECT,
                project.getId(),
                orgId,
                AuditConstants.ACTION_STATUS_CHANGE,
                null,
                AuditService.values("status", previousStatus),
                AuditService.values("status", project.getStatus())
        );
        log.info("Deactivated project id={} for org id={}", projectId, orgId);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Load an organization and ensure it is ACTIVE.
     * Throws ResourceNotFoundException if not found, IllegalStateException if suspended/inactive.
     */
    private Organization loadActiveOrganization(Long orgId) {
        Organization org = organizationRepository.findById(orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + orgId));

        if (org.getStatus() != Status.ACTIVE) {
            throw new IllegalArgumentException(
                    "Organization '" + org.getName() + "' is not ACTIVE. Current status: " + org.getStatus());
        }
        return org;
    }

    /**
     * Map Project + control counts to ProjectResponse DTO.
     * Template id/name are null-safe (custom projects have no template).
     */
    private ProjectResponse buildResponse(Project project, int total, int active, int disabled) {
        return ProjectResponse.builder()
                .id(project.getId())
                .organizationId(project.getOrganization().getId())
                .organizationName(project.getOrganization().getName())
                // null-safe template fields
                .templateId(project.getTemplate() != null ? project.getTemplate().getId() : null)
                .templateName(project.getTemplate() != null ? project.getTemplate().getName() : null)
                .name(project.getName())
                .description(project.getDescription())
                .targetFramework(project.getTargetFramework())
                .status(ProjectStatus.fromStoredValue(project.getStatus()).name())
                .totalControls(total)
                .activeControls(active)
                .disabledControls(disabled)
                .createdByUserId(project.getCreatedBy().getUserId())
                .createdByUserName(project.getCreatedBy().getFullName())
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .build();
    }
}

package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ProjectRequestDto;
import com.nucleusteq.isms.dto.ProjectResponseDto;
import com.nucleusteq.isms.dto.ProjectUpdateRequestDto;
import com.nucleusteq.isms.dto.ProjectControlAddRequest;
import com.nucleusteq.isms.dto.ProjectControlDepartmentRequest;
import com.nucleusteq.isms.dto.ProjectControlResponseDto;
import com.nucleusteq.isms.dto.ProjectControlScopeRequest;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ControlAssignment;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.ProjectControl;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.StatusHistory;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.ControlAssignmentRepository;
import com.nucleusteq.isms.repository.ControlRepository;
import com.nucleusteq.isms.repository.ProjectControlRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.repository.StatusHistoryRepository;
import com.nucleusteq.isms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final OrganizationRepository organizationRepository;
    private final ProjectTemplateRepository templateRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final ProjectControlRepository projectControlRepository;
    private final ControlRepository controlRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final ControlAssignmentRepository controlAssignmentRepository;

    @Transactional
    public ProjectResponseDto createProject(
            ProjectRequestDto requestDto
    ) {
        authorizationService.validateRole(UserRoleType.PORTAL_ADMIN);
        authorizationService.validateOrganizationAccess(requestDto.getOrganizationId());

        Long authenticatedUserId = authorizationService.getCurrentUserId();
        if (!authenticatedUserId.equals(requestDto.getCreatedByUserId())) {
            throw new AccessDeniedException("Created By User Id must match the authenticated user");
        }

        Organization organization =
                organizationRepository.findById(
                                requestDto.getOrganizationId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + requestDto.getOrganizationId()
                                ));

        ProjectTemplate template =
                templateRepository.findByIdWithControls(
                                requestDto.getTemplateId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Template not found with id: "
                                                + requestDto.getTemplateId()
                                ));
        if (!Boolean.TRUE.equals(template.getIsActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot create a project from an inactive template"
            );
        }
        if (template.getTemplateControls().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot create a project from a template without controls"
            );
        }

        User createdBy =
                userRepository.findById(
                                authenticatedUserId
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "User not found with id: "
                                                + authenticatedUserId
                                ));

        Project project = Project.builder()
                .organization(organization)
                .template(template)
                .name(requestDto.getName())
                .status(requestDto.getStatus() == null ? "ACTIVE" : requestDto.getStatus())
                .createdBy(createdBy)
                .build();

        Project saved = projectRepository.save(project);

        for (var templateControl : template.getTemplateControls()) {
            ProjectControl projectControl = ProjectControl.builder()
                    .project(saved)
                    .organization(organization)
                    .control(templateControl.getControl())
                    .currentStatus("ALLOCATED_DEPT")
                    .isDisabled(false)
                    .build();
            ProjectControl savedControl = projectControlRepository.save(projectControl);
            statusHistoryRepository.save(StatusHistory.builder()
                    .projectControl(savedControl)
                    .toStatus(savedControl.getCurrentStatus())
                    .changedBy(createdBy)
                    .comment("Inherited from project template: " + template.getName())
                    .build());
        }

        return mapToDto(saved);
    }

    @Transactional(readOnly = true)
    public Page<ProjectResponseDto> getProjects(Long requestedOrganizationId, int page, int size) {
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN
        );

        AuthorizationContext context = authorizationService.getCurrentContext();
        Long organizationId;
        if (context.hasRole(UserRoleType.PORTAL_ADMIN)) {
            organizationId = requestedOrganizationId;
        } else {
            organizationId = context.getOrganizationId();
            if (organizationId == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Organization Admin has no organization assigned"
                );
            }
            if (requestedOrganizationId != null) {
                authorizationService.validateOrganizationAccess(requestedOrganizationId);
            }
        }

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<Project> projects = organizationId == null
                ? projectRepository.findAll(pageable)
                : projectRepository.findByOrganizationId(organizationId, pageable);
        return projects.map(this::mapToDto);
    }

    @Transactional(readOnly = true)
    public ProjectResponseDto getProjectById(Long id) {
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN
        );

        Project project =
                projectRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Project not found with id: "
                                                + id
                                ));

        authorizationService.validateOrganizationAccess(project.getOrganization().getId());
        return mapToDto(project);
    }

    @Transactional
    public ProjectResponseDto updateProject(
            Long id,
            ProjectUpdateRequestDto requestDto
    ) {
        authorizationService.validateRole(UserRoleType.PORTAL_ADMIN);

        Project project =
                projectRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Project not found with id: "
                                                + id
                                ));

        project.setName(requestDto.getName());
        project.setStatus(requestDto.getStatus());

        Project updated =
                projectRepository.save(project);

        return mapToDto(updated);
    }

    @Transactional
    public void deleteProject(Long id) {
        authorizationService.validateRole(UserRoleType.PORTAL_ADMIN);

        Project project =
                projectRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Project not found with id: "
                                                + id
                                ));

        projectRepository.delete(project);
    }

    @Transactional(readOnly = true)
    public java.util.List<ProjectControlResponseDto> getProjectControls(Long projectId) {
        Project project = requireAccessibleProject(projectId);
        return projectControlRepository.findByProject_IdOrderById(project.getId())
                .stream()
                .map(this::mapProjectControl)
                .toList();
    }

    @Transactional
    public ProjectControlResponseDto updateProjectControlScope(
            Long projectId,
            Long projectControlId,
            ProjectControlScopeRequest request
    ) {
        Project project = requireAccessibleProject(projectId);
        ProjectControl projectControl = projectControlRepository
                .findByIdAndProject_Id(projectControlId, project.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Project control not found with id: " + projectControlId
                ));

        boolean wasDisabled = Boolean.TRUE.equals(projectControl.getIsDisabled());
        boolean isDisabled = Boolean.TRUE.equals(request.getIsDisabled());
        projectControl.setIsDisabled(isDisabled);
        projectControl.setDisableReason(isDisabled ? request.getReason().trim() : null);
        projectControl.setScopeReason(
                request.getReason() == null ? null : request.getReason().trim()
        );
        ProjectControl saved = projectControlRepository.save(projectControl);

        User actor = getCurrentUser();
        statusHistoryRepository.save(StatusHistory.builder()
                .projectControl(saved)
                .fromStatus(wasDisabled ? "DISABLED" : "ENABLED")
                .toStatus(isDisabled ? "DISABLED" : "ENABLED")
                .changedBy(actor)
                .comment(request.getReason() == null ? "Scope status changed" : request.getReason().trim())
                .build());
        return mapProjectControl(saved);
    }

    @Transactional
    public ProjectControlResponseDto addProjectControl(
            Long projectId,
            ProjectControlAddRequest request
    ) {
        Project project = requireAccessibleProject(projectId);
        Control control = controlRepository.findByIdWithAssociations(request.getControlId())
                .filter(item -> Boolean.TRUE.equals(item.getIsActive()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Active control not found with id: " + request.getControlId()
                ));
        if (projectControlRepository.existsByProject_IdAndControl_ControlId(
                project.getId(), control.getControlId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This control is already included in the project"
            );
        }

        ProjectControl projectControl = ProjectControl.builder()
                .project(project)
                .organization(project.getOrganization())
                .control(control)
                .scopeReason(request.getReason().trim())
                .currentStatus("ALLOCATED_DEPT")
                .isDisabled(false)
                .build();
        ProjectControl saved = projectControlRepository.save(projectControl);
        statusHistoryRepository.save(StatusHistory.builder()
                .projectControl(saved)
                .toStatus(saved.getCurrentStatus())
                .changedBy(getCurrentUser())
                .comment("Supplemental control added: " + request.getReason().trim())
                .build());
        return mapProjectControl(saved);
    }

    @Transactional
    public ProjectControlResponseDto assignProjectControlDepartment(
            Long projectId,
            Long projectControlId,
            ProjectControlDepartmentRequest request
    ) {
        Project project = requireAccessibleProject(projectId);
        ProjectControl projectControl = projectControlRepository
                .findByIdAndProject_Id(projectControlId, project.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Project control not found with id: " + projectControlId
                ));
        OrganizationDepartment departmentAssignment = organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_IdAndIsActiveTrue(
                        request.getDepartmentId(),
                        project.getOrganization().getId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Department is not active in this project's organization"
                ));

        User actor = getCurrentUser();
        projectControl.setAssignedDept(departmentAssignment.getDepartment());
        ProjectControl saved = projectControlRepository.save(projectControl);
        controlAssignmentRepository.save(ControlAssignment.builder()
                .projectControl(saved)
                .department(departmentAssignment.getDepartment())
                .assignedBy(actor)
                .build());
        statusHistoryRepository.save(StatusHistory.builder()
                .projectControl(saved)
                .fromStatus(saved.getCurrentStatus())
                .toStatus(saved.getCurrentStatus())
                .changedBy(actor)
                .comment("Assigned to department: " + departmentAssignment.getDepartment().getName())
                .build());
        return mapProjectControl(saved);
    }

    private Project requireAccessibleProject(Long projectId) {
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN
        );
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Project not found with id: " + projectId
                ));
        authorizationService.validateOrganizationAccess(project.getOrganization().getId());
        return project;
    }

    private User getCurrentUser() {
        return userRepository.findById(authorizationService.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Authenticated user was not found"
                ));
    }

    private ProjectControlResponseDto mapProjectControl(ProjectControl projectControl) {
        return ProjectControlResponseDto.builder()
                .id(projectControl.getId())
                .controlId(projectControl.getControl().getControlId())
                .controlCode(projectControl.getControl().getControlCode())
                .controlStatement(projectControl.getControl().getControlStatement())
                .currentStatus(projectControl.getCurrentStatus())
                .isDisabled(projectControl.getIsDisabled())
                .disableReason(projectControl.getDisableReason())
                .scopeReason(projectControl.getScopeReason())
                .assignedDepartmentId(
                        projectControl.getAssignedDept() == null
                                ? null : projectControl.getAssignedDept().getId()
                )
                .assignedDepartmentName(
                        projectControl.getAssignedDept() == null
                                ? null : projectControl.getAssignedDept().getName()
                )
                .build();
    }

    private ProjectResponseDto mapToDto(
            Project project
    ) {

        return ProjectResponseDto.builder()
                .id(project.getId())

                .organizationId(
                        project.getOrganization().getId()
                )
                .organizationName(
                        project.getOrganization().getName()
                )

                .templateId(
                        project.getTemplate().getId()
                )
                .templateName(
                        project.getTemplate().getName()
                )

                .name(project.getName())
                .status(project.getStatus())

                .createdByUserId(
                        project.getCreatedBy().getUserId()
                )
                .createdByUserName(
                        project.getCreatedBy().getFullName()
                )

                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .build();
    }
}
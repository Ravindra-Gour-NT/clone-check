package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ProjectRequestDto;
import com.nucleusteq.isms.dto.ProjectResponseDto;
import com.nucleusteq.isms.dto.ProjectUpdateRequestDto;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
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
                templateRepository.findById(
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

        Project saved =
                projectRepository.save(project);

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
                        project.getTemplate() != null ? project.getTemplate().getId() : null
                )
                .templateName(
                        project.getTemplate() != null ? project.getTemplate().getName() : null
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
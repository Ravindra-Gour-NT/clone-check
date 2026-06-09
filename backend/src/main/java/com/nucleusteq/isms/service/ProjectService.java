package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ProjectRequestDto;
import com.nucleusteq.isms.dto.ProjectResponseDto;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final OrganizationRepository organizationRepository;
    private final ProjectTemplateRepository templateRepository;
    private final UserRepository userRepository;

    public ProjectResponseDto createProject(
            ProjectRequestDto requestDto
    ) {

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

        User createdBy =
                userRepository.findById(
                                requestDto.getCreatedByUserId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "User not found with id: "
                                                + requestDto.getCreatedByUserId()
                                ));

        Project project = Project.builder()
                .organization(organization)
                .template(template)
                .name(requestDto.getName())
                .status(requestDto.getStatus())
                .createdBy(createdBy)
                .build();

        Project saved =
                projectRepository.save(project);

        return mapToDto(saved);
    }

    public List<ProjectResponseDto> getAllProjects() {

        return projectRepository.findAll()
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    public ProjectResponseDto getProjectById(Long id) {

        Project project =
                projectRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Project not found with id: "
                                                + id
                                ));

        return mapToDto(project);
    }

    public ProjectResponseDto updateProject(
            Long id,
            ProjectRequestDto requestDto
    ) {

        Project project =
                projectRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Project not found with id: "
                                                + id
                                ));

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

        User createdBy =
                userRepository.findById(
                                requestDto.getCreatedByUserId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "User not found with id: "
                                                + requestDto.getCreatedByUserId()
                                ));

        project.setOrganization(organization);
        project.setTemplate(template);
        project.setName(requestDto.getName());
        project.setStatus(requestDto.getStatus());
        project.setCreatedBy(createdBy);

        Project updated =
                projectRepository.save(project);

        return mapToDto(updated);
    }

    public void deleteProject(Long id) {

        Project project =
                projectRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Project not found with id: "
                                                + id
                                ));

        projectRepository.delete(project);
    }

    private ProjectResponseDto mapToDto(Project project) {
        return ProjectResponseDto.builder()
                .id(project.getId())
                .name(project.getName())
                .status(project.getStatus())
                .organizationId(
                        project.getOrganization() != null
                                ? project.getOrganization().getId()
                                : null
                )
                .organizationName(
                        project.getOrganization() != null
                                ? project.getOrganization().getName()
                                : null
                )
                .templateId(
                        project.getTemplate() != null
                                ? project.getTemplate().getId()
                                : null
                )
                .templateName(
                        project.getTemplate() != null
                                ? project.getTemplate().getName()
                                : null
                )
                .createdByUserId(
                        project.getCreatedBy() != null
                                ? project.getCreatedBy().getUserId()
                                : null
                )
                .createdByUserName(
                        project.getCreatedBy() != null
                                ? project.getCreatedBy().getFullName()
                                : null
                )
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .projectControlCount(
                        project.getProjectControls() != null
                                ? project.getProjectControls().size()
                                : 0
                )
                .build();
    }
}
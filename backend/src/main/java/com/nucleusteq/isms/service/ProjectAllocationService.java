package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectSummaryResponse;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectAllocationService {

    private final ProjectRepository projectRepository;
    private final ProjectTemplateRepository templateRepository;
    private final TemplateControlRepository templateControlRepository;
    private final ProjectControlRepository projectControlRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    @Transactional
    public ProjectSummaryResponse allotProjectToOrganization(
            Long organizationId,
            ProjectAllotRequest request,
            String userEmail) {
        log.info("Allotting template id {} to organization id {} with name '{}'",
                request.getTemplateId(), organizationId, request.getProjectName());

        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + organizationId));

        ProjectTemplate template = templateRepository.findById(request.getTemplateId())
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + request.getTemplateId()));

        if (!Boolean.TRUE.equals(template.getIsActive())) {
            throw new IllegalArgumentException("Cannot allot an inactive template: " + template.getName());
        }

        String projectName = request.getProjectName().trim();
        if (projectRepository.existsByOrganizationIdAndName(organizationId, projectName)) {
            throw new DuplicateResourceException("Project with name '" + projectName + "' already exists in this organization");
        }

        User user = resolveUser(userEmail);

        String framework = request.getTargetFramework() != null && !request.getTargetFramework().isBlank()
                ? request.getTargetFramework().trim().toUpperCase()
                : template.getFramework();

        Project project = Project.builder()
                .organization(org)
                .template(template)
                .name(projectName)
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .targetFramework(framework)
                .status("ACTIVE")
                .createdBy(user)
                .projectControls(new ArrayList<>())
                .build();

        Project savedProject = projectRepository.save(project);

        List<TemplateControl> templateControls = templateControlRepository.findByTemplate(template);
        for (TemplateControl tc : templateControls) {
            ControlsLibrary lib = tc.getControlLibrary();
            ProjectControl pc = ProjectControl.builder()
                    .project(savedProject)
                    .controlLibrary(lib)
                    .organization(org)
                    .policy(lib.getPolicy())
                    .currentStatus("ALLOCATED_DEPT")
                    .isDisabled(false)
                    .priority("MEDIUM")
                    .build();
            projectControlRepository.save(pc);
            savedProject.getProjectControls().add(pc);
        }

        log.info("Successfully allotted project '{}' (id: {}) with {} cloned controls",
                savedProject.getName(), savedProject.getId(), savedProject.getProjectControls().size());

        return mapToSummary(savedProject);
    }

    @Transactional
    public ProjectSummaryResponse createCustomProject(
            Long organizationId,
            CustomProjectCreateRequest request,
            String userEmail) {
        log.info("Creating custom project for organization id {} with name '{}'",
                organizationId, request.getName());

        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + organizationId));

        String projectName = request.getName().trim();
        if (projectRepository.existsByOrganizationIdAndName(organizationId, projectName)) {
            throw new DuplicateResourceException("Project with name '" + projectName + "' already exists in this organization");
        }

        User user = resolveUser(userEmail);

        Project project = Project.builder()
                .organization(org)
                .template(null)
                .name(projectName)
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .targetFramework(request.getTargetFramework().trim().toUpperCase())
                .status("ACTIVE")
                .createdBy(user)
                .projectControls(new ArrayList<>())
                .build();

        Project saved = projectRepository.save(project);
        log.info("Successfully created custom project '{}' (id: {})", saved.getName(), saved.getId());
        return mapToSummary(saved);
    }

    @Transactional(readOnly = true)
    public List<ProjectSummaryResponse> getOrganizationProjects(Long organizationId) {
        log.info("Fetching projects for organization id: {}", organizationId);

        if (!organizationRepository.existsById(organizationId)) {
            throw new ResourceNotFoundException("Organization not found with id: " + organizationId);
        }

        List<Project> projects = projectRepository.findByOrganizationId(organizationId);
        return projects.stream()
                .map(this::mapToSummary)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProjectSummaryResponse getProjectById(Long organizationId, Long projectId) {
        log.info("Fetching project id {} for organization id: {}", projectId, organizationId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        if (!project.getOrganization().getId().equals(organizationId)) {
            throw new ResourceNotFoundException("Project with id " + projectId + " does not belong to organization " + organizationId);
        }

        return mapToSummary(project);
    }

    private User resolveUser(String email) {
        if (email == null) {
            return userRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No users found"));
        }
        return userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.findAll().stream().findFirst().orElse(null));
    }

    private ProjectSummaryResponse mapToSummary(Project p) {
        long total = projectControlRepository.countByProjectId(p.getId());
        long disabled = projectControlRepository.countByProjectIdAndIsDisabled(p.getId(), true);
        long active = total - disabled;

        String framework = p.getTargetFramework();
        if (framework == null && p.getTemplate() != null) {
            framework = p.getTemplate().getFramework();
        }

        return ProjectSummaryResponse.builder()
                .id(p.getId())
                .name(p.getName())
                .description(p.getDescription())
                .organizationId(p.getOrganization().getId())
                .organizationName(p.getOrganization().getName())
                .templateId(p.getTemplate() != null ? p.getTemplate().getId() : null)
                .templateName(p.getTemplate() != null ? p.getTemplate().getName() : null)
                .framework(framework)
                .status(p.getStatus())
                .totalControls(total)
                .activeControls(active)
                .disabledControls(disabled)
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }
}

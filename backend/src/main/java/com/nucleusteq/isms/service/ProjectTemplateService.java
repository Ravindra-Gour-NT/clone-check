package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.ProjectTemplateResponse;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.TemplateControl;
import com.nucleusteq.isms.repository.ControlRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectTemplateService {

    private final ProjectTemplateRepository repository;
    private final ControlRepository controlRepository;

    /**
     * Create a new project template with controls
     */
    @Transactional
    public ProjectTemplateResponse create(ProjectTemplateRequest request) {
        log.info("Creating new project template: {}", request.getName());

        if (repository.existsByName(request.getName())) {
            throw new IllegalArgumentException("Project template with this name already exists");
        }

        ProjectTemplate projectTemplate = ProjectTemplate.builder()
                .name(request.getName())
                .framework(request.getFramework())
                .version(request.getVersion())
                .isActive(true)
                .build();

        projectTemplate.setTemplateControls(buildTemplateControls(projectTemplate, request.getControlIds()));

        ProjectTemplate saved = repository.save(projectTemplate);
        log.info("Project template created successfully with ID: {} with {} controls", 
                saved.getId(),
                saved.getTemplateControls().size());

        return mapToResponse(saved);
    }

    /**
     * Get project template by ID
     */
    @Transactional(readOnly = true)
    public ProjectTemplateResponse getById(Long id) {
        log.info("Fetching project template with ID: {}", id);

        ProjectTemplate template = repository.findByIdWithControls(id)
                .orElseThrow(() -> {
                    log.error("Project template not found with ID: {}", id);
                    return new ResourceNotFoundException("Project template not found");
                });
        return mapToResponse(template);
    }

    /**
     * Update an existing project template
     */
    @Transactional
    public ProjectTemplateResponse update(Long id, ProjectTemplateRequest request) {
        log.info("Updating project template with ID: {}", id);

        ProjectTemplate existing = repository.findByIdWithControls(id)
                .orElseThrow(() -> {
                    log.error("Project template not found with ID: {}", id);
                    return new ResourceNotFoundException("Project template not found");
                });

        if (request.getName() != null && !request.getName().equals(existing.getName())) {
            if (repository.existsByName(request.getName())) {
                throw new IllegalArgumentException("Project template with this name already exists");
            }
            existing.setName(request.getName());
        }

        if (request.getFramework() != null) {
            existing.setFramework(request.getFramework());
        }

        if (request.getVersion() != null) {
            existing.setVersion(request.getVersion());
        }

        if (request.getControlIds() != null) {
            List<TemplateControl> desiredControls =
                    buildTemplateControls(existing, request.getControlIds());
            Set<Long> desiredControlIds = desiredControls.stream()
                    .map(templateControl -> templateControl.getControl().getControlId())
                    .collect(Collectors.toSet());
            existing.getTemplateControls().removeIf(templateControl ->
                    !desiredControlIds.contains(templateControl.getControl().getControlId())
            );
            Set<Long> existingControlIds = existing.getTemplateControls().stream()
                    .map(templateControl -> templateControl.getControl().getControlId())
                    .collect(Collectors.toSet());
            desiredControls.stream()
                    .filter(templateControl ->
                            !existingControlIds.contains(templateControl.getControl().getControlId()))
                    .forEach(existing.getTemplateControls()::add);
            log.info("Updated template with {} controls", existing.getTemplateControls().size());
        }

        ProjectTemplate updated = repository.save(existing);
        log.info("Project template updated successfully with ID: {}", id);
        return mapToResponse(updated);
    }

    /**
     * Delete a project template
     */
    @Transactional
    public void delete(Long id, String reason) {
        log.info("Deleting project template with ID: {} | Reason: {}", id, reason);

        ProjectTemplate existing = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project template not found"));

        repository.delete(existing);
        log.info("Project template deleted successfully with ID: {}", id);
    }

    /**
     * Toggle project template active status
     */
    @Transactional
    public ProjectTemplateResponse toggleStatus(Long id) {
        log.info("Toggling status for project template with ID: {}", id);

        ProjectTemplate existing = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found"));

        boolean currentStatus = existing.getIsActive();
        existing.setIsActive(!currentStatus);

        ProjectTemplate updated = repository.save(existing);
        log.info("Project template status toggled. ID: {}, New Status: {}", id, !currentStatus);

        return mapToResponse(updated);
    }

    /**
     * Get all project templates with controls
     */
    @Transactional(readOnly = true)
    public List<ProjectTemplateResponse> listAll() {
        log.info("Fetching all project templates");
        return repository.findAllWithControls().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get all active project templates
     */
    @Transactional(readOnly = true)
    public List<ProjectTemplateResponse> getAllActive() {
        log.info("Fetching all active project templates");
        return repository.findAllActiveWithControls().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get project templates by framework
     */
    @Transactional(readOnly = true)
    public List<ProjectTemplateResponse> getByFramework(String framework) {
        log.info("Fetching project templates for framework: {}", framework);
        return repository.findByFrameworkWithControls(framework).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Map entity to response DTO
     */
    private ProjectTemplateResponse mapToResponse(ProjectTemplate template) {
        return ProjectTemplateResponse.builder()
                .id(template.getId())
                .name(template.getName())
                .framework(template.getFramework())
                .version(template.getVersion())
                .isActive(template.getIsActive())
                .controlCount(template.getTemplateControls() != null ? template.getTemplateControls().size() : 0)
                .templateControlCount(template.getTemplateControls() != null ? template.getTemplateControls().size() : 0)
                .createdAt(template.getCreatedAt())
                .updatedAt(template.getUpdatedAt())
                .build();
    }

    /**
     * Get all controls for a specific template
     */
    @Transactional(readOnly = true)
    public List<ControlDTO> getControlsByTemplateId(Long templateId) {
        log.info("Fetching all controls for template ID: {}", templateId);

        ProjectTemplate template = repository.findByIdWithControls(templateId)
                .orElseThrow(() -> {
                    log.error("Template not found with ID: {}", templateId);
                    return new ResourceNotFoundException("Project template not found");
                });

        if (template.getTemplateControls() == null || template.getTemplateControls().isEmpty()) {
            log.info("No controls found for template ID: {}", templateId);
            return List.of();
        }

        return template.getTemplateControls().stream()
                .map(TemplateControl::getControl)
                .map(this::mapControlToDTO)
                .collect(Collectors.toList());
    }

    private List<TemplateControl> buildTemplateControls(
            ProjectTemplate template,
            List<Long> controlIds
    ) {
        if (controlIds == null || controlIds.isEmpty()) {
            return new java.util.ArrayList<>();
        }

        if (controlIds.stream().anyMatch(id -> id == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Control IDs cannot contain null values"
            );
        }
        Set<Long> uniqueIds = new HashSet<>(controlIds);
        if (uniqueIds.size() != controlIds.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Duplicate control IDs are not allowed"
            );
        }

        List<Control> controls = controlRepository.findAllById(uniqueIds);
        if (controls.size() != uniqueIds.size()) {
            throw new ResourceNotFoundException("One or more selected controls were not found");
        }

        return controls.stream()
                .map(control -> TemplateControl.builder()
                        .template(template)
                        .control(control)
                        .build())
                .collect(Collectors.toCollection(java.util.ArrayList::new));
    }

    /**
     * Map Control entity to ControlDTO
     */
    private ControlDTO mapControlToDTO(Control control) {
        return ControlDTO.builder()
                .id(control.getControlId())
                .controlCode(control.getControlCode())
                .controlStatement(control.getControlStatement())
                .controlDefinition(control.getControlDefinition())
                .controlPurpose(control.getControlPurpose())
                .isActive(control.getIsActive())
                .status(control.getStatus() != null ? control.getStatus().name() : null)
                .build();
    }

}
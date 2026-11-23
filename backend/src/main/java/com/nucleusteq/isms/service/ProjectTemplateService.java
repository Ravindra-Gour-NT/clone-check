package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.ProjectTemplateResponse;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ProjectTemplate;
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

        String name = request.getName().trim();
        String version = request.getVersion().trim();

        // Same name is allowed with a different version, but not with the same version
        if (repository.existsByNameIgnoreCaseAndVersionIgnoreCase(name, version)) {
            throw new IllegalArgumentException(
                    "Project template '" + name + "' with version '" + version + "' already exists");
        }

        ProjectTemplate projectTemplate = ProjectTemplate.builder()
                .name(name)
                .framework(request.getFramework())
                .version(version)
                .isActive(true)
                .build();

        // Add controls if provided
        if (request.getControlIds() != null && !request.getControlIds().isEmpty()) {
            List<Control> controls = controlRepository.findAllById(request.getControlIds());
            
            if (controls.isEmpty()) {
                log.warn("No controls found for the provided control IDs");
            } else {
                projectTemplate.setControls(controls);
                log.info("Added {} controls to template", controls.size());
            }
        }

        ProjectTemplate saved = repository.save(projectTemplate);
        log.info("Project template created successfully with ID: {} with {} controls", 
                saved.getId(),
                saved.getControls() != null ? saved.getControls().size() : 0);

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

        ProjectTemplate existing = repository.findById(id)
                .orElseThrow(() -> {
                    log.error("Project template not found with ID: {}", id);
                    return new ResourceNotFoundException("Project template not found");
                });

        // Final values after the update (fall back to current values if not sent)
        String newName = request.getName() != null ? request.getName().trim() : existing.getName();
        String newVersion = request.getVersion() != null ? request.getVersion().trim() : existing.getVersion();

        // Check name + version against every other template (exclude this one)
        if (repository.existsByNameIgnoreCaseAndVersionIgnoreCaseAndIdNot(newName, newVersion, id)) {
            throw new IllegalArgumentException(
                    "Project template '" + newName + "' with version '" + newVersion + "' already exists");
        }
        existing.setName(newName);
        existing.setVersion(newVersion);

        if (request.getFramework() != null) {
            existing.setFramework(request.getFramework());
        }

        // Update controls if provided
        if (request.getControlIds() != null && !request.getControlIds().isEmpty()) {
            List<Control> controls = controlRepository.findAllById(request.getControlIds());
            existing.setControls(controls);
            log.info("Updated template with {} controls", controls.size());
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
        return repository.findAllByIsActiveTrue().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get project templates by framework
     */
    @Transactional(readOnly = true)
    public List<ProjectTemplateResponse> getByFramework(String framework) {
        log.info("Fetching project templates for framework: {}", framework);
        return repository.findByFramework(framework).stream()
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
                .controlCount(template.getControls() != null ? template.getControls().size() : 0)
                .templateControlCount(0)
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

        if (template.getControls() == null || template.getControls().isEmpty()) {
            log.info("No controls found for template ID: {}", templateId);
            return List.of();
        }

        return template.getControls().stream()
                .map(this::mapControlToDTO)
                .collect(Collectors.toList());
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
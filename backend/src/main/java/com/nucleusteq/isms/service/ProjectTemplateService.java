package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ControlSummaryDto;
import com.nucleusteq.isms.dto.template.ProjectTemplateDetailResponse;
import com.nucleusteq.isms.dto.template.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.template.ProjectTemplateResponse;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.TemplateControl;
import com.nucleusteq.isms.repository.ControlsLibraryRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.repository.TemplateControlRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectTemplateService {

    private final ProjectTemplateRepository templateRepository;
    private final TemplateControlRepository templateControlRepository;
    private final ControlsLibraryRepository controlsLibraryRepository;

    @Transactional(readOnly = true)
    public List<ProjectTemplateResponse> listAll(String framework, Boolean activeOnly) {
        log.info("Fetching project templates with framework: {}, activeOnly: {}", framework, activeOnly);

        List<ProjectTemplate> templates;
        if (framework != null && !framework.isBlank()) {
            templates = templateRepository.findByFrameworkIgnoreCase(framework.trim());
        } else if (Boolean.TRUE.equals(activeOnly)) {
            templates = templateRepository.findByIsActiveTrue();
        } else {
            templates = templateRepository.findAll();
        }

        return templates.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProjectTemplateDetailResponse getById(Long id) {
        log.info("Fetching project template detail for id: {}", id);

        ProjectTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + id));

        return mapToDetailResponse(template);
    }

    @Transactional
    public ProjectTemplateDetailResponse create(ProjectTemplateRequest request) {
        log.info("Creating project template: {}", request.getName());

        if (templateRepository.existsByName(request.getName().trim())) {
            throw new DuplicateResourceException("Project template with name '" + request.getName() + "' already exists");
        }

        ProjectTemplate template = ProjectTemplate.builder()
                .name(request.getName().trim())
                .framework(request.getFramework().trim().toUpperCase())
                .version(request.getVersion() != null ? request.getVersion().trim() : null)
                .isActive(true)
                .templateControls(new ArrayList<>())
                .build();

        ProjectTemplate savedTemplate = templateRepository.save(template);

        if (request.getControlLibraryIds() != null && !request.getControlLibraryIds().isEmpty()) {
            List<ControlsLibrary> controls = controlsLibraryRepository.findAllById(request.getControlLibraryIds());
            for (ControlsLibrary control : controls) {
                TemplateControl tc = TemplateControl.builder()
                        .template(savedTemplate)
                        .controlLibrary(control)
                        .build();
                templateControlRepository.save(tc);
                savedTemplate.getTemplateControls().add(tc);
            }
        }

        log.info("Successfully created template '{}' with {} controls", savedTemplate.getName(), savedTemplate.getTemplateControls().size());
        return mapToDetailResponse(savedTemplate);
    }

    @Transactional
    public ProjectTemplateDetailResponse update(Long id, ProjectTemplateRequest request) {
        log.info("Updating project template id: {}", id);

        ProjectTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + id));

        if (!template.getName().equalsIgnoreCase(request.getName().trim())
                && templateRepository.existsByName(request.getName().trim())) {
            throw new DuplicateResourceException("Project template with name '" + request.getName() + "' already exists");
        }

        template.setName(request.getName().trim());
        template.setFramework(request.getFramework().trim().toUpperCase());
        template.setVersion(request.getVersion() != null ? request.getVersion().trim() : null);

        if (request.getControlLibraryIds() != null) {
            Set<Long> requestedControlIds = new LinkedHashSet<>(request.getControlLibraryIds());
            Set<Long> existingControlIds = template.getTemplateControls().stream()
                    .map(templateControl -> templateControl.getControlLibrary().getId())
                    .filter(requestedControlIds::contains)
                    .collect(Collectors.toSet());

            template.getTemplateControls().removeIf(
                    templateControl -> !requestedControlIds.contains(
                            templateControl.getControlLibrary().getId()
                    )
            );

            List<Long> newControlIds = requestedControlIds.stream()
                    .filter(controlId -> !existingControlIds.contains(controlId))
                    .collect(Collectors.toList());
            List<ControlsLibrary> controls = controlsLibraryRepository.findAllById(newControlIds);
            for (ControlsLibrary control : controls) {
                TemplateControl tc = TemplateControl.builder()
                        .template(template)
                        .controlLibrary(control)
                        .build();
                template.getTemplateControls().add(tc);
            }
        }

        ProjectTemplate updated = templateRepository.save(template);
        return mapToDetailResponse(updated);
    }

    @Transactional
    public ProjectTemplateResponse toggleStatus(Long id) {
        log.info("Toggling status for project template id: {}", id);

        ProjectTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + id));

        template.setIsActive(!Boolean.TRUE.equals(template.getIsActive()));
        ProjectTemplate saved = templateRepository.save(template);

        return mapToResponse(saved);
    }

    @Transactional
    public void delete(Long id, String reason) {
        log.info("Soft-deleting project template id: {}, reason: {}", id, reason);

        ProjectTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + id));

        template.setIsActive(false);
        templateRepository.save(template);
    }

    private ProjectTemplateResponse mapToResponse(ProjectTemplate t) {
        int count = t.getTemplateControls() != null ? t.getTemplateControls().size() : 0;
        return ProjectTemplateResponse.builder()
                .id(t.getId())
                .name(t.getName())
                .framework(t.getFramework())
                .version(t.getVersion())
                .isActive(t.getIsActive())
                .controlCount(count)
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }

    private ProjectTemplateDetailResponse mapToDetailResponse(ProjectTemplate t) {
        List<ControlSummaryDto> controls = new ArrayList<>();
        if (t.getTemplateControls() != null) {
            controls = t.getTemplateControls().stream()
                    .map(tc -> {
                        ControlsLibrary c = tc.getControlLibrary();
                        return ControlSummaryDto.builder()
                                .id(c.getId())
                                .code(c.getCode())
                                .name(c.getName())
                                .category(c.getCategory())
                                .framework(c.getFramework())
                                .description(c.getDescription())
                                .build();
                    })
                    .collect(Collectors.toList());
        }

        return ProjectTemplateDetailResponse.builder()
                .id(t.getId())
                .name(t.getName())
                .framework(t.getFramework())
                .version(t.getVersion())
                .isActive(t.getIsActive())
                .controlCount(controls.size())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .controls(controls)
                .build();
    }
}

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
import com.nucleusteq.isms.utils.AuditConstants;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.repository.TemplateControlRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectTemplateService {

    private final ProjectTemplateRepository templateRepository;
    private final TemplateControlRepository templateControlRepository;
    private final ControlsLibraryService controlsLibraryService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<ProjectTemplateResponse> listAll(String framework, Boolean activeOnly) {
        log.info("Fetching project templates with framework: {}, activeOnly: {}", framework, activeOnly);

        boolean hasFramework = framework != null && !framework.isBlank();
        boolean onlyActive = Boolean.TRUE.equals(activeOnly);

        List<ProjectTemplate> templates;
        if (hasFramework && onlyActive) {
            templates = templateRepository.findByFrameworkIgnoreCaseAndIsActiveTrue(framework.trim());
        } else if (hasFramework) {
            templates = templateRepository.findByFrameworkIgnoreCase(framework.trim());
        } else if (onlyActive) {
            templates = templateRepository.findByIsActiveTrue();
        } else {
            templates = templateRepository.findAll();
        }

        Map<Long, Integer> controlCounts = getControlCounts(templates);
        return templates.stream()
                .map(template -> mapToResponse(
                        template,
                        controlCounts.getOrDefault(template.getId(), 0)))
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
        String name = request.getName().trim();
        String version = normalizeVersion(request.getVersion());

        if (templateRepository.existsByNameIgnoreCaseAndVersion(name, version)) {
            throw duplicateTemplateException(name, version);
        }

        ProjectTemplate template = ProjectTemplate.builder()
                .name(name)
                .framework(request.getFramework().trim().toUpperCase())
                .version(version)
                .description(trimToNull(request.getDescription()))
                .isActive(true)
                .templateControls(new ArrayList<>())
                .build();

        if (request.getControlLibraryIds() != null) {
            addControlLinks(template, controlsLibraryService.resolveGlobalControls(request.getControlLibraryIds()));
        }

        // template_controls rows are persisted through cascade = ALL on ProjectTemplate.templateControls
        ProjectTemplate savedTemplate = templateRepository.save(template);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_TEMPLATE,
                savedTemplate.getId(),
                null,
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "name", savedTemplate.getName(),
                        "framework", savedTemplate.getFramework(),
                        "version", savedTemplate.getVersion(),
                        "controlCount", savedTemplate.getTemplateControls().size()
                )
        );

        log.info("Successfully created template '{}' with {} controls", savedTemplate.getName(), savedTemplate.getTemplateControls().size());
        return mapToDetailResponse(savedTemplate);
    }

    @Transactional
    public ProjectTemplateDetailResponse update(Long id, ProjectTemplateRequest request) {
        log.info("Updating project template id: {}", id);

        ProjectTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + id));
        String oldName = template.getName();
        String oldFramework = template.getFramework();
        String oldVersion = template.getVersion();
        String name = request.getName().trim();
        String version = normalizeVersion(request.getVersion());
        int oldControlCount = template.getTemplateControls().size();

        if (templateRepository.existsByNameIgnoreCaseAndVersionAndIdNot(name, version, id)) {
            throw duplicateTemplateException(name, version);
        }

        template.setName(name);
        template.setFramework(request.getFramework().trim().toUpperCase());
        template.setVersion(version);
        template.setDescription(trimToNull(request.getDescription()));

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
            addControlLinks(template, controlsLibraryService.resolveGlobalControls(newControlIds));
        }

        ProjectTemplate updated = templateRepository.save(template);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_TEMPLATE,
                updated.getId(),
                null,
                AuditConstants.ACTION_UPDATE,
                null,
                AuditService.values(
                        "name", oldName,
                        "framework", oldFramework,
                        "version", oldVersion,
                        "controlCount", oldControlCount
                ),
                AuditService.values(
                        "name", updated.getName(),
                        "framework", updated.getFramework(),
                        "version", updated.getVersion(),
                        "controlCount", updated.getTemplateControls().size()
                )
        );
        return mapToDetailResponse(updated);
    }

    @Transactional
    public ProjectTemplateResponse toggleStatus(Long id) {
        log.info("Toggling status for project template id: {}", id);

        ProjectTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + id));

        boolean oldActive = Boolean.TRUE.equals(template.getIsActive());
        template.setIsActive(!Boolean.TRUE.equals(template.getIsActive()));
        ProjectTemplate saved = templateRepository.save(template);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_TEMPLATE,
                saved.getId(),
                null,
                AuditConstants.ACTION_STATUS_CHANGE,
                null,
                AuditService.values("active", oldActive),
                AuditService.values("active", saved.getIsActive())
        );

        return mapToResponse(saved);
    }

    @Transactional
    public void delete(Long id, String reason) {
        log.info("Soft-deleting project template id: {}, reason: {}", id, reason);

        ProjectTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found with id: " + id));

        boolean oldActive = Boolean.TRUE.equals(template.getIsActive());
        template.setIsActive(false);
        templateRepository.save(template);
        auditService.record(
                AuditConstants.ENTITY_PROJECT_TEMPLATE,
                template.getId(),
                null,
                AuditConstants.ACTION_STATUS_CHANGE,
                reason,
                AuditService.values("active", oldActive),
                AuditService.values("active", false)
        );
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String normalizeVersion(String version) {
        return version == null || version.isBlank() ? "1.0" : version.trim();
    }

    private static DuplicateResourceException duplicateTemplateException(String name, String version) {
        return new DuplicateResourceException(
                "Project template '" + name + "' with version '" + version + "' already exists");
    }

    private void addControlLinks(ProjectTemplate template, List<ControlsLibrary> controls) {
        for (ControlsLibrary control : controls) {
            template.getTemplateControls().add(TemplateControl.builder()
                    .template(template)
                    .controlLibrary(control)
                    .build());
        }
    }

    private ProjectTemplateResponse mapToResponse(ProjectTemplate t) {
        int count = t.getTemplateControls() != null ? t.getTemplateControls().size() : 0;
        return mapToResponse(t, count);
    }

    private ProjectTemplateResponse mapToResponse(ProjectTemplate t, int controlCount) {
        return ProjectTemplateResponse.builder()
                .id(t.getId())
                .name(t.getName())
                .framework(t.getFramework())
                .version(t.getVersion())
                .description(t.getDescription())
                .isActive(t.getIsActive())
                .controlCount(controlCount)
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }

    private Map<Long, Integer> getControlCounts(List<ProjectTemplate> templates) {
        if (templates.isEmpty()) {
            return java.util.Collections.emptyMap();
        }
        return templateControlRepository.countControlsByTemplateIds(
                        templates.stream().map(ProjectTemplate::getId).toList())
                .stream()
                .collect(Collectors.toMap(
                        row -> ((Number) row[0]).longValue(),
                        row -> ((Number) row[1]).intValue()));
    }

    private ProjectTemplateDetailResponse mapToDetailResponse(ProjectTemplate t) {
        List<ControlSummaryDto> controls = new ArrayList<>();
        if (t.getTemplateControls() != null) {
            controls = t.getTemplateControls().stream()
                    .map(tc -> ControlSummaryDto.from(tc.getControlLibrary()))
                    .collect(Collectors.toList());
        }

        return ProjectTemplateDetailResponse.builder()
                .id(t.getId())
                .name(t.getName())
                .framework(t.getFramework())
                .version(t.getVersion())
                .description(t.getDescription())
                .isActive(t.getIsActive())
                .controlCount(controls.size())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .controls(controls)
                .build();
    }
}

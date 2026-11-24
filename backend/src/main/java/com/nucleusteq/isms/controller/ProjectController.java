package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ProjectRequestDto;
import com.nucleusteq.isms.dto.ProjectResponseDto;
import com.nucleusteq.isms.dto.ProjectUpdateRequestDto;
import com.nucleusteq.isms.dto.ProjectControlAddRequest;
import com.nucleusteq.isms.dto.ProjectControlDepartmentRequest;
import com.nucleusteq.isms.dto.ProjectControlResponseDto;
import com.nucleusteq.isms.dto.ProjectControlScopeRequest;
import com.nucleusteq.isms.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ProjectResponseDto createProject(
            @Valid @RequestBody
            ProjectRequestDto requestDto
    ) {

        return projectService.createProject(requestDto);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public Page<ProjectResponseDto> getAllProjects(
            @RequestParam(required = false) Long organizationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page and size must be positive");
        }
        return projectService.getProjects(organizationId, page, Math.min(size, 50));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ProjectResponseDto getProjectById(
            @PathVariable Long id
    ) {

        return projectService.getProjectById(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ProjectResponseDto updateProject(
            @PathVariable Long id,
            @Valid @RequestBody
            ProjectUpdateRequestDto requestDto
    ) {

        return projectService.updateProject(
                id,
                requestDto
        );
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public void deleteProject(
            @PathVariable Long id
    ) {

        projectService.deleteProject(id);
    }

    @GetMapping("/{id}/controls")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public java.util.List<ProjectControlResponseDto> getProjectControls(
            @PathVariable Long id
    ) {
        return projectService.getProjectControls(id);
    }

    @PatchMapping("/{id}/controls/{projectControlId}/scope")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ProjectControlResponseDto updateProjectControlScope(
            @PathVariable Long id,
            @PathVariable Long projectControlId,
            @Valid @RequestBody ProjectControlScopeRequest request
    ) {
        return projectService.updateProjectControlScope(id, projectControlId, request);
    }

    @PostMapping("/{id}/controls")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ProjectControlResponseDto addProjectControl(
            @PathVariable Long id,
            @Valid @RequestBody ProjectControlAddRequest request
    ) {
        return projectService.addProjectControl(id, request);
    }

    @PutMapping("/{id}/controls/{projectControlId}/department")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ProjectControlResponseDto assignProjectControlDepartment(
            @PathVariable Long id,
            @PathVariable Long projectControlId,
            @Valid @RequestBody ProjectControlDepartmentRequest request
    ) {
        return projectService.assignProjectControlDepartment(id, projectControlId, request);
    }
}
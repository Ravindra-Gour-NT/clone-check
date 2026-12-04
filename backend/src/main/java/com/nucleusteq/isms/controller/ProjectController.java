package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ProjectResponseDto;
import com.nucleusteq.isms.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private static final Set<String> PROJECT_STATUS_FILTERS = Set.of(
            "ACTIVE",
            "INACTIVE",
            "ALL"
    );

    private final ProjectService projectService;

    @GetMapping
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public Page<ProjectResponseDto> getAllProjects(
            @RequestParam(required = false) Long organizationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "ACTIVE") String status) {
        if (page < 0 || size < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page and size must be positive");
        }
        String normalizedStatus = status.trim().toUpperCase(Locale.ROOT);
        if (!PROJECT_STATUS_FILTERS.contains(normalizedStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Status must be one of: ACTIVE, INACTIVE, ALL"
            );
        }
        return projectService.getProjects(
                organizationId,
                page,
                Math.min(size, 50),
                search,
                normalizedStatus
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ProjectResponseDto getProjectById(
            @PathVariable Long id
    ) {

        return projectService.getProjectById(id);
    }

}
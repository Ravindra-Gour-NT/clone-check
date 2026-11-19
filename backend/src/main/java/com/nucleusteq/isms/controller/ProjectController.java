package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectSummaryResponse;
import com.nucleusteq.isms.service.ProjectAllocationService;
import com.nucleusteq.isms.utils.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects")
@RequiredArgsConstructor
@Slf4j
public class ProjectController {

    private final ProjectAllocationService projectAllocationService;

    @PostMapping("/allot")
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectSummaryResponse>> allotProject(
            @PathVariable Long organizationId,
            @Valid @RequestBody ProjectAllotRequest request) {
        log.info("Request from Portal Admin to allot template {} to organization {}",
                request.getTemplateId(), organizationId);
        String currentUserEmail = SecurityUtils.getCurrentUserEmail();
        ProjectSummaryResponse response = projectAllocationService.allotProjectToOrganization(
                organizationId, request, currentUserEmail);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Project successfully allotted to organization", response));
    }

    @PostMapping("/custom")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectSummaryResponse>> createCustomProject(
            @PathVariable Long organizationId,
            @Valid @RequestBody CustomProjectCreateRequest request) {
        log.info("Request from Org Admin to create custom project '{}' in organization {}",
                request.getName(), organizationId);
        String currentUserEmail = SecurityUtils.getCurrentUserEmail();
        ProjectSummaryResponse response = projectAllocationService.createCustomProject(
                organizationId, request, currentUserEmail);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Custom project created successfully", response));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN', 'DEPT_HEAD', 'ORG_INTERNAL_AUDITOR', 'EXTERNAL_AUDITOR')")
    public ResponseEntity<ApiResponse<List<ProjectSummaryResponse>>> getOrganizationProjects(
            @PathVariable Long organizationId) {
        log.info("Request to fetch projects for organization {}", organizationId);
        List<ProjectSummaryResponse> list = projectAllocationService.getOrganizationProjects(organizationId);
        return ResponseEntity.ok(ApiResponse.success("Projects fetched successfully", list));
    }

    @GetMapping("/{projectId}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN', 'DEPT_HEAD', 'ORG_INTERNAL_AUDITOR', 'EXTERNAL_AUDITOR')")
    public ResponseEntity<ApiResponse<ProjectSummaryResponse>> getProjectById(
            @PathVariable Long organizationId,
            @PathVariable Long projectId) {
        log.info("Request to fetch project {} for organization {}", projectId, organizationId);
        ProjectSummaryResponse project = projectAllocationService.getProjectById(organizationId, projectId);
        return ResponseEntity.ok(ApiResponse.success("Project fetched successfully", project));
    }
}

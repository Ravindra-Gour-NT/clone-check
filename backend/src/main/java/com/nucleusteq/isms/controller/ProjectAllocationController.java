package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectResponse;
import com.nucleusteq.isms.dto.project.ProjectUpdateRequest;
import com.nucleusteq.isms.service.ProjectAllocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for MVP2 project management (BE-1 scope).
 *
 * <p>All endpoints are org-scoped under {@code /api/v1/organizations/{orgId}/projects}.
 * This follows the multi-tenant principle: every resource is accessed through its owning org.
 *
 * <p>Role summary:
 * <ul>
 *   <li>POST /allot          → PORTAL_ADMIN only (deep-clone template to org)</li>
 *   <li>POST /custom         → PORTAL_ADMIN or ORG_ADMIN (template-free project)</li>
 *   <li>GET  /               → PORTAL_ADMIN or ORG_ADMIN (list org's projects)</li>
 *   <li>GET  /{projectId}    → PORTAL_ADMIN or ORG_ADMIN (get one project)</li>
 *   <li>PUT  /{projectId}    → PORTAL_ADMIN or ORG_ADMIN (update name/description/status)</li>
 *   <li>DELETE /{projectId}  → PORTAL_ADMIN only (soft deactivate)</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/organizations/{orgId}/projects")
@RequiredArgsConstructor
@Slf4j
public class ProjectAllocationController {

    private final ProjectAllocationService allocationService;

    // ─────────────────────────────────────────────────────────────────────────
    // CREATE
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Allot a template to an organization (Portal Admin).
     * Deep-clones all template controls into project_controls with status ALLOCATED_DEPT.
     *
     * <pre>POST /api/v1/organizations/{orgId}/projects/allot</pre>
     */
    @PostMapping("/allot")
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectResponse>> allotProject(
            @PathVariable Long orgId,
            @Valid @RequestBody ProjectAllotRequest request) {
        log.info("POST /api/v1/organizations/{}/projects/allot — template={}", orgId, request.getTemplateId());
        ProjectResponse response = allocationService.allotProject(orgId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Project allotted successfully with " + response.getTotalControls() + " controls", response));
    }

    /**
     * Create a custom (template-free) project (Org Admin or Portal Admin).
     * Controls are added later via scoping endpoints.
     *
     * <pre>POST /api/v1/organizations/{orgId}/projects/custom</pre>
     */
    @PostMapping("/custom")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectResponse>> createCustomProject(
            @PathVariable Long orgId,
            @Valid @RequestBody CustomProjectCreateRequest request) {
        log.info("POST /api/v1/organizations/{}/projects/custom — name='{}'", orgId, request.getName());
        ProjectResponse response = allocationService.createCustomProject(orgId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Custom project created successfully", response));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // READ
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Paginated list of projects for the organization.
     *
     * <pre>GET /api/v1/organizations/{orgId}/projects?page=0&amp;size=20</pre>
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ProjectResponse>>> getOrgProjects(
            @PathVariable Long orgId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("GET /api/v1/organizations/{}/projects (page={}, size={})", orgId, page, size);
        if (page < 0 || size < 1) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Page must be >= 0 and size must be >= 1", null));
        }
        Page<ProjectResponse> result = allocationService.getOrgProjects(orgId, page, size);
        return ResponseEntity.ok(ApiResponse.success("Projects fetched successfully", result));
    }

    /**
     * Get a single project by id (must belong to orgId).
     *
     * <pre>GET /api/v1/organizations/{orgId}/projects/{projectId}</pre>
     */
    @GetMapping("/{projectId}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectResponse>> getProjectById(
            @PathVariable Long orgId,
            @PathVariable Long projectId) {
        log.info("GET /api/v1/organizations/{}/projects/{}", orgId, projectId);
        ProjectResponse response = allocationService.getProjectById(orgId, projectId);
        return ResponseEntity.ok(ApiResponse.success("Project fetched successfully", response));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // UPDATE
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Update project name, description, or status.
     *
     * <pre>PUT /api/v1/organizations/{orgId}/projects/{projectId}</pre>
     */
    @PutMapping("/{projectId}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectResponse>> updateProject(
            @PathVariable Long orgId,
            @PathVariable Long projectId,
            @Valid @RequestBody ProjectUpdateRequest request) {
        log.info("PUT /api/v1/organizations/{}/projects/{}", orgId, projectId);
        ProjectResponse response = allocationService.updateProject(orgId, projectId, request);
        return ResponseEntity.ok(ApiResponse.success("Project updated successfully", response));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ARCHIVE
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Soft-deactivate a project (Portal Admin only).
     * Sets status = INACTIVE. Does NOT delete project_controls.
     *
     * <pre>DELETE /api/v1/organizations/{orgId}/projects/{projectId}</pre>
     */
    @DeleteMapping("/{projectId}")
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> archiveProject(
            @PathVariable Long orgId,
            @PathVariable Long projectId) {
        log.info("DELETE /api/v1/organizations/{}/projects/{}", orgId, projectId);
        allocationService.archiveProject(orgId, projectId);
        return ResponseEntity.ok(ApiResponse.success("Project deactivated successfully", null));
    }
}

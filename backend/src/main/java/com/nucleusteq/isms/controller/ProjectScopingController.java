package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.scoping.*;
import com.nucleusteq.isms.service.ProjectScopingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Milestone 3: Project Scoping Engine (BE-2).
 */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/controls")
@RequiredArgsConstructor
@Slf4j
public class ProjectScopingController {

    private final ProjectScopingService scopingService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'DEPT_INTERNAL_AUDITOR', 'ORG_INTERNAL_AUDITOR', 'EXTERNAL_AUDITOR', 'EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<Page<ProjectControlDto>>> getProjectControls(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "true") boolean includeDisabled,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long deptId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        if (page < 0 || size < 1) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Page must be >= 0 and size must be >= 1", null));
        }
        Page<ProjectControlDto> result = scopingService.getProjectControls(
                projectId, includeDisabled, status, deptId, page, size);
        return ResponseEntity.ok(ApiResponse.success("Project controls fetched successfully", result));
    }

    @PatchMapping("/{controlId}/disable")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> disableControl(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody ControlScopingRequest request
    ) {
        ProjectControlDto updated = scopingService.disableControl(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Control disabled with audit justification", updated));
    }

    @PatchMapping("/{controlId}/enable")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> enableControl(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @RequestParam(required = false) String comment
    ) {
        ProjectControlDto updated = scopingService.enableControl(projectId, controlId, comment);
        return ResponseEntity.ok(ApiResponse.success("Control re-enabled successfully", updated));
    }

    @PostMapping("/supplemental")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> addSupplementalControl(
            @PathVariable Long projectId,
            @Valid @RequestBody SupplementalControlRequest request
    ) {
        ProjectControlDto created = scopingService.addSupplementalControl(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Supplemental control added successfully", created));
    }

    @PostMapping("/assign-departments")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ApiResponse<List<ProjectControlDto>>> bulkAssignDepartment(
            @PathVariable Long projectId,
            @Valid @RequestBody BulkDepartmentAssignRequest request
    ) {
        List<ProjectControlDto> updated = scopingService.bulkAssignDepartment(projectId, request);
        return ResponseEntity.ok(ApiResponse.success(
                "Assigned " + updated.size() + " control instance(s) to department(s) successfully", updated));
    }

    /** Option B: sync the exact list of departments assigned to a control within a project. */
    @PutMapping("/library/{controlLibraryId}/departments")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<ApiResponse<List<ProjectControlDto>>> syncControlDepartments(
            @PathVariable Long projectId,
            @PathVariable Long controlLibraryId,
            @RequestBody java.util.Map<String, List<Long>> body
    ) {
        List<Long> departmentIds = body != null ? body.getOrDefault("departmentIds", List.of()) : List.of();
        List<ProjectControlDto> updated = scopingService.syncControlDepartments(
                projectId, controlLibraryId, departmentIds);
        return ResponseEntity.ok(ApiResponse.success(
                "Updated department assignments successfully", updated));
    }
}

package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.template.ProjectTemplateDetailResponse;
import com.nucleusteq.isms.dto.template.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.template.ProjectTemplateResponse;
import com.nucleusteq.isms.service.ProjectTemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/templates")
@RequiredArgsConstructor
@Slf4j
public class ProjectTemplateController {

    private final ProjectTemplateService templateService;

    @GetMapping
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ResponseEntity<ApiResponse<List<ProjectTemplateResponse>>> listAll(
            @RequestParam(required = false) String framework,
            @RequestParam(required = false) Boolean activeOnly) {
        log.info("Request to list templates (framework: {}, activeOnly: {})", framework, activeOnly);
        List<ProjectTemplateResponse> list = templateService.listAll(framework, activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Project templates fetched successfully", list));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectTemplateDetailResponse>> getById(@PathVariable Long id) {
        log.info("Request to get template detail with id: {}", id);
        ProjectTemplateDetailResponse detail = templateService.getById(id);
        return ResponseEntity.ok(ApiResponse.success("Project template fetched successfully", detail));
    }

    @PostMapping
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectTemplateDetailResponse>> create(
            @Valid @RequestBody ProjectTemplateRequest request) {
        log.info("Request to create template: {}", request.getName());
        ProjectTemplateDetailResponse created = templateService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Project template created successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectTemplateDetailResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody ProjectTemplateRequest request) {
        log.info("Request to update template id: {}", id);
        ProjectTemplateDetailResponse updated = templateService.update(id, request);
        return ResponseEntity.ok(ApiResponse.success("Project template updated successfully", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectTemplateResponse>> toggleStatus(@PathVariable Long id) {
        log.info("Request to toggle status for template id: {}", id);
        ProjectTemplateResponse updated = templateService.toggleStatus(id);
        return ResponseEntity.ok(ApiResponse.success("Template status updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {
        log.info("Request to delete template id: {}, reason: {}", id, reason);
        templateService.delete(id, reason);
        return ResponseEntity.ok(ApiResponse.success("Project template deactivated successfully", null));
    }
}

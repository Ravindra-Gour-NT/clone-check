package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.ProjectTemplateResponse;
import com.nucleusteq.isms.service.ProjectTemplateService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/project-templates")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PORTAL_ADMIN')")
public class ProjectTemplateController {

    private final ProjectTemplateService service;

    /**
     * Get all project templates
     */
    @GetMapping
    public ResponseEntity<List<ProjectTemplateResponse>> listAll(HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.listAll());
    }

    /**
     * Get project template by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<ProjectTemplateResponse> getById(
            @PathVariable Long id,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.getById(id));
    }

    /**
     * Create a new project template
     */
    @PostMapping
    public ResponseEntity<ProjectTemplateResponse> create(
            @Valid @RequestBody ProjectTemplateRequest request,
            HttpServletRequest httpRequest) {
        ProjectTemplateResponse created = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Update an existing project template
     */
    @PutMapping("/{id}")
    public ResponseEntity<ProjectTemplateResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ProjectTemplateRequest request,
            HttpServletRequest httpRequest) {
        ProjectTemplateResponse updated = service.update(id, request);
        return ResponseEntity.ok(updated);
    }

    /**
     * Delete a project template
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {
        service.delete(id, reason != null ? reason : "");
        return ResponseEntity.noContent().build();
    }

    /**
     * Toggle project template active status
     */
    @PatchMapping("/{id}/status")
    public ResponseEntity<ProjectTemplateResponse> toggleStatus(
            @PathVariable Long id,
            HttpServletRequest httpRequest) {
        ProjectTemplateResponse updated = service.toggleStatus(id);
        return ResponseEntity.ok(updated);
    }

    /**
     * Get all active project templates
     */
    @GetMapping("/active/list")
    public ResponseEntity<List<ProjectTemplateResponse>> getAllActive(HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.getAllActive());
    }

    /**
     * Get project template by framework
     */
    @GetMapping("/framework/{framework}")
    public ResponseEntity<List<ProjectTemplateResponse>> getByFramework(
            @PathVariable String framework,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.getByFramework(framework));
    }

    /**
     * Get all controls for a specific project template by template ID
     */
    @GetMapping("/{id}/controls")
    public ResponseEntity<List<ControlDTO>> getControlsByTemplateId(
            @PathVariable Long id,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.getControlsByTemplateId(id));
    }
}
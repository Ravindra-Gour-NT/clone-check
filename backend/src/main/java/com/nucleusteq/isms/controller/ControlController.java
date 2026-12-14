package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ControlCreateRequest;
import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ControlDeleteRequest;
import com.nucleusteq.isms.dto.ControlStatusUpdateRequest;
import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.model.EvidenceFile;
import com.nucleusteq.isms.service.ControlService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

@RestController
@PreAuthorize("hasAnyRole('ORG_ADMIN', 'PORTAL_ADMIN','DEPT_HEAD')")
@RequestMapping("/api/controls")
public class ControlController {

    @Autowired
    private ControlService controlService;
    // Get all the controls
    @GetMapping
    public ResponseEntity<List<ControlDTO>> getAllControls(
            @RequestParam(required = false) Long policyId,
            @RequestParam(required = false) Long familyId,
            @RequestParam(required = false) Long criteriaId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean isActive
    ) {
        return ResponseEntity.ok(
                controlService.getControlsWithFilters(
                        policyId,
                        familyId,
                        criteriaId,
                        status,
                        isActive
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ControlDTO> getControlById(@PathVariable Long id) {
        return ResponseEntity.ok(controlService.getControlById(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ControlDTO> updateStatus(
            @PathVariable Long id,
            @RequestBody ControlStatusUpdateRequest request) {

        return ResponseEntity.ok(
                controlService.updateStatus(id, request)
        );
    }


    @GetMapping("/policy/{policyId}")
    public ResponseEntity<List<ControlDTO>> getControlsByPolicy(
            @PathVariable Long policyId) {

        return ResponseEntity.ok(
                controlService.getControlsByPolicy(policyId)
        );

    }

    @GetMapping("/search")
    public ResponseEntity<List<ControlDTO>> searchControls(
            @RequestParam String keyword) {

        return ResponseEntity.ok(
                controlService.searchControls(keyword)
        );

    }

    @PostMapping
    public ResponseEntity<ControlDTO> createControl(@RequestBody ControlCreateRequest request) {
        ControlDTO dto =
                controlService.createControl(request);

        return ResponseEntity
                .status(201)
                .body(dto);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ControlDTO> updateControl(
            @PathVariable Long id,
            @RequestBody @Valid ControlUpdateRequest request) {
        ControlDTO dto =
                controlService.updateControl(id, request);

        return ResponseEntity.ok(dto);
    }

    @GetMapping("/external-audit-queue")
    public ResponseEntity<List<ControlDTO>> getExternalAuditQueue() {

        return ResponseEntity.ok(
                controlService.getExternalAuditQueue()
        );

    }


    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteControl(
            @PathVariable Long id,
            @RequestBody(required = false) ControlDeleteRequest request) {
        controlService.deleteControl(id, request != null ? request.getReason() : null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/upload-csv")
    public ResponseEntity<List<ControlDTO>> uploadControlsFromCSV(
            @RequestParam("file") MultipartFile file,
            @RequestParam("policyId") Long policyId) {
        return ResponseEntity.ok(controlService.uploadControlsFromCSV(file, policyId));
    }

    @PostMapping("/{controlId}/evidence/{evidenceId}/attach")
    public ResponseEntity<Void> attachEvidenceFile(
            @PathVariable Long controlId,
            @PathVariable Long evidenceId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("comment") String comment
            ) throws java.io.IOException {
        controlService.attachEvidenceFile(controlId, evidenceId, file,comment);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{controlId}/evidence/{evidenceId}/attachment")
    public ResponseEntity<Void> clearEvidenceAttachment(
            @PathVariable Long controlId,
            @PathVariable Long evidenceId) {
        controlService.clearEvidenceAttachment(controlId, evidenceId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{controlId}/evidence/{evidenceId}/file")
    public ResponseEntity<Resource> getEvidenceFile(
            @PathVariable Long controlId,
            @PathVariable Long evidenceId) {
        return controlService.getEvidenceAttachmentPath(controlId, evidenceId)
                .map(key -> {
                    try {
                        Resource resource = controlService.getEvidenceFileResource(key);
                        String filename = key.contains("/") ? key.substring(key.lastIndexOf('/') + 1) : "attachment";
                        String contentType = controlService.getEvidenceFileContentType(controlId, evidenceId)
                                .orElse("application/pdf");
                        return ResponseEntity.ok()
                                .header("Content-Type", contentType)
                                .header("Content-Disposition", "inline; filename=\"" + filename + "\"")
                                .body(resource);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                })
                .orElseThrow(() -> new com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException("Evidence file not found"));
    }

    @GetMapping("/{controlId}/evidence/{evidenceId}/files/{fileId}")
    public ResponseEntity<Resource> getEvidenceFileById(
            @PathVariable Long controlId,
            @PathVariable Long evidenceId,
            @PathVariable Long fileId) {
        return controlService.getEvidenceFileById(controlId, evidenceId, fileId)
                .map(file -> {
                    try {
                        Resource resource = controlService.getEvidenceFileResource(file.getStorageKey());
                        String filename = file.getFileName() != null && !file.getFileName().isBlank()
                                ? file.getFileName() : (file.getStorageKey().contains("/") ? file.getStorageKey().substring(file.getStorageKey().lastIndexOf('/') + 1) : "attachment");
                        String contentType = file.getContentType() != null && !file.getContentType().isBlank()
                                ? file.getContentType() : "application/pdf";
                        return ResponseEntity.ok()
                                .header("Content-Type", contentType)
                                .header("Content-Disposition", "inline; filename=\"" + filename + "\"")
                                .body(resource);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                })
                .orElseThrow(() -> new com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException("Evidence file not found"));
    }

    @DeleteMapping("/{controlId}/evidence/{evidenceId}/files/{fileId}")
    public ResponseEntity<Void> deleteEvidenceFile(
            @PathVariable Long controlId,
            @PathVariable Long evidenceId,
            @PathVariable Long fileId) {
        controlService.deleteEvidenceFile(controlId, evidenceId, fileId);
        return ResponseEntity.noContent().build();
    }
}
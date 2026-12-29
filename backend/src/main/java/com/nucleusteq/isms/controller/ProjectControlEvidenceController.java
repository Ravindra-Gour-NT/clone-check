package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ProjectEvidencePointDto;
import com.nucleusteq.isms.dto.ProjectEvidenceProjectOptionDto;
import com.nucleusteq.isms.model.ProjectControlEvidenceFile;
import com.nucleusteq.isms.service.ProjectControlEvidenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/project-control-evidence")
@RequiredArgsConstructor
public class ProjectControlEvidenceController {

    private final ProjectControlEvidenceService evidenceService;

    @GetMapping("/controls/{controlId}/projects")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'DEPT_HEAD')")
    public ResponseEntity<List<ProjectEvidenceProjectOptionDto>> getProjectOptions(
            @PathVariable Long controlId
    ) {
        return ResponseEntity.ok(evidenceService.getProjectOptions(controlId));
    }

    @GetMapping("/projects/{projectId}/controls/{projectControlId}/evidence-points")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'DEPT_HEAD')")
    public ResponseEntity<List<ProjectEvidencePointDto>> getEvidencePoints(
            @PathVariable Long projectId,
            @PathVariable Long projectControlId
    ) {
        return ResponseEntity.ok(evidenceService.getEvidencePoints(projectId, projectControlId));
    }

    @PostMapping("/projects/{projectId}/controls/{projectControlId}/evidence-points/{evidenceId}/files")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<Void> attachFile(
            @PathVariable Long projectId,
            @PathVariable Long projectControlId,
            @PathVariable Long evidenceId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("comment") String comment
    ) throws IOException {
        evidenceService.attachFile(projectId, projectControlId, evidenceId, file, comment);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/projects/{projectId}/controls/{projectControlId}/evidence-points/{evidenceId}/files/{fileId}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'DEPT_HEAD')")
    public ResponseEntity<Resource> getFile(
            @PathVariable Long projectId,
            @PathVariable Long projectControlId,
            @PathVariable Long evidenceId,
            @PathVariable Long fileId
    ) {
        ProjectControlEvidenceFile file = evidenceService.getFile(
                projectId, projectControlId, evidenceId, fileId);
        try {
            Resource resource = evidenceService.getFileResource(file.getStorageKey());
            MediaType contentType = file.getContentType() == null || file.getContentType().isBlank()
                    ? MediaType.APPLICATION_OCTET_STREAM
                    : MediaType.parseMediaType(file.getContentType());
            String filename = file.getFileName() == null || file.getFileName().isBlank()
                    ? "evidence"
                    : file.getFileName();
            return ResponseEntity.ok()
                    .contentType(contentType)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.inline().filename(filename).build().toString())
                    .body(resource);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @DeleteMapping("/projects/{projectId}/controls/{projectControlId}/evidence-points/{evidenceId}/files/{fileId}")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<Void> deleteFile(
            @PathVariable Long projectId,
            @PathVariable Long projectControlId,
            @PathVariable Long evidenceId,
            @PathVariable Long fileId
    ) {
        evidenceService.deleteFile(projectId, projectControlId, evidenceId, fileId);
        return ResponseEntity.noContent().build();
    }
}

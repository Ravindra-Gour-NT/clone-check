package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.workflow.*;
import com.nucleusteq.isms.enums.WorkflowQueueStage;
import com.nucleusteq.isms.service.WorkflowFsmService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.nucleusteq.isms.model.Evidence;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Milestone 4: 12-Step FSM Workflow & Audit Timeline (BE-2).
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Slf4j
public class WorkflowController {

    private final WorkflowFsmService workflowService;

    @PostMapping("/projects/{projectId}/controls/{controlId}/assign-collector")
    @PreAuthorize("hasAnyRole('DEPT_HEAD', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> assignCollector(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody CollectorAssignRequest request
    ) {
        ProjectControlDto updated = workflowService.assignCollector(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Collector assigned successfully", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/start-progress")
    @PreAuthorize("hasRole('EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> startProgress(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.startProgress(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Control moved to IN_PROGRESS", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/self-review")
    @PreAuthorize("hasRole('EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> moveToSelfReview(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.moveToSelfReview(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Control moved to SELF_REVIEW", updated));
    }

    /** Upload a PDF/JPG/PNG evidence draft (max 5 MB) to a primary or supplementary evidence point. */
    @PostMapping(value = "/projects/{projectId}/controls/{controlId}/evidence/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<EvidenceUploadResponse>> uploadEvidence(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("evidencePointId") Long evidencePointId,
            @RequestParam("comment") @NotBlank @Size(min = 5, max = 1000) String comment
    ) {
        EvidenceUploadResponse uploaded = workflowService.uploadEvidenceFile(
                projectId, controlId, evidencePointId, file, comment);
        return ResponseEntity.ok(ApiResponse.success("Evidence file uploaded", uploaded));
    }

    /** Import a PDF/JPG/PNG (or Google Doc exported to PDF, max 5 MB) from Google Drive. */
    @PostMapping("/projects/{projectId}/controls/{controlId}/evidence/import-drive")
    @PreAuthorize("hasRole('EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<EvidenceUploadResponse>> importEvidenceFromDrive(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody GoogleDriveImportRequest request
    ) {
        EvidenceUploadResponse imported = workflowService.importEvidenceFromDrive(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Evidence imported from Google Drive", imported));
    }

    @GetMapping("/projects/{projectId}/controls/{controlId}/evidence/{evidenceId}/file")
    @PreAuthorize("hasAnyRole('EVIDENCE_COLLECTOR', 'DEPT_HEAD', 'DEPT_INTERNAL_AUDITOR', "
            + "'ORG_INTERNAL_AUDITOR', 'EXTERNAL_AUDITOR', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<Resource> downloadEvidence(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @PathVariable Long evidenceId
    ) {
        Evidence evidence = workflowService.loadEvidenceForDownload(projectId, controlId, evidenceId);
        Resource file = workflowService.loadEvidenceFile(evidence);
        String name = evidence.getFileName() != null ? evidence.getFileName() : "evidence";
        MediaType contentType = MediaTypeFactory.getMediaType(name).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(name).build().toString())
                .body(file);
    }

    @DeleteMapping("/projects/{projectId}/controls/{controlId}/evidence/{evidenceId}")
    @PreAuthorize("hasRole('EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<Void>> deleteDraftEvidence(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @PathVariable Long evidenceId
    ) {
        workflowService.deleteDraftEvidence(projectId, controlId, evidenceId);
        return ResponseEntity.ok(ApiResponse.success("Draft evidence deleted", null));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/submit-evidence")
    @PreAuthorize("hasRole('EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> submitEvidence(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody EvidenceSubmitRequest request
    ) {
        ProjectControlDto updated = workflowService.submitEvidence(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Evidence submitted for review", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/dept-review/accept")
    @PreAuthorize("hasAnyRole('DEPT_HEAD', 'DEPT_INTERNAL_AUDITOR', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> deptReviewAccept(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.deptReviewAccept(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Evidence accepted by internal review", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/dept-review/reject")
    @PreAuthorize("hasAnyRole('DEPT_HEAD', 'DEPT_INTERNAL_AUDITOR', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> deptReviewReject(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.deptReviewReject(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Evidence rejected; collector must start rework", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/org-review/accept")
    @PreAuthorize("hasAnyRole('ORG_INTERNAL_AUDITOR', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> orgReviewAccept(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.orgReviewAccept(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Accepted by org-level internal review", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/org-review/reject")
    @PreAuthorize("hasAnyRole('ORG_INTERNAL_AUDITOR', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> orgReviewReject(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.orgReviewReject(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Rejected by org review; collector must start rework", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/external-review/start")
    @PreAuthorize("hasAnyRole('EXTERNAL_AUDITOR', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> startExternalReview(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.startExternalReview(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("External review started", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/external-review/accept")
    @PreAuthorize("hasAnyRole('EXTERNAL_AUDITOR', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> externalReviewAccept(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.externalReviewAccept(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Control accepted externally, finalized and locked", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/external-review/gap")
    @PreAuthorize("hasAnyRole('EXTERNAL_AUDITOR', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> externalReviewGap(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.externalReviewGap(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Gap logged and reverted to DEPT_REVIEW", updated));
    }

    /** Work queue for a workflow stage: ASSIGNMENT, DEPT_REVIEW, ORG_REVIEW or EXTERNAL_REVIEW. */
    @GetMapping("/workflow/queue")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN', 'DEPT_HEAD', 'DEPT_INTERNAL_AUDITOR', 'ORG_INTERNAL_AUDITOR', 'EXTERNAL_AUDITOR')")
    public ResponseEntity<ApiResponse<List<ProjectControlDto>>> getQueue(
            @RequestParam WorkflowQueueStage stage,
            @RequestParam(required = false) Long organizationId
    ) {
        List<ProjectControlDto> queue = workflowService.getQueue(stage, organizationId);
        return ResponseEntity.ok(ApiResponse.success("Workflow queue fetched successfully", queue));
    }

    /** Counts of controls waiting in each workflow queue stage the caller can access. */
    @GetMapping("/workflow/queue/counts")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN', 'DEPT_HEAD', 'DEPT_INTERNAL_AUDITOR', 'ORG_INTERNAL_AUDITOR', 'EXTERNAL_AUDITOR')")
    public ResponseEntity<ApiResponse<java.util.Map<String, Long>>> getQueueCounts(
            @RequestParam(required = false) Long organizationId
    ) {
        java.util.Map<String, Long> counts = workflowService.getQueueCounts(organizationId);
        return ResponseEntity.ok(ApiResponse.success("Workflow queue counts fetched successfully", counts));
    }

    @GetMapping("/tasks/my")
    @PreAuthorize("hasRole('EVIDENCE_COLLECTOR')")
    public ResponseEntity<ApiResponse<List<ProjectControlDto>>> getMyTasks() {
        List<ProjectControlDto> tasks = workflowService.getMyTasks();
        return ResponseEntity.ok(ApiResponse.success("Assigned tasks fetched successfully", tasks));
    }

    @GetMapping("/projects/{projectId}/controls/{controlId}/timeline")
    public ResponseEntity<ApiResponse<List<StatusHistoryDto>>> getControlTimeline(
            @PathVariable Long projectId,
            @PathVariable Long controlId
    ) {
        List<StatusHistoryDto> timeline = workflowService.getControlTimeline(projectId, controlId);
        return ResponseEntity.ok(ApiResponse.success("Control audit timeline fetched successfully", timeline));
    }

    @GetMapping("/projects/{projectId}/controls/{controlId}/evidence")
    public ResponseEntity<ApiResponse<List<EvidenceDto>>> getControlEvidence(
            @PathVariable Long projectId,
            @PathVariable Long controlId
    ) {
        List<EvidenceDto> evidence = workflowService.getControlEvidence(projectId, controlId);
        return ResponseEntity.ok(ApiResponse.success("Control evidence fetched successfully", evidence));
    }

    @GetMapping("/projects/{projectId}/controls/{controlId}/evidence/points")
    public ResponseEntity<ApiResponse<List<EvidencePointDto>>> getEvidencePoints(
            @PathVariable Long projectId,
            @PathVariable Long controlId
    ) {
        List<EvidencePointDto> points = workflowService.getEvidencePoints(projectId, controlId);
        return ResponseEntity.ok(ApiResponse.success("Evidence points fetched successfully", points));
    }
}

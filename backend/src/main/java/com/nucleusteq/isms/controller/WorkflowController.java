package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.workflow.*;
import com.nucleusteq.isms.service.WorkflowFsmService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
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
    @PreAuthorize("hasAnyRole('EVIDENCE_COLLECTOR', 'DEPT_HEAD', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> startProgress(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.startProgress(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Control moved to IN_PROGRESS", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/self-review")
    @PreAuthorize("hasAnyRole('EVIDENCE_COLLECTOR', 'DEPT_HEAD', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> moveToSelfReview(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.moveToSelfReview(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Control moved to SELF_REVIEW", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/submit-evidence")
    @PreAuthorize("hasAnyRole('EVIDENCE_COLLECTOR', 'DEPT_HEAD', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> submitEvidence(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody EvidenceSubmitRequest request
    ) {
        ProjectControlDto updated = workflowService.submitEvidence(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Evidence submitted for review", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/dept-review/accept")
    @PreAuthorize("hasAnyRole('DEPT_HEAD', 'DEPT_INTERNAL_AUDITOR', 'ORG_INTERNAL_AUDITOR', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> deptReviewAccept(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.deptReviewAccept(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Evidence accepted by internal review", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/dept-review/reject")
    @PreAuthorize("hasAnyRole('DEPT_HEAD', 'DEPT_INTERNAL_AUDITOR', 'ORG_INTERNAL_AUDITOR', 'ORG_ADMIN', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> deptReviewReject(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.deptReviewReject(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Evidence rejected and reverted to IN_PROGRESS", updated));
    }

    @PostMapping("/projects/{projectId}/controls/{controlId}/external-review/accept")
    @PreAuthorize("hasAnyRole('EXTERNAL_AUDITOR', 'PORTAL_ADMIN')")
    public ResponseEntity<ApiResponse<ProjectControlDto>> externalReviewAccept(
            @PathVariable Long projectId,
            @PathVariable Long controlId,
            @Valid @RequestBody(required = false) StatusTransitionRequest request
    ) {
        ProjectControlDto updated = workflowService.externalReviewAccept(projectId, controlId, request);
        return ResponseEntity.ok(ApiResponse.success("Control finalized and locked by external auditor", updated));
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

    @GetMapping("/tasks/my")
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
}

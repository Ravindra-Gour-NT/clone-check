package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.enums.EvidenceStatus;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.Evidence;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.ProjectControl;
import com.nucleusteq.isms.model.StatusHistory;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared helper for BE-2 services (ProjectScopingService & WorkflowFsmService).
 * Centralizes ProjectControl loading, org-scope validation, FSM lock guards,
 * DTO mapping, and immutable StatusHistory recording.
 */
@Component
@RequiredArgsConstructor
public class ProjectControlHelper {

    private final ProjectRepository projectRepository;
    private final ProjectControlRepository projectControlRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final EvidenceRepository evidenceRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final ControlRepository controlRepository;

    public Project loadProjectAndValidateAccess(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        authorizationService.validateOrganizationAccess(project.getOrganization().getId());
        return project;
    }

    public ProjectControl loadControlAndValidateAccess(Long projectId, Long controlId) {
        ProjectControl pc = projectControlRepository.findByIdAndProjectId(controlId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Project control not found with id: " + controlId + " in project: " + projectId));
        authorizationService.validateOrganizationAccess(pc.getOrganization().getId());
        return pc;
    }

    public User loadCurrentUser() {
        Long userId = authorizationService.getCurrentUserId();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found: " + userId));
    }

    public void ensureNotFinalized(ProjectControl pc) {
        if (ProjectControlStatus.FINALIZED.name().equalsIgnoreCase(pc.getCurrentStatus())) {
            throw new IllegalArgumentException("Control is FINALIZED, locked, and compliant; no further edits allowed");
        }
    }

    public void ensureNotDisabled(ProjectControl pc) {
        if (Boolean.TRUE.equals(pc.getIsDisabled())
                || ProjectControlStatus.DISABLED.name().equalsIgnoreCase(pc.getCurrentStatus())) {
            throw new IllegalArgumentException("Control is DISABLED; enable it before performing workflow actions");
        }
    }

    public StatusHistory recordStatusHistory(
            ProjectControl pc,
            String fromStatus,
            String toStatus,
            User actor,
            String comment
    ) {
        StatusHistory history = StatusHistory.builder()
                .projectControl(pc)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .changedBy(actor)
                .comment(comment)
                .build();
        return statusHistoryRepository.save(history);
    }

    public ProjectControlDto mapToDto(ProjectControl pc) {
        long evidenceCount = evidenceRepository.countByProjectControlIdAndEvidenceStatus(
                pc.getId(), EvidenceStatus.SUBMITTED);
        List<Evidence> drafts = evidenceRepository.findByProjectControlIdAndEvidenceStatusOrderByUploadedAtDesc(
                pc.getId(), EvidenceStatus.DRAFT);
        Evidence draft = drafts.isEmpty() ? null : drafts.get(0);
        Control organizationControl = controlRepository
                .findByControlCodesAndOrganizationIdWithAssociations(
                        List.of(pc.getControlLibrary().getCode()), pc.getOrganization().getId())
                .stream()
                .findFirst()
                .orElse(null);
        return mapToDto(pc, evidenceCount, draft, drafts.size(), organizationControl);
    }

    public List<ProjectControlDto> mapToDtos(List<ProjectControl> controls) {
        if (controls.isEmpty()) {
            return List.of();
        }

        List<Long> controlIds = controls.stream().map(ProjectControl::getId).toList();
        Map<Long, Long> evidenceCounts = new HashMap<>();
        for (Object[] count : evidenceRepository.countByProjectControlIdsAndEvidenceStatus(
                controlIds, EvidenceStatus.SUBMITTED)) {
            evidenceCounts.put(((Number) count[0]).longValue(), ((Number) count[1]).longValue());
        }

        Map<Long, Evidence> drafts = new HashMap<>();
        Map<Long, Long> draftCounts = new HashMap<>();
        for (Evidence draft : evidenceRepository.findByProjectControlIdInAndEvidenceStatusOrderByUploadedAtDesc(
                controlIds, EvidenceStatus.DRAFT)) {
            drafts.putIfAbsent(draft.getProjectControl().getId(), draft);
            draftCounts.merge(draft.getProjectControl().getId(), 1L, Long::sum);
        }

        Map<Long, List<String>> codesByOrg = new HashMap<>();
        for (ProjectControl control : controls) {
            codesByOrg.computeIfAbsent(control.getOrganization().getId(), ignored -> new ArrayList<>())
                    .add(control.getControlLibrary().getCode());
        }
        Map<String, Control> organizationControls = new HashMap<>();
        for (Map.Entry<Long, List<String>> entry : codesByOrg.entrySet()) {
            List<String> distinctCodes = entry.getValue().stream().distinct().toList();
            for (Control orgControl : controlRepository.findByControlCodesAndOrganizationIdWithAssociations(
                    distinctCodes, entry.getKey())) {
                organizationControls.putIfAbsent(
                        orgControlKey(entry.getKey(), orgControl.getControlCode()), orgControl);
            }
        }

        return controls.stream()
                .map(control -> mapToDto(
                        control,
                        evidenceCounts.getOrDefault(control.getId(), 0L),
                        drafts.get(control.getId()),
                        draftCounts.getOrDefault(control.getId(), 0L),
                        organizationControls.get(orgControlKey(
                                control.getOrganization().getId(),
                                control.getControlLibrary().getCode()))))
                .toList();
    }

    private String orgControlKey(Long organizationId, String controlCode) {
        return organizationId + ":" + controlCode;
    }

    private ProjectControlDto mapToDto(
            ProjectControl pc,
            long evidenceCount,
            Evidence draft,
            long draftCount,
            Control organizationControl
    ) {
        return ProjectControlDto.builder()
                .id(pc.getId())
                .projectId(pc.getProject().getId())
                .projectName(pc.getProject().getName())
                .organizationId(pc.getOrganization().getId())
                .controlLibraryId(pc.getControlLibrary().getId())
                .controlCode(pc.getControlLibrary().getCode())
                .controlName(organizationControl != null
                        ? organizationControl.getControlStatement()
                        : pc.getControlLibrary().getName())
                .framework(pc.getControlLibrary().getFramework())
                .category(organizationControl != null
                        && organizationControl.getControlFamilies() != null
                        ? organizationControl.getControlFamilies().getName()
                        : pc.getControlLibrary().getCategory())
                .controlDescription(organizationControl != null
                        && organizationControl.getControlDefinition() != null
                        ? organizationControl.getControlDefinition()
                        : pc.getControlLibrary().getDescription())
                .policyId(pc.getPolicy() != null ? pc.getPolicy().getPolicyId() : null)
                .policyName(pc.getPolicy() != null ? pc.getPolicy().getName() : null)
                .currentStatus(pc.getCurrentStatus())
                .isDisabled(pc.getIsDisabled())
                .disableReason(pc.getDisableReason())
                .dueDate(pc.getDueDate())
                .priority(pc.getPriority())
                .assignedDeptId(pc.getAssignedDept() != null ? pc.getAssignedDept().getId() : null)
                .assignedDeptName(pc.getAssignedDept() != null ? pc.getAssignedDept().getName() : null)
                .assignedUserId(pc.getAssignedUser() != null ? pc.getAssignedUser().getUserId() : null)
                .assignedUserName(pc.getAssignedUser() != null ? pc.getAssignedUser().getFullName() : null)
                .evidenceCount(evidenceCount)
                // Uncomment if ProjectControlDto includes these fields on your merged branch:
                // .draftEvidenceId(draft != null ? draft.getId() : null)
                // .draftEvidenceFileName(draft != null ? draft.getFileName() : null)
                // .draftEvidenceCount(draftCount)
                .createdAt(pc.getCreatedAt())
                .updatedAt(pc.getUpdatedAt())
                .build();
    }
}
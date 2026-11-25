package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.workflow.CollectorAssignRequest;
import com.nucleusteq.isms.dto.workflow.EvidenceSubmitRequest;
import com.nucleusteq.isms.dto.workflow.StatusTransitionRequest;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import com.nucleusteq.isms.security.AuthorizationContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkflowFsmServiceTest {

    @Mock private ProjectControlRepository projectControlRepository;
    @Mock private CollectorAssignmentRepository collectorAssignmentRepository;
    @Mock private EvidenceRepository evidenceRepository;
    @Mock private StatusHistoryRepository statusHistoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorizationService authorizationService;
    @Mock private ProjectControlHelper helper;

    @InjectMocks
    private WorkflowFsmService workflowService;

    private Organization org;
    private Department dept;
    private User deptHead;
    private User collector;
    private User auditor;
    private ProjectControl control;

    @BeforeEach
    void setUp() {
        org = Organization.builder().id(1L).name("Acme").build();
        dept = Department.builder().id(5L).name("IT").build();
        deptHead = User.builder().userId(10L).firstName("Dept").lastName("Head").organization(org).isActive(true).build();
        collector = User.builder().userId(20L).firstName("Jane").lastName("Collector").organization(org).isActive(true).build();
        auditor = User.builder().userId(30L).firstName("Ext").lastName("Auditor").organization(org).isActive(true).build();

        control = ProjectControl.builder()
                .id(50L)
                .organization(org)
                .assignedDept(dept)
                .currentStatus(ProjectControlStatus.ALLOCATED_DEPT.name())
                .isDisabled(false)
                .build();
    }

    @Test
    void assignCollector_happyPath_transitionsToAllocatedCollector() {
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());
        when(userRepository.findById(20L)).thenReturn(Optional.of(collector));
        when(helper.loadCurrentUser()).thenReturn(deptHead);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).currentStatus("ALLOCATED_COLLECTOR").build());

        CollectorAssignRequest req = CollectorAssignRequest.builder().collectorUserId(20L).build();
        ProjectControlDto res = workflowService.assignCollector(10L, 50L, req);

        assertThat(res.getCurrentStatus()).isEqualTo("ALLOCATED_COLLECTOR");
        assertThat(control.getAssignedUser()).isEqualTo(collector);
        verify(collectorAssignmentRepository).save(any(CollectorAssignment.class));
        verify(helper).recordStatusHistory(eq(control), eq("ALLOCATED_DEPT"), eq("ALLOCATED_COLLECTOR"), eq(deptHead), anyString());
    }

    @Test
    void submitEvidence_happyPath_savesEvidenceAndTransitionsToSubmitted() {
        control.setCurrentStatus(ProjectControlStatus.SELF_REVIEW.name());
        control.setAssignedUser(collector);

        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).currentStatus("SUBMITTED").build());

        EvidenceSubmitRequest req = EvidenceSubmitRequest.builder()
                .fileUrl("https://storage.example.com/policy.pdf")
                .fileName("policy.pdf")
                .description("Approved security policy PDF")
                .build();

        ProjectControlDto res = workflowService.submitEvidence(10L, 50L, req);

        assertThat(res.getCurrentStatus()).isEqualTo("SUBMITTED");
        verify(evidenceRepository).save(any(Evidence.class));
        verify(helper).recordStatusHistory(eq(control), eq("SELF_REVIEW"), eq("SUBMITTED"), eq(collector), anyString());
    }

    @Test
    void submitEvidence_byUnassignedCollector_throwsAccessDenied() {
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        control.setAssignedUser(collector); // userId 20

        User otherCollector = User.builder().userId(99L).build();
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(otherCollector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(99L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());

        EvidenceSubmitRequest req = EvidenceSubmitRequest.builder()
                .fileUrl("https://example.com/a.pdf").fileName("a.pdf").description("Some evidence").build();

        assertThatThrownBy(() -> workflowService.submitEvidence(10L, 50L, req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("assigned to you");
    }

    @Test
    void deptReviewReject_withoutComment_throwsIllegalArgument() {
        control.setCurrentStatus(ProjectControlStatus.SUBMITTED.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());
        when(helper.loadCurrentUser()).thenReturn(deptHead);

        StatusTransitionRequest req = StatusTransitionRequest.builder().comment("   ").build();

        assertThatThrownBy(() -> workflowService.deptReviewReject(10L, 50L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("comment explaining the reason is required");
    }

    @Test
    void externalReviewAccept_happyPath_finalizesControl() {
        control.setCurrentStatus(ProjectControlStatus.INTERNAL_ACCEPTED.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(auditor);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).currentStatus("FINALIZED").build());

        ProjectControlDto res = workflowService.externalReviewAccept(10L, 50L,
                StatusTransitionRequest.builder().comment("Verified compliant").build());

        assertThat(res.getCurrentStatus()).isEqualTo("FINALIZED");
        verify(helper).recordStatusHistory(control, "INTERNAL_ACCEPTED", "FINALIZED", auditor, "Verified compliant");
    }

    @Test
    void invalidStateTransition_throwsIllegalArgument() {
        control.setCurrentStatus(ProjectControlStatus.ALLOCATED_DEPT.name()); // cannot jump straight to FINALIZED
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(auditor);

        assertThatThrownBy(() -> workflowService.externalReviewAccept(10L, 50L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid state transition");
    }
}

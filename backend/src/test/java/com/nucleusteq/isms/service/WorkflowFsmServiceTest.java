package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.workflow.CollectorAssignRequest;
import com.nucleusteq.isms.dto.workflow.EvidenceSubmitRequest;
import com.nucleusteq.isms.dto.workflow.StatusTransitionRequest;
import com.nucleusteq.isms.enums.EvidenceStatus;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.enums.WorkflowQueueStage;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkflowFsmServiceTest {

    @Mock private ProjectControlRepository projectControlRepository;
    @Mock private CollectorAssignmentRepository collectorAssignmentRepository;
    @Mock private EvidenceRepository evidenceRepository;
    @Mock private ControlRepository controlRepository;
    @Mock private ControlEvidenceRepository controlEvidenceRepository;
    @Mock private StatusHistoryRepository statusHistoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserRoleMappingRepository userRoleMappingRepository;
    @Mock private OrganizationDepartmentRepository organizationDepartmentRepository;
    @Mock private AuthorizationService authorizationService;
    @Mock private ProjectControlHelper helper;
    @Mock private FileStorageService fileStorageService;
    @Mock private AuditService auditService;
    @Mock private EmailService emailService;

    @InjectMocks
    private WorkflowFsmService workflowService;

    private Organization org;
    private Department dept;
    private User deptHead;
    private User collector;
    private User auditor;
    private Project project;
    private ControlsLibrary controlLibrary;
    private ProjectControl control;
    private Control sourceControl;
    private ControlEvidence evidencePoint;

    @BeforeEach
    void setUp() {
        org = Organization.builder().id(1L).name("Acme").build();
        dept = Department.builder().id(5L).name("IT").build();
        deptHead = User.builder().userId(10L).firstName("Dept").lastName("Head")
                .email("dept-head@example.com").organization(org).isActive(true).build();
        collector = User.builder().userId(20L).firstName("Jane").lastName("Collector")
                .email("collector@example.com").organization(org).isActive(true).build();
        auditor = User.builder().userId(30L).firstName("Ext").lastName("Auditor").organization(org).isActive(true).build();
        project = Project.builder().id(100L).name("Acme SOC 2").organization(org).build();
        controlLibrary = ControlsLibrary.builder().id(70L).code("CC6.1").name("Logical Access").build();
        sourceControl = new Control();
        sourceControl.setControlId(71L);
        sourceControl.setControlCode("CC6.1");
        evidencePoint = new ControlEvidence();
        evidencePoint.setId(90L);
        evidencePoint.setControl(sourceControl);
        evidencePoint.setType(ControlEvidence.EvidenceType.PRIMARY);
        evidencePoint.setDescription("Security policy documentation");

        control = ProjectControl.builder()
                .id(50L)
                .project(project)
                .controlLibrary(controlLibrary)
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
        when(userRoleMappingRepository.findByUser_UserIdAndOrganization_Id(20L, 1L))
                .thenReturn(List.of(roleMapping("EVIDENCE_COLLECTOR", dept)));
        when(helper.loadCurrentUser()).thenReturn(deptHead);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(collectorAssignmentRepository
                .findFirstByProjectControlIdOrderByAssignedAtDescIdDesc(50L))
                .thenReturn(Optional.empty());
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).currentStatus("ALLOCATED_COLLECTOR").build());

        CollectorAssignRequest req = CollectorAssignRequest.builder().collectorUserId(20L).build();
        ProjectControlDto res = workflowService.assignCollector(10L, 50L, req);

        assertThat(res.getCurrentStatus()).isEqualTo("ALLOCATED_COLLECTOR");
        assertThat(control.getAssignedUser()).isEqualTo(collector);
        verify(collectorAssignmentRepository).save(any(CollectorAssignment.class));
        verify(helper).recordStatusHistory(eq(control), eq("ALLOCATED_DEPT"), eq("ALLOCATED_COLLECTOR"), eq(deptHead), anyString());
    }

    @Test
    void assignCollector_updatesExistingAssignmentInsteadOfInsertingDuplicate() {
        User previousCollector = User.builder()
                .userId(21L)
                .firstName("Previous")
                .lastName("Collector")
                .organization(org)
                .isActive(true)
                .build();
        CollectorAssignment existingAssignment = CollectorAssignment.builder()
                .id(100L)
                .projectControl(control)
                .user(previousCollector)
                .assignedBy(deptHead)
                .build();
        control.setCurrentStatus(ProjectControlStatus.ALLOCATED_COLLECTOR.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());
        when(userRepository.findById(20L)).thenReturn(Optional.of(collector));
        when(userRoleMappingRepository.findByUser_UserIdAndOrganization_Id(20L, 1L))
                .thenReturn(List.of(roleMapping("EVIDENCE_COLLECTOR", dept)));
        when(helper.loadCurrentUser()).thenReturn(deptHead);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(collectorAssignmentRepository
                .findFirstByProjectControlIdOrderByAssignedAtDescIdDesc(50L))
                .thenReturn(Optional.of(existingAssignment));
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder()
                .id(50L)
                .currentStatus("ALLOCATED_COLLECTOR")
                .build());

        workflowService.assignCollector(10L, 50L,
                CollectorAssignRequest.builder().collectorUserId(20L).build());

        verify(collectorAssignmentRepository).save(existingAssignment);
        assertThat(existingAssignment.getUser()).isEqualTo(collector);
        assertThat(existingAssignment.getAssignedBy()).isEqualTo(deptHead);
        verify(helper).recordStatusHistory(
                eq(control),
                eq("ALLOCATED_COLLECTOR"),
                eq("ALLOCATED_COLLECTOR"),
                eq(deptHead),
                anyString());
    }

    @Test
    void submitEvidence_happyPath_savesEvidenceAndTransitionsToSubmitted() {
        control.setCurrentStatus(ProjectControlStatus.SELF_REVIEW.name());
        control.setAssignedUser(collector);
        Evidence draft = Evidence.builder()
                .id(45L)
                .projectControl(control)
                .evidencePoint(evidencePoint)
                .organization(org)
                .uploadedBy(collector)
                .fileUrl("50/0/sample.pdf")
                .fileName("sample.pdf")
                .description("Approved security policy PDF")
                .evidenceStatus(EvidenceStatus.DRAFT)
                .build();

        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(collector);
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatus(
                50L, EvidenceStatus.DRAFT)).thenReturn(List.of(draft));
        when(evidenceRepository.save(any(Evidence.class))).thenAnswer(inv -> inv.getArgument(0));
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(projectControlRepository.findActiveControlsByProjectAndDepartment(100L, 5L))
                .thenReturn(List.of(control));
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).currentStatus("SUBMITTED").build());
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(5L, 1L))
                .thenReturn(Optional.of(OrganizationDepartment.builder()
                        .organization(org).department(dept).headUser(deptHead).build()));

        EvidenceSubmitRequest req = EvidenceSubmitRequest.builder().build();

        TransactionSynchronizationManager.initSynchronization();
        ProjectControlDto res;
        try {
            res = workflowService.submitEvidence(10L, 50L, req);
            verify(emailService, never()).sendEvidenceSubmittedEmail(
                    anyString(), anyString(), anyString(), anyString(), anyList());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(synchronization -> synchronization.afterCommit());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertThat(res.getCurrentStatus()).isEqualTo("SUBMITTED");
        verify(evidenceRepository).save(any(Evidence.class));
        verify(helper).recordStatusHistory(eq(control), eq("SELF_REVIEW"), eq("SUBMITTED"), eq(collector), anyString());
        verify(emailService).sendEvidenceSubmittedEmail(
                "dept-head@example.com",
                "Dept",
                "Acme SOC 2",
                "IT",
                List.of("CC6.1 - Logical Access (Collector: Jane Collector)")
        );
    }

    @Test
    void submitEvidence_requiresPrimaryDraftWhenOnlySupplementaryEvidenceExists() {
        control.setCurrentStatus(ProjectControlStatus.SELF_REVIEW.name());
        control.setAssignedUser(collector);
        ControlEvidence supplementaryPoint = new ControlEvidence();
        supplementaryPoint.setType(ControlEvidence.EvidenceType.SUPPLEMENTARY);
        Evidence draft = Evidence.builder()
                .id(45L)
                .projectControl(control)
                .evidencePoint(supplementaryPoint)
                .evidenceStatus(EvidenceStatus.DRAFT)
                .build();
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(collector);
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatus(50L, EvidenceStatus.DRAFT))
                .thenReturn(List.of(draft));
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());

        assertThatThrownBy(() -> workflowService.submitEvidence(10L, 50L, EvidenceSubmitRequest.builder().build()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Primary evidence is required");
        verify(evidenceRepository, never()).save(any(Evidence.class));
    }

    @Test
    void submitEvidence_notifiesDepartmentHeadOnceAllDepartmentControlsAreSubmitted() {
        control.setCurrentStatus(ProjectControlStatus.SELF_REVIEW.name());
        control.setAssignedUser(collector);
        ProjectControl secondControl = ProjectControl.builder()
                .id(51L)
                .project(project)
                .controlLibrary(controlLibrary)
                .organization(org)
                .assignedDept(dept)
                .assignedUser(collector)
                .currentStatus(ProjectControlStatus.ALLOCATED_COLLECTOR.name())
                .isDisabled(false)
                .build();
        Evidence firstDraft = Evidence.builder()
                .id(45L).projectControl(control).evidencePoint(evidencePoint).organization(org).uploadedBy(collector)
                .fileUrl("50/0/first.pdf").fileName("first.pdf").evidenceStatus(EvidenceStatus.DRAFT).build();
        Evidence secondDraft = Evidence.builder()
                .id(46L).projectControl(secondControl).evidencePoint(evidencePoint).organization(org).uploadedBy(collector)
                .fileUrl("51/0/second.pdf").fileName("second.pdf").evidenceStatus(EvidenceStatus.DRAFT).build();

        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadControlAndValidateAccess(10L, 51L)).thenReturn(secondControl);
        when(helper.loadCurrentUser()).thenReturn(collector);
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatus(50L, EvidenceStatus.DRAFT))
                .thenReturn(List.of(firstDraft));
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatus(51L, EvidenceStatus.DRAFT))
                .thenReturn(List.of(secondDraft));
        when(evidenceRepository.save(any(Evidence.class))).thenAnswer(inv -> inv.getArgument(0));
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(any(ProjectControl.class))).thenAnswer(inv -> {
            ProjectControl item = inv.getArgument(0);
            return ProjectControlDto.builder().id(item.getId()).currentStatus(item.getCurrentStatus()).build();
        });
        when(projectControlRepository.findActiveControlsByProjectAndDepartment(100L, 5L))
                .thenReturn(List.of(control, secondControl));
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(5L, 1L))
                .thenReturn(Optional.of(OrganizationDepartment.builder()
                        .organization(org).department(dept).headUser(deptHead).build()));

        workflowService.submitEvidence(10L, 50L, EvidenceSubmitRequest.builder().build());

        verify(emailService, never()).sendEvidenceSubmittedEmail(
                anyString(), anyString(), anyString(), anyString(), anyList());

        secondControl.setCurrentStatus(ProjectControlStatus.SELF_REVIEW.name());
        workflowService.submitEvidence(10L, 51L, EvidenceSubmitRequest.builder().build());

        verify(emailService, times(1)).sendEvidenceSubmittedEmail(
                "dept-head@example.com",
                "Dept",
                "Acme SOC 2",
                "IT",
                List.of(
                        "CC6.1 - Logical Access (Collector: Jane Collector)",
                        "CC6.1 - Logical Access (Collector: Jane Collector)"
                )
        );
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

        EvidenceSubmitRequest req = EvidenceSubmitRequest.builder().build();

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
    void deptReviewReject_keepsControlRejectedUntilCollectorStartsRework() {
        control.setCurrentStatus(ProjectControlStatus.SUBMITTED.name());
        control.setAssignedUser(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());
        stubTransition(deptHead);

        workflowService.deptReviewReject(10L, 50L,
                StatusTransitionRequest.builder().comment("Please attach the approved policy version").build());

        assertThat(control.getCurrentStatus()).isEqualTo("INTERNAL_REJECTED");
        verify(helper).recordStatusHistory(
                control, "SUBMITTED", "INTERNAL_REJECTED", deptHead, "Please attach the approved policy version");

        control.setCurrentStatus(ProjectControlStatus.INTERNAL_REJECTED.name());
        control.setAssignedUser(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
                50L, EvidenceStatus.DRAFT)).thenReturn(List.of(Evidence.builder()
                .projectControl(control).evidencePoint(evidencePoint).evidenceStatus(EvidenceStatus.DRAFT).build()));
        stubTransition(collector);

        workflowService.startProgress(10L, 50L, null);

        assertThat(control.getCurrentStatus()).isEqualTo("IN_PROGRESS");
        verify(helper).recordStatusHistory(
                control,
                "INTERNAL_REJECTED",
                "IN_PROGRESS",
                collector,
                "Collector started rework after internal rejection");
    }

    @Test
    void deptReviewReject_notifiesAssignedCollectorAfterCommitWithReason() {
        control.setCurrentStatus(ProjectControlStatus.SUBMITTED.name());
        control.setAssignedUser(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());
        stubTransition(deptHead);

        TransactionSynchronizationManager.initSynchronization();
        try {
            workflowService.deptReviewReject(10L, 50L,
                    StatusTransitionRequest.builder()
                            .comment("Please attach the approved policy version")
                            .build());

            verify(emailService, never()).sendEvidenceRejectedEmail(
                    anyString(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), anyString());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(synchronization -> synchronization.afterCommit());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        verify(emailService).sendEvidenceRejectedEmail(
                "collector@example.com",
                "Jane",
                "Acme SOC 2",
                "IT",
                "CC6.1",
                "Logical Access",
                "Dept Head",
                "Please attach the approved policy version"
        );
    }

    @Test
    void orgReviewReject_setsInternalRejected() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.ORG_REVIEW.name());
        stubTransition(deptHead);

        workflowService.orgReviewReject(10L, 50L,
                StatusTransitionRequest.builder().comment("Evidence does not cover the full review period").build());

        assertThat(control.getCurrentStatus()).isEqualTo("INTERNAL_REJECTED");
        verify(helper).recordStatusHistory(
                control,
                "ORG_REVIEW",
                "INTERNAL_REJECTED",
                deptHead,
                "Evidence does not cover the full review period");
    }

    @Test
    void moveToSelfReview_requiresUploadedDraft() {
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(deptHead);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).build());
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
                50L, EvidenceStatus.DRAFT)).thenReturn(List.of());

        assertThatThrownBy(() -> workflowService.moveToSelfReview(10L, 50L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Primary evidence is required");
        verify(projectControlRepository, never()).save(any(ProjectControl.class));
    }

    @Test
    void moveToSelfReview_withDraftMovesToSelfReview() {
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        control.setAssignedUser(collector);
        stubTransition(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
                50L, EvidenceStatus.DRAFT)).thenReturn(List.of(Evidence.builder()
                .id(45L).projectControl(control).evidencePoint(evidencePoint)
                .evidenceStatus(EvidenceStatus.DRAFT).build()));

        ProjectControlDto result = workflowService.moveToSelfReview(10L, 50L, null);

        assertThat(result.getCurrentStatus()).isEqualTo("SELF_REVIEW");
        verify(helper).recordStatusHistory(
                control, "IN_PROGRESS", "SELF_REVIEW", collector, "Moved to collector self-review");
    }

    @Test
    void moveToSelfReview_requiresPrimaryDraftEvenWhenSupplementaryEvidenceExists() {
        ControlEvidence supplementaryPoint = new ControlEvidence();
        supplementaryPoint.setType(ControlEvidence.EvidenceType.SUPPLEMENTARY);
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        control.setAssignedUser(collector);
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());
        when(evidenceRepository.findByProjectControlIdAndEvidenceStatusOrderByEvidencePoint_SortOrderAscUploadedAtDesc(
                50L, EvidenceStatus.DRAFT)).thenReturn(List.of(Evidence.builder()
                .projectControl(control).evidencePoint(supplementaryPoint).evidenceStatus(EvidenceStatus.DRAFT).build()));

        assertThatThrownBy(() -> workflowService.moveToSelfReview(10L, 50L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Primary evidence is required");
        verify(projectControlRepository, never()).save(any(ProjectControl.class));
    }

    @Test
    void submitEvidence_fromInternalRejected_requiresExplicitReworkStart() {
        control.setCurrentStatus(ProjectControlStatus.INTERNAL_REJECTED.name());
        control.setAssignedUser(collector);
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());

        EvidenceSubmitRequest req = EvidenceSubmitRequest.builder().build();

        assertThatThrownBy(() -> workflowService.submitEvidence(10L, 50L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only be confirmed from SELF_REVIEW");
        verify(evidenceRepository, never()).save(any(Evidence.class));
    }

    @Test
    void startProgress_fromInternalRejected_requiresAssignedEvidenceCollector() {
        control.setCurrentStatus(ProjectControlStatus.INTERNAL_REJECTED.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(deptHead);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());

        assertThatThrownBy(() -> workflowService.startProgress(10L, 50L, null))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only the assigned evidence collector");
        verify(projectControlRepository, never()).save(any(ProjectControl.class));
    }

    @Test
    void externalReviewAccept_happyPath_finalizesControl() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.EXTERNAL_REVIEW.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(auditor);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).currentStatus("FINALIZED").build());

        ProjectControlDto res = workflowService.externalReviewAccept(10L, 50L,
                StatusTransitionRequest.builder().comment("Verified compliant").build());

        assertThat(res.getCurrentStatus()).isEqualTo("FINALIZED");
        assertThat(control.getCurrentStatus()).isEqualTo("FINALIZED");
        verify(helper).recordStatusHistory(control, "EXTERNAL_REVIEW", "EXTERNAL_ACCEPTED", auditor, "Verified compliant");
        verify(helper).recordStatusHistory(control, "EXTERNAL_ACCEPTED", "FINALIZED", auditor,
                "Finalized and locked after external acceptance");
    }

    @Test
    void externalReviewAccept_beforeExternalReviewStarted_isRejected() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.INTERNAL_ACCEPTED.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(auditor);

        assertThatThrownBy(() -> workflowService.externalReviewAccept(10L, 50L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("INTERNAL_ACCEPTED to EXTERNAL_ACCEPTED");
    }

    @Test
    void startExternalReview_movesInternalAcceptedToExternalReview() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.INTERNAL_ACCEPTED.name());
        stubTransition(auditor);

        workflowService.startExternalReview(10L, 50L, null);

        assertThat(control.getCurrentStatus()).isEqualTo("EXTERNAL_REVIEW");
        verify(helper).recordStatusHistory(control, "INTERNAL_ACCEPTED", "EXTERNAL_REVIEW", auditor,
                "External review started");
    }

    @Test
    void externalReviewGap_returnsControlToDeptReview() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.EXTERNAL_REVIEW.name());
        stubTransition(auditor);

        workflowService.externalReviewGap(10L, 50L, StatusTransitionRequest.builder().comment("Log retention gap").build());

        assertThat(control.getCurrentStatus()).isEqualTo("DEPT_REVIEW");
    }

    @Test
    void deptReviewAccept_sendsControlToOrgReviewAndNotifiesCollectorAfterCommit() {
        control.setCurrentStatus(ProjectControlStatus.SUBMITTED.name());
        control.setAssignedUser(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());
        stubTransition(deptHead);
        when(projectControlRepository.findActiveDepartmentAssignedControlsByProjectId(100L))
                .thenReturn(List.of(control));

        TransactionSynchronizationManager.initSynchronization();
        try {
            workflowService.deptReviewAccept(10L, 50L, null);

            assertThat(control.getCurrentStatus()).isEqualTo("ORG_REVIEW");
            verify(emailService, never()).sendEvidenceAcceptedEmail(
                    anyString(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), anyBoolean());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(synchronization -> synchronization.afterCommit());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        verify(emailService).sendEvidenceAcceptedEmail(
                "collector@example.com",
                "Jane",
                "Acme SOC 2",
                "IT",
                "CC6.1",
                "Logical Access",
                "Dept Head",
                true
        );
    }

    @Test
    void deptReviewAccept_waitsForEveryAssignedDepartmentBeforeReleasingOrgReview() {
        Department secondDepartment = Department.builder().id(6L).name("Finance").build();
        ProjectControl secondControl = ProjectControl.builder()
                .id(51L)
                .project(project)
                .controlLibrary(controlLibrary)
                .organization(org)
                .assignedDept(secondDepartment)
                .assignedUser(collector)
                .currentStatus(ProjectControlStatus.SUBMITTED.name())
                .isDisabled(false)
                .build();
        control.setCurrentStatus(ProjectControlStatus.SUBMITTED.name());
        control.setAssignedUser(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD))
                        .departmentIds(Set.of(5L, 6L)).build());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadControlAndValidateAccess(10L, 51L)).thenReturn(secondControl);
        when(helper.loadCurrentUser()).thenReturn(deptHead);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(any(ProjectControl.class))).thenAnswer(inv -> {
            ProjectControl item = inv.getArgument(0);
            return ProjectControlDto.builder().id(item.getId()).currentStatus(item.getCurrentStatus()).build();
        });
        User orgAdmin = User.builder().userId(40L).firstName("Alex").lastName("Admin")
                .email("org-admin@example.com").organization(org).isActive(true).build();
        Role orgAdminRole = new Role();
        orgAdminRole.setName(UserRoleType.ORG_ADMIN.name());
        when(userRoleMappingRepository.findByOrganization_IdAndRole_Name(1L, UserRoleType.ORG_ADMIN.name()))
                .thenReturn(List.of(UserRoleMapping.builder()
                        .user(orgAdmin)
                        .role(orgAdminRole)
                        .organization(org)
                        .build()));
        when(projectControlRepository.findActiveDepartmentAssignedControlsByProjectId(100L))
                .thenReturn(List.of(control, secondControl));

        workflowService.deptReviewAccept(10L, 50L, null);

        assertThat(control.getCurrentStatus()).isEqualTo("DEPT_ACCEPTED");
        assertThat(secondControl.getCurrentStatus()).isEqualTo("SUBMITTED");
        assertThat(project.getDepartmentReviewComplete()).isFalse();
        verify(emailService, never()).sendDepartmentReviewCompleteEmail(
                anyString(), anyString(), anyString(), anyInt(), anyInt());

        workflowService.deptReviewAccept(10L, 51L, null);

        assertThat(project.getDepartmentReviewComplete()).isTrue();
        assertThat(control.getCurrentStatus()).isEqualTo("ORG_REVIEW");
        assertThat(secondControl.getCurrentStatus()).isEqualTo("ORG_REVIEW");
        verify(emailService).sendDepartmentReviewCompleteEmail(
                "org-admin@example.com", "Alex", "Acme SOC 2", 2, 2);
    }

    @Test
    void orgReviewAccept_movesToInternalAccepted() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.ORG_REVIEW.name());
        stubTransition(deptHead);

        workflowService.orgReviewAccept(10L, 50L, null);

        assertThat(control.getCurrentStatus()).isEqualTo("INTERNAL_ACCEPTED");
    }

    @Test
    void orgReviewAccept_isBlockedUntilAllDepartmentsCompleteReview() {
        control.setCurrentStatus(ProjectControlStatus.ORG_REVIEW.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);

        assertThatThrownBy(() -> workflowService.orgReviewAccept(10L, 50L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("every department with assigned controls");
    }

    @Test
    void orgReviewReject_withoutComment_throwsIllegalArgument() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.ORG_REVIEW.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(deptHead);

        assertThatThrownBy(() -> workflowService.orgReviewReject(10L, 50L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("comment explaining the reason is required");
    }

    @Test
    void assignCollector_withoutDepartment_isRejected() {
        control.setAssignedDept(null);
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(1L).roles(Set.of(UserRoleType.ORG_ADMIN)).build());

        assertThatThrownBy(() -> workflowService.assignCollector(10L, 50L,
                CollectorAssignRequest.builder().collectorUserId(20L).build()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("department before assigning a collector");
    }

    @Test
    void assignCollector_userWithoutCollectorRoleInDepartment_isRejected() {
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(1L).roles(Set.of(UserRoleType.ORG_ADMIN)).build());
        when(userRepository.findById(20L)).thenReturn(Optional.of(collector));
        Department otherDept = Department.builder().id(9L).name("HR").build();
        when(userRoleMappingRepository.findByUser_UserIdAndOrganization_Id(20L, 1L))
                .thenReturn(List.of(roleMapping("EVIDENCE_COLLECTOR", otherDept), roleMapping("DEPT_HEAD", dept)));

        assertThatThrownBy(() -> workflowService.assignCollector(10L, 50L,
                CollectorAssignRequest.builder().collectorUserId(20L).build()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("EVIDENCE_COLLECTOR role in department 'IT'");
    }

    @Test
    void getQueue_deptHeadSeesOnlyOwnDepartments() {
        when(authorizationService.getCurrentContext()).thenReturn(AuthorizationContext.builder()
                .userId(10L).organizationId(1L).roles(Set.of(UserRoleType.DEPT_HEAD)).departmentIds(Set.of(5L)).build());
        when(projectControlRepository.findQueueForDepartments(eq(1L), any(), eq(Set.of(5L)))).thenReturn(List.of(control));
        when(helper.mapToDtos(List.of(control))).thenReturn(List.of(ProjectControlDto.builder().id(50L).build()));

        assertThat(workflowService.getQueue(WorkflowQueueStage.DEPT_REVIEW, null)).hasSize(1);
        verify(projectControlRepository, never()).findQueue(any(), any());
    }

    @Test
    void getQueue_orgAdminSeesWholeOrganizationAndSkipsControlsWithoutDepartment() {
        ProjectControl noDept = ProjectControl.builder().id(51L).organization(org)
                .currentStatus("ALLOCATED_DEPT").isDisabled(false).build();
        when(authorizationService.getCurrentContext()).thenReturn(AuthorizationContext.builder()
                .userId(1L).organizationId(1L).roles(Set.of(UserRoleType.ORG_ADMIN)).build());
        when(projectControlRepository.findQueue(eq(1L), any())).thenReturn(List.of(control, noDept));
        when(helper.mapToDtos(List.of(control))).thenReturn(List.of(ProjectControlDto.builder().id(50L).build()));

        assertThat(workflowService.getQueue(WorkflowQueueStage.ASSIGNMENT, null)).hasSize(1);
    }

    @Test
    void getQueue_collectorCannotOpenReviewQueue() {
        when(authorizationService.getCurrentContext()).thenReturn(AuthorizationContext.builder()
                .userId(20L).organizationId(1L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());

        assertThatThrownBy(() -> workflowService.getQueue(WorkflowQueueStage.DEPT_REVIEW, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getQueue_portalAdminMustPassOrganization() {
        when(authorizationService.getCurrentContext()).thenReturn(AuthorizationContext.builder()
                .userId(99L).roles(Set.of(UserRoleType.PORTAL_ADMIN)).build());

        assertThatThrownBy(() -> workflowService.getQueue(WorkflowQueueStage.ORG_REVIEW, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("organizationId is required");
    }

    @Test
    void uploadEvidence_supportedImageAndPdfTypesAreStoredAsDrafts() throws Exception {
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        stubUploadAccess();
        List<Evidence> savedDrafts = new ArrayList<>();
        when(evidenceRepository.save(any(Evidence.class))).thenAnswer(inv -> {
            Evidence saved = inv.getArgument(0);
            saved.setId(80L);
            savedDrafts.add(saved);
            return saved;
        });

        for (String[] type : List.of(
                new String[]{"pdf", "application/pdf"},
                new String[]{"jpg", "image/jpeg"},
                new String[]{"jpeg", "image/jpeg"},
                new String[]{"png", "image/png"})) {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "backup-policy." + type[0], type[1], new byte[1024]);
            when(fileStorageService.saveEvidenceFile(file, 50L, 0L))
                    .thenReturn("50/0/uuid_backup-policy." + type[0]);

            var result = workflowService.uploadEvidenceFile(
                    10L, 50L, 90L, file, "Evidence description for audit");

            assertThat(result.getEvidenceId()).isEqualTo(80L);
            assertThat(result.getFileName()).isEqualTo("backup-policy." + type[0]);
        }
        assertThat(savedDrafts).hasSize(4).allSatisfy(saved -> {
            assertThat(saved.getEvidenceStatus()).isEqualTo(EvidenceStatus.DRAFT);
            assertThat(saved.getEvidencePoint()).isEqualTo(evidencePoint);
            assertThat(saved.getDescription()).isEqualTo("Evidence description for audit");
        });
        assertThat(control.getCurrentStatus()).isEqualTo("IN_PROGRESS"); // upload alone does not transition
    }

    @Test
    void uploadEvidence_unsupportedFileTypeIsRejected() {
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        stubUploadAccess();
        MockMultipartFile text = new MockMultipartFile("file", "evidence.txt", "text/plain", new byte[10]);

        assertThatThrownBy(() -> workflowService.uploadEvidenceFile(
                10L, 50L, 90L, text, "Evidence description"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PDF, JPG, and PNG");
    }

    @Test
    void uploadEvidence_over5Mb_returns413() {
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        stubUploadAccess();
        MockMultipartFile big = new MockMultipartFile("file", "big.pdf", "application/pdf",
                new byte[(int) WorkflowFsmService.MAX_EVIDENCE_BYTES + 1]);

        assertThatThrownBy(() -> workflowService.uploadEvidenceFile(
                10L, 50L, 90L, big, "Evidence description"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("5MB");
    }

    @Test
    void uploadEvidence_whileAssignedCollector_canSaveDraftBeforeProgressStarts() throws Exception {
        control.setCurrentStatus(ProjectControlStatus.ALLOCATED_COLLECTOR.name());
        stubUploadAccess();
        MockMultipartFile pdf = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[10]);
        when(fileStorageService.saveEvidenceFile(pdf, 50L, 0L)).thenReturn("50/0/a.pdf");
        when(evidenceRepository.save(any(Evidence.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = workflowService.uploadEvidenceFile(10L, 50L, 90L, pdf, "Evidence description");

        assertThat(result.getEvidencePointId()).isEqualTo(90L);
        assertThat(control.getCurrentStatus()).isEqualTo(ProjectControlStatus.ALLOCATED_COLLECTOR.name());
    }

    @Test
    void uploadEvidence_duringSelfReviewCanAddMoreDraftFiles() throws Exception {
        control.setCurrentStatus(ProjectControlStatus.SELF_REVIEW.name());
        stubUploadAccess();
        MockMultipartFile pdf = new MockMultipartFile("file", "additional.pdf", "application/pdf", new byte[10]);
        when(fileStorageService.saveEvidenceFile(pdf, 50L, 0L)).thenReturn("50/0/additional.pdf");
        when(evidenceRepository.save(any(Evidence.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = workflowService.uploadEvidenceFile(10L, 50L, 90L, pdf, "Additional evidence for audit");

        assertThat(result.getEvidencePointId()).isEqualTo(90L);
        assertThat(control.getCurrentStatus()).isEqualTo(ProjectControlStatus.SELF_REVIEW.name());
    }

    @Test
    void uploadEvidence_afterRejection_savesDraftUntilReworkStarts() throws Exception {
        control.setCurrentStatus(ProjectControlStatus.INTERNAL_REJECTED.name());
        stubUploadAccess();
        MockMultipartFile pdf = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[10]);
        when(fileStorageService.saveEvidenceFile(pdf, 50L, 0L)).thenReturn("50/0/a.pdf");
        when(evidenceRepository.save(any(Evidence.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = workflowService.uploadEvidenceFile(10L, 50L, 90L, pdf, "Evidence description");

        assertThat(result.getEvidencePointId()).isEqualTo(90L);
        assertThat(control.getCurrentStatus()).isEqualTo(ProjectControlStatus.INTERNAL_REJECTED.name());
    }

    @Test
    void downloadEvidence_fromAnotherControl_isNotFound() {
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(deptHead);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(10L).roles(Set.of(UserRoleType.DEPT_HEAD)).build());
        ProjectControl other = ProjectControl.builder().id(77L).build();
        when(evidenceRepository.findById(9L)).thenReturn(Optional.of(Evidence.builder().id(9L).projectControl(other).build()));

        assertThatThrownBy(() -> workflowService.loadEvidenceForDownload(10L, 50L, 9L))
                .isInstanceOf(com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException.class);
    }

    @Test
    void getControlEvidence_unassignedCollectorIsDenied() {
        control.setAssignedUser(collector);
        User otherCollector = User.builder().userId(99L).build();
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(otherCollector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(99L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());

        assertThatThrownBy(() -> workflowService.getControlEvidence(10L, 50L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("assigned to you");

        verify(evidenceRepository, never()).findByProjectControlIdAndEvidenceStatusOrderByUploadedAtDesc(
                50L, EvidenceStatus.SUBMITTED);
    }

    private void stubUploadAccess() {
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        control.setAssignedUser(collector);
        when(helper.loadCurrentUser()).thenReturn(collector);
        when(authorizationService.getCurrentContext()).thenReturn(
                AuthorizationContext.builder().userId(20L).roles(Set.of(UserRoleType.EVIDENCE_COLLECTOR)).build());
        when(controlRepository.findByControlCode("CC6.1")).thenReturn(Optional.of(sourceControl));
        when(controlEvidenceRepository.findById(90L)).thenReturn(Optional.of(evidencePoint));
    }

    private void stubTransition(User actor) {
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(actor);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(control)).thenAnswer(inv -> ProjectControlDto.builder()
                .id(50L).currentStatus(control.getCurrentStatus()).build());
    }

    private UserRoleMapping roleMapping(String roleName, Department department) {
        Role role = new Role();
        role.setName(roleName);
        UserRoleMapping mapping = new UserRoleMapping();
        mapping.setRole(role);
        mapping.setDepartment(department);
        return mapping;
    }

    @Test
    void invalidStateTransition_throwsIllegalArgument() {
        project.setDepartmentReviewComplete(true);
        control.setCurrentStatus(ProjectControlStatus.ALLOCATED_DEPT.name()); // cannot jump straight to FINALIZED
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(auditor);

        assertThatThrownBy(() -> workflowService.externalReviewAccept(10L, 50L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid state transition");
    }
}

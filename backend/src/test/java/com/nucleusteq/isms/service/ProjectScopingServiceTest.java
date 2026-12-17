package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.BulkDepartmentAssignRequest;
import com.nucleusteq.isms.dto.scoping.ControlScopingRequest;
import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.scoping.SupplementalControlRequest;
import com.nucleusteq.isms.enums.ProjectControlStatus;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectScopingServiceTest {

    @Mock private ProjectControlRepository projectControlRepository;
    @Mock private ControlsLibraryRepository controlsLibraryRepository;
    @Mock private OrganizationDepartmentRepository organizationDepartmentRepository;
    @Mock private ControlAssignmentRepository controlAssignmentRepository;
    @Mock private StatusHistoryRepository statusHistoryRepository;
    @Mock private AuthorizationService authorizationService;
    @Mock private ProjectControlHelper helper;
    @Mock private OrganizationCatalogScopeService catalogScope;
    @Mock private AuditService auditService;

    @InjectMocks
    private ProjectScopingService scopingService;

    private Organization org;
    private Project project;
    private User actor;
    private ControlsLibrary controlLib;
    private ProjectControl control;
    private Department dept;

    @BeforeEach
    void setUp() {
        org = Organization.builder().id(1L).name("Acme").build();
        project = Project.builder().id(10L).organization(org).name("SOC2").build();
        actor = User.builder().userId(100L).firstName("Org").lastName("Admin").build();
        controlLib = ControlsLibrary.builder().id(200L).code("CC1.1").name("Integrity").framework("SOC2").build();
        dept = Department.builder().id(5L).name("IT Security").build();
        control = ProjectControl.builder()
                .id(50L)
                .project(project)
                .organization(org)
                .controlLibrary(controlLib)
                .currentStatus(ProjectControlStatus.ALLOCATED_DEPT.name())
                .isDisabled(false)
                .build();
    }

    @Test
    void disableControl_happyPath_setsDisabledAndLogsHistory() {
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(actor);
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(any(ProjectControl.class))).thenReturn(
                ProjectControlDto.builder().id(50L).isDisabled(true).currentStatus("DISABLED").build());

        ControlScopingRequest req = ControlScopingRequest.builder()
                .reason("Physical security not applicable for fully remote org")
                .build();

        ProjectControlDto result = scopingService.disableControl(10L, 50L, req);

        assertThat(result.getIsDisabled()).isTrue();
        assertThat(control.getCurrentStatus()).isEqualTo("DISABLED");
        assertThat(control.getDisableReason()).isEqualTo("Physical security not applicable for fully remote org");
        verify(helper).recordStatusHistory(control, "ALLOCATED_DEPT", "DISABLED", actor,
                "Physical security not applicable for fully remote org");
    }

    @Test
    void disableControl_alreadyDisabled_isIdempotent() {
        control.setIsDisabled(true);
        control.setCurrentStatus(ProjectControlStatus.DISABLED.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).isDisabled(true).build());

        ControlScopingRequest req = ControlScopingRequest.builder().reason("Duplicate disable attempt").build();

        assertThat(scopingService.disableControl(10L, 50L, req).getIsDisabled()).isTrue();
        verify(projectControlRepository, never()).save(any());
        verify(helper, never()).recordStatusHistory(any(), any(), any(), any(), any());
    }

    @Test
    void disableControl_afterWorkStarted_isRejected() {
        control.setCurrentStatus(ProjectControlStatus.IN_PROGRESS.name());
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);

        ControlScopingRequest req = ControlScopingRequest.builder().reason("Not applicable to us").build();

        assertThatThrownBy(() -> scopingService.disableControl(10L, 50L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already in workflow");
    }

    @Test
    void enableControl_notDisabled_isIdempotent() {
        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).isDisabled(false).build());

        assertThat(scopingService.enableControl(10L, 50L, null).getIsDisabled()).isFalse();
        verify(projectControlRepository, never()).save(any());
    }

    @Test
    void enableControl_restoresPreviousStatusFromHistory() {
        control.setIsDisabled(true);
        control.setCurrentStatus("DISABLED");
        control.setDisableReason("Out of scope");

        StatusHistory prev = StatusHistory.builder()
                .fromStatus("IN_PROGRESS")
                .toStatus("DISABLED")
                .build();

        when(helper.loadControlAndValidateAccess(10L, 50L)).thenReturn(control);
        when(helper.loadCurrentUser()).thenReturn(actor);
        when(statusHistoryRepository.findByProjectControlIdOrderByChangedAtDesc(50L)).thenReturn(List.of(prev));
        when(projectControlRepository.save(any(ProjectControl.class))).thenAnswer(inv -> inv.getArgument(0));
        when(helper.mapToDto(any(ProjectControl.class))).thenReturn(
                ProjectControlDto.builder().id(50L).isDisabled(false).currentStatus("IN_PROGRESS").build());

        ProjectControlDto result = scopingService.enableControl(10L, 50L, "Re-scoped for Q4");

        assertThat(result.getIsDisabled()).isFalse();
        assertThat(control.getCurrentStatus()).isEqualTo("IN_PROGRESS");
        assertThat(control.getDisableReason()).isNull();
        verify(helper).recordStatusHistory(control, "DISABLED", "IN_PROGRESS", actor, "Re-scoped for Q4");
    }

    @Test
    void addSupplementalControl_duplicateInProject_throwsDuplicateResource() {
        when(helper.loadProjectAndValidateAccess(10L)).thenReturn(project);
        when(controlsLibraryRepository.findById(200L)).thenReturn(Optional.of(controlLib));
        when(catalogScope.canUseLibraryControl(controlLib)).thenReturn(true);
        when(projectControlRepository.existsByProjectIdAndControlLibraryId(10L, 200L)).thenReturn(true);

        SupplementalControlRequest req = SupplementalControlRequest.builder().controlLibraryId(200L).build();

        assertThatThrownBy(() -> scopingService.addSupplementalControl(10L, req))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already present");
    }

    @Test
    void bulkAssignDepartment_happyPath_assignsDeptAndLogsHistory() {
        OrganizationDepartment orgDept = OrganizationDepartment.builder()
                .organization(org).department(dept).isActive(true).build();

        when(helper.loadProjectAndValidateAccess(10L)).thenReturn(project);
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(5L, 1L))
                .thenReturn(Optional.of(orgDept));
        when(helper.loadCurrentUser()).thenReturn(actor);
        when(projectControlRepository.findByIdInAndProjectId(List.of(50L), 10L)).thenReturn(List.of(control));
        when(helper.mapToDto(control)).thenReturn(ProjectControlDto.builder().id(50L).assignedDeptId(5L).build());

        BulkDepartmentAssignRequest req = BulkDepartmentAssignRequest.builder()
                .projectControlIds(List.of(50L))
                .departmentId(5L)
                .build();

        List<ProjectControlDto> res = scopingService.bulkAssignDepartment(10L, req);

        assertThat(res).hasSize(1);
        assertThat(control.getAssignedDept()).isEqualTo(dept);
        verify(controlAssignmentRepository).saveAll(anyList());
        verify(helper).recordStatusHistory(control, "ALLOCATED_DEPT", "ALLOCATED_DEPT", actor,
                "Assigned to department: IT Security");
    }

    @Test
    void getProjectControls_rejectsEvidenceCollectorRole() {
        doThrow(new AccessDeniedException("Your role does not have access to this resource"))
                .when(authorizationService).validateAnyRole(any(UserRoleType[].class));

        assertThatThrownBy(() -> scopingService.getProjectControls(10L, true, null, null, 0, 50))
                .isInstanceOf(AccessDeniedException.class);

        verify(helper, never()).loadProjectAndValidateAccess(anyLong());
    }
}

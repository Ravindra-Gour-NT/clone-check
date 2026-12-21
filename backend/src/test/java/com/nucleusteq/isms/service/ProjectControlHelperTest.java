package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.enums.EvidenceStatus;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.ProjectControl;
import com.nucleusteq.isms.repository.EvidenceRepository;
import com.nucleusteq.isms.repository.ControlRepository;
import com.nucleusteq.isms.repository.ProjectControlRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.StatusHistoryRepository;
import com.nucleusteq.isms.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectControlHelperTest {

    @Mock private ProjectRepository projectRepository;
    @Mock private ProjectControlRepository projectControlRepository;
    @Mock private StatusHistoryRepository statusHistoryRepository;
    @Mock private EvidenceRepository evidenceRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorizationService authorizationService;
    @Mock private ControlRepository controlRepository;

    @InjectMocks
    private ProjectControlHelper helper;

    @Test
    void mapToDtosCountsEvidenceForAllControlsInOneQuery() {
        Organization organization = Organization.builder().id(1L).name("Acme").build();
        Project project = Project.builder().id(10L).organization(organization).name("SOC2").build();
        ProjectControl first = control(50L, project, organization, 200L, "CC1.1");
        ProjectControl second = control(51L, project, organization, 201L, "CC1.2");
        when(evidenceRepository.countByProjectControlIdsAndEvidenceStatus(
                List.of(50L, 51L), EvidenceStatus.SUBMITTED))
                .thenReturn(List.<Object[]>of(
                        new Object[]{50L, 3L},
                        new Object[]{51L, 1L}));
        when(evidenceRepository.findByProjectControlIdInAndEvidenceStatusOrderByUploadedAtDesc(
                List.of(50L, 51L), EvidenceStatus.DRAFT))
                .thenReturn(List.of(
                        Evidence.builder().id(501L).projectControl(first).fileName("latest.pdf").build(),
                        Evidence.builder().id(500L).projectControl(first).fileName("older.pdf").build(),
                        Evidence.builder().id(510L).projectControl(second).fileName("second.pdf").build()));

        List<ProjectControlDto> results = helper.mapToDtos(List.of(first, second));

        assertThat(results).extracting(ProjectControlDto::getEvidenceCount)
                .containsExactly(3L, 1L);
        assertThat(results).extracting(ProjectControlDto::getDraftEvidenceCount)
                .containsExactly(2L, 1L);
        assertThat(results).extracting(ProjectControlDto::getDraftEvidenceId)
                .containsExactly(501L, 510L);
        assertThat(results).extracting(ProjectControlDto::getDraftEvidenceFileName)
                .containsExactly("latest.pdf", "second.pdf");
        verify(evidenceRepository).countByProjectControlIdsAndEvidenceStatus(
                List.of(50L, 51L), EvidenceStatus.SUBMITTED);
        verify(evidenceRepository).findByProjectControlIdInAndEvidenceStatusOrderByUploadedAtDesc(
                List.of(50L, 51L), EvidenceStatus.DRAFT);
        verify(evidenceRepository, never()).countByProjectControlIdAndEvidenceStatus(
                anyLong(), any(EvidenceStatus.class));
    }

    @Test
    void mapToDtosForEmptyPageDoesNotQueryEvidence() {
        assertThat(helper.mapToDtos(List.of())).isEmpty();
        verifyNoInteractions(evidenceRepository);
    }

    @Test
    void projectControlDtoUsesOrganizationSpecificControlStatement() {
        Organization organization = Organization.builder().id(1L).name("Acme").build();
        Project project = Project.builder().id(10L).organization(organization).name("SOC2").build();
        ProjectControl projectControl = control(50L, project, organization, 200L, "CC1.1");
        Control override = new Control();
        override.setControlCode("CC1.1");
        override.setControlStatement("Acme-specific statement");
        when(evidenceRepository.countByProjectControlIds(List.of(50L)))
                .thenReturn(List.of());
        when(controlRepository.findByControlCodesAndOrganizationIdWithAssociations(
                List.of("CC1.1"), 1L))
                .thenReturn(List.of(override));

        List<ProjectControlDto> results = helper.mapToDtos(List.of(projectControl));

        assertThat(results).extracting(ProjectControlDto::getControlName)
                .containsExactly("Acme-specific statement");
    }

    private ProjectControl control(
            Long id,
            Project project,
            Organization organization,
            Long libraryId,
            String code
    ) {
        ControlsLibrary library = ControlsLibrary.builder()
                .id(libraryId)
                .code(code)
                .name("Control " + code)
                .build();
        return ProjectControl.builder()
                .id(id)
                .project(project)
                .organization(organization)
                .controlLibrary(library)
                .build();
    }
}

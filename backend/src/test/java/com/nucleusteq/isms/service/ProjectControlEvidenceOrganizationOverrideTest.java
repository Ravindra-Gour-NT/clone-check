package com.nucleusteq.isms.service;

import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectControlEvidenceOrganizationOverrideTest {

    @Mock private AuthorizationService authorizationService;
    @Mock private OrganizationCatalogScopeService catalogScope;
    @Mock private ProjectControlRepository projectControlRepository;
    @Mock private ProjectControlEvidenceFileRepository projectEvidenceFileRepository;
    @Mock private ControlRepository controlRepository;
    @Mock private ControlEvidenceRepository controlEvidenceRepository;
    @Mock private UserRepository userRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private AuditService auditService;

    @InjectMocks
    private ProjectControlEvidenceService evidenceService;

    @Test
    void organizationOverrideKeepsExistingProjectEvidenceFileMappingsVisible() {
        Organization organization = Organization.builder().id(7L).name("Acme").build();
        Project project = Project.builder().id(30L).organization(organization)
                .name("Acme SOC 2").status("ACTIVE").build();
        ControlsLibrary library = ControlsLibrary.builder().id(40L).code("CC1.1").build();
        ProjectControl projectControl = ProjectControl.builder()
                .id(50L)
                .project(project)
                .organization(organization)
                .controlLibrary(library)
                .build();
        Control override = new Control();
        override.setControlId(60L);
        override.setControlCode("CC1.1");
        override.setOrganization(organization);
        Control original = new Control();
        original.setControlId(61L);
        ControlEvidence originalPoint = evidencePoint(70L, original, null);
        ControlEvidence overridePoint = evidencePoint(80L, override, originalPoint);
        ProjectControlEvidenceFile attachment = new ProjectControlEvidenceFile();
        attachment.setId(90L);
        attachment.setFileName("existing-evidence.pdf");
        when(projectControlRepository.findByIdAndProjectId(50L, 30L))
                .thenReturn(Optional.of(projectControl));
        when(controlRepository.findByControlCodeAndOrganization_Id("CC1.1", 7L))
                .thenReturn(Optional.of(override));
        when(controlEvidenceRepository
                .findByControlControlIdOrderByTypeAscSortOrderAsc(60L))
                .thenReturn(List.of(overridePoint));
        when(projectEvidenceFileRepository
                .findByProjectControlIdAndControlEvidenceIdInOrderByCreatedAtDesc(
                        50L, List.of(80L, 70L)))
                .thenReturn(List.of(attachment));

        var result = evidenceService.getEvidencePoints(30L, 50L);

        assertEquals(80L, result.get(0).getId());
        assertEquals("existing-evidence.pdf", result.get(0).getAttachments().get(0).getFileName());
        verify(controlRepository, never())
                .findByControlCodeAndOrganizationIsNull("CC1.1");
    }

    private ControlEvidence evidencePoint(
            Long id, Control control, ControlEvidence sourceEvidence
    ) {
        ControlEvidence evidence = new ControlEvidence();
        evidence.setId(id);
        evidence.setControl(control);
        evidence.setSourceEvidence(sourceEvidence);
        evidence.setType(ControlEvidence.EvidenceType.PRIMARY);
        evidence.setDescription("Evidence");
        evidence.setSortOrder(0);
        return evidence;
    }
}

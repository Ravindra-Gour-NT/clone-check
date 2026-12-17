package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ControlServiceOrganizationOverrideTest {

    @Mock private ControlRepository controlRepository;
    @Mock private UserRepository userRepository;
    @Mock private PolicyRepository policyRepository;
    @Mock private TrustServicesCriteriaRepository trustServicesCriteriaRepository;
    @Mock private ControlFamiliesRepository controlFamiliesRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private ControlEvidenceRepository controlEvidenceRepository;
    @Mock private EvidenceFileRepository evidenceFileRepository;
    @Mock private ProjectControlEvidenceFileRepository projectControlEvidenceFileRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private ControlsLibraryService controlsLibraryService;
    @Mock private AuditService auditService;
    @Mock private OrganizationCatalogScopeService catalogScope;

    @InjectMocks
    private ControlService controlService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updatingAssignedOriginalCreatesAnOrganizationCopy() {
        Organization organization = Organization.builder().id(7L).name("Acme").build();
        User editor = User.builder().userId(20L).organization(organization).build();
        Control original = control(100L, "CC1.1", "Portal statement", null, null);
        when(controlRepository.findById(100L)).thenReturn(Optional.of(original));
        when(catalogScope.isOrganizationAdmin()).thenReturn(true);
        when(catalogScope.isPortalAdmin()).thenReturn(false);
        when(catalogScope.canCreateOrganizationCopy(original)).thenReturn(true);
        when(catalogScope.currentOrganizationId()).thenReturn(7L);
        when(controlRepository.findBySourceControl_ControlIdAndOrganization_Id(100L, 7L))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("org@example.com")).thenReturn(Optional.of(editor));
        when(controlRepository.save(any(Control.class))).thenAnswer(invocation -> {
            Control saved = invocation.getArgument(0);
            if (saved.getControlId() == null) {
                saved.setControlId(200L);
            }
            return saved;
        });
        when(controlEvidenceRepository
                .findByControlControlIdOrderByTypeAscSortOrderAsc(any()))
                .thenReturn(List.of());
        authenticateAs("org@example.com");

        ControlUpdateRequest request = new ControlUpdateRequest();
        request.setControlStatement("Acme statement");
        request.setReasonForChange("Organization-specific customization");

        var updated = controlService.updateControl(100L, request);

        assertEquals(200L, updated.getId());
        assertEquals("Portal statement", original.getControlStatement());
        verify(controlRepository, times(2)).save(any(Control.class));
        verify(controlsLibraryService).syncFromControl(argThat(
                control -> control.getSourceControl() == original));
    }

    @Test
    void updatingOriginalAgainReusesTheOrganizationsExistingCopy() {
        Organization organization = Organization.builder().id(7L).name("Acme").build();
        User editor = User.builder().userId(20L).organization(organization).build();
        Control original = control(100L, "CC1.1", "Portal statement", null, null);
        Control copy = control(200L, "CC1.1", "Previous copy", organization, original);
        when(controlRepository.findById(100L)).thenReturn(Optional.of(original));
        when(catalogScope.isOrganizationAdmin()).thenReturn(true);
        when(catalogScope.isPortalAdmin()).thenReturn(false);
        when(catalogScope.canCreateOrganizationCopy(original)).thenReturn(true);
        when(catalogScope.currentOrganizationId()).thenReturn(7L);
        when(controlRepository.findBySourceControl_ControlIdAndOrganization_Id(100L, 7L))
                .thenReturn(Optional.of(copy));
        when(userRepository.findByEmail("org@example.com")).thenReturn(Optional.of(editor));
        when(controlRepository.save(any(Control.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(controlEvidenceRepository
                .findByControlControlIdOrderByTypeAscSortOrderAsc(any()))
                .thenReturn(List.of());
        authenticateAs("org@example.com");

        ControlUpdateRequest request = new ControlUpdateRequest();
        request.setControlStatement("Updated copy");
        request.setReasonForChange("Second organization-specific edit");

        var updated = controlService.updateControl(100L, request);

        assertEquals(200L, updated.getId());
        assertEquals("Updated copy", copy.getControlStatement());
        assertEquals("Portal statement", original.getControlStatement());
        verify(controlRepository, times(1)).save(copy);
        verify(controlsLibraryService).syncFromControl(copy);
    }

    @Test
    void deletingOrganizationControlRetainsItsEvidenceMappings() {
        Organization organization = Organization.builder().id(7L).name("Acme").build();
        User editor = User.builder().userId(20L).organization(organization).build();
        Control copy = control(200L, "CC1.1", "Acme statement", organization, null);
        when(controlRepository.findById(200L)).thenReturn(Optional.of(copy));
        when(userRepository.findByEmail("org@example.com")).thenReturn(Optional.of(editor));
        authenticateAs("org@example.com");

        controlService.deleteControl(200L, null);

        assertTrue(copy.getIsDeleted());
        verify(controlRepository).save(copy);
        verify(controlRepository, never()).delete(copy);
    }

    private Control control(
            Long id, String code, String statement, Organization organization, Control source
    ) {
        Control control = new Control();
        control.setControlId(id);
        control.setControlCode(code);
        control.setControlStatement(statement);
        control.setOrganization(organization);
        control.setSourceControl(source);
        control.setIsActive(true);
        control.setStatus(Control.ControlStatus.NOT_STARTED);
        return control;
    }

    private void authenticateAs(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, "password"));
    }
}

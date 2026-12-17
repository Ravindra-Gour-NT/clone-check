package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectResponse;
import com.nucleusteq.isms.dto.project.ProjectUpdateRequest;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectAllocationServiceTest {

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private ProjectTemplateRepository projectTemplateRepository;
    @Mock
    private TemplateControlRepository templateControlRepository;
    @Mock
    private ProjectControlRepository projectControlRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private ProjectAllocationService allocationService;

    private Organization activeOrg;
    private ProjectTemplate activeTemplate;
    private User portalAdmin;
    private ControlsLibrary control1;
    private ControlsLibrary control2;

    @BeforeEach
    void setUp() {
        activeOrg = Organization.builder()
                .id(1L)
                .name("Acme Corp")
                .status(Status.ACTIVE)
                .build();

        activeTemplate = ProjectTemplate.builder()
                .id(10L)
                .name("ISO 27001")
                .framework("ISO27001")
                .version("2022")
                .isActive(true)
                .build();

        portalAdmin = User.builder()
                .userId(100L)
                .firstName("Portal")
                .lastName("Admin")
                .email("admin@portal.com")
                .build();

        control1 = ControlsLibrary.builder().id(101L).code("A.5.1").name("Policies").framework("ISO27001").build();
        control2 = ControlsLibrary.builder().id(102L).code("A.5.2").name("Roles").framework("ISO27001").build();
    }

    @Test
    void allotProject_happyPath_deepClonesControls() {
        ProjectAllotRequest req = ProjectAllotRequest.builder()
                .templateId(10L)
                .name("  ISO 27001 Audit 2026  ")
                .description("Annual audit")
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(activeOrg));
        when(projectTemplateRepository.findById(10L)).thenReturn(Optional.of(activeTemplate));
        when(projectRepository.existsByOrganizationIdAndName(1L, "ISO 27001 Audit 2026")).thenReturn(false);
        when(authorizationService.getCurrentUserId()).thenReturn(100L);
        when(userRepository.findById(100L)).thenReturn(Optional.of(portalAdmin));

        Project savedProject = Project.builder()
                .id(50L)
                .organization(activeOrg)
                .template(activeTemplate)
                .name("ISO 27001 Audit 2026")
                .description("Annual audit")
                .status("ACTIVE")
                .createdBy(portalAdmin)
                .build();
        when(projectRepository.save(any(Project.class))).thenReturn(savedProject);

        TemplateControl tc1 = TemplateControl.builder().id(1L).template(activeTemplate).controlLibrary(control1).build();
        TemplateControl tc2 = TemplateControl.builder().id(2L).template(activeTemplate).controlLibrary(control2).build();
        when(templateControlRepository.findByTemplateId(10L)).thenReturn(List.of(tc1, tc2));

        ProjectResponse response = allocationService.allotProject(1L, req);

        verify(authorizationService).validateRole(UserRoleType.PORTAL_ADMIN);
        verify(authorizationService).validateOrganizationAccess(1L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ProjectControl>> captor = ArgumentCaptor.forClass(List.class);
        verify(projectControlRepository).saveAll(captor.capture());

        List<ProjectControl> cloned = captor.getValue();
        assertThat(cloned).hasSize(2);
        assertThat(cloned).allSatisfy(pc -> {
            assertThat(pc.getCurrentStatus()).isEqualTo("ALLOCATED_DEPT");
            assertThat(pc.getIsDisabled()).isFalse();
            assertThat(pc.getOrganization()).isEqualTo(activeOrg);
            assertThat(pc.getProject()).isEqualTo(savedProject);
        });

        assertThat(response.getId()).isEqualTo(50L);
        assertThat(response.getTotalControls()).isEqualTo(2);
        assertThat(response.getActiveControls()).isEqualTo(2);
        assertThat(response.getDisabledControls()).isEqualTo(0);
        assertThat(response.getTemplateId()).isEqualTo(10L);
    }

    @Test
    void allotProject_inactiveOrg_throwsIllegalArgument() {
        activeOrg.setStatus(Status.INACTIVE);
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(activeOrg));

        ProjectAllotRequest req = ProjectAllotRequest.builder().templateId(10L).name("Audit").build();

        assertThatThrownBy(() -> allocationService.allotProject(1L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not ACTIVE");

        verify(projectRepository, never()).save(any());
    }

    @Test
    void allotProject_inactiveTemplate_throwsIllegalArgument() {
        activeTemplate.setIsActive(false);
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(activeOrg));
        when(projectTemplateRepository.findById(10L)).thenReturn(Optional.of(activeTemplate));

        ProjectAllotRequest req = ProjectAllotRequest.builder().templateId(10L).name("Audit").build();

        assertThatThrownBy(() -> allocationService.allotProject(1L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("inactive template");

        verify(projectRepository, never()).save(any());
    }

    @Test
    void allotProject_duplicateName_throwsDuplicateResource() {
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(activeOrg));
        when(projectTemplateRepository.findById(10L)).thenReturn(Optional.of(activeTemplate));
        when(projectRepository.existsByOrganizationIdAndName(1L, "Existing Audit")).thenReturn(true);

        ProjectAllotRequest req = ProjectAllotRequest.builder().templateId(10L).name("Existing Audit").build();

        assertThatThrownBy(() -> allocationService.allotProject(1L, req))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void allotProject_templateWithZeroControls_createsProjectGracefully() {
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(activeOrg));
        when(projectTemplateRepository.findById(10L)).thenReturn(Optional.of(activeTemplate));
        when(projectRepository.existsByOrganizationIdAndName(1L, "Empty Audit")).thenReturn(false);
        when(authorizationService.getCurrentUserId()).thenReturn(100L);
        when(userRepository.findById(100L)).thenReturn(Optional.of(portalAdmin));

        Project saved = Project.builder().id(51L).organization(activeOrg).template(activeTemplate)
                .name("Empty Audit").status("ACTIVE").createdBy(portalAdmin).build();
        when(projectRepository.save(any(Project.class))).thenReturn(saved);
        when(templateControlRepository.findByTemplateId(10L)).thenReturn(Collections.emptyList());

        ProjectAllotRequest req = ProjectAllotRequest.builder().templateId(10L).name("Empty Audit").build();
        ProjectResponse response = allocationService.allotProject(1L, req);

        assertThat(response.getTotalControls()).isEqualTo(0);
    }

    @Test
    void createCustomProject_happyPath_createsTemplateFreeProject() {
        CustomProjectCreateRequest req = CustomProjectCreateRequest.builder()
                .name("GDPR Program")
                .description("EU privacy")
                .targetFramework("gdpr")
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(activeOrg));
        when(projectRepository.existsByOrganizationIdAndName(1L, "GDPR Program")).thenReturn(false);
        when(authorizationService.getCurrentUserId()).thenReturn(100L);
        when(userRepository.findById(100L)).thenReturn(Optional.of(portalAdmin));

        Project saved = Project.builder()
                .id(60L)
                .organization(activeOrg)
                .template(null)
                .name("GDPR Program")
                .description("EU privacy")
                .targetFramework("GDPR")
                .status("ACTIVE")
                .createdBy(portalAdmin)
                .build();
        when(projectRepository.save(any(Project.class))).thenReturn(saved);

        ProjectResponse response = allocationService.createCustomProject(1L, req);

        assertThat(response.getTemplateId()).isNull();
        assertThat(response.getTemplateName()).isNull();
        assertThat(response.getTargetFramework()).isEqualTo("GDPR");
        assertThat(response.getTotalControls()).isEqualTo(0);
    }

    @Test
    void getProjectById_wrongOrg_throwsResourceNotFound() {
        Organization otherOrg = Organization.builder().id(2L).name("Other Corp").build();
        Project projectInOrg2 = Project.builder().id(70L).organization(otherOrg).build();

        when(projectRepository.findById(70L)).thenReturn(Optional.of(projectInOrg2));

        assertThatThrownBy(() -> allocationService.getProjectById(1L, 70L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("70");
    }

    @Test
    void updateProject_happyPath_updatesFields() {
        Project existing = Project.builder()
                .id(80L)
                .organization(activeOrg)
                .name("Old Name")
                .status("ACTIVE")
                .createdBy(portalAdmin)
                .build();

        when(projectRepository.findById(80L)).thenReturn(Optional.of(existing));
        when(projectRepository.existsByOrganizationIdAndName(1L, "New Name")).thenReturn(false);
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));
        when(projectControlRepository.countByProjectId(80L)).thenReturn(5L);
        when(projectControlRepository.countByProjectIdAndIsDisabled(80L, true)).thenReturn(1L);

        ProjectUpdateRequest req = ProjectUpdateRequest.builder()
                .name("New Name")
                .description("Updated desc")
                .status("INACTIVE")
                .build();

        ProjectResponse response = allocationService.updateProject(1L, 80L, req);

        assertThat(response.getName()).isEqualTo("New Name");
        assertThat(response.getStatus()).isEqualTo("INACTIVE");
        assertThat(response.getTotalControls()).isEqualTo(5);
        assertThat(response.getActiveControls()).isEqualTo(4);
        assertThat(response.getDisabledControls()).isEqualTo(1);
    }

    @Test
    void updateProject_normalizesLegacyStatusToInactive() {
        Project existing = Project.builder()
                .id(81L)
                .organization(activeOrg)
                .name("Legacy Project")
                .status("ARCHIVED")
                .createdBy(portalAdmin)
                .build();
        when(projectRepository.findById(81L)).thenReturn(Optional.of(existing));
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectUpdateRequest request = ProjectUpdateRequest.builder()
                .name("Legacy Project")
                .build();

        ProjectResponse response = allocationService.updateProject(1L, 81L, request);

        assertThat(existing.getStatus()).isEqualTo("INACTIVE");
        assertThat(response.getStatus()).isEqualTo("INACTIVE");
    }

    @Test
    void archiveProject_setsStatusInactive() {
        Project existing = Project.builder()
                .id(90L)
                .organization(activeOrg)
                .name("To Archive")
                .status("ACTIVE")
                .build();

        when(projectRepository.findById(90L)).thenReturn(Optional.of(existing));

        allocationService.archiveProject(1L, 90L);

        verify(authorizationService).validateRole(UserRoleType.PORTAL_ADMIN);
        assertThat(existing.getStatus()).isEqualTo("INACTIVE");
        verify(projectRepository).save(existing);
    }
}

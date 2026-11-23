package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectSummaryResponse;
import com.nucleusteq.isms.enums.PlanType;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectAllocationServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectTemplateRepository templateRepository;

    @Mock
    private TemplateControlRepository templateControlRepository;

    @Mock
    private ProjectControlRepository projectControlRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ProjectAllocationService allocationService;

    private Organization testOrg;
    private ProjectTemplate testTemplate;
    private User testUser;
    private ControlsLibrary control1;

    @BeforeEach
    void setUp() {
        testOrg = Organization.builder()
                .id(1L)
                .name("Acme Corp")
                .planType(PlanType.ENTERPRISE)
                .build();

        testTemplate = ProjectTemplate.builder()
                .id(10L)
                .name("SOC 2 Baseline")
                .framework("SOC2")
                .isActive(true)
                .build();

        testUser = User.builder()
                .userId(100L)
                .email("admin@isms.com")
                .build();

        control1 = ControlsLibrary.builder()
                .id(501L)
                .code("AC-1")
                .name("Access Control Policy")
                .framework("SOC2")
                .build();
    }

    @Test
    @DisplayName("allotProject - Success: Clones controls into project_controls")
    void allotProject_Success_ClonesControls() {
        ProjectAllotRequest request = ProjectAllotRequest.builder()
                .templateId(10L)
                .projectName("Acme SOC2 2026")
                .description("Annual cycle")
                .build();

        TemplateControl tc = TemplateControl.builder()
                .id(1L)
                .template(testTemplate)
                .controlLibrary(control1)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(testOrg));
        when(templateRepository.findById(10L)).thenReturn(Optional.of(testTemplate));
        when(projectRepository.existsByOrganizationIdAndName(1L, "Acme SOC2 2026")).thenReturn(false);
        when(userRepository.findByEmail("admin@isms.com")).thenReturn(Optional.of(testUser));

        Project savedProject = Project.builder()
                .id(200L)
                .organization(testOrg)
                .template(testTemplate)
                .name("Acme SOC2 2026")
                .targetFramework("SOC2")
                .status("ACTIVE")
                .projectControls(new ArrayList<>())
                .build();

        when(projectRepository.save(any(Project.class))).thenReturn(savedProject);
        when(templateControlRepository.findByTemplate(testTemplate)).thenReturn(List.of(tc));
        when(projectControlRepository.countByProjectId(200L)).thenReturn(1L);
        when(projectControlRepository.countByProjectIdAndIsDisabled(200L, true)).thenReturn(0L);

        ProjectSummaryResponse response = allocationService.allotProjectToOrganization(1L, request, "admin@isms.com");

        assertNotNull(response);
        assertEquals(200L, response.getId());
        assertEquals("Acme SOC2 2026", response.getName());
        assertEquals("Acme SOC2 2026", response.getTitle());
        assertEquals("SOC2", response.getFramework());
        assertEquals("SOC2", response.getTargetFramework());
        assertEquals(1L, response.getTotalControls());

        verify(projectControlRepository).save(any(ProjectControl.class));
    }

    @Test
    @DisplayName("allotProject - Fails when organization does not exist")
    void allotProject_ThrowsNotFound_WhenOrgNotFound() {
        ProjectAllotRequest request = ProjectAllotRequest.builder()
                .templateId(10L)
                .projectName("Acme Project")
                .build();

        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                allocationService.allotProjectToOrganization(999L, request, "admin@isms.com"));

        verify(projectRepository, never()).save(any());
    }

    @Test
    @DisplayName("allotProject - Fails when template does not exist")
    void allotProject_ThrowsNotFound_WhenTemplateNotFound() {
        ProjectAllotRequest request = ProjectAllotRequest.builder()
                .templateId(999L)
                .projectName("Acme Project")
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(testOrg));
        when(templateRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                allocationService.allotProjectToOrganization(1L, request, "admin@isms.com"));
    }

    @Test
    @DisplayName("allotProject - Fails when template is inactive")
    void allotProject_ThrowsIllegalArgument_WhenTemplateInactive() {
        testTemplate.setIsActive(false);

        ProjectAllotRequest request = ProjectAllotRequest.builder()
                .templateId(10L)
                .projectName("Acme Project")
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(testOrg));
        when(templateRepository.findById(10L)).thenReturn(Optional.of(testTemplate));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                allocationService.allotProjectToOrganization(1L, request, "admin@isms.com"));

        assertTrue(ex.getMessage().contains("Cannot allot an inactive template"));
    }

    @Test
    @DisplayName("allotProject - Fails when project name already exists in same organization")
    void allotProject_ThrowsDuplicate_WhenProjectNameExists() {
        ProjectAllotRequest request = ProjectAllotRequest.builder()
                .templateId(10L)
                .projectName("Existing Project")
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(testOrg));
        when(templateRepository.findById(10L)).thenReturn(Optional.of(testTemplate));
        when(projectRepository.existsByOrganizationIdAndName(1L, "Existing Project")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () ->
                allocationService.allotProjectToOrganization(1L, request, "admin@isms.com"));
    }

    @Test
    @DisplayName("createCustomProject - Success: Creates custom project with null template")
    void createCustomProject_Success_NullTemplate() {
        CustomProjectCreateRequest request = CustomProjectCreateRequest.builder()
                .name("Acme Internal HIPAA")
                .targetFramework("HIPAA")
                .description("Internal audit")
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(testOrg));
        when(projectRepository.existsByOrganizationIdAndName(1L, "Acme Internal HIPAA")).thenReturn(false);
        when(userRepository.findByEmail("admin@isms.com")).thenReturn(Optional.of(testUser));

        Project savedCustom = Project.builder()
                .id(300L)
                .organization(testOrg)
                .template(null)
                .name("Acme Internal HIPAA")
                .targetFramework("HIPAA")
                .status("ACTIVE")
                .projectControls(new ArrayList<>())
                .build();

        when(projectRepository.save(any(Project.class))).thenReturn(savedCustom);

        ProjectSummaryResponse response = allocationService.createCustomProject(1L, request, "admin@isms.com");

        assertNotNull(response);
        assertEquals(300L, response.getId());
        assertNull(response.getTemplateId());
        assertEquals("HIPAA", response.getFramework());
        assertEquals("Acme Internal HIPAA", response.getTitle());
    }

    @Test
    @DisplayName("getProjectById - Throws ResourceNotFoundException when project belongs to another organization")
    void getProjectById_ThrowsNotFound_WhenProjectBelongsToOtherOrg() {
        Organization otherOrg = Organization.builder().id(99L).name("Other Corp").build();
        Project project = Project.builder()
                .id(10L)
                .organization(otherOrg)
                .name("Secret Project")
                .build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));

        assertThrows(ResourceNotFoundException.class, () ->
                allocationService.getProjectById(1L, 10L));
    }
}

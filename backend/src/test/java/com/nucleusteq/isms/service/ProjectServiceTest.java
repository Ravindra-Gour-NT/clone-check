package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ProjectRequestDto;
import com.nucleusteq.isms.dto.ProjectResponseDto;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private ProjectTemplateRepository templateRepository;

    @Mock
    private UserRepository userRepository;

    private ProjectService projectService;  // ✅ NOT @InjectMocks

    private Project project;
    private Organization organization;
    private ProjectTemplate template;
    private User user;

    @BeforeEach
    void setUp() {
        // ✅ Manually create service with mocked repositories
        projectService = new ProjectService(
                projectRepository,
                organizationRepository,
                templateRepository,
                userRepository
        );

        organization = Organization.builder()
                .id(1L)
                .name("Tech Corp")
                .build();

        template = ProjectTemplate.builder()
                .id(1L)
                .name("SOC2")
                .build();

        // ✅ Create user with full setup
        user = User.builder()
                .userId(1L)
                .email("creator@example.com")
                .firstName("Jane")
                .lastName("Smith")
                .build();

        // ✅ Ensure all fields are set
        project = Project.builder()
                .id(1L)
                .name("SOC2 Audit")
                .status("ACTIVE")
                .organization(organization)
                .template(template)
                .createdBy(user)
                .projectControls(new ArrayList<>())
                .build();
    }

    @Test
    @DisplayName("Should create project successfully")
    void testCreateProjectSuccess() {
        ProjectRequestDto request = ProjectRequestDto.builder()
                .name("SOC2 Audit")
                .status("ACTIVE")
                .organizationId(1L)
                .templateId(1L)
                .createdByUserId(1L)
                .build();

        // ✅ Mock all repositories
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(templateRepository.findById(1L)).thenReturn(Optional.of(template));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(projectRepository.save(any(Project.class))).thenReturn(project);

        ProjectResponseDto response = projectService.createProject(request);

        assertNotNull(response);
        assertEquals("SOC2 Audit", response.getName());
        assertEquals("ACTIVE", response.getStatus());
        assertEquals(1L, response.getOrganizationId());
        assertEquals("Tech Corp", response.getOrganizationName());
        verify(projectRepository, times(1)).save(any(Project.class));
    }

    @Test
    @DisplayName("Should throw exception when organization not found on create")
    void testCreateProjectOrganizationNotFound() {
        ProjectRequestDto request = ProjectRequestDto.builder()
                .name("SOC2 Audit")
                .organizationId(999L)
                .templateId(1L)
                .createdByUserId(1L)
                .build();

        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                        projectService.createProject(request),
                "Should throw exception when organization not found"
        );
    }

    @Test
    @DisplayName("Should throw exception when template not found on create")
    void testCreateProjectTemplateNotFound() {
        ProjectRequestDto request = ProjectRequestDto.builder()
                .name("SOC2 Audit")
                .organizationId(1L)
                .templateId(999L)
                .createdByUserId(1L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(templateRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                projectService.createProject(request)
        );
    }

    @Test
    @DisplayName("Should throw exception when user not found on create")
    void testCreateProjectUserNotFound() {
        ProjectRequestDto request = ProjectRequestDto.builder()
                .name("SOC2 Audit")
                .organizationId(1L)
                .templateId(1L)
                .createdByUserId(999L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(templateRepository.findById(1L)).thenReturn(Optional.of(template));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                projectService.createProject(request)
        );
    }

    @Test
    @DisplayName("Should get project by ID successfully")
    void testGetProjectByIdSuccess() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        ProjectResponseDto response = projectService.getProjectById(1L);

        assertNotNull(response);
        assertEquals("SOC2 Audit", response.getName());
        assertEquals(1L, response.getId());
        assertEquals("Jane Smith", response.getCreatedByUserName());  // ✅ Correct assertion
    }

    @Test
    @DisplayName("Should throw exception when project not found")
    void testGetProjectByIdNotFound() {
        when(projectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                projectService.getProjectById(999L)
        );
    }

    @Test
    @DisplayName("Should get all projects successfully")
    void testGetAllProjectsSuccess() {
        when(projectRepository.findAll()).thenReturn(List.of(project));

        var response = projectService.getAllProjects();

        assertNotNull(response);
        assertEquals(1, response.size());
        assertEquals("SOC2 Audit", response.get(0).getName());
        assertEquals("Jane Smith", response.get(0).getCreatedByUserName());  // ✅ Correct assertion
        verify(projectRepository, times(1)).findAll();
    }

    @Test
    @DisplayName("Should get all projects returns empty list")
    void testGetAllProjectsEmpty() {
        when(projectRepository.findAll()).thenReturn(List.of());

        var response = projectService.getAllProjects();

        assertNotNull(response);
        assertEquals(0, response.size());
    }

    @Test
    @DisplayName("Should update project successfully")
    void testUpdateProjectSuccess() {
        ProjectRequestDto request = ProjectRequestDto.builder()
                .name("Updated SOC2 Audit")
                .status("COMPLETED")
                .organizationId(1L)
                .templateId(1L)
                .createdByUserId(1L)
                .build();

        project.setName("Updated SOC2 Audit");
        project.setStatus("COMPLETED");

        // ✅ Mock all repositories
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(templateRepository.findById(1L)).thenReturn(Optional.of(template));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(projectRepository.save(any(Project.class))).thenReturn(project);

        ProjectResponseDto response = projectService.updateProject(1L, request);

        assertNotNull(response);
        assertEquals("Updated SOC2 Audit", response.getName());
        assertEquals("COMPLETED", response.getStatus());
        verify(projectRepository, times(1)).findById(1L);
        verify(projectRepository, times(1)).save(any(Project.class));
    }

    @Test
    @DisplayName("Should throw exception when updating non-existent project")
    void testUpdateProjectNotFound() {
        ProjectRequestDto request = ProjectRequestDto.builder()
                .name("Updated")
                .organizationId(1L)
                .templateId(1L)
                .createdByUserId(1L)
                .build();

        when(projectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                projectService.updateProject(999L, request)
        );
    }

    @Test
    @DisplayName("Should throw exception when updating with non-existent organization")
    void testUpdateProjectOrganizationNotFound() {
        ProjectRequestDto request = ProjectRequestDto.builder()
                .name("Updated")
                .organizationId(999L)
                .templateId(1L)
                .createdByUserId(1L)
                .build();

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                projectService.updateProject(1L, request)
        );
    }

    @Test
    @DisplayName("Should delete project successfully")
    void testDeleteProjectSuccess() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        projectService.deleteProject(1L);

        verify(projectRepository, times(1)).findById(1L);
        verify(projectRepository, times(1)).delete(project);
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existent project")
    void testDeleteProjectNotFound() {
        when(projectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                projectService.deleteProject(999L)
        );
        verify(projectRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should handle project with null createdBy")
    void testGetProjectWithNullCreatedBy() {
        Project projectWithoutCreator = Project.builder()
                .id(2L)
                .name("Incomplete Project")
                .status("ACTIVE")
                .organization(organization)
                .template(template)
                .createdBy(null)
                .projectControls(new ArrayList<>())
                .build();

        when(projectRepository.findById(2L)).thenReturn(Optional.of(projectWithoutCreator));

        ProjectResponseDto response = projectService.getProjectById(2L);

        assertNotNull(response);
        assertNull(response.getCreatedByUserId());  // ✅ Should be null
        assertNull(response.getCreatedByUserName());  // ✅ Should be null
    }
}
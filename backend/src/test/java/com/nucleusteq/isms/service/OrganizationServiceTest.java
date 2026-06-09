package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.AssignDepartmentRequest;
import com.nucleusteq.isms.dto.AssignProjectRequest;
import com.nucleusteq.isms.dto.AssignUserRequest;
import com.nucleusteq.isms.dto.OrganizationRequestDto;
import com.nucleusteq.isms.dto.OrganizationResponseDto;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private OrganizationService organizationService;

    private Organization organization;
    private User user;
    private Department department;
    private Project project;

    @BeforeEach
    void setUp() {
        organization = Organization.builder()
                .id(1L)
                .name("Tech Corp")
                .planType("PROFESSIONAL")
                .status("ACTIVE")
                .users(new ArrayList<>())
                .departments(new ArrayList<>())
                .projects(new ArrayList<>())
                .build();

        user = User.builder()
                .userId(1L)
                .email("user@example.com")
                .build();

        department = Department.builder()
                .id(1L)
                .name("IT Department")
                .organization(null)
                .build();

        project = Project.builder()
                .id(1L)
                .name("SOC2 Audit")
                .organization(null)
                .build();
    }

    // ============ CREATE TESTS ============

    @Test
    @DisplayName("Should create organization successfully")
    void testCreateOrganizationSuccess() {
        OrganizationRequestDto request = OrganizationRequestDto.builder()
                .name("New Tech Corp")
                .planType("STARTER")
                .status("ACTIVE")
                .build();

        when(organizationRepository.existsByName("New Tech Corp")).thenReturn(false);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.createOrganization(request);

        assertNotNull(response);
        assertEquals("Tech Corp", response.getName());
        assertEquals("PROFESSIONAL", response.getPlanType());
        verify(organizationRepository, times(1)).save(any(Organization.class));
    }

    @Test
    @DisplayName("Should throw exception when organization name already exists")
    void testCreateOrganizationDuplicateName() {
        OrganizationRequestDto request = OrganizationRequestDto.builder()
                .name("Tech Corp")
                .planType("STARTER")
                .build();

        when(organizationRepository.existsByName("Tech Corp")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> 
            organizationService.createOrganization(request)
        );
        verify(organizationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should use default values when planType and status are null")
    void testCreateOrganizationWithDefaults() {
        OrganizationRequestDto request = OrganizationRequestDto.builder()
                .name("New Org")
                .planType(null)
                .status(null)
                .build();

        when(organizationRepository.existsByName("New Org")).thenReturn(false);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.createOrganization(request);

        assertNotNull(response);
        verify(organizationRepository, times(1)).save(any(Organization.class));
    }

    // ============ READ TESTS ============

    @Test
    @DisplayName("Should get organization by ID successfully")
    void testGetOrganizationByIdSuccess() {
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));

        OrganizationResponseDto response = organizationService.getOrganizationById(1L);

        assertNotNull(response);
        assertEquals("Tech Corp", response.getName());
        assertEquals(1L, response.getId());
    }

    @Test
    @DisplayName("Should throw exception when organization not found")
    void testGetOrganizationByIdNotFound() {
        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> 
            organizationService.getOrganizationById(999L)
        );
    }

    @Test
    @DisplayName("Should get all organizations successfully")
    void testGetAllOrganizationsSuccess() {
        when(organizationRepository.findAllWithRelations())
                .thenReturn(java.util.List.of(organization));

        var response = organizationService.getAllOrganizations();

        assertNotNull(response);
        assertEquals(1, response.size());
        assertEquals("Tech Corp", response.get(0).getName());
    }

    // ============ UPDATE TESTS ============

    @Test
    @DisplayName("Should update organization successfully")
    void testUpdateOrganizationSuccess() {
        OrganizationRequestDto request = OrganizationRequestDto.builder()
                .name("Updated Tech Corp")
                .planType("ENTERPRISE")
                .status("ACTIVE")
                .build();

        organization.setName("Updated Tech Corp");
        organization.setPlanType("ENTERPRISE");

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.updateOrganization(1L, request);

        assertNotNull(response);
        assertEquals("Updated Tech Corp", response.getName());
        verify(organizationRepository, times(1)).save(any(Organization.class));
    }

    @Test
    @DisplayName("Should throw exception when updating non-existent organization")
    void testUpdateOrganizationNotFound() {
        OrganizationRequestDto request = OrganizationRequestDto.builder()
                .name("Updated")
                .build();

        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> 
            organizationService.updateOrganization(999L, request)
        );
    }

    @Test
    @DisplayName("Should throw exception when updating to duplicate name")
    void testUpdateOrganizationDuplicateName() {
        OrganizationRequestDto request = OrganizationRequestDto.builder()
                .name("Duplicate Name")
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(organizationRepository.existsByName("Duplicate Name")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> 
            organizationService.updateOrganization(1L, request)
        );
    }

    // ============ DELETE TESTS ============

    @Test
    @DisplayName("Should delete organization successfully")
    void testDeleteOrganizationSuccess() {
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));

        organizationService.deleteOrganization(1L);

        verify(organizationRepository, times(1)).delete(organization);
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existent organization")
    void testDeleteOrganizationNotFound() {
        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> 
            organizationService.deleteOrganization(999L)
        );
    }

    // ============ ASSIGN USER TESTS ============

    @Test
    @DisplayName("Should assign user to organization successfully")
    void testAssignUserSuccess() {
        AssignUserRequest request = AssignUserRequest.builder()
                .userId(1L)
                .organizationId(1L)
                .build();

        user.setOrganization(null);

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.assignUser(request);

        assertNotNull(response);
        verify(userRepository, times(1)).save(any(User.class));
        verify(organizationRepository, times(1)).save(any(Organization.class));
    }

    @Test
    @DisplayName("Should throw exception when assigning non-existent user")
    void testAssignUserNotFound() {
        AssignUserRequest request = AssignUserRequest.builder()
                .userId(999L)
                .organizationId(1L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> 
            organizationService.assignUser(request)
        );
    }

    @Test
    @DisplayName("Should throw exception when user already assigned to organization")
    void testAssignUserAlreadyAssigned() {
        AssignUserRequest request = AssignUserRequest.builder()
                .userId(1L)
                .organizationId(1L)
                .build();

        user.setOrganization(organization);

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(IllegalArgumentException.class, () -> 
            organizationService.assignUser(request)
        );
    }

    // ============ ASSIGN DEPARTMENT TESTS ============

    @Test
    @DisplayName("Should assign department to organization successfully")
    void testAssignDepartmentSuccess() {
        AssignDepartmentRequest request = AssignDepartmentRequest.builder()
                .departmentId(1L)
                .organizationId(1L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(departmentRepository.findById(1L)).thenReturn(Optional.of(department));
        when(departmentRepository.save(any(Department.class))).thenReturn(department);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.assignDepartment(request);

        assertNotNull(response);
        verify(departmentRepository, times(1)).save(any(Department.class));
        verify(organizationRepository, times(1)).save(any(Organization.class));
    }

    @Test
    @DisplayName("Should throw exception when assigning non-existent department")
    void testAssignDepartmentNotFound() {
        AssignDepartmentRequest request = AssignDepartmentRequest.builder()
                .departmentId(999L)
                .organizationId(1L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(departmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> 
            organizationService.assignDepartment(request)
        );
    }

    // ============ ASSIGN PROJECT TESTS ============

    @Test
    @DisplayName("Should assign project to organization successfully")
    void testAssignProjectSuccess() {
        AssignProjectRequest request = AssignProjectRequest.builder()
                .projectId(1L)
                .organizationId(1L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any(Project.class))).thenReturn(project);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.assignProject(request);

        assertNotNull(response);
        verify(projectRepository, times(1)).save(any(Project.class));
        verify(organizationRepository, times(1)).save(any(Organization.class));
    }

    // ============ REMOVE USER TESTS ============

    @Test
    @DisplayName("Should remove user from organization successfully")
    void testRemoveUserSuccess() {
        organization.getUsers().add(user);
        user.setOrganization(organization);

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.removeUser(1L, 1L);

        assertNotNull(response);
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when removing user not assigned to organization")
    void testRemoveUserNotAssigned() {
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(IllegalArgumentException.class, () -> 
            organizationService.removeUser(1L, 1L)
        );
    }

    // ============ REMOVE DEPARTMENT TESTS ============

    @Test
    @DisplayName("Should remove department from organization successfully")
    void testRemoveDepartmentSuccess() {
        organization.getDepartments().add(department);
        department.setOrganization(organization);

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(departmentRepository.findById(1L)).thenReturn(Optional.of(department));
        when(departmentRepository.save(any(Department.class))).thenReturn(department);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.removeDepartment(1L, 1L);

        assertNotNull(response);
        verify(departmentRepository, times(1)).save(any(Department.class));
    }

    // ============ REMOVE PROJECT TESTS ============

    @Test
    @DisplayName("Should remove project from organization successfully")
    void testRemoveProjectSuccess() {
        organization.getProjects().add(project);
        project.setOrganization(organization);

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any(Project.class))).thenReturn(project);
        when(organizationRepository.save(any(Organization.class))).thenReturn(organization);

        OrganizationResponseDto response = organizationService.removeProject(1L, 1L);

        assertNotNull(response);
        verify(projectRepository, times(1)).save(any(Project.class));
    }
}
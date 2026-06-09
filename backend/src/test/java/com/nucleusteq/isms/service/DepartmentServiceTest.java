package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    private DepartmentService departmentService;  // ✅ NOT @InjectMocks

    private Department department;
    private Organization organization;
    private User user;

    @BeforeEach
    void setUp() {
        // ✅ Manually create service with mocked repositories
        departmentService = new DepartmentService(
                departmentRepository,
                organizationRepository,
                userRepository
        );

        organization = Organization.builder()
                .id(1L)
                .name("Tech Corp")
                .build();

        user = User.builder()
                .userId(1L)
                .email("head@example.com")
                .firstName("John")
                .lastName("Doe")
                .build();

        department = Department.builder()
                .id(1L)
                .name("IT Department")
                .organization(organization)
                .headUser(user)
                .build();
    }

    @Test
    @DisplayName("Should create department successfully")
    void testCreateDepartmentSuccess() {
        DepartmentRequestDto request = DepartmentRequestDto.builder()
                .name("HR Department")
                .organizationId(1L)
                .headUserId(1L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(departmentRepository.save(any(Department.class))).thenReturn(department);

        DepartmentResponseDto response = departmentService.createDepartment(request);

        assertNotNull(response);
        assertEquals("IT Department", response.getName());
        assertEquals(1L, response.getOrganizationId());
        verify(departmentRepository, times(1)).save(any(Department.class));
    }

    @Test
    @DisplayName("Should throw exception when organization not found")
    void testCreateDepartmentOrganizationNotFound() {
        DepartmentRequestDto request = DepartmentRequestDto.builder()
                .name("HR Department")
                .organizationId(999L)
                .build();

        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                        departmentService.createDepartment(request),
                "Should throw ResourceNotFoundException when organization not found"
        );
        verify(organizationRepository, times(1)).findById(999L);
    }

    @Test
    @DisplayName("Should throw exception when head user not found")
    void testCreateDepartmentHeadUserNotFound() {
        DepartmentRequestDto request = DepartmentRequestDto.builder()
                .name("HR Department")
                .organizationId(1L)
                .headUserId(999L)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                        departmentService.createDepartment(request),
                "Should throw ResourceNotFoundException when user not found"
        );
    }

    @Test
    @DisplayName("Should create department without head user")
    void testCreateDepartmentWithoutHeadUser() {
        DepartmentRequestDto request = DepartmentRequestDto.builder()
                .name("Finance Department")
                .organizationId(1L)
                .headUserId(null)
                .build();

        Department deptWithoutHead = Department.builder()
                .id(2L)
                .name("Finance Department")
                .organization(organization)
                .headUser(null)
                .build();

        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(departmentRepository.save(any(Department.class))).thenReturn(deptWithoutHead);

        DepartmentResponseDto response = departmentService.createDepartment(request);

        assertNotNull(response);
        assertEquals("Finance Department", response.getName());
        assertNull(response.getHeadUserId());
        verify(departmentRepository, times(1)).save(any(Department.class));
    }

    @Test
    @DisplayName("Should get department by ID successfully")
    void testGetDepartmentByIdSuccess() {
        when(departmentRepository.findById(1L)).thenReturn(Optional.of(department));

        DepartmentResponseDto response = departmentService.getDepartmentById(1L);

        assertNotNull(response);
        assertEquals("IT Department", response.getName());
        assertEquals(1L, response.getId());
        assertEquals("Tech Corp", response.getOrganizationName());
        assertEquals("John Doe", response.getHeadUserName());
    }

    @Test
    @DisplayName("Should throw exception when department not found")
    void testGetDepartmentByIdNotFound() {
        when(departmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                        departmentService.getDepartmentById(999L),
                "Should throw ResourceNotFoundException"
        );
        verify(departmentRepository, times(1)).findById(999L);
    }

    @Test
    @DisplayName("Should get all departments successfully")
    void testGetAllDepartmentsSuccess() {
        when(departmentRepository.findAll()).thenReturn(List.of(department));

        var response = departmentService.getAllDepartments();

        assertNotNull(response);
        assertEquals(1, response.size());
        assertEquals("IT Department", response.get(0).getName());
        verify(departmentRepository, times(1)).findAll();
    }

    @Test
    @DisplayName("Should get all departments returns empty list")
    void testGetAllDepartmentsEmpty() {
        when(departmentRepository.findAll()).thenReturn(List.of());

        var response = departmentService.getAllDepartments();

        assertNotNull(response);
        assertEquals(0, response.size());
    }

    @Test
    @DisplayName("Should update department successfully")
    void testUpdateDepartmentSuccess() {
        DepartmentRequestDto request = DepartmentRequestDto.builder()
                .name("Updated IT Department")
                .organizationId(1L)
                .headUserId(1L)
                .build();

        department.setName("Updated IT Department");

        when(departmentRepository.findById(1L)).thenReturn(Optional.of(department));
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(organization));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(departmentRepository.save(any(Department.class))).thenReturn(department);

        DepartmentResponseDto response = departmentService.updateDepartment(1L, request);

        assertNotNull(response);
        assertEquals("Updated IT Department", response.getName());
        verify(departmentRepository, times(1)).findById(1L);
        verify(departmentRepository, times(1)).save(any(Department.class));
    }

    @Test
    @DisplayName("Should throw exception when updating non-existent department")
    void testUpdateDepartmentNotFound() {
        DepartmentRequestDto request = DepartmentRequestDto.builder()
                .name("Updated")
                .organizationId(1L)
                .build();

        when(departmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                departmentService.updateDepartment(999L, request)
        );
    }

    @Test
    @DisplayName("Should throw exception when updating with non-existent organization")
    void testUpdateDepartmentOrganizationNotFound() {
        DepartmentRequestDto request = DepartmentRequestDto.builder()
                .name("Updated")
                .organizationId(999L)
                .build();

        when(departmentRepository.findById(1L)).thenReturn(Optional.of(department));
        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                departmentService.updateDepartment(1L, request)
        );
    }

    @Test
    @DisplayName("Should delete department successfully")
    void testDeleteDepartmentSuccess() {
        when(departmentRepository.findById(1L)).thenReturn(Optional.of(department));

        departmentService.deleteDepartment(1L);

        verify(departmentRepository, times(1)).findById(1L);
        verify(departmentRepository, times(1)).delete(department);
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existent department")
    void testDeleteDepartmentNotFound() {
        when(departmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                        departmentService.deleteDepartment(999L),
                "Should throw ResourceNotFoundException"
        );
        verify(departmentRepository, times(1)).findById(999L);
        verify(departmentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should handle department with null head user in response")
    void testDepartmentResponseWithoutHeadUser() {
        Department deptWithoutHead = Department.builder()
                .id(3L)
                .name("Sales Department")
                .organization(organization)
                .headUser(null)
                .build();

        when(departmentRepository.findById(3L)).thenReturn(Optional.of(deptWithoutHead));

        DepartmentResponseDto response = departmentService.getDepartmentById(3L);

        assertNotNull(response);
        assertEquals("Sales Department", response.getName());
        assertNull(response.getHeadUserId());
        assertNull(response.getHeadUserName());
    }
}
package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.service.OrganizationOnboardingService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationControllerUnitTest {

    @Mock
    private OrganizationOnboardingService organizationOnboardingService;

    @InjectMocks
    private OrganizationController controller;


    // =====================================================
    // 1. ONBOARD ORGANIZATION
    // =====================================================

    @Test
    void onboardOrganization_success_returnsCreated() {

        OrganizationOnboardingResponse response =
                OrganizationOnboardingResponse.builder()
                        .message("Organization onboarding successful")
                        .build();

        when(organizationOnboardingService.onboardOrganization(
                any(OrganizationOnboardingRequest.class)))
                .thenReturn(response);

        ResponseEntity<OrganizationOnboardingResponse> result =
                controller.onboardOrganization(
                        new OrganizationOnboardingRequest());

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(
                "Organization onboarding successful",
                result.getBody().getMessage());

        verify(organizationOnboardingService)
                .onboardOrganization(
                        any(OrganizationOnboardingRequest.class));
    }


    @Test
    void onboardOrganization_duplicateName_throwsException() {

        when(organizationOnboardingService.onboardOrganization(
                any(OrganizationOnboardingRequest.class)))
                .thenThrow(new DuplicateResourceException(
                        "Organization name already exists"));

        assertThrows(
                DuplicateResourceException.class,
                () -> controller.onboardOrganization(
                        new OrganizationOnboardingRequest()));
    }


    @Test
    void onboardOrganization_validationFailure_propagatesException() {

        when(organizationOnboardingService.onboardOrganization(
                any(OrganizationOnboardingRequest.class)))
                .thenThrow(new IllegalArgumentException(
                        "Organization details are required"));

        assertThrows(
                IllegalArgumentException.class,
                () -> controller.onboardOrganization(
                        new OrganizationOnboardingRequest()));
    }


    // =====================================================
    // 2. GET ALL ORGANIZATIONS
    // =====================================================

    @Test
    void getAllOrganizations_success_returnsOk() {

        OrganizationSummaryResponse organization =
                OrganizationSummaryResponse.builder()
                        .id(1L)
                        .name("Test Organization")
                        .planType("STARTER")
                        .status("ACTIVE")
                        .build();

        when(organizationOnboardingService.getAllOrganizations())
                .thenReturn(List.of(organization));

        ResponseEntity<List<OrganizationSummaryResponse>> result =
                controller.getAllOrganizations();

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(1, result.getBody().size());
        assertEquals(
                "Test Organization",
                result.getBody().get(0).getName());

        verify(organizationOnboardingService).getAllOrganizations();
    }

    @Test
    void getOrganizationsPage_returnsPageAndSummary() {
        OrganizationPageResponse page = OrganizationPageResponse.builder()
                .content(List.of(OrganizationSummaryResponse.builder()
                        .id(1L)
                        .name("Test Organization")
                        .build()))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .organizationCount(1)
                .activeCount(1)
                .inactiveCount(0)
                .build();
        when(organizationOnboardingService.getOrganizationsPage("", "ALL", 0, 10))
                .thenReturn(page);

        ResponseEntity<OrganizationPageResponse> result =
                controller.getOrganizationsPage("", "ALL", 0, 10);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(1, result.getBody().getContent().size());
        assertEquals(1, result.getBody().getOrganizationCount());
    }


    @Test
    void getAllOrganizations_emptyList_returnsEmptyList() {

        when(organizationOnboardingService.getAllOrganizations())
                .thenReturn(Collections.emptyList());

        ResponseEntity<List<OrganizationSummaryResponse>> result =
                controller.getAllOrganizations();

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().isEmpty());
    }


    @Test
    void getAllOrganizations_serviceFailure_propagatesException() {

        when(organizationOnboardingService.getAllOrganizations())
                .thenThrow(new RuntimeException("Database error"));

        assertThrows(
                RuntimeException.class,
                () -> controller.getAllOrganizations());
    }


    // =====================================================
    // 3. GET ORGANIZATION BY ID
    // =====================================================

    @Test
    void getOrganizationById_success_returnsOk() {

        OrganizationOnboardingResponse response =
                OrganizationOnboardingResponse.builder()
                        .message("Organization fetched successfully")
                        .build();

        when(organizationOnboardingService.getOrganizationById(1L))
                .thenReturn(response);

        ResponseEntity<OrganizationOnboardingResponse> result =
                controller.getOrganizationById(1L);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(
                "Organization fetched successfully",
                result.getBody().getMessage());

        verify(organizationOnboardingService)
                .getOrganizationById(1L);
    }


    @Test
    void getOrganizationById_notFound_throwsException() {

        when(organizationOnboardingService.getOrganizationById(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Organization not found: 999"));

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.getOrganizationById(999L));
    }


    // =====================================================
    // 4. UPDATE ORGANIZATION
    // =====================================================

    @Test
    void updateOrganization_success_returnsOk() {

        OrganizationUpdateRequest request =
                new OrganizationUpdateRequest();

        OrganizationOnboardingResponse response =
                OrganizationOnboardingResponse.builder()
                        .message("Organization updated successfully")
                        .build();

        when(organizationOnboardingService.updateOrganization(
                1L, request))
                .thenReturn(response);

        ResponseEntity<OrganizationOnboardingResponse> result =
                controller.updateOrganization(1L, request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(
                "Organization updated successfully",
                result.getBody().getMessage());

        verify(organizationOnboardingService)
                .updateOrganization(1L, request);
    }


    @Test
    void updateOrganization_notFound_throwsException() {

        OrganizationUpdateRequest request =
                new OrganizationUpdateRequest();

        when(organizationOnboardingService.updateOrganization(
                999L, request))
                .thenThrow(new ResourceNotFoundException(
                        "Organization not found: 999"));

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.updateOrganization(999L, request));
    }


    @Test
    void updateOrganization_duplicateName_throwsException() {

        OrganizationUpdateRequest request =
                new OrganizationUpdateRequest();

        when(organizationOnboardingService.updateOrganization(
                1L, request))
                .thenThrow(new DuplicateResourceException(
                        "Another organization already uses this name"));

        assertThrows(
                DuplicateResourceException.class,
                () -> controller.updateOrganization(1L, request));
    }


    // =====================================================
    // 5. DELETE ORGANIZATION
    // =====================================================

    @Test
    void deleteOrganization_success_returnsOk() {

        doNothing().when(organizationOnboardingService)
                .deleteOrganization(1L);

        ResponseEntity<String> result =
                controller.deleteOrganization(1L);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(
                "Organization deleted successfully",
                result.getBody());

        verify(organizationOnboardingService)
                .deleteOrganization(1L);
    }


    @Test
    void deleteOrganization_notFound_throwsException() {

        doThrow(new ResourceNotFoundException(
                "Organization not found: 999"))
                .when(organizationOnboardingService)
                .deleteOrganization(999L);

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.deleteOrganization(999L));
    }


    // =====================================================
    // 6. UPDATE ORGANIZATION ADMIN
    // =====================================================

    @Test
    void updateOrganizationAdmin_success_returnsOk() {

        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();

        OrganizationAdminUpdateResponse response =
                OrganizationAdminUpdateResponse.builder()
                        .message("Organization Admin updated successfully")
                        .build();

        when(organizationOnboardingService.updateOrganizationAdmin(
                1L, request))
                .thenReturn(response);

        ResponseEntity<OrganizationAdminUpdateResponse> result =
                controller.updateOrganizationAdmin(1L, request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(
                "Organization Admin updated successfully",
                result.getBody().getMessage());

        verify(organizationOnboardingService)
                .updateOrganizationAdmin(1L, request);
    }


    @Test
    void updateOrganizationAdmin_notFound_throwsException() {

        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();

        when(organizationOnboardingService.updateOrganizationAdmin(
                999L, request))
                .thenThrow(new ResourceNotFoundException(
                        "Organization not found with ID: 999"));

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.updateOrganizationAdmin(999L, request));
    }


    @Test
    void updateOrganizationAdmin_duplicateEmail_throwsException() {

        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();

        when(organizationOnboardingService.updateOrganizationAdmin(
                1L, request))
                .thenThrow(new DuplicateResourceException(
                        "Email is already registered"));

        assertThrows(
                DuplicateResourceException.class,
                () -> controller.updateOrganizationAdmin(1L, request));
    }


    // =====================================================
    // 7. UPDATE ORGANIZATION STATUS
    // =====================================================

    @Test
    void updateOrganizationStatus_active_returnsOk() {

        OrganizationSummaryResponse organization =
                OrganizationSummaryResponse.builder()
                        .id(1L)
                        .name("Test Organization")
                        .planType("STARTER")
                        .status("ACTIVE")
                        .build();

        ApiResponse<OrganizationSummaryResponse> response =
                ApiResponse.success(
                        "Organization status updated successfully",
                        organization);

        when(organizationOnboardingService.updateOrganizationStatus(
                1L, Status.ACTIVE))
                .thenReturn(response);

        ResponseEntity<ApiResponse<OrganizationSummaryResponse>> result =
                controller.updateOrganizationStatus(1L, Status.ACTIVE);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());

        verify(organizationOnboardingService)
                .updateOrganizationStatus(1L, Status.ACTIVE);
    }


    @Test
    void updateOrganizationStatus_inactive_returnsOk() {

        OrganizationSummaryResponse organization =
                OrganizationSummaryResponse.builder()
                        .id(1L)
                        .name("Test Organization")
                        .planType("STARTER")
                        .status("INACTIVE")
                        .build();

        ApiResponse<OrganizationSummaryResponse> response =
                ApiResponse.success(
                        "Organization status updated successfully",
                        organization);

        when(organizationOnboardingService.updateOrganizationStatus(
                1L, Status.INACTIVE))
                .thenReturn(response);

        ResponseEntity<ApiResponse<OrganizationSummaryResponse>> result =
                controller.updateOrganizationStatus(1L, Status.INACTIVE);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());

        verify(organizationOnboardingService)
                .updateOrganizationStatus(1L, Status.INACTIVE);
    }


    @Test
    void updateOrganizationStatus_notFound_throwsException() {

        when(organizationOnboardingService.updateOrganizationStatus(
                999L, Status.INACTIVE))
                .thenThrow(new ResourceNotFoundException(
                        "Organization not found with ID: 999"));

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.updateOrganizationStatus(
                        999L, Status.INACTIVE));
    }


    @Test
    void updateOrganizationStatus_invalidStatus_throwsException() {

        when(organizationOnboardingService.updateOrganizationStatus(
                1L, null))
                .thenThrow(new IllegalArgumentException(
                        "Status is required"));

        assertThrows(
                IllegalArgumentException.class,
                () -> controller.updateOrganizationStatus(1L, null));
    }
}








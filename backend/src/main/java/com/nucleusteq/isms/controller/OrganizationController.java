package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.service.OrganizationOnboardingService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@PreAuthorize("hasAnyRole('ADMIN', 'PORTAL_ADMIN')")
@RequestMapping("/api/organizations")
@RequiredArgsConstructor
@Slf4j
public class OrganizationController {

    private final OrganizationOnboardingService organizationOnboardingService;

    // Onboard a new organization
    @PostMapping("/onboard")
    public ResponseEntity<OrganizationOnboardingResponse> onboardOrganization(
            @Valid @RequestBody OrganizationOnboardingRequest request) {

        log.info("Received request to onboard a new organization");

        OrganizationOnboardingResponse response =
                organizationOnboardingService.onboardOrganization(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get all organizations
    @GetMapping
    public ResponseEntity<List<OrganizationSummaryResponse>> getAllOrganizations() {

        log.info("Received request to fetch all organizations");

        List<OrganizationSummaryResponse> organizations =
                organizationOnboardingService.getAllOrganizations();

        return ResponseEntity.ok(organizations);
    }

    @GetMapping("/page")
    public ResponseEntity<OrganizationPageResponse> getOrganizationsPage(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        OrganizationPageResponse response =
                organizationOnboardingService.getOrganizationsPage(
                        search, status, page, size);
        return ResponseEntity.ok(response);
    }

    // Get organization by ID
    @GetMapping("/{id}")
    public ResponseEntity<OrganizationOnboardingResponse> getOrganizationById(
            @PathVariable Long id) {

        log.info("Received request to fetch organization with ID: {}", id);

        OrganizationOnboardingResponse response =
                organizationOnboardingService.getOrganizationById(id);

        return ResponseEntity.ok(response);
    }

    // Update organization
    @PutMapping("/{id}")
    public ResponseEntity<OrganizationOnboardingResponse> updateOrganization(
            @PathVariable Long id,
            @Valid @RequestBody OrganizationUpdateRequest request) {

        log.info("Received request to update organization with ID: {}", id);

        OrganizationOnboardingResponse response =
                organizationOnboardingService.updateOrganization(id, request);

        return ResponseEntity.ok(response);
    }

    // Delete organization
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteOrganization(@PathVariable Long id) {

        log.info("Received request to delete organization with ID: {}", id);

        organizationOnboardingService.deleteOrganization(id);

        log.info("Organization with ID: {} deleted successfully", id);

        return ResponseEntity.ok("Organization deleted successfully");
    }

    // Update organization admin
    @PutMapping("/{organizationId}/admin")
    public ResponseEntity<OrganizationAdminUpdateResponse>
    updateOrganizationAdmin(
            @PathVariable Long organizationId,
            @Valid @RequestBody OrganizationAdminUpdateRequest request) {

        log.info(
                "Received request to update Org Admin for organization ID: {}",
                organizationId
        );

        OrganizationAdminUpdateResponse response =
                organizationOnboardingService.updateOrganizationAdmin(
                        organizationId,
                        request
                );

        return ResponseEntity.ok(response);
    }

    // Update Organization Status
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<OrganizationSummaryResponse>> updateOrganizationStatus(
            @PathVariable Long id,
            @RequestBody Status status
    ) {
        return ResponseEntity.ok(
                organizationOnboardingService.updateOrganizationStatus(id, status)
        );
    }
}
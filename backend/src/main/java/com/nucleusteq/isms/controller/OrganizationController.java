package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.service.OrganizationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organizations")
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationService organizationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationResponseDto createOrganization(
            @Valid @RequestBody
            OrganizationRequestDto requestDto
    ) {

        return organizationService
                .createOrganization(requestDto);
    }

    @GetMapping
    public List<OrganizationResponseDto>
    getAllOrganizations() {

        return organizationService
                .getAllOrganizations();
    }

    @GetMapping("/{id}")
    public OrganizationResponseDto getOrganizationById(
            @PathVariable Long id
    ) {

        return organizationService
                .getOrganizationById(id);
    }

    @PutMapping("/{id}")
    public OrganizationResponseDto updateOrganization(
            @PathVariable Long id,
            @Valid @RequestBody
            OrganizationRequestDto requestDto
    ) {

        return organizationService
                .updateOrganization(id, requestDto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOrganization(
            @PathVariable Long id
    ) {

        organizationService.deleteOrganization(id);
    }

    /**     * Assign User to Organization     */
    @PostMapping("/assign-user")
    public ResponseEntity<OrganizationResponseDto> assignUser(
            @Valid @RequestBody AssignUserRequest request) {
        OrganizationResponseDto result = organizationService.assignUser(request);
        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    /**     * Assign Department to Organization     */
    @PostMapping("/assign-department")
    public ResponseEntity<OrganizationResponseDto> assignDepartment(
            @Valid @RequestBody AssignDepartmentRequest request) {
        OrganizationResponseDto result = organizationService.assignDepartment(request);
        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    /**     * Assign Project to Organization     */
    @PostMapping("/assign-project")
    public ResponseEntity<OrganizationResponseDto> assignProject(
            @Valid @RequestBody AssignProjectRequest request) {
        OrganizationResponseDto result = organizationService.assignProject(request);
        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    /**     * Remove User from Organization     */
    @DeleteMapping("/{organizationId}/remove-user/{userId}")
    public ResponseEntity<OrganizationResponseDto> removeUser(
            @PathVariable Long organizationId,
            @PathVariable Long userId,
            HttpServletRequest httpRequest) {
        OrganizationResponseDto result = organizationService.removeUser(organizationId, userId);
        return ResponseEntity.ok(result);
    }

    /**
     * Remove Department from Organization
     */
    @DeleteMapping("/{organizationId}/remove-department/{departmentId}")
    public ResponseEntity<OrganizationResponseDto> removeDepartment(
            @PathVariable Long organizationId,
            @PathVariable Long departmentId,
            HttpServletRequest httpRequest) {
        OrganizationResponseDto result = organizationService.removeDepartment(organizationId, departmentId);
        return ResponseEntity.ok(result);
    }

    /**
     * Remove Project from Organization
     */
    @DeleteMapping("/{organizationId}/remove-project/{projectId}")
    public ResponseEntity<OrganizationResponseDto> removeProject(
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            HttpServletRequest httpRequest) {
        OrganizationResponseDto result = organizationService.removeProject(organizationId, projectId);
        return ResponseEntity.ok(result);
    }
}
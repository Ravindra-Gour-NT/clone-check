package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrganizationService {
    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private ProjectRepository projectRepository;

    /**     * Create a new organization     */
    @Transactional
    public OrganizationResponseDto createOrganization(
            OrganizationRequestDto requestDto
    ) {
        log.info("Creating new organization: {}", requestDto.getName());
        if (organizationRepository.existsByName(requestDto.getName())) {
            throw new IllegalArgumentException(
                    "Organization already exists with name: "
                            + requestDto.getName()
            );
        }

        Organization organization = Organization.builder()
                .name(requestDto.getName())
                .planType(requestDto.getPlanType() != null ? requestDto.getPlanType() : "STARTER")
                .status(requestDto.getStatus() != null ? requestDto.getStatus() : "ACTIVE")
                .build();

        Organization saved =
                organizationRepository.save(organization);
        log.debug("Organization created successfully with ID: {}", saved.getId());
        return mapToDto(saved);
    }

    public List<OrganizationResponseDto> getAllOrganizations() {

        return organizationRepository.findAllWithRelations()
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    public OrganizationResponseDto getOrganizationById(Long id) {

        Organization organization =
                organizationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + id
                                ));

        return mapToDto(organization);
    }

    @Transactional
    public OrganizationResponseDto updateOrganization(
            Long id,
            OrganizationRequestDto request
    ) {


        log.info("Updating organization with ID: {}", id);

        Organization existing = organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        if (request.getName() != null && !request.getName().equals(existing.getName())) {
            if (organizationRepository.existsByName(request.getName())) {
                throw new IllegalArgumentException("Organization with this name already exists");
            }
            existing.setName(request.getName());
        }

        if (request.getPlanType() != null) {
            existing.setPlanType(request.getPlanType());
        }

        if (request.getStatus() != null) {
            existing.setStatus(request.getStatus());
        }

        Organization updated = organizationRepository.save(existing);
        log.info("Organization updated successfully with ID: {}", id);

        return mapToDto(updated);
    }

    @Transactional
    public void deleteOrganization(Long id) {

        Organization organization =
                organizationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + id
                                ));

        organizationRepository.delete(organization);
    }

    /**     * Assign User to Organization     */
    @Transactional
    public OrganizationResponseDto assignUser(AssignUserRequest request) {
        log.info("Assigning user {} to organization {}", request.getUserId(), request.getOrganizationId());

        Organization organization = organizationRepository.findById(request.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Check if user is already assigned
        if (user.getOrganization() != null && user.getOrganization().getId().equals(organization.getId())) {
            log.warn("User {} is already assigned to organization {}", request.getUserId(), request.getOrganizationId());
            throw new IllegalArgumentException("User is already assigned to this organization");
        }

        // Assign user to organization
        user.setOrganization(organization);
        organization.getUsers().add(user);

        userRepository.save(user);
        organizationRepository.save(organization);

        log.info("User {} assigned to organization {} successfully", request.getUserId(), request.getOrganizationId());
        return mapToDto(organization);
    }

    /**     * Assign Department to Organization     */
    @Transactional
    public OrganizationResponseDto assignDepartment(AssignDepartmentRequest request) {
        log.info("Assigning department {} to organization {}", request.getDepartmentId(), request.getOrganizationId());

        Organization organization =organizationRepository.findById(request.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        // Check if department is already assigned
        if (department.getOrganization() != null && department.getOrganization().getId().equals(organization.getId())) {
            log.warn("Department {} is already assigned to organization {}", request.getDepartmentId(), request.getOrganizationId());
            throw new IllegalArgumentException("Department is already assigned to this organization");
        }

        // Assign department to organization
        department.setOrganization(organization);
        organization.getDepartments().add(department);

        departmentRepository.save(department);
        organizationRepository.save(organization);

        log.info("Department {} assigned to organization {} successfully", request.getDepartmentId(), request.getOrganizationId());
        return mapToDto(organization);
    }

    /**     * Assign Project to Organization     */
    @Transactional
    public OrganizationResponseDto assignProject(AssignProjectRequest request) {
        log.info("Assigning project {} to organization {}", request.getProjectId(), request.getOrganizationId());

        Organization organization = organizationRepository.findById(request.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        // Check if project is already assigned
        if (project.getOrganization() != null && project.getOrganization().getId().equals(organization.getId())) {
            log.warn("Project {} is already assigned to organization {}", request.getProjectId(), request.getOrganizationId());
            throw new IllegalArgumentException("Project is already assigned to this organization");
        }

        // Assign project to organization
        project.setOrganization(organization);
        organization.getProjects().add(project);

        projectRepository.save(project);
        organizationRepository.save(organization);

        log.info("Project {} assigned to organization {} successfully", request.getProjectId(), request.getOrganizationId());
        return mapToDto(organization);
    }

    /**     * Remove User from Organization     */
    @Transactional
    public OrganizationResponseDto removeUser(Long organizationId, Long userId) {
        log.info("Removing user {} from organization {}", userId, organizationId);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!organization.getUsers().contains(user)) {
            throw new IllegalArgumentException("User is not assigned to this organization");
        }

        organization.getUsers().remove(user);
        user.setOrganization(null);

        userRepository.save(user);
        organizationRepository.save(organization);

        log.info("User {} removed from organization {} successfully", userId, organizationId);
        return mapToDto(organization);
    }

    /**
     * Remove Department from Organization
     */
    @Transactional
    public OrganizationResponseDto removeDepartment(Long organizationId, Long departmentId) {
        log.info("Removing department {} from organization {}", departmentId, organizationId);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        if (!organization.getDepartments().contains(department)) {
            throw new IllegalArgumentException("Department is not assigned to this organization");
        }

        organization.getDepartments().remove(department);
        department.setOrganization(null);

        departmentRepository.save(department);
        organizationRepository.save(organization);

        log.info("Department {} removed from organization {} successfully", departmentId, organizationId);
        return mapToDto(organization);
    }

    /**
     * Remove Project from Organization
     */
    @Transactional
    public OrganizationResponseDto removeProject(Long organizationId, Long projectId) {
        log.info("Removing project {} from organization {}", projectId, organizationId);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        if (!organization.getProjects().contains(project)) {
            throw new IllegalArgumentException("Project is not assigned to this organization");
        }

        organization.getProjects().remove(project);
        project.setOrganization(null);

        projectRepository.save(project);
        organizationRepository.save(organization);

        log.info("Project {} removed from organization {} successfully", projectId, organizationId);
        return mapToDto(organization);
    }


    private OrganizationResponseDto mapToDto(
            Organization organization
    ) {

        return OrganizationResponseDto.builder()
                .id(organization.getId())
                .name(organization.getName())
                .planType(organization.getPlanType())
                .status(organization.getStatus())
                .userCount(organization.getUsers() != null ? organization.getUsers().size() : 0)
                .departmentCount(organization.getDepartments() != null ? organization.getDepartments().size() : 0)
                .projectCount(organization.getProjects() != null ? organization.getProjects().size() : 0)
                .createdAt(organization.getCreatedAt())
                .updatedAt(organization.getUpdatedAt())
                .build();
    }
}
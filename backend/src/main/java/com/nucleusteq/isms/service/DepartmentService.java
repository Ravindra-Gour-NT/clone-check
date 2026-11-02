package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentRenameRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.dto.DepartmentStatusRequestDto;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.utils.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    @Transactional
    public DepartmentResponseDto createDepartment(DepartmentRequestDto requestDto) {
        User actor = getCurrentUser();
        String name = requestDto.getName().trim();

        if (actor.getRole() == UserRole.PORTAL_ADMIN) {
            if (departmentRepository.existsGlobalName(name)
                    || departmentRepository.existsCustomNameAnywhere(name)) {
                throw new DuplicateResourceException(
                        "A global department with this name already exists"
                );
            }

            Department department = departmentRepository.save(
                    Department.builder()
                            .name(name)
                            .organization(null)
                            .build()
            );

            List<OrganizationDepartment> assignments = organizationRepository.findAll()
                    .stream()
                    .map(organization -> OrganizationDepartment.builder()
                            .organization(organization)
                            .department(department)
                            .isActive(true)
                            .build())
                    .toList();
            organizationDepartmentRepository.saveAll(assignments);

            return mapDepartment(department, null);
        }

        Organization organization = getOrganization(actor);
        if (organizationDepartmentRepository.existsDepartmentNameForOrganization(
                organization.getId(),
                name
        )) {
            throw new DuplicateResourceException(
                    "A department with this name already exists in your organization"
            );
        }

        Department department = departmentRepository.save(
                Department.builder()
                        .name(name)
                        .organization(organization)
                        .build()
        );
        OrganizationDepartment assignment =
                organizationDepartmentRepository.save(
                        OrganizationDepartment.builder()
                                .organization(organization)
                                .department(department)
                                .isActive(true)
                                .build()
                );
        return mapAssignment(assignment);
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponseDto> getAllDepartments() {
        User actor = getCurrentUser();
        if (actor.getRole() == UserRole.PORTAL_ADMIN) {
            return departmentRepository.findByOrganizationIsNullOrderByNameAsc()
                    .stream()
                    .map(department -> mapDepartment(department, null))
                    .toList();
        }

        Organization organization = getOrganization(actor);
        return organizationDepartmentRepository
                .findAllForOrganization(organization.getId())
                .stream()
                .map(this::mapAssignment)
                .toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponseDto getDepartmentById(Long id) {
        User actor = getCurrentUser();
        if (actor.getRole() == UserRole.PORTAL_ADMIN) {
            Department department = departmentRepository.findById(id)
                    .filter(item -> item.getOrganization() == null)
                    .orElseThrow(() -> departmentNotFound(id));
            return mapDepartment(department, null);
        }

        Organization organization = getOrganization(actor);
        OrganizationDepartment assignment =
                organizationDepartmentRepository
                        .findByDepartment_IdAndOrganization_Id(
                                id,
                                organization.getId()
                        )
                        .orElseThrow(() -> departmentNotFound(id));
        return mapAssignment(assignment);
    }

    @Transactional
    public DepartmentResponseDto updateDepartmentStatus(
            Long departmentId,
            DepartmentStatusRequestDto requestDto
    ) {
        User actor = getCurrentUser();
        if (actor.getRole() != UserRole.ORG_ADMIN) {
            throw new AccessDeniedException(
                    "Only organization admins can change department activation"
            );
        }

        Organization organization = getOrganization(actor);
        OrganizationDepartment assignment =
                organizationDepartmentRepository
                        .findByDepartment_IdAndOrganization_Id(
                                departmentId,
                                organization.getId()
                        )
                        .orElseThrow(() -> departmentNotFound(departmentId));

        assignment.setIsActive(requestDto.getIsActive());
        return mapAssignment(
                organizationDepartmentRepository.save(assignment)
        );
    }

    @Transactional
    public DepartmentResponseDto renameDepartment(
            Long departmentId,
            DepartmentRenameRequestDto requestDto
    ) {
        User actor = getCurrentUser();
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> departmentNotFound(departmentId));
        String name = requestDto.getName().trim();

        if (actor.getRole() == UserRole.PORTAL_ADMIN) {
            if (department.getOrganization() != null) {
                throw departmentNotFound(departmentId);
            }
            if (departmentRepository.existsGlobalNameExcludingId(name, departmentId)
                    || organizationDepartmentRepository
                            .existsCustomNameConflictForGlobalRename(departmentId, name)) {
                throw new DuplicateResourceException(
                        "A department with this name already exists"
                );
            }
            department.setName(name);
            return mapDepartment(departmentRepository.save(department), null);
        }

        Organization organization = getOrganization(actor);
        if (department.getOrganization() == null
                || !department.getOrganization().getId().equals(organization.getId())) {
            throw departmentNotFound(departmentId);
        }
        if (organizationDepartmentRepository
                .existsOtherDepartmentNameForOrganization(
                        organization.getId(),
                        departmentId,
                        name
                )) {
            throw new DuplicateResourceException(
                    "A department with this name already exists in your organization"
            );
        }

        department.setName(name);
        departmentRepository.save(department);
        OrganizationDepartment assignment =
                organizationDepartmentRepository
                        .findByDepartment_IdAndOrganization_Id(
                                departmentId,
                                organization.getId()
                        )
                        .orElseThrow(() -> departmentNotFound(departmentId));
        return mapAssignment(assignment);
    }

    private User getCurrentUser() {
        String email = SecurityUtils.getCurrentUserEmail();
        if (email == null || email.isBlank()) {
            throw new AccessDeniedException("Authenticated user is required");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException(
                        "Authenticated user was not found"
                ));
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AccessDeniedException("Inactive users cannot manage departments");
        }
        if (user.getRole() != UserRole.PORTAL_ADMIN
                && user.getRole() != UserRole.ORG_ADMIN) {
            throw new AccessDeniedException(
                    "Only portal admins and organization admins can manage departments"
            );
        }
        return user;
    }

    private Organization getOrganization(User user) {
        if (user.getOrganization() == null) {
            throw new AccessDeniedException(
                    "Organization admin is not associated with an organization"
            );
        }
        return user.getOrganization();
    }

    private ResourceNotFoundException departmentNotFound(Long id) {
        return new ResourceNotFoundException(
                "Department not found with id: " + id
        );
    }

    private DepartmentResponseDto mapAssignment(
            OrganizationDepartment assignment
    ) {
        return mapDepartment(assignment.getDepartment(), assignment);
    }

    private DepartmentResponseDto mapDepartment(
            Department department,
            OrganizationDepartment assignment
    ) {
        Organization organization = assignment != null
                ? assignment.getOrganization()
                : department.getOrganization();
        User headUser = assignment != null
                ? assignment.getHeadUser()
                : department.getHeadUser();

        return DepartmentResponseDto.builder()
                .id(department.getId())
                .organizationId(organization != null ? organization.getId() : null)
                .organizationName(organization != null ? organization.getName() : null)
                .name(department.getName())
                .global(department.getOrganization() == null)
                .active(assignment != null ? assignment.getIsActive() : null)
                .headUserId(headUser != null ? headUser.getUserId() : null)
                .headUserName(headUser != null ? headUser.getFullName() : null)
                .createdAt(department.getCreatedAt())
                .updatedAt(department.getUpdatedAt())
                .build();
    }
}

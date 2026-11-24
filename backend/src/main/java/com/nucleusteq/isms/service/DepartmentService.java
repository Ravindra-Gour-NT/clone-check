package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentRenameRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.dto.DepartmentStatusRequestDto;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.validation.DepartmentValidation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final UserRoleMappingRepository userRoleMappingRepository;
    private final DepartmentValidation departmentValidation;
    private final AuthorizationService authorizationService;

    @Transactional
    public DepartmentResponseDto createDepartment(DepartmentRequestDto requestDto) {
        getCurrentUser();
        String name = requestDto.getName().trim();

        if (isPortalAdmin()) {
            departmentValidation.validateGlobalNameAvailable(name);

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
            log.info(
                    "Global department created and assigned. departmentId={}, organizationCount={}",
                    department.getId(),
                    assignments.size()
            );

            return mapDepartment(department, null);
        }

        Organization organization = getOrganization();
        departmentValidation.validateCustomNameAvailable(organization.getId(), name);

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
        log.info(
                "Custom department created. departmentId={}, organizationId={}",
                department.getId(),
                organization.getId()
        );
        return mapAssignment(assignment);
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponseDto> getAllDepartments() {
        getCurrentUser();
        if (isPortalAdmin()) {
            List<DepartmentResponseDto> departments =
                    departmentRepository.findByOrganizationIsNullOrderByNameAsc()
                    .stream()
                    .map(department -> mapDepartment(department, null))
                    .toList();
            log.debug("Global department catalog viewed. count={}", departments.size());
            return departments;
        }

        Organization organization = getOrganization();
        List<DepartmentResponseDto> departments = organizationDepartmentRepository
                .findAllForOrganization(organization.getId())
                .stream()
                .map(this::mapAssignment)
                .toList();
        log.debug(
                "Organization departments viewed. organizationId={}, count={}",
                organization.getId(),
                departments.size()
        );
        return departments;
    }

    @Transactional(readOnly = true)
    public DepartmentResponseDto getDepartmentById(Long id) {
        getCurrentUser();
        if (isPortalAdmin()) {
            Department department = departmentRepository.findById(id)
                    .filter(item -> item.getOrganization() == null)
                    .orElseThrow(() -> departmentNotFound(id));
            log.debug("Global department viewed. departmentId={}", id);
            return mapDepartment(department, null);
        }

        Organization organization = getOrganization();
        OrganizationDepartment assignment =
                organizationDepartmentRepository
                        .findByDepartment_IdAndOrganization_Id(
                                id,
                                organization.getId()
                        )
                        .orElseThrow(() -> departmentNotFound(id));
        log.debug(
                "Organization department viewed. departmentId={}, organizationId={}",
                id,
                organization.getId()
        );
        return mapAssignment(assignment);
    }

    @Transactional
    public DepartmentResponseDto updateDepartmentStatus(
            Long departmentId,
            DepartmentStatusRequestDto requestDto
    ) {
        getCurrentUser();
        authorizationService.validateRole(UserRoleType.ORG_ADMIN);

        Organization organization = getOrganization();
        OrganizationDepartment assignment =
                organizationDepartmentRepository
                        .findByDepartment_IdAndOrganization_Id(
                                departmentId,
                                organization.getId()
                        )
                        .orElseThrow(() -> departmentNotFound(departmentId));

        boolean previousStatus = Boolean.TRUE.equals(assignment.getIsActive());
        assignment.setIsActive(requestDto.getIsActive());
        log.info(
                "Organization department activation changed. departmentId={}, organizationId={}, previousActive={}, active={}",
                departmentId,
                organization.getId(),
                previousStatus,
                requestDto.getIsActive()
        );
        return mapAssignment(
                organizationDepartmentRepository.save(assignment)
        );
    }

    @Transactional
    public DepartmentResponseDto renameDepartment(
            Long departmentId,
            DepartmentRenameRequestDto requestDto
    ) {
        getCurrentUser();
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> departmentNotFound(departmentId));
        String name = requestDto.getName().trim();

        if (isPortalAdmin()) {
            if (department.getOrganization() != null) {
                throw departmentNotFound(departmentId);
            }
            departmentValidation.validateGlobalRename(departmentId, name);
            department.setName(name);
            log.info("Global department renamed. departmentId={}", departmentId);
            return mapDepartment(departmentRepository.save(department), null);
        }

        Organization organization = getOrganization();
        if (department.getOrganization() == null
                || !department.getOrganization().getId().equals(organization.getId())) {
            throw departmentNotFound(departmentId);
        }
        departmentValidation.validateCustomRename(
                organization.getId(),
                departmentId,
                name
        );

        department.setName(name);
        departmentRepository.save(department);
        log.info(
                "Custom department renamed. departmentId={}, organizationId={}",
                departmentId,
                organization.getId()
        );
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
        AuthorizationContext context = authorizationService.getCurrentContext();
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN
        );
        User user = userRepository.findById(context.getUserId())
                .orElseThrow(() -> new AccessDeniedException(
                        "Authenticated user was not found"
                ));
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AccessDeniedException("Inactive users cannot manage departments");
        }
        return user;
    }

    private Organization getOrganization() {
        Long organizationId = authorizationService.getCurrentContext().getOrganizationId();
        if (organizationId == null) {
            throw new AccessDeniedException(
                    "Organization admin is not associated with an organization"
            );
        }
        authorizationService.validateOrganizationAccess(organizationId);
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new AccessDeniedException(
                        "Organization admin is not associated with an organization"
                ));
    }

    private boolean isPortalAdmin() {
        return authorizationService.getCurrentContext()
                .hasRole(UserRoleType.PORTAL_ADMIN);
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
        if (headUser == null && assignment != null) {
            headUser = userRoleMappingRepository
                    .findFirstByOrganization_IdAndDepartment_IdAndRole_NameInOrderByCreatedAtDescIdDesc(
                            assignment.getOrganization().getId(),
                            department.getId(),
                            List.of("DEPARTMENT_HEAD", "DEPT_HEAD"))
                    .map(mapping -> mapping.getUser())
                    .orElse(null);
        }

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

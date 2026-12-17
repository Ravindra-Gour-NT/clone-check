package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentRenameRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.dto.DepartmentStatusRequestDto;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.utils.AuditConstants;
import com.nucleusteq.isms.utils.SecurityUtils;
import com.nucleusteq.isms.validation.DepartmentValidation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
    private final AuditService auditService;

    @Transactional
    public DepartmentResponseDto createDepartment(DepartmentRequestDto requestDto) {
        User actor = getCurrentUser();
        String name = requestDto.getName().trim();

        if (actor.getRole() == UserRole.PORTAL_ADMIN) {
            departmentValidation.validateGlobalNameAvailable(name);

            Department department = departmentRepository.save(
                    Department.builder()
                            .name(name)
                            .organization(null)
                            .build()
            );
            auditService.record(
                    AuditConstants.ENTITY_DEPARTMENT,
                    department.getId(),
                    null,
                    AuditConstants.ACTION_CREATE,
                    null,
                    null,
                    AuditService.values("name", department.getName(), "global", true)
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

        Organization organization = getOrganization(actor);
        departmentValidation.validateCustomNameAvailable(organization.getId(), name);

        Department department = departmentRepository.save(
                Department.builder()
                        .name(name)
                        .organization(organization)
                        .build()
        );
        auditService.record(
                AuditConstants.ENTITY_DEPARTMENT,
                department.getId(),
                organization.getId(),
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values("name", department.getName(), "global", false)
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
        User actor = getCurrentReader();
        if (actor.getRole() == UserRole.PORTAL_ADMIN) {
            List<DepartmentResponseDto> departments =
                    departmentRepository.findByOrganizationIsNullOrderByNameAsc()
                    .stream()
                    .map(department -> mapDepartment(department, null))
                    .toList();
            log.debug("Global department catalog viewed. count={}", departments.size());
            return departments;
        }

        Organization organization = getOrganization(actor);
        List<DepartmentResponseDto> departments = mapAssignments(
                organizationDepartmentRepository.findAllForOrganization(organization.getId()));
        log.debug(
                "Organization departments viewed. organizationId={}, count={}",
                organization.getId(),
                departments.size()
        );
        return departments;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponseDto> getManagedDepartments() {
        User actor = getCurrentReader();
        Organization organization = getOrganization(actor);
        List<DepartmentResponseDto> departments = mapAssignments(
                organizationDepartmentRepository.findAllForOrganization(organization.getId()))
                .stream()
                .filter(department -> Boolean.TRUE.equals(department.getActive())
                        && actor.getUserId().equals(department.getHeadUserId()))
                .toList();
        log.debug("Managed departments viewed. organizationId={} userId={} count={}",
                organization.getId(), actor.getUserId(), departments.size());
        return departments;
    }

    @Transactional(readOnly = true)
    public DepartmentResponseDto getDepartmentById(Long id) {
        User actor = getCurrentReader();
        if (actor.getRole() == UserRole.PORTAL_ADMIN) {
            Department department = departmentRepository.findById(id)
                    .filter(item -> item.getOrganization() == null)
                    .orElseThrow(() -> departmentNotFound(id));
            log.debug("Global department viewed. departmentId={}", id);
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

        boolean previousStatus = Boolean.TRUE.equals(assignment.getIsActive());
        assignment.setIsActive(requestDto.getIsActive());
        log.info(
                "Organization department activation changed. departmentId={}, organizationId={}, previousActive={}, active={}",
                departmentId,
                organization.getId(),
                previousStatus,
                requestDto.getIsActive()
        );
        OrganizationDepartment saved = organizationDepartmentRepository.save(assignment);
        auditService.record(
                AuditConstants.ENTITY_DEPARTMENT,
                departmentId,
                organization.getId(),
                AuditConstants.ACTION_STATUS_CHANGE,
                null,
                AuditService.values("active", previousStatus),
                AuditService.values("active", requestDto.getIsActive())
        );
        return mapAssignment(saved);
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
            departmentValidation.validateGlobalRename(departmentId, name);
            String oldName = department.getName();
            department.setName(name);
            log.info("Global department renamed. departmentId={}", departmentId);
            auditService.record(
                    AuditConstants.ENTITY_DEPARTMENT,
                    departmentId,
                    null,
                    AuditConstants.ACTION_UPDATE,
                    null,
                    AuditService.values("name", oldName),
                    AuditService.values("name", name)
            );
            return mapDepartment(departmentRepository.save(department), null);
        }

        Organization organization = getOrganization(actor);
        if (department.getOrganization() == null
                || !department.getOrganization().getId().equals(organization.getId())) {
            throw departmentNotFound(departmentId);
        }
        departmentValidation.validateCustomRename(
                organization.getId(),
                departmentId,
                name
        );

        String oldName = department.getName();
        department.setName(name);
        departmentRepository.save(department);
        auditService.record(
                AuditConstants.ENTITY_DEPARTMENT,
                departmentId,
                organization.getId(),
                AuditConstants.ACTION_UPDATE,
                null,
                AuditService.values("name", oldName),
                AuditService.values("name", name)
        );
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

    /**
     * Read access: any active user. Portal admins read the global catalog; everyone else
     * reads their own organization's departments (e.g. Dept Heads populating user forms).
     */
    private User getCurrentReader() {
        String email = SecurityUtils.getCurrentUserEmail();
        if (email == null || email.isBlank()) {
            throw new AccessDeniedException("Authenticated user is required");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException(
                        "Authenticated user was not found"
                ));
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AccessDeniedException("Inactive users cannot access departments");
        }
        return user;
    }

    /** Manage access: portal admins and organization admins only. */
    private User getCurrentUser() {
        User user = getCurrentReader();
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
        User headUser = assignment.getHeadUser();
        if (headUser == null) {
            headUser = userRoleMappingRepository
                    .findFirstByOrganization_IdAndDepartment_IdAndRole_NameInOrderByCreatedAtDescIdDesc(
                            assignment.getOrganization().getId(),
                            assignment.getDepartment().getId(),
                            List.of("DEPARTMENT_HEAD", "DEPT_HEAD"))
                    .map(UserRoleMapping::getUser)
                    .orElse(null);
        }
        return mapDepartment(assignment.getDepartment(), assignment, headUser);
    }

    private DepartmentResponseDto mapDepartment(
            Department department,
            OrganizationDepartment assignment
    ) {
        User headUser = assignment == null
                ? department.getHeadUser()
                : assignment.getHeadUser();
        return mapDepartment(department, assignment, headUser);
    }

    private List<DepartmentResponseDto> mapAssignments(List<OrganizationDepartment> assignments) {
        List<Long> departmentsWithoutHead = assignments.stream()
                .filter(assignment -> assignment.getHeadUser() == null)
                .map(assignment -> assignment.getDepartment().getId())
                .toList();

        if (departmentsWithoutHead.isEmpty()) {
            return assignments.stream()
                    .map(assignment -> mapDepartment(
                            assignment.getDepartment(), assignment, assignment.getHeadUser()))
                    .toList();
        }

        Long organizationId = assignments.get(0).getOrganization().getId();
        Map<Long, User> roleAssignedHeads = userRoleMappingRepository.findLatestDepartmentHeads(
                        organizationId,
                        departmentsWithoutHead,
                        List.of("DEPARTMENT_HEAD", "DEPT_HEAD"))
                .stream()
                .collect(Collectors.toMap(
                        mapping -> mapping.getDepartment().getId(),
                        UserRoleMapping::getUser,
                        (first, ignored) -> first));

        return assignments.stream()
                .map(assignment -> {
                    User headUser = assignment.getHeadUser();
                    if (headUser == null) {
                        headUser = roleAssignedHeads.get(assignment.getDepartment().getId());
                    }
                    return mapDepartment(assignment.getDepartment(), assignment, headUser);
                })
                .toList();
    }

    private DepartmentResponseDto mapDepartment(
            Department department,
            OrganizationDepartment assignment,
            User headUser
    ) {
        Organization organization = assignment != null
                ? assignment.getOrganization()
                : department.getOrganization();
        if (headUser == null && assignment == null) headUser = department.getHeadUser();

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

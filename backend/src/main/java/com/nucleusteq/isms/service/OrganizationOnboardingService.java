package com.nucleusteq.isms.service;
import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.Address;
import com.nucleusteq.isms.model.Contact;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.AddressRepository;
import com.nucleusteq.isms.repository.ContactRepository;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
import com.nucleusteq.isms.repository.RoleRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.utils.AuditConstants;
import com.nucleusteq.isms.validation.OrganizationOnboardingValidation;
import com.nucleusteq.isms.validation.PasswordPolicy;
import com.nucleusteq.isms.exceptionhandler.*;
import com.nucleusteq.isms.enums.Status;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.nucleusteq.isms.dto.project.ProjectResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrganizationOnboardingService {
    private final OrganizationOnboardingValidation validation;
    private final OrganizationRepository organizationRepository;
    private final ProjectRepository projectRepository;
    private final DepartmentRepository departmentRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final AddressRepository addressRepository;
    private final ContactRepository contactRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleMappingRepository userRoleMappingRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetService passwordResetService;
    private final AuditService auditService;
    private final ProjectAllocationService projectAllocationService;

    // Onboard organization and create its admin
    @Transactional
    public OrganizationOnboardingResponse onboardOrganization(
            OrganizationOnboardingRequest request) {
        validation.validate(request);
        var orgRequest = request.getOrganization();
        var addressRequest = request.getAddress();
        var contactRequest = request.getContact();
        var adminRequest = request.getAdmin();
        Role orgAdminRole = roleRepository.findByName("ORG_ADMIN")
                .orElseThrow(() -> new IllegalStateException(
                        "ORG_ADMIN role not found in database"
                ));
        Organization organization = Organization.builder()
                .name(orgRequest.getName().trim())
                .planType(orgRequest.getPlanType())
                .status(Status.ACTIVE)
                .build();
        organization = organizationRepository.save(organization);
        Organization createdOrganization = organization;
        List<Department> globalDepartments =
                departmentRepository.findByOrganizationIsNullOrderByNameAsc();
        List<OrganizationDepartment> departmentMappings = globalDepartments.stream()
                .map(department -> OrganizationDepartment.builder()
                        .organization(createdOrganization)
                        .department(department)
                        .isActive(true)
                        .build())
                .toList();
        if (!departmentMappings.isEmpty()) {
            organizationDepartmentRepository.saveAll(departmentMappings);
        }
        log.info(
                "Global departments assigned during organization onboarding. organizationId={}, departmentCount={}",
                createdOrganization.getId(),
                departmentMappings.size()
        );
        Address address = Address.builder()
                .organization(organization)
                .addressLine(addressRequest.getAddressLine().trim())
                .city(addressRequest.getCity().trim())
                .state(normalizeOptional(addressRequest.getState()))
                .country(addressRequest.getCountry().trim())
                .zipPinCode(normalizeOptional(addressRequest.getZipPinCode()))
                .build();
        address = addressRepository.save(address);
        Contact contact = Contact.builder()
                .organization(organization)
                .name(contactRequest.getName().trim())
                .email(normalizeEmail(contactRequest.getEmail()))
                .phone(normalizeOptional(contactRequest.getPhone()))
                .build();
        contact = contactRepository.save(contact);
        User admin = User.builder()
                .firstName(adminRequest.getFirstName().trim())
                .middleName(normalizeOptional(adminRequest.getMiddleName()))
                .lastName(adminRequest.getLastName().trim())
                .email(normalizeEmail(adminRequest.getEmail()))
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .isActive(false)
                .build();
        admin = userRepository.save(admin);
        UserRoleMapping mapping = UserRoleMapping.builder()
                .user(admin)
                .role(orgAdminRole)
                .organization(organization)
                .department(null)
                .build();
        userRoleMappingRepository.save(mapping);
        ProjectResponse allottedProject = request.getInitialProject() == null
                ? null
                : projectAllocationService.allotProject(
                        organization.getId(),
                        request.getInitialProject()
                );
        auditService.record(
                AuditConstants.ENTITY_ORGANIZATION,
                organization.getId(),
                organization.getId(),
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "name", organization.getName(),
                        "status", organization.getStatus().name(),
                        "adminUserId", admin.getUserId(),
                        "globalDepartmentCount", departmentMappings.size()
                )
        );
        auditService.record(
                AuditConstants.ENTITY_USER,
                admin.getUserId(),
                organization.getId(),
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "email", admin.getEmail(),
                        "role", UserRole.ORG_ADMIN.name(),
                        "active", admin.getIsActive()
                )
        );
        passwordResetService.createAndSendResetToken(admin, true);
        log.info("Organization onboarded successfully. organizationId={}",
                organization.getId());
        OrganizationOnboardingResponse response = buildResponse(
                organization,
                address,
                contact,
                admin,
                "Organization onboarding successful"
        );
        response.setAllottedProject(allottedProject);
        return response;
    }

    // Get all organizations
    @Transactional(readOnly = true)
    public List<OrganizationSummaryResponse> getAllOrganizations() {

        log.info("Fetching all organizations");

        List<OrganizationSummaryResponse> organizations =
                toOrganizationSummaries(organizationRepository.findAll());

        log.info("Successfully fetched {} organizations", organizations.size());

        return organizations;
    }

    @Transactional(readOnly = true)
    public OrganizationPageResponse getOrganizationsPage(
            String search, String status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        Status selectedStatus = parseStatusFilter(status);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<Organization> organizations = organizationRepository.findAll(
                organizationSpecification(search, selectedStatus),
                pageable);

        long totalCount = 0;
        long activeCount = 0;
        long inactiveCount = 0;
        for (Object[] result : organizationRepository.countOrganizationsByStatus()) {
            Status organizationStatus = (Status) result[0];
            long count = ((Number) result[1]).longValue();
            totalCount += count;
            if (organizationStatus == Status.ACTIVE) {
                activeCount = count;
            } else if (organizationStatus == Status.INACTIVE) {
                inactiveCount = count;
            }
        }

        return OrganizationPageResponse.builder()
                .content(toOrganizationSummaries(organizations.getContent()))
                .page(organizations.getNumber())
                .size(organizations.getSize())
                .totalElements(organizations.getTotalElements())
                .totalPages(organizations.getTotalPages())
                .organizationCount(totalCount)
                .activeCount(activeCount)
                .inactiveCount(inactiveCount)
                .build();
    }

    private Specification<Organization> organizationSpecification(
            String search, Status status) {
        return (root, query, criteriaBuilder) -> {
                var predicates = new ArrayList<Predicate>();
            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }

            String normalizedSearch = search == null ? "" : search.trim();
            if (!normalizedSearch.isEmpty()) {
                String searchPattern = "%"
                        + normalizedSearch.toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_")
                        + "%";
                var matchingFields = new ArrayList<Predicate>();
                matchingFields.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("name")),
                        searchPattern,
                        '\\'));
                matchingFields.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("planType").as(String.class)),
                        searchPattern,
                        '\\'));
                matchingFields.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("status").as(String.class)),
                        searchPattern,
                        '\\'));
                try {
                    matchingFields.add(criteriaBuilder.equal(
                            root.get("id"), Long.parseLong(normalizedSearch)));
                } catch (NumberFormatException ignored) {
                    // A non-numeric search term cannot match the numeric ID.
                }
                predicates.add(criteriaBuilder.or(
                        matchingFields.toArray(new Predicate[0])));
            }
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Status parseStatusFilter(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        try {
            return Status.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Status must be ALL, ACTIVE, or INACTIVE", exception);
        }
    }

    private Set<Long> findOrganizationIdsWithProjects(List<Organization> organizations) {
        List<Long> organizationIds = organizations.stream()
                .map(Organization::getId)
                .toList();
        if (organizationIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(projectRepository.findOrganizationIdsWithProjects(organizationIds));
    }

    private List<OrganizationSummaryResponse> toOrganizationSummaries(
            List<Organization> organizations
    ) {
        if (organizations.isEmpty()) {
            return List.of();
        }
        List<Long> organizationIds = organizations.stream()
                .map(Organization::getId)
                .toList();
        Set<Long> organizationsWithProjects =
                findOrganizationIdsWithProjects(organizations);
        Map<Long, User> adminsByOrganization = new HashMap<>();
        userRepository.findByOrganization_IdInAndRoleOrderByUserIdAsc(
                        organizationIds,
                        UserRole.ORG_ADMIN
                )
                .forEach(admin -> adminsByOrganization.putIfAbsent(
                        admin.getOrganization().getId(),
                        admin
                ));

        return organizations.stream()
                .map(organization -> toOrganizationSummary(
                        organization,
                        organizationsWithProjects.contains(organization.getId()),
                        adminsByOrganization.get(organization.getId())
                ))
                .toList();
    }

    private OrganizationSummaryResponse toOrganizationSummary(
            Organization organization,
            boolean hasProject,
            User admin
    ) {
        return OrganizationSummaryResponse.builder()
                .id(organization.getId())
                .name(organization.getName())
                .planType(organization.getPlanType().name())
                .status(organization.getStatus().name())
                .adminName(admin != null ? admin.getFullName() : null)
                .adminEmail(admin != null ? admin.getEmail() : null)
                .adminOnboardingStatus(admin == null
                        ? "NOT_INVITED"
                        : Boolean.TRUE.equals(admin.getIsActive())
                                ? "PASSWORD_SET"
                                : "PASSWORD_PENDING")
                .hasProject(hasProject)
                .createdAt(organization.getCreatedAt())
                .build();
    }

    // Get organization by ID
    @Transactional(readOnly = true)
    public OrganizationOnboardingResponse getOrganizationById(Long id) {
        Organization organization = findOrganization(id);
        return buildResponseForOrganization(organization);
    }

    // Update organization name, plan, address and contact
    @Transactional
    public OrganizationOnboardingResponse updateOrganization(
            Long id,
            OrganizationUpdateRequest request) {
        Organization organization = findOrganization(id);
        String oldName = organization.getName();
        String oldPlanType = organization.getPlanType() != null
                ? organization.getPlanType().name()
                : null;
        String name = request.getName().trim();
        if (organizationRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateResourceException(
                    "Another organization already uses this name"
            );
        }
        organization.setName(name);
        organization.setPlanType(request.getPlanType());
        organization = organizationRepository.save(organization);
        Address address = addressRepository
                .findAll()
                .stream()
                .filter(a -> a.getOrganization().getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Organization address not found"
                ));
        String oldAddressLine = address.getAddressLine();
        String oldCity = address.getCity();
        String oldCountry = address.getCountry();
        var addressRequest = request.getAddress();
        address.setAddressLine(addressRequest.getAddressLine().trim());
        address.setCity(addressRequest.getCity().trim());
        address.setState(normalizeOptional(addressRequest.getState()));
        address.setCountry(addressRequest.getCountry().trim());
        address.setZipPinCode(normalizeOptional(addressRequest.getZipPinCode()));
        addressRepository.save(address);
        Contact contact = contactRepository
                .findAll()
                .stream()
                .filter(c -> c.getOrganization().getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Organization contact not found"
                ));
        String oldContactName = contact.getName();
        String oldContactEmail = contact.getEmail();
        var contactRequest = request.getContact();
        contact.setName(contactRequest.getName().trim());
        contact.setEmail(normalizeEmail(contactRequest.getEmail()));
        contact.setPhone(normalizeOptional(contactRequest.getPhone()));
        contactRepository.save(contact);
        auditService.record(
                AuditConstants.ENTITY_ORGANIZATION,
                organization.getId(),
                organization.getId(),
                AuditConstants.ACTION_UPDATE,
                null,
                AuditService.values(
                        "name", oldName,
                        "planType", oldPlanType,
                        "addressLine", oldAddressLine,
                        "city", oldCity,
                        "country", oldCountry,
                        "contactName", oldContactName,
                        "contactEmail", oldContactEmail
                ),
                AuditService.values(
                        "name", organization.getName(),
                        "planType", organization.getPlanType().name(),
                        "addressLine", address.getAddressLine(),
                        "city", address.getCity(),
                        "country", address.getCountry(),
                        "contactName", contact.getName(),
                        "contactEmail", contact.getEmail()
                )
        );
        User admin = findOrganizationAdmin(id);
        log.info("Organization updated successfully. organizationId={}", id);
        return buildResponse(organization, address, contact, admin, "Organization updated successfully");
    }

    // Delete organization
    @Transactional
    public void deleteOrganization(Long id) {
        Organization organization = findOrganization(id);
        /*
         * Check database foreign-key relationships before enabling
         * deletion in production. Organization may be referenced by
         * departments, projects, policies, audits or other records.
         */
        auditService.record(
                AuditConstants.ENTITY_ORGANIZATION,
                id,
                id,
                AuditConstants.ACTION_DELETE,
                null,
                AuditService.values(
                        "name", organization.getName(),
                        "status", organization.getStatus() != null
                                ? organization.getStatus().name()
                                : null
                ),
                null
        );
        organizationRepository.delete(organization);
        log.info("Organization deleted. organizationId={}", id);
    }
    // Find organization or return an error
    private Organization findOrganization(Long id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Organization not found: " + id
                ));
    }
    // Find the organization's admin
    private User findOrganizationAdmin(Long organizationId) {
        return userRepository.findByOrganization_IdAndRole(
                        organizationId,
                        UserRole.ORG_ADMIN
                )
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Organization admin not found for organization: "
                                + organizationId
                ));
    }
    // Build response for an existing organization
    private OrganizationOnboardingResponse buildResponseForOrganization(
            Organization organization) {
        Address address = addressRepository.findAll()
                .stream()
                .filter(a -> a.getOrganization().getId()
                        .equals(organization.getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Address not found for organization: "
                                + organization.getId()
                ));
        Contact contact = contactRepository.findAll()
                .stream()
                .filter(c -> c.getOrganization().getId()
                        .equals(organization.getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Contact not found for organization: "
                                + organization.getId()
                ));
        User admin = findOrganizationAdmin(organization.getId());
        return buildResponse(organization, address, contact, admin, "Organization fetched successfully");
    }
    // Map entities to response DTO
    private OrganizationOnboardingResponse buildResponse(
            Organization organization,
            Address address,
            Contact contact,
            User admin,
            String message) {
        return OrganizationOnboardingResponse.builder()
                .message(message)
                .organization(
                        OrganizationOnboardingResponse.OrganizationInfo.builder()
                                .id(organization.getId())
                                .name(organization.getName())
                                .planType(organization.getPlanType().name())
                                .status(organization.getStatus().name())
                                .createdAt(organization.getCreatedAt())
                                .updatedAt(organization.getUpdatedAt())
                                .build()
                )
                .address(
                        OrganizationOnboardingResponse.AddressInfo.builder()
                                .id(address.getId())
                                .addressLine(address.getAddressLine())
                                .city(address.getCity())
                                .state(address.getState())
                                .country(address.getCountry())
                                .zipPinCode(address.getZipPinCode())
                                .build()
                )
                .contact(
                        OrganizationOnboardingResponse.ContactInfo.builder()
                                .id(contact.getId())
                                .name(contact.getName())
                                .email(contact.getEmail())
                                .phone(contact.getPhone())
                                .build()
                )
                .admin(
                        OrganizationOnboardingResponse.AdminInfo.builder()
                                .userId(admin.getUserId())
                                .firstName(admin.getFirstName())
                                .lastName(admin.getLastName())
                                .email(admin.getEmail())
                                .role(admin.getRole().name())
                                .isActive(admin.getIsActive())
                                .build()
                )
                .build();
    }
    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public OrganizationAdminUpdateResponse updateOrganizationAdmin(
            Long organizationId,
            OrganizationAdminUpdateRequest request) {

        log.info(
                "Updating Org Admin for organization ID: {}",
                organizationId
        );

        // Find organization
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Organization not found with ID: " + organizationId
                        ));

        // Find the existing Org Admin
        User admin = userRepository
                .findByOrganization_IdAndRole(organizationId, UserRole.ORG_ADMIN)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Org Admin not found for organization ID: "
                                        + organizationId
                        ));
        String oldEmail = admin.getEmail();
        String oldFirstName = admin.getFirstName();
        String oldLastName = admin.getLastName();

        // Normalize and validate email uniqueness
        String updatedEmail = normalizeEmail(request.getEmail());
        boolean emailChanged = !updatedEmail.equals(normalizeEmail(admin.getEmail()));

        userRepository.findByEmail(updatedEmail)
                .filter(existingUser ->
                        !existingUser.getUserId().equals(admin.getUserId()))
                .ifPresent(existingUser -> {
                    throw new DuplicateResourceException(
                            "Email is already registered: " + updatedEmail
                    );
                });

        if (emailChanged
                && request.getPassword() != null
                && !request.getPassword().isBlank()) {
            throw new IllegalArgumentException(
                    "Do not provide a password when changing the Org Admin email; "
                            + "the new admin must use the emailed setup link"
            );
        }
        if (request.getPassword() != null
                && !request.getPassword().isBlank()
                && !PasswordPolicy.isValid(request.getPassword())) {
            throw new IllegalArgumentException(PasswordPolicy.MESSAGE);
        }

        // Update admin details
        admin.setFirstName(request.getFirstName().trim());
        admin.setMiddleName(normalizeOptional(request.getMiddleName()));
        admin.setLastName(request.getLastName().trim());
        admin.setEmail(updatedEmail);

        if (emailChanged) {
            admin.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            admin.setIsActive(false);
        } else if (request.getPassword() != null
                && !request.getPassword().isBlank()) {
            admin.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        User savedAdmin = userRepository.save(admin);
        auditService.record(
                AuditConstants.ENTITY_USER,
                savedAdmin.getUserId(),
                organizationId,
                emailChanged ? AuditConstants.ACTION_UPDATE : AuditConstants.ACTION_UPDATE,
                emailChanged ? "Org Admin email changed" : "Org Admin details updated",
                AuditService.values(
                        "email", oldEmail,
                        "firstName", oldFirstName,
                        "lastName", oldLastName
                ),
                AuditService.values(
                        "email", savedAdmin.getEmail(),
                        "firstName", savedAdmin.getFirstName(),
                        "lastName", savedAdmin.getLastName(),
                        "active", savedAdmin.getIsActive()
                )
        );
        if (emailChanged) {
            passwordResetService.createAndSendAdminEmailChangeToken(savedAdmin);
        }

        log.info(
                "Successfully updated Org Admin for organization ID: {}",
                organizationId
        );

        // Return response without password
        OrganizationOnboardingResponse.AdminInfo response =
                new OrganizationOnboardingResponse.AdminInfo();

        response.setUserId(savedAdmin.getUserId());
        response.setFirstName(savedAdmin.getFirstName());
        response.setLastName(savedAdmin.getLastName());
        response.setEmail(savedAdmin.getEmail());
        response.setRole(savedAdmin.getRole().name());

        return OrganizationAdminUpdateResponse.builder()
                .message("Organization Admin updated successfully")
                .admin(response)
                .build();
    }

    @Transactional
    public ApiResponse<OrganizationSummaryResponse> updateOrganizationStatus(
            Long id,
            Status status
    ) {
        Organization organization = organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Organization not found with ID: " + id
                ));

        String oldStatus = organization.getStatus().name();
        organization.setStatus(status);
        organization = organizationRepository.save(organization);
        if (status == Status.INACTIVE) {
            userRepository.findByOrganization_IdAndRole(id, UserRole.ORG_ADMIN)
                    .ifPresent(admin ->
                            passwordResetService.invalidateOutstandingTokensForUser(
                                    admin.getUserId()
                            )
                    );
        }
        auditService.record(
                AuditConstants.ENTITY_ORGANIZATION,
                id,
                id,
                AuditConstants.ACTION_STATUS_CHANGE,
                null,
                AuditService.values("status", oldStatus),
                AuditService.values("status", organization.getStatus().name())
        );

        OrganizationSummaryResponse response = toOrganizationSummary(
                organization,
                projectRepository.existsByOrganizationId(id),
                userRepository.findByOrganization_IdAndRole(id, UserRole.ORG_ADMIN)
                        .orElse(null)
        );

        log.info(
                "Organization status updated successfully. organizationId={}, status={}",
                id,
                status
        );

        return ApiResponse.success(
                "Organization status updated successfully",
                response
        );
    }
}
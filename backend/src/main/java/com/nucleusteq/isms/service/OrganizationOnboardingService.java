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
import com.nucleusteq.isms.repository.RoleRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.validation.OrganizationOnboardingValidation;
import com.nucleusteq.isms.validation.PasswordPolicy;
import com.nucleusteq.isms.exceptionhandler.*;
import com.nucleusteq.isms.enums.Status;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrganizationOnboardingService {
    private final OrganizationOnboardingValidation validation;
    private final OrganizationRepository organizationRepository;
    private final DepartmentRepository departmentRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final AddressRepository addressRepository;
    private final ContactRepository contactRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleMappingRepository userRoleMappingRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetService passwordResetService;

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
                .status(Status.INACTIVE)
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
        passwordResetService.createAndSendResetToken(admin, true);
        log.info("Organization onboarded successfully. organizationId={}",
                organization.getId());
        return buildResponse(organization, address, contact, admin, "Organization onboarding successful");
    }

    // Get a filtered page of organizations.
    @Transactional(readOnly = true)
    public Page<OrganizationSummaryResponse> getOrganizations(
            int page,
            int requestedSize,
            String search,
            Status status) {
        if (page < 0 || requestedSize < 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be positive"
            );
        }

        int size = Math.min(requestedSize, 50);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );
        String query = search == null ? "" : search.trim();

        Specification<Organization> filters = (root, criteriaQuery, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }

            if (!query.isEmpty()) {
                String searchPattern = "%" + query.toLowerCase(Locale.ROOT) + "%";
                List<Predicate> searchPredicates = new ArrayList<>();
                searchPredicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("name")),
                        searchPattern
                ));
                searchPredicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("planType").as(String.class)),
                        searchPattern
                ));
                searchPredicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("status").as(String.class)),
                        searchPattern
                ));
                try {
                    searchPredicates.add(criteriaBuilder.equal(
                            root.get("id"),
                            Long.valueOf(query)
                    ));
                } catch (NumberFormatException ignored) {
                    // Non-numeric searches match the text fields only.
                }
                predicates.add(criteriaBuilder.or(searchPredicates.toArray(new Predicate[0])));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
        Page<Organization> organizations =
                organizationRepository.findAll(filters, pageable);

        log.info(
                "Fetched organization page. page={} size={} resultCount={} totalElements={}",
                page,
                size,
                organizations.getNumberOfElements(),
                organizations.getTotalElements()
        );

        return organizations.map(organization -> OrganizationSummaryResponse.builder()
                .id(organization.getId())
                .name(organization.getName())
                .planType(organization.getPlanType().name())
                .status(organization.getStatus().name())
                .createdAt(organization.getCreatedAt())
                .build());
    }

    @Transactional(readOnly = true)
    public OrganizationSummaryCountsResponse getOrganizationSummary() {
        return new OrganizationSummaryCountsResponse(
                organizationRepository.count(),
                organizationRepository.countByStatus(Status.ACTIVE),
                organizationRepository.countByStatus(Status.INACTIVE)
        );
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
        var contactRequest = request.getContact();
        contact.setName(contactRequest.getName().trim());
        contact.setEmail(normalizeEmail(contactRequest.getEmail()));
        contact.setPhone(normalizeOptional(contactRequest.getPhone()));
        contactRepository.save(contact);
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

        organization.setStatus(status);
        organization = organizationRepository.save(organization);

        OrganizationSummaryResponse response =
                OrganizationSummaryResponse.builder()
                        .id(organization.getId())
                        .name(organization.getName())
                        .planType(organization.getPlanType().name())
                        .status(organization.getStatus().name())
                        .createdAt(organization.getCreatedAt())
                        .build();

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
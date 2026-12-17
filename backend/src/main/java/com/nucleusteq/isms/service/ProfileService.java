package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.profile.ChangePasswordRequest;
import com.nucleusteq.isms.dto.profile.ProfileResponse;
import com.nucleusteq.isms.dto.profile.UpdateProfileRequest;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository users;
    private final UserRoleMappingRepository roleMappings;
    private final AuthorizationService authorizationService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile() {
        Long userId = authorizationService.getCurrentUserId();

        User user = users.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        List<ProfileResponse.RoleAssignment> assignments =
                roleMappings.findByUser_UserId(userId)
                        .stream()
                        .map(mapping ->
                                ProfileResponse.RoleAssignment.builder()
                                        .role(mapping.getRole().getName())
                                        .departmentId(
                                                mapping.getDepartment() == null
                                                        ? null
                                                        : mapping.getDepartment().getId())
                                        .departmentName(
                                                mapping.getDepartment() == null
                                                        ? null
                                                        : mapping.getDepartment().getName())
                                        .build())
                        .distinct()
                        .toList();

        // Users without role-mapping rows (e.g. portal admins) still have a primary role on the user record.
        if (assignments.isEmpty() && user.getRole() != null) {
            assignments = List.of(
                    ProfileResponse.RoleAssignment.builder()
                            .role(user.getRole().name())
                            .build());
        }

        return ProfileResponse.builder()
                .userId(user.getUserId())
                .firstName(user.getFirstName())
                .middleName(user.getMiddleName())
                .lastName(user.getLastName())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .active(user.getIsActive())
                .createdAt(user.getCreatedAt())
                .organizationId(
                        user.getOrganization() == null
                                ? null
                                : user.getOrganization().getId())
                .organizationName(
                        user.getOrganization() == null
                                ? null
                                : user.getOrganization().getName())
                .roleAssignments(assignments)
                .build();
    }

    @Transactional
    public ProfileResponse updateMyProfile(UpdateProfileRequest request) {
        Long userId = authorizationService.getCurrentUserId();

        User user = users.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        String oldFirstName = user.getFirstName();
        String oldMiddleName = user.getMiddleName();
        String oldLastName = user.getLastName();
        user.setFirstName(request.getFirstName().trim());

        user.setMiddleName(
                request.getMiddleName() == null
                        || request.getMiddleName().isBlank()
                        ? null
                        : request.getMiddleName().trim());

        user.setLastName(request.getLastName().trim());

        users.save(user);
        auditService.record(
                com.nucleusteq.isms.utils.AuditConstants.ENTITY_USER,
                userId,
                user.getOrganization() != null ? user.getOrganization().getId() : null,
                com.nucleusteq.isms.utils.AuditConstants.ACTION_UPDATE,
                "Profile updated",
                AuditService.values(
                        "firstName", oldFirstName,
                        "middleName", oldMiddleName,
                        "lastName", oldLastName
                ),
                AuditService.values(
                        "firstName", user.getFirstName(),
                        "middleName", user.getMiddleName(),
                        "lastName", user.getLastName()
                )
        );

        return getMyProfile();
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        Long userId = authorizationService.getCurrentUserId();

        User user = users.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(
                request.getCurrentPassword(),
                user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect");
        }

        if (passwordEncoder.matches(
                request.getNewPassword(),
                user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must be different from the current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        users.save(user);
        auditService.record(
                com.nucleusteq.isms.utils.AuditConstants.ENTITY_USER,
                userId,
                user.getOrganization() != null ? user.getOrganization().getId() : null,
                com.nucleusteq.isms.utils.AuditConstants.ACTION_PASSWORD_CHANGE,
                "Password changed",
                null,
                null
        );
    }
}
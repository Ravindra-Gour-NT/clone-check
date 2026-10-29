package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.AuthResponse;
import com.nucleusteq.isms.dto.UserDto;
import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.utils.JwtTokenProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final JwtTokenProvider jwtTokenProvider;

    private final UserRoleMappingRepository userRoleMappingRepository;

    @Transactional(readOnly = true)
    public AuthResponse authenticateUser(UserLoginRequest request) {

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid email or password")
                );

        // verify password
        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword()
        )) {

            throw new IllegalArgumentException("Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        List<UserRoleMapping> roleMappings = userRoleMappingRepository
                .findByUser_UserId(user.getUserId());
        if (roleMappings.isEmpty()) {
            throw new AccessDeniedException("User is not assigned to an organization");
        }

        List<String> roles = roleMappings.stream()
                .map(mapping -> UserRoleType.valueOf(mapping.getRole().getName()).name())
                .distinct()
                .toList();
        boolean portalAdmin = roles.contains(UserRoleType.PORTAL_ADMIN.name());

        List<Long> organizationIds = roleMappings.stream()
                .map(UserRoleMapping::getOrganization)
                .filter(java.util.Objects::nonNull)
                .map(organization -> organization.getId())
                .distinct()
                .toList();
        boolean hasUnassignedMapping = roleMappings.stream()
                .anyMatch(mapping -> mapping.getOrganization() == null);

        Long organizationId;
        if (portalAdmin) {
            if (!organizationIds.isEmpty()) {
                throw new AccessDeniedException(
                        "Portal admin role mappings must not be assigned to an organization");
            }
            organizationId = null;
        } else if (hasUnassignedMapping || organizationIds.size() != 1) {
            log.error("User {} has role mappings across multiple organizations", user.getUserId());
            throw new AccessDeniedException(
                    "User must be assigned to exactly one organization");
        } else {
            organizationId = organizationIds.get(0);
        }

        List<Long> departmentIds = roleMappings.stream()
                .map(UserRoleMapping::getDepartment)
                .filter(java.util.Objects::nonNull)
                .map(department -> department.getId())
                .distinct()
                .toList();

        // generate JWT
        String token = jwtTokenProvider.generateToken(
                user.getUserId(),
                user.getEmail(),
                organizationId,
                roles,
                departmentIds,
                user.getFirstName(),
                user.getLastName()
        );

        log.info("User authenticated successfully: {}", user.getEmail());

        return AuthResponse.builder()
                .token(token)
                .expiresIn(jwtTokenProvider.getExpirationTimeMs())
                .userId(user.getUserId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .build();
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found")
                );

        return mapToUserDto(user);
    }

    @Transactional(readOnly = true)
    public UserDto getUserByEmail(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found")
                );

        return mapToUserDto(user);
    }

    private UserDto mapToUserDto(User user) {

        return UserDto.builder()
                .userId(user.getUserId())
                .firstName(user.getFirstName())
                .middleName(user.getMiddleName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
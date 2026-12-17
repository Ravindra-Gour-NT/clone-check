package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.users.AssignUserRoleRequest;
import com.nucleusteq.isms.dto.users.CreateUserRequest;
import com.nucleusteq.isms.dto.users.RoleResponse;
import com.nucleusteq.isms.dto.users.UpdateUserRequest;
import com.nucleusteq.isms.dto.users.UpdateUserStatusRequest;
import com.nucleusteq.isms.dto.users.UserResponse;
import com.nucleusteq.isms.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping
    public ResponseEntity<UserResponse> createUser(
            @PathVariable Long organizationId,
            @Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.createUser(organizationId, request));
    }

    @GetMapping("/roles")
    public List<RoleResponse> getRoles(@PathVariable Long organizationId) {
        return userService.getRoles(organizationId);
    }

    @GetMapping
    public Page<UserResponse> getUsers(
            @PathVariable Long organizationId,
            Pageable pageable) {
        return userService.getUsers(organizationId, null, null, pageable);
    }

    @GetMapping("/{userId:\\d+}")
    public UserResponse getUser(
            @PathVariable Long organizationId,
            @PathVariable Long userId) {
        return userService.getUserById(organizationId, userId);
    }

    @GetMapping("/{userId}/assignments")
    public UserResponse getUserAssignments(
            @PathVariable Long organizationId,
            @PathVariable Long userId) {
        return userService.getUserById(organizationId, userId);
    }

    @GetMapping("/by-role/{roleId}")
    public Page<UserResponse> getUsersByRole(
            @PathVariable Long organizationId,
            @PathVariable Long roleId,
            Pageable pageable) {
        return userService.getUsers(organizationId, null, roleId, pageable);
    }

    @GetMapping("/by-department/{departmentId}")
    public Page<UserResponse> getUsersByDepartment(
            @PathVariable Long organizationId,
            @PathVariable Long departmentId,
            Pageable pageable) {
        return userService.getUsers(organizationId, departmentId, null, pageable);
    }

    @GetMapping("/filter")
    public Page<UserResponse> filterUsers(
            @PathVariable Long organizationId,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) Long departmentId,
            Pageable pageable) {
        return userService.getUsers(organizationId, departmentId, roleId, pageable);
    }

    @PatchMapping("/{userId}")
    public UserResponse updateUser(
            @PathVariable Long organizationId,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserRequest request) {
        return userService.updateUser(organizationId, userId, request);
    }

    @PatchMapping("/{userId}/status")
    public UserResponse updateUserStatus(
            @PathVariable Long organizationId,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        return userService.updateUserStatus(organizationId, userId, request);
    }

    @PostMapping("/{userId}/assignments")
    public ResponseEntity<UserResponse> assignRole(
            @PathVariable Long organizationId,
            @PathVariable Long userId,
            @Valid @RequestBody AssignUserRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.assignRole(organizationId, userId, request));
    }
}

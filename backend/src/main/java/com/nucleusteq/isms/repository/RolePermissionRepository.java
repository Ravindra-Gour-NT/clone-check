package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.enums.PermissionType;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {
    
    // Find all permissions for a specific role
    List<RolePermission> findByRoleType(UserRoleType roleType);
    
    // Check if a role has a specific permission
    Optional<RolePermission> findByRoleTypeAndPermission(UserRoleType roleType, PermissionType permission);
    
    // Check if role has permission
    @Query("SELECT CASE WHEN COUNT(rp) > 0 THEN true ELSE false END " +
           "FROM RolePermission rp WHERE rp.roleType = ?1 AND rp.permission = ?2")
    boolean hasPermission(UserRoleType roleType, PermissionType permission);
    
    // Find all roles with a specific permission
    @Query("SELECT DISTINCT rp.roleType FROM RolePermission rp WHERE rp.permission = ?1")
    List<UserRoleType> findRolesWithPermission(PermissionType permission);
}
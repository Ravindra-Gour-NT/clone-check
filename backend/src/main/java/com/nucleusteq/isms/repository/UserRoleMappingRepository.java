package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.UserRoleMapping;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRoleMappingRepository
        extends JpaRepository<UserRoleMapping, Long> {

    @EntityGraph(attributePaths = {"role", "department"})
    List<UserRoleMapping> findByUser_UserId(Long userId);

    @EntityGraph(attributePaths = {"role", "department"})
    List<UserRoleMapping> findByUser_UserIdAndOrganization_Id(Long userId, Long organizationId);

    @EntityGraph(attributePaths = {"role", "department"})
    List<UserRoleMapping> findByUser_UserIdInAndOrganization_Id(
            Collection<Long> userIds, Long organizationId);

    @EntityGraph(attributePaths = {"user"})
    Optional<UserRoleMapping>
            findFirstByOrganization_IdAndDepartment_IdAndRole_NameInOrderByCreatedAtDescIdDesc(
                    Long organizationId,
                    Long departmentId,
                    Collection<String> roleNames);

    @EntityGraph(attributePaths = {"user", "role"})
    List<UserRoleMapping> findByOrganization_IdAndRole_Name(
            Long organizationId,
            String roleName);

    @Query("""
            SELECT mapping
            FROM UserRoleMapping mapping
            JOIN FETCH mapping.user
            JOIN FETCH mapping.department
            JOIN FETCH mapping.role role
            WHERE mapping.organization.id = :organizationId
              AND mapping.department.id IN :departmentIds
              AND role.name IN :roleNames
              AND NOT EXISTS (
                  SELECT newer.id
                  FROM UserRoleMapping newer
                  JOIN newer.role newerRole
                  WHERE newer.organization.id = mapping.organization.id
                    AND newer.department.id = mapping.department.id
                    AND newerRole.name IN :roleNames
                    AND (
                        newer.createdAt > mapping.createdAt
                        OR (newer.createdAt = mapping.createdAt AND newer.id > mapping.id)
                    )
              )
            """)
    List<UserRoleMapping> findLatestDepartmentHeads(
            @Param("organizationId") Long organizationId,
            @Param("departmentIds") Collection<Long> departmentIds,
            @Param("roleNames") Collection<String> roleNames);

    boolean existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartment_Id(
            Long userId, Long roleId, Long organizationId, Long departmentId);

    boolean existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartmentIsNull(
            Long userId, Long roleId, Long organizationId);
}
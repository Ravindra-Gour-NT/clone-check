package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.UserRoleMapping;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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

    boolean existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartment_Id(
            Long userId, Long roleId, Long organizationId, Long departmentId);

    boolean existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartmentIsNull(
            Long userId, Long roleId, Long organizationId);
}
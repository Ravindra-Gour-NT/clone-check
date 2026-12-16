package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmail(String email);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndUserIdNot(String email, Long userId);

    Optional<User> findByUserIdAndOrganization_Id(Long userId, Long organizationId);

    Page<User> findByOrganization_Id(Long organizationId, Pageable pageable);

    Page<User> findDistinctByOrganization_IdAndRoleMappings_Role_Id(
            Long organizationId, Long roleId, Pageable pageable);

    Page<User> findDistinctByOrganization_IdAndRoleMappings_Department_Id(
            Long organizationId, Long departmentId, Pageable pageable);

    Page<User> findDistinctByOrganization_IdAndRoleMappings_Department_IdIn(
            Long organizationId, Collection<Long> departmentIds, Pageable pageable);

    Page<User> findDistinctByOrganization_IdAndRoleMappings_Role_IdAndRoleMappings_Department_Id(
            Long organizationId, Long roleId, Long departmentId, Pageable pageable);

    Page<User> findDistinctByOrganization_IdAndRoleMappings_Role_IdAndRoleMappings_Department_IdIn(
            Long organizationId, Long roleId, Collection<Long> departmentIds, Pageable pageable);

    Optional<User> findByOrganization_IdAndRole(
            Long organizationId, UserRole role
    );

    List<User> findByOrganization_IdInAndRoleOrderByUserIdAsc(
            Collection<Long> organizationIds,
            UserRole role
    );

    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END "
            + "FROM User u LEFT JOIN u.organization o "
            + "WHERE u.email = :email AND u.isActive = true "
            + "AND (o.id IS NULL OR o.status = :activeStatus)")
    boolean isActiveForAuthentication(
            @Param("email") String email,
            @Param("activeStatus") Status activeStatus
    );
}
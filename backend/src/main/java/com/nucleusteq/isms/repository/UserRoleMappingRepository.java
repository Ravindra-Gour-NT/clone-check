package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.UserRoleMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRoleMappingRepository
        extends JpaRepository<UserRoleMapping, Long> {

    List<UserRoleMapping> findByUser_UserId(Long userId);

    List<UserRoleMapping> findByUser_UserIdAndOrganization_Id(Long userId, Long organizationId);

    Optional<UserRoleMapping> findByUser_UserIdAndRole_NameAndOrganization_Id(
            Long userId, String roleName, Long organizationId);
}
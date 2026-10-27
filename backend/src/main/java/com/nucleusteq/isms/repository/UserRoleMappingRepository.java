package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.UserRoleMapping;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleMappingRepository
        extends JpaRepository<UserRoleMapping, Long> {
}
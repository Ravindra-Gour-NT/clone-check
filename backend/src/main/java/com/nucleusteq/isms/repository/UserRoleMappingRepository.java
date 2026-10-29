package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.UserRoleMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserRoleMappingRepository extends JpaRepository<UserRoleMapping, Long> {

    List<UserRoleMapping> findByUser_UserId(Long userId);
}

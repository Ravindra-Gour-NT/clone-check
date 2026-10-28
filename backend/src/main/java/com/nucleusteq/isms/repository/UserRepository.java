package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    Optional<User> findByOrganization_IdAndRole(
            Long organizationId, UserRole role
    );
}
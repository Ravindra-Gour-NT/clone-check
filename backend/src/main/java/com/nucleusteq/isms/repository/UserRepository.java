package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    Optional<User> findByOrganization_IdAndRole(
            Long organizationId, UserRole role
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
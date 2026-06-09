package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationRepository
        extends JpaRepository<Organization, Long> {


    /**     * Find organization by name     */
    Optional<Organization> findByName(String name);

    /**     * Check if organization exists by name     */
    boolean existsByName(String name);

    /**     * Find all organizations by status     */
    List<Organization> findByStatus(String status);

    /**     * Find all active organizations     */
    List<Organization> findByStatusIgnoreCase(String status);

    /**     * Get organization with users, departments, and projects (eager loaded)     */
    @Query("SELECT DISTINCT o FROM Organization o " +
            "LEFT JOIN FETCH o.users " +
            "LEFT JOIN FETCH o.departments " +
            "LEFT JOIN FETCH o.projects " +
            "WHERE o.id = :id")
    Optional<Organization> findByIdWithRelations(@Param("id") Long id);

    /**     * Get all organizations with relations     */
    @Query("SELECT DISTINCT o FROM Organization o " +
            "LEFT JOIN FETCH o.users " +
            "LEFT JOIN FETCH o.departments " +
            "LEFT JOIN FETCH o.projects")
    List<Organization> findAllWithRelations();
    
}
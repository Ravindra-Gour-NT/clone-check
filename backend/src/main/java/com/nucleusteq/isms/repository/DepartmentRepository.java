package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository
        extends JpaRepository<Department, Long> {

    List<Department> findByOrganizationIsNullOrderByNameAsc();

    Optional<Department> findByIdAndOrganization_Id(
            Long departmentId,
            Long organizationId
    );

    @Query("""
            SELECT COUNT(d) > 0
            FROM Department d
            WHERE d.organization IS NULL
              AND LOWER(TRIM(d.name)) = LOWER(TRIM(:name))
            """)
    boolean existsGlobalName(@Param("name") String name);

    @Query("""
            SELECT COUNT(d) > 0
            FROM Department d
            WHERE d.organization IS NOT NULL
              AND LOWER(TRIM(d.name)) = LOWER(TRIM(:name))
            """)
    boolean existsCustomNameAnywhere(@Param("name") String name);

    @Query("""
            SELECT COUNT(d) > 0
            FROM Department d
            WHERE d.organization IS NULL
              AND d.id <> :departmentId
              AND LOWER(TRIM(d.name)) = LOWER(TRIM(:name))
            """)
    boolean existsGlobalNameExcludingId(
            @Param("name") String name,
            @Param("departmentId") Long departmentId
    );
}
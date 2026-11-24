package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.OrganizationDepartment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrganizationDepartmentRepository
        extends JpaRepository<OrganizationDepartment, Long> {

    @EntityGraph(attributePaths = {"organization", "department", "headUser"})
    @Query("""
            SELECT od
            FROM OrganizationDepartment od
            WHERE od.organization.id = :organizationId
            ORDER BY od.department.name
            """)
    List<OrganizationDepartment> findAllForOrganization(
            @Param("organizationId") Long organizationId
    );

    @EntityGraph(attributePaths = {"organization", "department", "headUser"})
    Optional<OrganizationDepartment> findByDepartment_IdAndOrganization_Id(
            Long departmentId,
            Long organizationId
    );

    Optional<OrganizationDepartment> findByDepartment_IdAndOrganization_IdAndIsActiveTrue(
            Long departmentId,
            Long organizationId
    );

    @EntityGraph(attributePaths = {"organization", "department", "headUser"})
    List<OrganizationDepartment> findByDepartment_Id(Long departmentId);

    @Query("""
            SELECT COUNT(od) > 0
            FROM OrganizationDepartment od
            WHERE od.organization.id = :organizationId
              AND LOWER(TRIM(od.department.name)) = LOWER(TRIM(:name))
            """)
    boolean existsDepartmentNameForOrganization(
            @Param("organizationId") Long organizationId,
            @Param("name") String name
    );

    @Query("""
            SELECT COUNT(od) > 0
            FROM OrganizationDepartment od
            WHERE od.organization.id = :organizationId
              AND od.department.id <> :departmentId
              AND LOWER(TRIM(od.department.name)) = LOWER(TRIM(:name))
            """)
    boolean existsOtherDepartmentNameForOrganization(
            @Param("organizationId") Long organizationId,
            @Param("departmentId") Long departmentId,
            @Param("name") String name
    );

    @Query("""
            SELECT COUNT(od) > 0
            FROM OrganizationDepartment od
            WHERE od.department.id = :departmentId
              AND EXISTS (
                  SELECT other.id
                  FROM Department other
                  WHERE other.organization.id = od.organization.id
                    AND LOWER(TRIM(other.name)) = LOWER(TRIM(:name))
              )
            """)
    boolean existsCustomNameConflictForGlobalRename(
            @Param("departmentId") Long departmentId,
            @Param("name") String name
    );

}

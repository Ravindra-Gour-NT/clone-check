package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.dto.ControlDepartmentAssignmentDto;
import com.nucleusteq.isms.model.ProjectControl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectControlRepository extends JpaRepository<ProjectControl, Long> {

    List<ProjectControl> findByProjectId(Long projectId);

    @EntityGraph(attributePaths = {"controlLibrary", "assignedDept", "assignedUser", "policy"})
    Page<ProjectControl> findByProjectId(Long projectId, Pageable pageable);

    @EntityGraph(attributePaths = {"controlLibrary", "assignedDept", "assignedUser", "policy"})
    @Query("""
            SELECT pc FROM ProjectControl pc
            WHERE pc.project.id = :projectId
              AND (:includeDisabled = true OR pc.isDisabled = false)
              AND (:status IS NULL OR pc.currentStatus = :status)
              AND (:deptId IS NULL OR pc.assignedDept.id = :deptId)
            """)
    Page<ProjectControl> findFilteredByProjectId(
            @Param("projectId") Long projectId,
            @Param("includeDisabled") boolean includeDisabled,
            @Param("status") String status,
            @Param("deptId") Long deptId,
            Pageable pageable);

    @EntityGraph(attributePaths = {"controlLibrary", "assignedDept", "assignedUser", "policy"})
    @Query("""
            SELECT pc FROM ProjectControl pc
            WHERE pc.project.id = :projectId
              AND pc.assignedDept.id IN :departmentIds
              AND (:includeDisabled = true OR pc.isDisabled = false)
              AND (:status IS NULL OR pc.currentStatus = :status)
              AND (:deptId IS NULL OR pc.assignedDept.id = :deptId)
            """)
    Page<ProjectControl> findFilteredByProjectAndDepartments(
            @Param("projectId") Long projectId,
            @Param("departmentIds") Collection<Long> departmentIds,
            @Param("includeDisabled") boolean includeDisabled,
            @Param("status") String status,
            @Param("deptId") Long deptId,
            Pageable pageable);

    Optional<ProjectControl> findByIdAndProjectId(Long id, Long projectId);

    /** Work queue across all non-archived projects of an organization, oldest first. */
    @EntityGraph(attributePaths = {"project", "controlLibrary", "assignedDept", "assignedUser"})
    @Query("""
            SELECT pc FROM ProjectControl pc
            WHERE pc.organization.id = :orgId
              AND pc.isDisabled = false
              AND pc.currentStatus IN :statuses
              AND pc.project.status <> 'ARCHIVED'
            ORDER BY pc.updatedAt ASC
            """)
    List<ProjectControl> findQueue(@Param("orgId") Long orgId,
                                   @Param("statuses") Collection<String> statuses);

    /** Same queue restricted to the given departments (Dept Head / Dept Internal Auditor). */
    @EntityGraph(attributePaths = {"project", "controlLibrary", "assignedDept", "assignedUser"})
    @Query("""
            SELECT pc FROM ProjectControl pc
            WHERE pc.organization.id = :orgId
              AND pc.isDisabled = false
              AND pc.currentStatus IN :statuses
              AND pc.project.status <> 'ARCHIVED'
              AND pc.assignedDept.id IN :deptIds
            ORDER BY pc.updatedAt ASC
            """)
    List<ProjectControl> findQueueForDepartments(@Param("orgId") Long orgId,
                                                 @Param("statuses") Collection<String> statuses,
                                                 @Param("deptIds") Collection<Long> deptIds);

    List<ProjectControl> findByIdInAndProjectId(List<Long> ids, Long projectId);

    List<ProjectControl> findByOrganizationId(Long organizationId);

    @EntityGraph(attributePaths = {"project", "controlLibrary", "controlLibrary.policy", "assignedDept", "policy"})
    @Query("""
            SELECT DISTINCT pc FROM ProjectControl pc
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.project.status <> 'ARCHIVED'
            """)
    List<ProjectControl> findCatalogScopeForOrganization(
            @Param("organizationId") Long organizationId);

    @EntityGraph(attributePaths = {"project", "controlLibrary", "controlLibrary.policy", "assignedDept", "policy"})
    @Query("""
            SELECT DISTINCT pc FROM ProjectControl pc
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.project.status <> 'ARCHIVED'
              AND pc.assignedDept.id IN :departmentIds
            """)
    List<ProjectControl> findCatalogScopeForDepartments(
            @Param("organizationId") Long organizationId,
            @Param("departmentIds") Collection<Long> departmentIds);

    @Query("""
            SELECT DISTINCT
                pc.controlLibrary.code AS controlCode,
                COALESCE(projectPolicy.policyId, libraryPolicy.policyId) AS policyId
            FROM ProjectControl pc
            LEFT JOIN pc.policy projectPolicy
            LEFT JOIN pc.controlLibrary library
            LEFT JOIN library.policy libraryPolicy
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.project.status <> 'ARCHIVED'
            """)
    List<ProjectControlCatalogProjection> findDashboardCatalogScopeForOrganization(
            @Param("organizationId") Long organizationId);

    @Query("""
            SELECT DISTINCT
                pc.controlLibrary.code AS controlCode,
                COALESCE(projectPolicy.policyId, libraryPolicy.policyId) AS policyId
            FROM ProjectControl pc
            LEFT JOIN pc.policy projectPolicy
            LEFT JOIN pc.controlLibrary library
            LEFT JOIN library.policy libraryPolicy
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.project.status <> 'ARCHIVED'
              AND pc.assignedDept.id IN :departmentIds
            """)
    List<ProjectControlCatalogProjection> findDashboardCatalogScopeForDepartments(
            @Param("organizationId") Long organizationId,
            @Param("departmentIds") Collection<Long> departmentIds);

    List<ProjectControl> findByAssignedDeptId(Long departmentId);

    List<ProjectControl> findByProjectIdAndAssignedDeptId(Long projectId, Long departmentId);

    @EntityGraph(attributePaths = {"project", "controlLibrary", "assignedDept", "assignedUser"})
    @Query("""
            SELECT pc FROM ProjectControl pc
            WHERE pc.project.id = :projectId
              AND pc.isDisabled = false
              AND pc.assignedDept IS NOT NULL
            """)
    List<ProjectControl> findActiveDepartmentAssignedControlsByProjectId(
            @Param("projectId") Long projectId);

    @EntityGraph(attributePaths = {"project", "controlLibrary", "assignedDept", "assignedUser"})
    @Query("""
            SELECT pc FROM ProjectControl pc
            WHERE pc.project.id = :projectId
              AND pc.assignedDept.id = :departmentId
              AND pc.isDisabled = false
            """)
    List<ProjectControl> findActiveControlsByProjectAndDepartment(
            @Param("projectId") Long projectId,
            @Param("departmentId") Long departmentId);

    @Query("SELECT pc FROM ProjectControl pc WHERE pc.assignedUser.userId = :userId")
    List<ProjectControl> findByAssignedUserId(@Param("userId") Long userId);

    @EntityGraph(attributePaths = {"project", "controlLibrary", "assignedDept", "policy"})
    @Query("SELECT pc FROM ProjectControl pc WHERE pc.assignedUser.userId = :userId AND pc.isDisabled = false ORDER BY pc.updatedAt DESC")
    List<ProjectControl> findActiveTasksByAssignedUserId(@Param("userId") Long userId);

    long countByProjectId(Long projectId);

    long countByProjectIdAndCurrentStatus(Long projectId, String currentStatus);

    long countByProjectIdAndIsDisabled(Long projectId, Boolean isDisabled);

    boolean existsByProjectIdAndControlLibraryId(Long projectId, Long controlLibId);

    boolean existsByProjectIdAndControlLibraryIdAndAssignedDeptId(Long projectId, Long controlLibId, Long deptId);

    List<ProjectControl> findAllByProjectIdAndControlLibraryId(Long projectId, Long controlLibId);

    @Query("SELECT pc FROM ProjectControl pc WHERE pc.project.id = :projectId AND pc.controlLibrary.id = :controlLibId")
    Optional<ProjectControl> findByProjectIdAndControlLibraryId(@Param("projectId") Long projectId, @Param("controlLibId") Long controlLibId);

    @EntityGraph(attributePaths = {"project", "controlLibrary"})
    @Query("""
            SELECT pc FROM ProjectControl pc
            WHERE pc.organization.id = :organizationId
              AND pc.controlLibrary.code = :controlCode
              AND pc.project.status <> 'ARCHIVED'
            ORDER BY pc.project.createdAt DESC
            """)
    List<ProjectControl> findEvidenceProjectOptions(
            @Param("organizationId") Long organizationId,
            @Param("controlCode") String controlCode);

    @Query("""
            SELECT DISTINCT pc.controlLibrary.code, pc.project.name
            FROM ProjectControl pc
            WHERE pc.controlLibrary.code IN :controlCodes
              AND pc.project.status <> 'ARCHIVED'
            """)
    List<Object[]> findProjectNamesByControlCodes(
            @Param("controlCodes") Collection<String> controlCodes);

    @Query("""
            SELECT DISTINCT pc.controlLibrary.code, pc.project.name
            FROM ProjectControl pc
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.controlLibrary.code IN :controlCodes
              AND pc.project.status <> 'ARCHIVED'
            """)
    List<Object[]> findProjectNamesByOrganizationAndControlCodes(
            @Param("organizationId") Long organizationId,
            @Param("controlCodes") Collection<String> controlCodes);

    @Query("""
            SELECT DISTINCT pc.controlLibrary.code, pc.project.name
            FROM ProjectControl pc
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.assignedDept.id IN :departmentIds
              AND pc.controlLibrary.code IN :controlCodes
              AND pc.project.status <> 'ARCHIVED'
            """)
    List<Object[]> findProjectNamesByDepartmentAndControlCodes(
            @Param("organizationId") Long organizationId,
            @Param("departmentIds") Collection<Long> departmentIds,
            @Param("controlCodes") Collection<String> controlCodes);

    @Query("""
            SELECT DISTINCT new com.nucleusteq.isms.dto.ControlDepartmentAssignmentDto(
                pc.project.name, pc.organization.name, pc.assignedDept.name)
            FROM ProjectControl pc
            WHERE pc.controlLibrary.code = :controlCode
              AND pc.assignedDept IS NOT NULL
              AND pc.project.status <> 'ARCHIVED'
            ORDER BY pc.project.name, pc.organization.name, pc.assignedDept.name
            """)
    List<ControlDepartmentAssignmentDto> findDepartmentAssignmentsByControlCode(
            @Param("controlCode") String controlCode);

    @Query("""
            SELECT DISTINCT new com.nucleusteq.isms.dto.ControlDepartmentAssignmentDto(
                pc.project.name, pc.organization.name, pc.assignedDept.name)
            FROM ProjectControl pc
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.controlLibrary.code = :controlCode
              AND pc.assignedDept IS NOT NULL
              AND pc.project.status <> 'ARCHIVED'
            ORDER BY pc.project.name, pc.organization.name, pc.assignedDept.name
            """)
    List<ControlDepartmentAssignmentDto> findDepartmentAssignmentsByOrganizationAndControlCode(
            @Param("organizationId") Long organizationId,
            @Param("controlCode") String controlCode);

    @Query("""
            SELECT DISTINCT new com.nucleusteq.isms.dto.ControlDepartmentAssignmentDto(
                pc.project.name, pc.organization.name, pc.assignedDept.name)
            FROM ProjectControl pc
            WHERE pc.organization.id = :organizationId
              AND pc.project.organization.id = :organizationId
              AND pc.assignedDept.id IN :departmentIds
              AND pc.controlLibrary.code = :controlCode
              AND pc.project.status <> 'ARCHIVED'
            ORDER BY pc.project.name, pc.organization.name, pc.assignedDept.name
            """)
    List<ControlDepartmentAssignmentDto> findDepartmentAssignmentsByDepartmentAndControlCode(
            @Param("organizationId") Long organizationId,
            @Param("departmentIds") Collection<Long> departmentIds,
            @Param("controlCode") String controlCode);
}

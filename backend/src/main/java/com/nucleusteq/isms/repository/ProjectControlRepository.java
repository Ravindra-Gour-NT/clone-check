package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectControl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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

    Optional<ProjectControl> findByIdAndProjectId(Long id, Long projectId);

    List<ProjectControl> findByIdInAndProjectId(List<Long> ids, Long projectId);

    List<ProjectControl> findByOrganizationId(Long organizationId);

    List<ProjectControl> findByAssignedDeptId(Long departmentId);

    List<ProjectControl> findByProjectIdAndAssignedDeptId(Long projectId, Long departmentId);

    @Query("SELECT pc FROM ProjectControl pc WHERE pc.assignedUser.userId = :userId")
    List<ProjectControl> findByAssignedUserId(@Param("userId") Long userId);

    @EntityGraph(attributePaths = {"project", "controlLibrary", "assignedDept", "policy"})
    @Query("SELECT pc FROM ProjectControl pc WHERE pc.assignedUser.userId = :userId AND pc.isDisabled = false ORDER BY pc.updatedAt DESC")
    List<ProjectControl> findActiveTasksByAssignedUserId(@Param("userId") Long userId);

    long countByProjectId(Long projectId);

    long countByProjectIdAndCurrentStatus(Long projectId, String currentStatus);

    long countByProjectIdAndIsDisabled(Long projectId, Boolean isDisabled);

    boolean existsByProjectIdAndControlLibraryId(Long projectId, Long controlLibId);

    @Query("SELECT pc FROM ProjectControl pc WHERE pc.project.id = :projectId AND pc.controlLibrary.id = :controlLibId")
    Optional<ProjectControl> findByProjectIdAndControlLibraryId(@Param("projectId") Long projectId, @Param("controlLibId") Long controlLibId);
}

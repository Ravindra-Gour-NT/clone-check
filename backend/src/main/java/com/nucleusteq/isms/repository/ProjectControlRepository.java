package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectControl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectControlRepository extends JpaRepository<ProjectControl, Long> {

    List<ProjectControl> findByProjectId(Long projectId);

    Page<ProjectControl> findByProjectId(Long projectId, Pageable pageable);

    List<ProjectControl> findByOrganizationId(Long organizationId);

    List<ProjectControl> findByAssignedDeptId(Long departmentId);

    @Query("SELECT pc FROM ProjectControl pc WHERE pc.assignedUser.userId = :userId")
    List<ProjectControl> findByAssignedUserId(@Param("userId") Long userId);

    long countByProjectId(Long projectId);

    long countByProjectIdAndCurrentStatus(Long projectId, String currentStatus);

    long countByProjectIdAndIsDisabled(Long projectId, Boolean isDisabled);

    @Query("SELECT pc FROM ProjectControl pc WHERE pc.project.id = :projectId AND pc.controlLibrary.id = :controlLibId")
    Optional<ProjectControl> findByProjectIdAndControlLibraryId(@Param("projectId") Long projectId, @Param("controlLibId") Long controlLibId);
}

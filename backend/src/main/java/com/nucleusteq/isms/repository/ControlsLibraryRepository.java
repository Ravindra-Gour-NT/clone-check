package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ControlsLibrary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ControlsLibraryRepository extends JpaRepository<ControlsLibrary, Long> {

    Optional<ControlsLibrary> findByCode(String code);

    boolean existsByCode(String code);

    List<ControlsLibrary> findByFrameworkIgnoreCase(String framework);

    @Query("SELECT c FROM ControlsLibrary c WHERE c.organization.id = :orgId OR c.organization IS NULL")
    List<ControlsLibrary> findAccessibleControls(@Param("orgId") Long orgId);

    List<ControlsLibrary> findByOrganizationIsNull();
}

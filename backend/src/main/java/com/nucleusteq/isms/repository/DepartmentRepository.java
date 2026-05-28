package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DepartmentRepository
        extends JpaRepository<Department, Long> {

    List<Department> findByOrganizationId(Long organizationId);

    boolean existsByName(String name);
}
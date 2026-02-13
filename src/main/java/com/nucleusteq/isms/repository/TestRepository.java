package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.TestEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestRepository extends JpaRepository<TestEntity, Integer>{
}


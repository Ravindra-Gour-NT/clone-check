package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Address;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AddressRepository extends JpaRepository<Address, Long> {
    Optional<Address> findByOrganization_Id(Long organizationId);
}
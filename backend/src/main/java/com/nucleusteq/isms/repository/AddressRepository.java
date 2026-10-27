package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Address;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AddressRepository extends JpaRepository<Address, Long> {
}
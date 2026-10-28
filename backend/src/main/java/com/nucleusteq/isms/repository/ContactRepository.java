package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.Contact;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactRepository extends JpaRepository<Contact, Long> {
}
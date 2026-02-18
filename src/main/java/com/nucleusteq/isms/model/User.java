package com.nucleusteq.isms.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@JsonIgnoreProperties({"password"})
@Entity
@Table(name = "users")
@Data
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "middle_name")
    private String middleName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name="role", nullable = false)
    private UserRole role;

    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    public enum UserRole {
        ADMIN,
        DEPARTMENT_HEAD,
        INTERNAL_AUDITOR,
        CONTRIBUTOR,
        EXTERNAL_AUDITOR
    }

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

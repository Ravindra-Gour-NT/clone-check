package com.nucleusteq.isms.model;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.cglib.core.Local;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor

@Entity
@Table(name = "control_families")
@Getter
@Setter
public class ControlFamily {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "control_family_id")
    private Long controlFamilyId;

    private Long policyId;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

//    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private Long createdBy;

    @Column(nullable = false)
    private Long updatedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        status = "active";
        createdBy = 1L;  //adding 1L because we need to fetch the user for these fields
        updatedBy = 1L;  //the user will be fetched from the current session
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
        updatedBy = 1L;
    }
//
//    public enum Status {
//        active,
//        inactive
//    }


//    public enum Status {
//        ACTIVE,
//        INACTIVE;
//
//        public static Status fromString(String status) {
//            if (status != null) {
//                for (Status s : Status.values()) {
//                    if (s.name().equalsIgnoreCase(status)) {
//                        return s;
//                    }
//                }
//            }
//            throw new IllegalArgumentException("No enum constant for status: " + status);
//        }
//    }


}














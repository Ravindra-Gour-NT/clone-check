package com.nucleusteq.isms.model;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "test_entity")
public class TestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private String name;

    private int age;


}

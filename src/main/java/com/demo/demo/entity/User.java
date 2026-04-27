package com.demo.demo.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "users")
@Data
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;

    User() {
        super();
    }

    public User(final String name, final String email) {
        this.name = name;
        this.email = email;
    }
}
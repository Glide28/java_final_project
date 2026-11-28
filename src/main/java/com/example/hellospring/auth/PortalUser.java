package com.example.hellospring.auth;

import jakarta.persistence.*;

@Entity
@Table(name = "portal_users", uniqueConstraints = @UniqueConstraint(columnNames = "email"))
public class PortalUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    protected PortalUser() {}

    public PortalUser(String email, String passwordHash) {
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
}

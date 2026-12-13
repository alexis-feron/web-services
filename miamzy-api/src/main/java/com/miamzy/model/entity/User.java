package com.miamzy.model.entity;

import com.miamzy.enumeration.Role;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Un compte : ce qui sert à se connecter (email, empreinte du mot de passe) et le rôle.
 * Le profil (nom, adresse...) est dans {@link Consumer} ou {@link Coursier}, qui partagent le même identifiant.
 * Un ADMIN n'a pas de profil.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    /** Empreinte BCrypt ($2a$12$...), jamais le mot de passe. Ne sort jamais de l'API. */
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public User() {}

    public User(String email, String passwordHash, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

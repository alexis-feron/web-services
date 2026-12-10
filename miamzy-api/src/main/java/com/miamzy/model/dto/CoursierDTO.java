package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Profil public d'un coursier. Liste blanche : l'email, le téléphone et le mot de passe ne sortent jamais de l'API.
 */
@Schema(name = "Coursier", description = "Profil d'un coursier (sans email, téléphone ni mot de passe)")
public class CoursierDTO {

    @Schema(description = "Identifiant du coursier", example = "5d2f8a90-1c3b-4e7a-9f21-6b0c4d8e7a13")
    private UUID id;

    @Schema(example = "Yanis")
    private String firstname;

    @Schema(example = "Petit")
    private String lastname;

    public CoursierDTO() {}

    public CoursierDTO(UUID id, String firstname, String lastname) {
        this.id = id;
        this.firstname = firstname;
        this.lastname = lastname;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getFirstname() { return firstname; }
    public void setFirstname(String firstname) { this.firstname = firstname; }

    public String getLastname() { return lastname; }
    public void setLastname(String lastname) { this.lastname = lastname; }
}

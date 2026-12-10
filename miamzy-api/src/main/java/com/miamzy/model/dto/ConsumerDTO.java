package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Profil public d'un consommateur, tel que l'écran du profil a le droit de l'afficher.
 * Liste blanche volontaire : email, téléphone et mot de passe ne sortent jamais de l'API.
 * Un champ ajouté demain à l'entité Consumer n'apparaît ici que si on l'ajoute explicitement.
 */
@Schema(name = "Consumer", description = "Profil d'un consommateur (sans email, téléphone ni mot de passe)")
public class ConsumerDTO {

    @Schema(description = "Identifiant du consommateur", example = "3f6c1d2e-8b4a-4c1e-9f0a-2b7d5e6a9c10")
    private UUID id;

    @Schema(example = "Camille")
    private String firstname;

    @Schema(example = "Martin")
    private String lastname;

    @Schema(description = "Adresse de livraison", example = "12 rue de la Paix, 75002 Paris")
    private String address;

    public ConsumerDTO() {}

    public ConsumerDTO(UUID id, String firstname, String lastname, String address) {
        this.id = id;
        this.firstname = firstname;
        this.lastname = lastname;
        this.address = address;
    }

    public UUID getId() {
        return id;
    }
    public void setId(UUID id) {
        this.id = id;
    }

    public String getFirstname() {
        return firstname;
    }
    public void setFirstname(String firstname) {
        this.firstname = firstname;
    }

    public String getLastname() {
        return lastname;
    }
    public void setLastname(String lastname) {
        this.lastname = lastname;
    }

    public String getAddress() {
        return address;
    }
    public void setAddress(String address) {
        this.address = address;
    }

}

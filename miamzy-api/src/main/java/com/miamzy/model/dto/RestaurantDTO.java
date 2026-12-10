package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(name = "Restaurant", description = "Restaurant partenaire")
public class RestaurantDTO {
    @Schema(description = "Identifiant du restaurant", example = "7c9e6679-7425-40de-944b-e07fc1f90ae7")
    private UUID id;

    @Schema(example = "Chez Miamzy")
    private String name;

    @Schema(example = "5 place Bellecour, 69002 Lyon")
    private String address;

    @Schema(description = "Téléphone de contact du restaurant", example = "+33 4 78 00 00 00", nullable = true)
    private String phone;

    @Schema(description = "Email de contact du restaurant", example = "contact@chezmiamzy.fr", nullable = true)
    private String email;

    public RestaurantDTO() {}

    public RestaurantDTO(UUID id, String name, String address, String phone, String email) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.email = email;
    }

    public UUID getId() {
        return id;
    }
    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }
    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
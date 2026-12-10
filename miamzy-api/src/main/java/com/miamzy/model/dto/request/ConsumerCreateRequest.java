package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(name = "ConsumerCreate", description = "Inscription d'un consommateur")
public record ConsumerCreateRequest(
        @Schema(example = "Camille")
        @NotBlank @Size(max = 100) String firstname,

        @Schema(example = "Martin")
        @NotBlank @Size(max = 100) String lastname,

        @Schema(example = "camille.martin@example.com")
        @NotBlank @Email @Size(max = 255) String email,

        @Schema(description = "Mot de passe en clair, haché (BCrypt) avant stockage. 8 caractères minimum.",
                example = "motdepasse123", accessMode = Schema.AccessMode.WRITE_ONLY)
        @NotBlank @Size(min = 8, max = 72) String password,

        @Schema(description = "Adresse de livraison", example = "12 rue de la Paix, 75002 Paris")
        @Size(max = 255) String address,

        @Schema(example = "+33 6 12 34 56 78")
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE) String phone
) {}

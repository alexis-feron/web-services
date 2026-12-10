package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(name = "RestaurantCreate", description = "Création d'un restaurant (back-office)")
public record RestaurantCreateRequest(
        @Schema(example = "Chez Miamzy")
        @NotBlank @Size(max = 150) String name,

        @Schema(example = "5 place Bellecour, 69002 Lyon")
        @NotBlank @Size(max = 255) String address,

        @Schema(example = "+33 4 78 00 00 00")
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE) String phone,

        @Schema(example = "contact@chezmiamzy.fr")
        @Email @Size(max = 255) String email
) {}

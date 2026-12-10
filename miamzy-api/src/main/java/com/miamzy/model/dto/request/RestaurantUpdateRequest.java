package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(name = "RestaurantUpdate", description = "Mise à jour partielle d'un restaurant : seuls les champs envoyés sont modifiés")
public record RestaurantUpdateRequest(
        @Schema(example = "Chez Miamzy")
        @Size(max = 150) @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = ValidationPatterns.NOT_BLANK_MESSAGE)
        String name,

        @Schema(example = "5 place Bellecour, 69002 Lyon")
        @Size(max = 255) @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = ValidationPatterns.NOT_BLANK_MESSAGE)
        String address,

        @Schema(example = "+33 4 78 00 00 00")
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE) String phone,

        @Schema(example = "contact@chezmiamzy.fr")
        @Email @Size(max = 255) String email
) {}

package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Mise à jour partielle du profil : un champ absent (null) n'est pas modifié.
 * Email et mot de passe ne se changent pas ici : ils demanderont une authentification (bloc 2).
 */
@Schema(name = "CoursierUpdate", description = "Mise à jour partielle du profil : seuls les champs envoyés sont modifiés")
public record CoursierUpdateRequest(
        @Schema(example = "Camille")
        @Size(max = 100) @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = ValidationPatterns.NOT_BLANK_MESSAGE)
        String firstname,

        @Schema(example = "Martin")
        @Size(max = 100) @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = ValidationPatterns.NOT_BLANK_MESSAGE)
        String lastname,

        @Schema(example = "+33 6 12 34 56 78")
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE) String phone
) {}

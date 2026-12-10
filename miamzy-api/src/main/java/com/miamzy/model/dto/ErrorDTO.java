package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Forme unique de toutes les erreurs de l'API (RFC 9457 « Problem Details », Content-Type application/problem+json).
 * Classe de documentation seulement : à l'exécution, les erreurs sont des ProblemDetail construits par
 * {@link com.miamzy.exception.ApiExceptionHandler}, qui ont exactement ces champs.
 */
@Schema(name = "Error", description = "Erreur au format RFC 9457 (application/problem+json), identique pour toutes les routes")
public record ErrorDTO(
        @Schema(description = "Libellé court du statut HTTP", example = "Not Found") String title,
        @Schema(description = "Code HTTP", example = "404") int status,
        @Schema(description = "Explication lisible de ce qui ne va pas et de quoi corriger",
                example = "Restaurant 7c9e6679-7425-40de-944b-e07fc1f90ae7 introuvable") String detail,
        @Schema(description = "Chemin de la requête", example = "/api/v1/restaurants/7c9e6679-7425-40de-944b-e07fc1f90ae7")
        String instance,
        @Schema(description = "Présent seulement pour les erreurs de validation : un élément par champ à corriger",
                nullable = true) List<FieldError> errors
) {
    @Schema(name = "FieldError")
    public record FieldError(
            @Schema(example = "name") String field,
            @Schema(example = "ne doit pas être vide") String message
    ) {}
}

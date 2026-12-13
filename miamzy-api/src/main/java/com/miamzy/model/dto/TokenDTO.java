package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "Token", description = "Jeton d'accès à envoyer dans l'en-tête `Authorization: Bearer <accessToken>`")
public record TokenDTO(
        @Schema(description = "JWT signé (HS256). Contient l'identifiant du compte (sub) et son rôle (role), rien d'autre de personnel.")
        String accessToken,

        @Schema(example = "Bearer")
        String tokenType,

        @Schema(description = "Durée de validité en secondes (900 = 15 min). Expiré : se reconnecter.", example = "900")
        long expiresIn
) {}

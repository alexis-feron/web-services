package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "PartnerToken", description = "Jeton d'accès limité émis pour un partenaire")
public record PartnerTokenResponse(
        @Schema(description = "Identifiant unique de l'autorisation (sert à la révoquer)") UUID tokenId,
        @Schema(description = "Nom du partenaire") String partnerName,
        @Schema(description = "Droit accordé", example = "orders:read") String scope,
        @Schema(description = "Restaurant ciblé (si applicable)", nullable = true) UUID restaurantId,
        @Schema(description = "Consommateur ciblé (si applicable)", nullable = true) UUID consumerId,
        @Schema(description = "Jeton JWT signé à envoyer dans Authorization: Bearer ...") String token,
        @Schema(description = "Date de création") Instant createdAt
) {}
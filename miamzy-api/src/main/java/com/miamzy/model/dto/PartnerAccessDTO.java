package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "PartnerAccess", description = "Autorisation accordée à une application partenaire")
public record PartnerAccessDTO(
        @Schema(description = "Identifiant de l'autorisation (utilisé pour la révoquer)") UUID id,
        @Schema(description = "Nom de l'application partenaire", example = "NutriStats") String partnerName,
        @Schema(description = "Droit accordé", example = "orders:read") String scope,
        @Schema(description = "Date d'autorisation") Instant createdAt
) {}
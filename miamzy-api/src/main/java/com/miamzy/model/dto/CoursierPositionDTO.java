package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(name = "CoursierPosition", description = "Dernière position connue d'un livreur")
public record CoursierPositionDTO(
        @Schema(description = "Identifiant du livreur") UUID coursierId,
        @Schema(description = "Latitude en degrés décimaux", example = "45.7640") double latitude,
        @Schema(description = "Longitude en degrés décimaux", example = "4.8357") double longitude,
        @Schema(description = "Date de réception par l'API (ISO 8601, UTC)") Instant recordedAt
) {}

package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

@Schema(name = "PositionUpdate", description = "Position GPS envoyée par le téléphone du livreur")
public record PositionUpdateRequest(
        @Schema(description = "Latitude en degrés décimaux (WGS 84)", example = "45.7640")
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,

        @Schema(description = "Longitude en degrés décimaux (WGS 84)", example = "4.8357")
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude
) {}

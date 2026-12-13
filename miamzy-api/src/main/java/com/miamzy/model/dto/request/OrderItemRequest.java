package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(name = "OrderItem", description = "Une ligne de commande : un plat de la carte et sa quantité")
public record OrderItemRequest(
        @Schema(description = "Identifiant d'un plat de la carte de ce restaurant (GET /restaurants/{id}/dishes)")
        @NotNull UUID dishId,

        @Schema(description = "Quantité, de 1 à 20", example = "2", minimum = "1", maximum = "20")
        @NotNull @Min(1) @Max(20) Integer quantity
) {}

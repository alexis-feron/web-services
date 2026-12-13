package com.miamzy.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(name = "Dish", description = "Plat de la carte d'un restaurant")
public record DishDTO(
        @Schema(description = "Identifiant du plat, à envoyer dans items[].dishId pour le commander") UUID id,
        @Schema(example = "Pizza Margherita") String name,
        @Schema(description = "Prix unitaire en euros, fixé par le restaurant", example = "11.50") BigDecimal price
) {}

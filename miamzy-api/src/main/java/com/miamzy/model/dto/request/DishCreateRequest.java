package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(name = "DishCreate", description = "Ajout d'un plat à la carte d'un restaurant (back-office)")
public record DishCreateRequest(
        @Schema(example = "Pizza Margherita") @NotBlank @Size(max = 100) String name,

        @Schema(description = "Prix unitaire en euros", example = "11.50")
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("500.00") @Digits(integer = 3, fraction = 2)
        BigDecimal price
) {}

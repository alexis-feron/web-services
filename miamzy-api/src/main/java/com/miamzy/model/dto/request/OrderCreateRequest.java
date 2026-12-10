package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(name = "OrderCreate", description = "Création d'une commande dans un restaurant")
public record OrderCreateRequest(
        @Schema(description = "Description des articles commandés", example = "2x Tacos XL, 1x Tiramisu")
        @NotBlank @Size(max = 255) String name,

        @Schema(description = "Montant brut de la commande en euros", example = "24.50")
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 8, fraction = 2)
        BigDecimal price,

        @Schema(description = "Identifiant du consommateur qui passe la commande", example = "3f6c1d2e-8b4a-4c1e-9f0a-2b7d5e6a9c10")
        @NotNull UUID consumerId,

        @Schema(description = "Identifiant d'une remise optionnelle à appliquer", nullable = true)
        UUID discountId,

        @Schema(description = "Code promo optionnel saisi par l'utilisateur (insensible à la casse). "
                + "Ajouté sans casser la v1 : une commande sans code se crée exactement comme avant.",
                example = "MIAMZY20", nullable = true)
        @Size(max = 30) String promoCode
) {}
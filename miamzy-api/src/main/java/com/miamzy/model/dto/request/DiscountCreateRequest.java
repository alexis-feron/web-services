package com.miamzy.model.dto.request;

import com.miamzy.enumeration.DiscountType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

@Schema(name = "DiscountCreate", description = "Création d'une remise (back-office)")
public record DiscountCreateRequest(
        @Schema(description = "PERCENTAGE : pourcentage entre 0 (exclu) et 100. FIXED : montant en euros, 2 décimales max.",
                example = "15.00")
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 8, fraction = 2)
        BigDecimal discount,

        @Schema(description = "PERCENTAGE ou FIXED", example = "PERCENTAGE")
        @NotNull DiscountType discountType,

        @Schema(description = "Code promo optionnel, 3 à 30 lettres, chiffres, - ou _. Enregistré en majuscules, unique.",
                example = "MIAMZY20", nullable = true)
        @Pattern(regexp = "^[A-Za-z0-9_-]{3,30}$", message = "doit faire 3 à 30 caractères : lettres, chiffres, - ou _")
        String code
) {}

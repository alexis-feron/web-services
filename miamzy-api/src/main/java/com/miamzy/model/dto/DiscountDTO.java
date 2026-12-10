package com.miamzy.model.dto;

import com.miamzy.enumeration.DiscountType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(name = "Discount", description = "Remise applicable à une commande")
public class DiscountDTO {
    @Schema(description = "Identifiant de la remise", example = "a1b2c3d4-0000-4000-8000-000000000001")
    private UUID id;

    @Schema(description = "Valeur de la remise. PERCENTAGE : pourcentage entre 0 (exclu) et 100. "
            + "FIXED : montant en euros, 2 décimales max.", example = "15.00")
    private BigDecimal discount;

    @Schema(description = "PERCENTAGE = pourcentage du prix, FIXED = montant fixe en euros")
    private DiscountType discountType;

    public DiscountDTO() {}

    public DiscountDTO(UUID id, BigDecimal discount, DiscountType discountType) {
        this.id = id;
        this.discount = discount;
        this.discountType = discountType;
    }

    public UUID getId() {
        return id;
    }
    public void setId(UUID id) {
        this.id = id;
    }

    public BigDecimal getDiscount() {
        return discount;
    }
    public void setDiscount(BigDecimal discount) {
        this.discount = discount;
    }

    public DiscountType getDiscountType() {
        return discountType;
    }
    public void setDiscountType(DiscountType discountType) {
        this.discountType = discountType;
    }
}
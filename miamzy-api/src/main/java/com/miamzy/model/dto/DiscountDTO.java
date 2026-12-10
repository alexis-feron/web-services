package com.miamzy.model.dto;

import com.miamzy.enumeration.DiscountType;

import java.math.BigDecimal;
import java.util.UUID;

public class DiscountDTO {
    private UUID id;
    private BigDecimal discount;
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
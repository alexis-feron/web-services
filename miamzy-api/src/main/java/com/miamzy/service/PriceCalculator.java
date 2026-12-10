package com.miamzy.service;

import com.miamzy.enumeration.DiscountType;
import com.miamzy.model.entity.Discount;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Prix à payer après remise, en euros. Jamais négatif. */
public final class PriceCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private PriceCalculator() {}

    public static BigDecimal totalPrice(BigDecimal price, Discount discount) {
        if (discount == null) {
            return price;
        }
        BigDecimal discounted;
        if (discount.getDiscountType() == DiscountType.PERCENTAGE) {
            BigDecimal reduction = price.multiply(discount.getDiscount()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            discounted = price.subtract(reduction);
        } else {
            discounted = price.subtract(discount.getDiscount());
        }
        return discounted.max(BigDecimal.ZERO);
    }
}

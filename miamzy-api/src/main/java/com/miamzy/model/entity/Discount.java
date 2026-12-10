package com.miamzy.model.entity;

import com.miamzy.enumeration.DiscountType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "discounts")
public class Discount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal discount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DiscountType discountType;

    /** Code promo saisi par l'utilisateur (ex. MIAMZY20), stocké en majuscules. Optionnel : une remise peut n'avoir que son id. */
    @Column(unique = true, length = 30)
    private String code;

    public Discount() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public BigDecimal getDiscount() { return discount; }
    public void setDiscount(BigDecimal discount) { this.discount = discount; }

    public DiscountType getDiscountType() { return discountType; }
    public void setDiscountType(DiscountType discountType) { this.discountType = discountType; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
}
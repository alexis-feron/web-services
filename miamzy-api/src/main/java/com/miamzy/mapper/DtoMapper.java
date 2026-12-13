package com.miamzy.mapper;

import com.miamzy.model.dto.*;
import com.miamzy.model.entity.*;

import java.math.BigDecimal;
import java.util.UUID;

/** Conversion entité → DTO. Les entités ne sortent jamais telles quelles des controllers. */
public final class DtoMapper {

    private DtoMapper() {}

    public static ConsumerDTO toDto(Consumer c) {
        return new ConsumerDTO(c.getId(), c.getFirstname(), c.getLastname(), c.getAddress());
    }

    public static RestaurantDTO toDto(Restaurant r) {
        return new RestaurantDTO(r.getId(), r.getName(), r.getAddress(), r.getPhone(), r.getEmail());
    }

    public static DishDTO toDto(Dish d) {
        return new DishDTO(d.getId(), d.getName(), d.getPrice());
    }

    public static DiscountDTO toDto(Discount d) {
        return new DiscountDTO(d.getId(), d.getDiscount(), d.getDiscountType(), d.getCode());
    }

    public static OrderDTO toDto(Order o) {
        return new OrderDTO(
                o.getId(),
                o.getName(),
                o.getPrice(),
                o.getTotalPrice(),
                o.getStatus(),
                o.getCreatedAt(),
                o.getDiscount() != null ? o.getDiscount().getId() : null,
                o.getConsumer().getId(),
                o.getRestaurant().getId(),
                o.getCoursier() != null ? o.getCoursier().getId() : null
        );
    }

    public static PaymentDTO toDto(Payment p) {
        return new PaymentDTO(p.getId(), p.getOrder().getId(), p.getAmount(), p.getPaymentMethod(),
                p.getOrder().getStatus(), p.getCreatedAt());
    }

    public static CoursierDTO toDto(Coursier c) {
        return new CoursierDTO(c.getId(), c.getFirstname(), c.getLastname());
    }

    public static PartnerAccessDTO toDto(PartnerAccess p) {
        return new PartnerAccessDTO(p.getId(), p.getPartnerName(), p.getScope(), p.getCreatedAt());
    }
}

package com.miamzy.mapper;

import com.miamzy.model.dto.ConsumerDTO;
import com.miamzy.model.dto.DiscountDTO;
import com.miamzy.model.dto.RestaurantDTO;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Discount;
import com.miamzy.model.entity.Restaurant;

/** Conversion entité → DTO. Les entités ne sortent jamais telles quelles des controllers. */
public final class DtoMapper {

    private DtoMapper() {}

    public static ConsumerDTO toDto(Consumer c) {
        return new ConsumerDTO(c.getId(), c.getFirstname(), c.getLastname(), c.getAddress());
    }

    public static RestaurantDTO toDto(Restaurant r) {
        return new RestaurantDTO(r.getId(), r.getName(), r.getAddress(), r.getPhone(), r.getEmail());
    }

    public static DiscountDTO toDto(Discount d) {
        return new DiscountDTO(d.getId(), d.getDiscount(), d.getDiscountType());
    }
}

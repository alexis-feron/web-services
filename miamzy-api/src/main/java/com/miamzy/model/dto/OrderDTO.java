package com.miamzy.model.dto;

import java.math.BigDecimal;
import java.util.UUID;

public class OrderDTO {
    private UUID id;
    private String name;
    private BigDecimal price;
    private String discount;
    private UUID consumerId;
    private UUID restaurantId;
    private UUID coursierId;


    public OrderDTO() {}

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getDiscount() {
        return discount;
    }

    public void setDiscount(String discount) {
        this.discount = discount;
    }

    public UUID getConsumerId() {
        return consumerId;
    }

    public void setConsumerId(UUID consumerId) {
        this.consumerId = consumerId;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public void setRestaurantId(UUID restaurantId) {
        this.restaurantId = restaurantId;
    }

    public UUID getCoursierId() {
        return coursierId;
    }

    public void setCoursierId(UUID coursierId) {
        this.coursierId = coursierId;
    }




}
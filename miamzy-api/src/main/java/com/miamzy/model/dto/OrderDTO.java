package com.miamzy.model.dto;

import com.miamzy.enumeration.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "Order", description = "Commande passée par un consommateur dans un restaurant")
public class OrderDTO {

    @Schema(description = "Identifiant de la commande", example = "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d")
    private UUID id;

    @Schema(description = "Libellé / contenu de la commande", example = "Menu Burger Classique + Frites")
    private String name;

    @Schema(description = "Prix initial avant remise en euros", example = "18.50")
    private BigDecimal price;

    @Schema(description = "Prix final à payer après remise en euros", example = "15.72")
    private BigDecimal totalPrice;

    @Schema(description = "Statut actuel de la commande", example = "PENDING")
    private OrderStatus status;

    @Schema(description = "Date de création de la commande")
    private Instant createdAt;

    @Schema(description = "Identifiant de la remise appliquée", nullable = true)
    private UUID discountId;

    @Schema(description = "Identifiant du consommateur")
    private UUID consumerId;

    @Schema(description = "Identifiant du restaurant")
    private UUID restaurantId;

    @Schema(description = "Identifiant du coursier assigné", nullable = true)
    private UUID coursierId;

    public OrderDTO() {}

    public OrderDTO(UUID id, String name, BigDecimal price, BigDecimal totalPrice, OrderStatus status,
                    Instant createdAt, UUID discountId, UUID consumerId, UUID restaurantId, UUID coursierId) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.totalPrice = totalPrice;
        this.status = status;
        this.createdAt = createdAt;
        this.discountId = discountId;
        this.consumerId = consumerId;
        this.restaurantId = restaurantId;
        this.coursierId = coursierId;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getTotalPrice() { return totalPrice; }
    public void setTotalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public UUID getDiscountId() { return discountId; }
    public void setDiscountId(UUID discountId) { this.discountId = discountId; }

    public UUID getConsumerId() { return consumerId; }
    public void setConsumerId(UUID consumerId) { this.consumerId = consumerId; }

    public UUID getRestaurantId() { return restaurantId; }
    public void setRestaurantId(UUID restaurantId) { this.restaurantId = restaurantId; }

    public UUID getCoursierId() { return coursierId; }
    public void setCoursierId(UUID coursierId) { this.coursierId = coursierId; }
}

package com.miamzy.model.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "partner_accesses")
public class PartnerAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id; // Sert de claim 'jti' dans le JWT

    @Column(nullable = false)
    private String partnerName;

    @Column(nullable = false)
    private String scope; // ex: "orders:read"

    private UUID restaurantId; // Pour l'étape 10 (partenaire restaurateur)
    private UUID consumerId;   // Pour l'étape 12 (consentement client)

    @Column(nullable = false)
    private boolean revoked = false;

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public void setRevoked(boolean revoked) {
        this.revoked = revoked;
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

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public String getPartnerName() {
        return partnerName;
    }

    public void setPartnerName(String partnerName) {
        this.partnerName = partnerName;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    @Column(nullable = false)
    private Instant createdAt = Instant.now();
}
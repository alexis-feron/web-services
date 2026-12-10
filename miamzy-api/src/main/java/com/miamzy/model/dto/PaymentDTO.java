package com.miamzy.model.dto;

import com.miamzy.enumeration.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "Payment", description = "Paiement d'une commande")
public record PaymentDTO(
        @Schema(description = "Identifiant du paiement") UUID id,
        @Schema(description = "Commande payée") UUID orderId,
        @Schema(description = "Montant débité en euros (prix après remise)", example = "19.60") BigDecimal amount,
        @Schema(description = "Moyen de paiement", example = "CARD") String paymentMethod,
        @Schema(description = "Statut de la commande après le paiement", example = "PAID") OrderStatus orderStatus,
        @Schema(description = "Date du paiement (ISO 8601, UTC)") Instant createdAt
) {}

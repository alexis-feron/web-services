package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(name = "OrderPay", description = "Informations de paiement d'une commande")
public record OrderPayRequest(
        @Schema(description = "Moyen de paiement", example = "CARD")
        @NotBlank @Pattern(regexp = "^(CARD|APPLE_PAY|GOOGLE_PAY)$", message = "doit être CARD, APPLE_PAY ou GOOGLE_PAY")
        String paymentMethod
) {}

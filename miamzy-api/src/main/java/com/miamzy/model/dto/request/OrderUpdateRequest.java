package com.miamzy.model.dto.request;

import com.miamzy.enumeration.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(name = "OrderUpdate", description = "Changement de statut d'une commande par son livreur (ou l'admin)")
public record OrderUpdateRequest(
        @Schema(description = "Nouveau statut. Seul DELIVERED est accepté, depuis DELIVERING.", example = "DELIVERED")
        @NotNull OrderStatus status
) {}

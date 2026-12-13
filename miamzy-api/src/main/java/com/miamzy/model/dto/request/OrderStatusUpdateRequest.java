package com.miamzy.model.dto.request;

import com.miamzy.enumeration.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusUpdateRequest(
        @NotNull(message = "le statut est obligatoire") OrderStatus status
) {}
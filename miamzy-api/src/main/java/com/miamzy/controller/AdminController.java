package com.miamzy.controller;

import com.miamzy.enumeration.OrderStatus;
import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.OrderDTO;
import com.miamzy.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.miamzy.controller.ApiDocs.PROBLEM_JSON;

/**
 * Back-office. Tout ce qui est sous /api/v1/admin est réservé au rôle ADMIN par une seule règle de SecurityConfig :
 * une route ajoutée ici plus tard est protégée sans rien écrire de plus.
 */
@RestController
@RequestMapping(ApiDocs.API_V1 + "/admin")
@Tag(name = "Admin", description = "Back-office : réservé au rôle ADMIN")
public class AdminController {

    private final OrderService orders;

    public AdminController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/orders")
    @Operation(operationId = "adminListOrders", summary = "Toutes les commandes de tous les clients (admin)",
            description = "Paginé : 20 par page par défaut, 100 maximum. Tri par date de création décroissante par défaut. "
                    + "Un client ou un livreur reçoit 403, un appel sans jeton 401.")
    @ApiResponse(responseCode = "200", description = "Une page de commandes")
    @ApiResponse(responseCode = "400", description = "Statut inconnu, paramètre de tri ou de pagination invalide",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public PagedModel<OrderDTO> listOrders(
            @Parameter(description = "Ne garder que les commandes à ce statut") @RequestParam(required = false) OrderStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(orders.listAll(pageable, status));
    }
}

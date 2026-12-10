package com.miamzy.controller;

import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.OrderDTO;
import com.miamzy.model.dto.request.OrderCreateRequest;
import com.miamzy.model.dto.request.OrderPayRequest;
import com.miamzy.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

import static com.miamzy.controller.ApiDocs.PROBLEM_JSON;

@RestController
@RequestMapping(ApiDocs.API_V1)
@Tag(name = "Orders", description = "Commandes : création dans un restaurant, consultation et paiement")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping("/orders")
    @Operation(operationId = "listOrders", summary = "Lister les commandes",
            description = "Paginé : 20 par page par défaut, 100 maximum. Tri par date de création décroissante par défaut.")
    @ApiResponse(responseCode = "200", description = "Une page de commandes")
    @ApiResponse(responseCode = "400", description = "Paramètre de tri ou de pagination invalide",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public PagedModel<OrderDTO> list(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(service.list(pageable));
    }

    @GetMapping("/orders/{id}")
    @Operation(operationId = "getOrder", summary = "Consulter une commande")
    @ApiResponse(responseCode = "200", description = "Commande trouvée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Commande introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public OrderDTO get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/restaurants/{restaurantId}/orders")
    @Operation(operationId = "createOrder", summary = "Créer une commande dans un restaurant",
            description = "Calcule automatiquement le prix total si une remise est fournie. La commande démarre au statut PENDING.")
    @ApiResponse(responseCode = "201", description = "Commande créée",
            headers = @Header(name = "Location", description = "URL de la commande créée"))
    @ApiResponse(responseCode = "400", description = "Champ manquant ou invalide, ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Restaurant, consommateur ou remise introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<OrderDTO> create(
            @PathVariable UUID restaurantId,
            @Valid @RequestBody OrderCreateRequest request) {
        OrderDTO created = service.createInRestaurant(restaurantId, request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path(ApiDocs.API_V1 + "/orders/{id}")
                        .buildAndExpand(created.getId())
                        .toUri())
                .body(created);
    }

    @PostMapping("/orders/{id}/pay")
    @Operation(operationId = "payOrder", summary = "Payer une commande",
            description = "Passe la commande du statut PENDING à PAID.")
    @ApiResponse(responseCode = "200", description = "Commande payée")
    @ApiResponse(responseCode = "400", description = "Moyen de paiement invalide ou identifiant invalide",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Commande introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "La commande est déjà payée ou annulée",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public OrderDTO pay(@PathVariable UUID id, @Valid @RequestBody OrderPayRequest request) {
        return service.pay(id, request);
    }
}

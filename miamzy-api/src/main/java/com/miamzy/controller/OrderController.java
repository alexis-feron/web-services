package com.miamzy.controller;

import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.OrderDTO;
import com.miamzy.model.dto.PaymentDTO;
import com.miamzy.model.dto.request.OrderCreateRequest;
import com.miamzy.model.dto.request.OrderPayRequest;
import com.miamzy.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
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
    public OrderDTO get(@PathVariable UUID id, Authentication auth) {
        if (hasRole(auth, "ROLE_CONSUMER") && auth.getPrincipal() instanceof UUID consumerId) {
            return service.getForConsumer(id, consumerId);
        }
        return service.get(id);
    }


    @PostMapping("/restaurants/{restaurantId}/orders")
    @PreAuthorize("hasAnyRole('CONSUMER', 'ADMIN')")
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


    @PostMapping("/orders/{id}/payments")
    @Operation(operationId = "payOrder", summary = "Payer une commande",
            description = "Crée le paiement et passe la commande du statut PENDING à PAID. Rejouable : le header "
                    + "Idempotency-Key est obligatoire. Renvoyer la même requête avec la même clé ne débite qu'une fois "
                    + "et renvoie exactement la même réponse (même code, même corps, même Location).")
    @ApiResponse(responseCode = "201", description = "Paiement créé (ou réponse rejouée si la clé a déjà servi pour ce paiement)",
            headers = @Header(name = "Location", description = "URL du paiement"))
    @ApiResponse(responseCode = "400", description = "Header Idempotency-Key absent, moyen de paiement invalide ou identifiant invalide",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Commande introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Commande déjà payée ou annulée, ou clé d'idempotence déjà utilisée pour un autre paiement",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<PaymentDTO> pay(
            @PathVariable UUID id,
            @RequestHeader(name = OrderService.IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody OrderPayRequest request,
            Authentication auth) {
        PaymentDTO payment = (hasRole(auth, "ROLE_CONSUMER") && auth.getPrincipal() instanceof UUID consumerId)
                ? service.payForConsumer(id, consumerId, idempotencyKey, request)
                : service.pay(id, idempotencyKey, request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path(ApiDocs.API_V1 + "/orders/{orderId}/payments/{paymentId}")
                        .buildAndExpand(id, payment.id())
                        .toUri())
                .body(payment);
    }

    @GetMapping("/orders/{orderId}/payments/{paymentId}")
    @Operation(operationId = "getPayment", summary = "Consulter un paiement")
    @ApiResponse(responseCode = "200", description = "Paiement trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Paiement introuvable pour cette commande",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public PaymentDTO getPayment(@PathVariable UUID orderId, @PathVariable UUID paymentId) {
        return service.getPayment(orderId, paymentId);
    }

    @GetMapping("/admin/orders")
    @PreAuthorize("hasRole('ADMIN')")
    public PagedModel<OrderDTO> listAllAdmin(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(service.list(pageable));
    }

    @GetMapping("/restaurants/{restaurantId}/orders")
    @PreAuthorize("hasRole('ADMIN') or (hasAuthority('SCOPE_orders:read') and #restaurantId.toString() == authentication.details['restaurantId'])")
    public PagedModel<OrderDTO> listByRestaurant(
            @PathVariable UUID restaurantId,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(service.listByRestaurant(restaurantId, pageable));
    }

    private static boolean hasRole(Authentication auth, String role) {
        return auth != null && auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }
}

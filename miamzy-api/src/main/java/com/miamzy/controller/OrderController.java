package com.miamzy.controller;

import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.OrderDTO;
import com.miamzy.model.dto.PaymentDTO;
import com.miamzy.model.dto.request.OrderCreateRequest;
import com.miamzy.model.dto.request.OrderPayRequest;
import com.miamzy.model.dto.request.OrderUpdateRequest;
import com.miamzy.security.CurrentUser;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    @Operation(operationId = "listOrders", summary = "Lister mes commandes",
            description = "Ne contient que les commandes de l'appelant : un client reçoit les siennes, un livreur celles "
                    + "qu'il livre, un admin toutes. Paginé : 20 par page par défaut, 100 maximum. "
                    + "Tri par date de création décroissante par défaut.")
    @ApiResponse(responseCode = "200", description = "Une page de commandes")
    @ApiResponse(responseCode = "400", description = "Paramètre de tri ou de pagination invalide",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public PagedModel<OrderDTO> list(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CurrentUser me) {
        return new PagedModel<>(service.list(pageable, me));
    }

    @GetMapping("/orders/{id}")
    @Operation(operationId = "getOrder", summary = "Consulter une commande",
            description = "La commande d'un autre client répond 404, exactement comme une commande qui n'existe pas.")
    @ApiResponse(responseCode = "200", description = "Commande trouvée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Commande introuvable, ou qui n'est pas à vous",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public OrderDTO get(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser me) {
        return service.get(id, me);
    }

    @PatchMapping("/orders/{id}")
    @Operation(operationId = "updateOrderStatus", summary = "Marquer une commande livrée (livreur)",
            description = "Le livreur de la commande (ou un admin) la passe de DELIVERING à DELIVERED. "
                    + "Un client reçoit 403 ; un livreur qui ne livre pas cette commande reçoit 404.")
    @ApiResponse(responseCode = "200", description = "Commande mise à jour")
    @ApiResponse(responseCode = "400", description = "JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Statut absent, inconnu ou autre que DELIVERED",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Commande introuvable, ou que vous ne livrez pas",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "La commande n'est pas en cours de livraison",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public OrderDTO updateStatus(@PathVariable UUID id, @Valid @RequestBody OrderUpdateRequest request, @AuthenticationPrincipal CurrentUser me) {
        return service.updateStatus(id, request, me);
    }

    @PostMapping("/restaurants/{restaurantId}/orders")
    @Operation(operationId = "createOrder", summary = "Créer une commande dans un restaurant",
            description = "Calcule automatiquement le prix total si une remise est fournie. La commande démarre au statut PENDING.")
    @ApiResponse(responseCode = "201", description = "Commande créée",
            headers = @Header(name = "Location", description = "URL de la commande créée"))
    @ApiResponse(responseCode = "400", description = "JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Champ manquant ou invalide, code promo inconnu (voir errors)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Restaurant ou remise introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<OrderDTO> create(
            @PathVariable UUID restaurantId,
            @Valid @RequestBody OrderCreateRequest request,
            @AuthenticationPrincipal CurrentUser me) {
        OrderDTO created = service.createInRestaurant(restaurantId, request, me);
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
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID, ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Header Idempotency-Key absent, moyen de paiement inconnu",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Commande introuvable, ou qui n'est pas à vous",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Commande déjà payée ou annulée, ou clé d'idempotence déjà utilisée pour un autre paiement",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<PaymentDTO> pay(
            @PathVariable UUID id,
            @Parameter(in = ParameterIn.HEADER, name = OrderService.IDEMPOTENCY_HEADER, required = true,
                    description = "Clé unique générée par le client pour ce paiement (ex. un UUID), renvoyée à l'identique en cas de nouvel essai")
            @RequestHeader(name = OrderService.IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody OrderPayRequest request,
            @AuthenticationPrincipal CurrentUser me) {
        PaymentDTO payment = service.pay(id, idempotencyKey, request, me);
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
    public PaymentDTO getPayment(@PathVariable UUID orderId, @PathVariable UUID paymentId, @AuthenticationPrincipal CurrentUser me) {
        return service.getPayment(orderId, paymentId, me);
    }

    @GetMapping("/restaurants/{restaurantId}/orders")
    @Operation(operationId = "listRestaurantOrders", summary = "Lister les commandes d'un restaurant (admin, partenaire)",
            description = "Pour un admin, ou pour un partenaire dont le jeton (émis par un admin, scope orders:read) "
                    + "vise ce restaurant. Un partenaire qui demande un autre restaurant reçoit 403.")
    @ApiResponse(responseCode = "200", description = "Une page de commandes du restaurant")
    @ApiResponse(responseCode = "404", description = "Restaurant introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public PagedModel<OrderDTO> listByRestaurant(
            @PathVariable UUID restaurantId,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal CurrentUser me) {
        return new PagedModel<>(service.listByRestaurant(restaurantId, pageable, me));
    }
}

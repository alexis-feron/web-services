package com.miamzy.service;

import com.miamzy.enumeration.OrderStatus;
import com.miamzy.enumeration.Role;
import com.miamzy.exception.ConflictException;
import com.miamzy.exception.ForbiddenException;
import com.miamzy.exception.InvalidFieldException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.OrderDTO;
import com.miamzy.model.dto.PaymentDTO;
import com.miamzy.model.dto.request.OrderCreateRequest;
import com.miamzy.model.dto.request.OrderItemRequest;
import com.miamzy.model.dto.request.OrderPayRequest;
import com.miamzy.model.dto.request.OrderUpdateRequest;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Discount;
import com.miamzy.model.entity.Dish;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.Payment;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.DiscountRepository;
import com.miamzy.repository.DishRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.PartnerAccessRepository;
import com.miamzy.repository.PaymentRepository;
import com.miamzy.repository.RestaurantRepository;
import com.miamzy.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    /** Nom du header HTTP qui porte la clé d'idempotence d'un paiement. */
    public static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final int MAX_KEY_LENGTH = 255;

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final ConsumerRepository consumers;
    private final DiscountRepository discounts;
    private final PaymentRepository payments;
    private final PartnerAccessRepository partnerAccesses;
    private final DishRepository dishes;
    private final ObjectMapper objectMapper;

    public OrderService(OrderRepository orders, RestaurantRepository restaurants, ConsumerRepository consumers,
                        DiscountRepository discounts, PaymentRepository payments,
                        PartnerAccessRepository partnerAccesses, DishRepository dishes, ObjectMapper objectMapper) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.consumers = consumers;
        this.discounts = discounts;
        this.payments = payments;
        this.partnerAccesses = partnerAccesses;
        this.dishes = dishes;
        this.objectMapper = objectMapper;
    }

    /**
     * « Mes commandes » : un client ne reçoit que les siennes, un livreur celles qu'il livre, l'admin toutes.
     * L'identité vient du jeton, et le filtre est dans la requête SQL (WHERE consumer_id = ?).
     */
    @Transactional(readOnly = true)
    public Page<OrderDTO> list(Pageable pageable, CurrentUser me) {
        Page<Order> page = switch (me.role()) {
            case CLIENT -> orders.findAllByConsumer_Id(me.id(), pageable);
            case COURSIER -> orders.findAllByCoursier_Id(me.id(), pageable);
            case ADMIN -> orders.findAll(pageable);
            // Bloqué avant, par les règles de SecurityConfig : un partenaire ne lit que GET /restaurants/{id}/orders
            case PARTNER -> throw new ForbiddenException("un jeton partenaire ne donne pas accès à cette liste");
        };
        return page.map(DtoMapper::toDto);
    }

    /** Back-office (admin seulement) : toutes les commandes de tous les clients, filtrables par statut. */
    @Transactional(readOnly = true)
    public Page<OrderDTO> listAll(Pageable pageable, OrderStatus status) {
        Page<Order> page = status == null ? orders.findAll(pageable) : orders.findAllByStatus(status, pageable);
        return page.map(DtoMapper::toDto);
    }

    @Transactional(readOnly = true)
    public OrderDTO get(UUID id, CurrentUser me) {
        return DtoMapper.toDto(findVisible(id, me));
    }

    /**
     * Le client qui commande est celui du jeton. {@code consumerId} n'est gardé dans le corps que pour ne pas casser
     * les applis de la v1 : absent, ou égal à l'identifiant du jeton. Un autre identifiant est refusé (403).
     */
    @Transactional
    public OrderDTO createInRestaurant(UUID restaurantId, OrderCreateRequest request, CurrentUser me) {
        if (request.consumerId() != null && !request.consumerId().equals(me.id())) {
            throw new ForbiddenException("Vous ne pouvez commander que pour votre propre compte : "
                    + "retirez consumerId, il est déduit de votre jeton");
        }
        Restaurant restaurant = restaurants.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", restaurantId));

        Consumer consumer = consumers.findById(me.id())
                .orElseThrow(() -> new ResourceNotFoundException("Consommateur", me.id()));

        Discount discount = findDiscount(request);

        // Prix et libellé calculés ici, à partir de la carte du restaurant : le client n'envoie que plats et quantités.
        Map<UUID, Dish> menu = dishes.findAllByRestaurant_IdAndIdIn(restaurantId,
                        request.items().stream().map(OrderItemRequest::dishId).toList())
                .stream().collect(Collectors.toMap(Dish::getId, Function.identity()));
        BigDecimal price = BigDecimal.ZERO;
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < request.items().size(); i++) {
            OrderItemRequest item = request.items().get(i);
            Dish dish = menu.get(item.dishId());
            if (dish == null) {
                throw new InvalidFieldException("items[" + i + "].dishId", "ce plat n'est pas à la carte de ce restaurant");
            }
            price = price.add(dish.getPrice().multiply(BigDecimal.valueOf(item.quantity())));
            lines.add(item.quantity() + "x " + dish.getName());
        }

        Order order = new Order();
        order.setName(String.join(", ", lines));
        order.setPrice(price);
        order.setDiscount(discount);
        order.setTotalPrice(PriceCalculator.totalPrice(price, discount));
        order.setConsumer(consumer);
        order.setRestaurant(restaurant);
        order.setStatus(OrderStatus.PENDING);

        return DtoMapper.toDto(orders.save(order));
    }

    /**
     * Paiement rejouable : la clé d'idempotence est fabriquée par le client (un UUID par tentative de paiement)
     * et renvoyée à l'identique s'il réessaie. Au premier envoi, le paiement est enregistré avec sa réponse ;
     * aux envois suivants avec la même clé, on renvoie exactement la même réponse sans rien débiter.
     */
    @Transactional
    public PaymentDTO pay(UUID orderId, String idempotencyKey, OrderPayRequest request, CurrentUser me) {
        String key = requireKey(idempotencyKey);
        // Payer la commande d'un autre : 404, comme si elle n'existait pas (même réponse que pour la lire).
        Order order = findVisible(orderId, me);

        Optional<Payment> existing = payments.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (!payment.getOrder().getId().equals(orderId) || !payment.getPaymentMethod().equals(request.paymentMethod())) {
                throw new ConflictException("Cette clé d'idempotence a déjà servi pour un autre paiement : "
                        + "générez une nouvelle clé pour une nouvelle requête");
            }
            return objectMapper.readValue(payment.getResponseBody(), PaymentDTO.class);
        }

        if (order.getStatus() == OrderStatus.PAID
                || order.getStatus() == OrderStatus.DELIVERING
                || order.getStatus() == OrderStatus.DELIVERED) {
            throw new ConflictException("Cette commande a déjà été payée");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Impossible de payer une commande annulée");
        }

        order.setStatus(OrderStatus.PAID);
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setIdempotencyKey(key);
        payment.setPaymentMethod(request.paymentMethod());
        payment.setAmount(order.getTotalPrice());
        payment.setResponseBody("");
        payments.save(payment); // attribue l'identifiant du paiement

        PaymentDTO response = DtoMapper.toDto(payment);
        payment.setResponseBody(objectMapper.writeValueAsString(response));
        payments.flush(); // la contrainte unique sur la clé est vérifiée ici, dans la transaction
        return response;
    }

    @Transactional(readOnly = true)
    public PaymentDTO getPayment(UUID orderId, UUID paymentId, CurrentUser me) {
        findVisible(orderId, me);
        return payments.findById(paymentId)
                .filter(p -> p.getOrder().getId().equals(orderId))
                .map(DtoMapper::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement", paymentId));
    }

    private static String requireKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidFieldException(IDEMPOTENCY_HEADER, "header obligatoire pour payer : générez une clé unique "
                    + "(ex. un UUID) pour ce paiement et renvoyez la même clé si vous réessayez");
        }
        if (idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new InvalidFieldException(IDEMPOTENCY_HEADER, "ne doit pas dépasser " + MAX_KEY_LENGTH + " caractères");
        }
        return idempotencyKey.trim();
    }

    /** Remise par identifiant (v1) ou par code promo (ajout non cassant). Les deux en même temps : refusé. */
    private Discount findDiscount(OrderCreateRequest request) {
        boolean hasCode = request.promoCode() != null && !request.promoCode().isBlank();
        if (hasCode && request.discountId() != null) {
            throw new InvalidFieldException("promoCode", "envoyez soit promoCode, soit discountId, pas les deux");
        }
        if (hasCode) {
            String code = request.promoCode().trim().toUpperCase();
            return discounts.findByCode(code)
                    .orElseThrow(() -> new InvalidFieldException("promoCode", "code promo inconnu : " + code));
        }
        if (request.discountId() != null) {
            return discounts.findById(request.discountId())
                    .orElseThrow(() -> new ResourceNotFoundException("Remise", request.discountId()));
        }
        return null;
    }

    /**
     * Passage à « livrée » : par le livreur de la commande (ou l'admin), seulement depuis DELIVERING.
     * La règle de rôle (un client reçoit 403) est dans SecurityConfig ; ici, la propriété : un livreur qui n'est pas
     * celui de la commande reçoit 404.
     */
    @Transactional
    public OrderDTO updateStatus(UUID id, OrderUpdateRequest request, CurrentUser me) {
        Order order = findVisible(id, me);
        if (request.status() != OrderStatus.DELIVERED) {
            throw new InvalidFieldException("status", "seul le passage à DELIVERED est possible avec cette route");
        }
        if (order.getStatus() != OrderStatus.DELIVERING) {
            throw new ConflictException("Seule une commande en cours de livraison (DELIVERING) peut passer à DELIVERED "
                    + "(statut actuel : " + order.getStatus() + ")");
        }
        order.setStatus(OrderStatus.DELIVERED);
        return DtoMapper.toDto(order);
    }

    /**
     * La commande si l'appelant a le droit de la voir, sinon 404 avec le même message que pour une commande qui
     * n'existe pas : un client ne peut pas savoir si l'identifiant d'un autre correspond à une commande.
     */
    private Order findVisible(UUID id, CurrentUser me) {
        Optional<Order> order = switch (me.role()) {
            case CLIENT -> orders.findByIdAndConsumer_Id(id, me.id());
            case COURSIER -> orders.findByIdAndCoursier_Id(id, me.id());
            case ADMIN -> orders.findById(id);
            case PARTNER -> Optional.empty();
        };
        return order.orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }

    /**
     * Commandes d'un restaurant : l'admin les voit toutes ; un partenaire seulement si l'autorisation enregistrée en
     * base (pas le contenu du jeton) porte le droit orders:read sur ce restaurant. Sinon 403, avant même de dire si le
     * restaurant existe.
     */
    @Transactional(readOnly = true)
    public Page<OrderDTO> listByRestaurant(UUID restaurantId, Pageable pageable, CurrentUser me) {
        if (me.is(Role.PARTNER)) {
            boolean allowed = partnerAccesses.findById(me.id())
                    .filter(access -> !access.isRevoked())
                    .filter(access -> PartnerTokenService.ORDERS_READ.equals(access.getScope()))
                    .filter(access -> restaurantId.equals(access.getRestaurantId()))
                    .isPresent();
            if (!allowed) {
                throw new ForbiddenException("ce jeton partenaire ne donne pas accès aux commandes de ce restaurant");
            }
        } else if (!me.isAdmin()) {
            throw new ForbiddenException("seuls un admin ou un partenaire autorisé lisent les commandes d'un restaurant");
        }
        if (!restaurants.existsById(restaurantId)) {
            throw new ResourceNotFoundException("Restaurant", restaurantId);
        }
        return orders.findAllByRestaurant_Id(restaurantId, pageable).map(DtoMapper::toDto);
    }

    /** Commandes d'un client, pour un accès partenaire consenti par ce client (étape 12, pas encore exposé). */
    @Transactional(readOnly = true)
    public Page<OrderDTO> listByConsumer(UUID consumerId, Pageable pageable) {
        if (!consumers.existsById(consumerId)) {
            throw new ResourceNotFoundException("Consommateur", consumerId);
        }
        return orders.findAllByConsumer_Id(consumerId, pageable).map(DtoMapper::toDto);
    }
}

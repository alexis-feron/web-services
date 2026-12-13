package com.miamzy.service;

import com.miamzy.enumeration.OrderStatus;
import com.miamzy.exception.ConflictException;
import com.miamzy.exception.InvalidFieldException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.OrderDTO;
import com.miamzy.model.dto.PaymentDTO;
import com.miamzy.model.dto.request.OrderCreateRequest;
import com.miamzy.model.dto.request.OrderPayRequest;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Discount;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.Payment;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.DiscountRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.PaymentRepository;
import com.miamzy.repository.RestaurantRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.UUID;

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
    private final ObjectMapper objectMapper;

    public OrderService(OrderRepository orders, RestaurantRepository restaurants, ConsumerRepository consumers,
                        DiscountRepository discounts, PaymentRepository payments, ObjectMapper objectMapper) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.consumers = consumers;
        this.discounts = discounts;
        this.payments = payments;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public Page<OrderDTO> list(Pageable pageable) {
        return orders.findAll(pageable).map(DtoMapper::toDto);
    }

    @Transactional(readOnly = true)
    public OrderDTO get(UUID id) {
        return DtoMapper.toDto(find(id));
    }

    @Transactional
    public OrderDTO createInRestaurant(UUID restaurantId, OrderCreateRequest request) {
        Restaurant restaurant = restaurants.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", restaurantId));

        Consumer consumer = consumers.findById(request.consumerId())
                .orElseThrow(() -> new ResourceNotFoundException("Consommateur", request.consumerId()));

        Discount discount = findDiscount(request);

        Order order = new Order();
        order.setName(request.name().trim());
        order.setPrice(request.price());
        order.setDiscount(discount);
        order.setTotalPrice(PriceCalculator.totalPrice(request.price(), discount));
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
    public PaymentDTO pay(UUID orderId, String idempotencyKey, OrderPayRequest request) {
        String key = requireKey(idempotencyKey);

        Optional<Payment> existing = payments.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (!payment.getOrder().getId().equals(orderId) || !payment.getPaymentMethod().equals(request.paymentMethod())) {
                throw new ConflictException("Cette clé d'idempotence a déjà servi pour un autre paiement : "
                        + "générez une nouvelle clé pour une nouvelle requête");
            }
            return objectMapper.readValue(payment.getResponseBody(), PaymentDTO.class);
        }

        Order order = find(orderId);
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
    public PaymentDTO getPayment(UUID orderId, UUID paymentId) {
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

    private Order find(UUID id) {
        return orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }

    @Transactional(readOnly = true)
    public Page<OrderDTO> listByRestaurant(UUID restaurantId, Pageable pageable) {
        if (!restaurants.existsById(restaurantId)) {
            throw new ResourceNotFoundException("Restaurant", restaurantId);
        }
        return orders.findByRestaurant_Id(restaurantId, pageable).map(DtoMapper::toDto);
    }

    @Transactional(readOnly = true)
    public Page<OrderDTO> listByConsumer(UUID consumerId, Pageable pageable) {
        if (!consumers.existsById(consumerId)) {
            throw new ResourceNotFoundException("Consommateur", consumerId);
        }
        return orders.findByConsumer_Id(consumerId, pageable).map(DtoMapper::toDto);
    }

    @Transactional(readOnly = true)
    public OrderDTO getForConsumer(UUID id, UUID consumerId) {
        Order order = find(id);
        if (!order.getConsumer().getId().equals(consumerId)) {
            throw new ResourceNotFoundException("Commande", id);
        }
        return DtoMapper.toDto(order);
    }

    @Transactional
    public PaymentDTO payForConsumer(UUID orderId, UUID consumerId, String idempotencyKey, OrderPayRequest request) {
        Order order = find(orderId);
        if (!order.getConsumer().getId().equals(consumerId)) {
            throw new ResourceNotFoundException("Commande", orderId);
        }
        return pay(orderId, idempotencyKey, request);
    }
}
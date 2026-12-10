package com.miamzy.service;

import com.miamzy.enumeration.DiscountType;
import com.miamzy.enumeration.OrderStatus;
import com.miamzy.exception.ConflictException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.OrderDTO;
import com.miamzy.model.dto.request.OrderCreateRequest;
import com.miamzy.model.dto.request.OrderPayRequest;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Discount;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.DiscountRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.RestaurantRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Service
public class OrderService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final ConsumerRepository consumers;
    private final DiscountRepository discounts;

    public OrderService(OrderRepository orders, RestaurantRepository restaurants,
                        ConsumerRepository consumers, DiscountRepository discounts) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.consumers = consumers;
        this.discounts = discounts;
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

        Discount discount = null;
        if (request.discountId() != null) {
            discount = discounts.findById(request.discountId())
                    .orElseThrow(() -> new ResourceNotFoundException("Remise", request.discountId()));
        }

        Order order = new Order();
        order.setName(request.name().trim());
        order.setPrice(request.price());
        order.setDiscount(discount);
        order.setTotalPrice(computeTotalPrice(request.price(), discount));
        order.setConsumer(consumer);
        order.setRestaurant(restaurant);
        order.setStatus(OrderStatus.PENDING);

        return DtoMapper.toDto(orders.save(order));
    }

    @Transactional
    public OrderDTO pay(UUID id, OrderPayRequest request) {
        Order order = find(id);
        if (order.getStatus() == OrderStatus.PAID
                || order.getStatus() == OrderStatus.DELIVERING
                || order.getStatus() == OrderStatus.DELIVERED) {
            throw new ConflictException("Cette commande a déjà été payée");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Impossible de payer une commande annulée");
        }

        order.setStatus(OrderStatus.PAID);
        return DtoMapper.toDto(order);
    }

    private BigDecimal computeTotalPrice(BigDecimal price, Discount discount) {
        if (discount == null) {
            return price;
        }
        BigDecimal discounted;
        if (discount.getDiscountType() == DiscountType.PERCENTAGE) {
            BigDecimal reduction = price.multiply(discount.getDiscount()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            discounted = price.subtract(reduction);
        } else {
            discounted = price.subtract(discount.getDiscount());
        }
        return discounted.max(BigDecimal.ZERO);
    }

    private Order find(UUID id) {
        return orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }
}
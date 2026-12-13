package com.miamzy.service;

import com.miamzy.exception.ConflictException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.RestaurantDTO;
import com.miamzy.model.dto.request.RestaurantCreateRequest;
import com.miamzy.model.dto.request.RestaurantUpdateRequest;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.DishRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.RestaurantRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class RestaurantService {

    private final RestaurantRepository restaurants;
    private final DishRepository dishes;
    private final OrderRepository orders;

    public RestaurantService(RestaurantRepository restaurants, OrderRepository orders, DishRepository dishes) {
        this.restaurants = restaurants;
        this.orders = orders;
        this.dishes = dishes;
    }

    /** La pagination est faite par la base (LIMIT/OFFSET), pas en mémoire. */
    @Transactional(readOnly = true)
    public Page<RestaurantDTO> list(String query, Pageable pageable) {
        if (query != null && !query.isBlank()) {
            return restaurants.findByNameContainingIgnoreCase(query.trim(), pageable)
                    .map(DtoMapper::toDto);
        }
        return restaurants.findAll(pageable).map(DtoMapper::toDto);
    }

    @Transactional(readOnly = true)
    public RestaurantDTO get(UUID id) {
        return DtoMapper.toDto(find(id));
    }

    @Transactional
    public RestaurantDTO create(RestaurantCreateRequest request) {
        Restaurant restaurant = new Restaurant();
        restaurant.setName(request.name().trim());
        restaurant.setAddress(request.address().trim());
        restaurant.setPhone(request.phone());
        restaurant.setEmail(request.email());
        return DtoMapper.toDto(restaurants.save(restaurant));
    }

    @Transactional
    public RestaurantDTO update(UUID id, RestaurantUpdateRequest request) {
        Restaurant restaurant = find(id);
        if (request.name() != null) restaurant.setName(request.name().trim());
        if (request.address() != null) restaurant.setAddress(request.address().trim());
        if (request.phone() != null) restaurant.setPhone(request.phone());
        if (request.email() != null) restaurant.setEmail(request.email());
        return DtoMapper.toDto(restaurant);
    }

    @Transactional
    public void delete(UUID id) {
        Restaurant restaurant = find(id);
        if (orders.existsByRestaurant_Id(id)) {
            throw new ConflictException("Ce restaurant a des commandes : il ne peut pas être supprimé");
        }
        // Sans commande, sa carte part avec lui.
        dishes.deleteAll(dishes.findAllByRestaurant_IdOrderByName(id));
        restaurants.delete(restaurant);
    }

    private Restaurant find(UUID id) {
        return restaurants.findById(id).orElseThrow(() -> new ResourceNotFoundException("Restaurant", id));
    }
}

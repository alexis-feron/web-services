package com.miamzy.service;

import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.DishDTO;
import com.miamzy.model.dto.request.DishCreateRequest;
import com.miamzy.model.entity.Dish;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.DishRepository;
import com.miamzy.repository.RestaurantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** La carte des restaurants : c'est elle qui fixe les prix des commandes. */
@Service
public class DishService {

    private final DishRepository dishes;
    private final RestaurantRepository restaurants;

    public DishService(DishRepository dishes, RestaurantRepository restaurants) {
        this.dishes = dishes;
        this.restaurants = restaurants;
    }

    @Transactional(readOnly = true)
    public List<DishDTO> menu(UUID restaurantId) {
        if (!restaurants.existsById(restaurantId)) {
            throw new ResourceNotFoundException("Restaurant", restaurantId);
        }
        return dishes.findAllByRestaurant_IdOrderByName(restaurantId).stream().map(DtoMapper::toDto).toList();
    }

    @Transactional
    public DishDTO add(UUID restaurantId, DishCreateRequest request) {
        Restaurant restaurant = restaurants.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", restaurantId));
        return DtoMapper.toDto(dishes.save(new Dish(restaurant, request.name().trim(), request.price())));
    }
}

package com.miamzy.repository;

import com.miamzy.model.entity.Dish;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DishRepository extends JpaRepository<Dish, UUID> {
    List<Dish> findAllByRestaurant_IdOrderByName(UUID restaurantId);

    /** Les plats demandés, seulement s'ils sont à la carte de ce restaurant. */
    List<Dish> findAllByRestaurant_IdAndIdIn(UUID restaurantId, Collection<UUID> ids);

    boolean existsByRestaurant_Id(UUID restaurantId);
}

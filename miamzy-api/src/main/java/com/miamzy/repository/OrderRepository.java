package com.miamzy.repository;

import com.miamzy.model.dto.OrderDTO;
import com.miamzy.model.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Pour l'instant utilisé seulement pour refuser la suppression d'une ressource encore liée à des commandes. */
public interface OrderRepository extends JpaRepository<Order, UUID> {
    boolean existsByConsumer_Id(UUID consumerId);
    boolean existsByRestaurant_Id(UUID restaurantId);
    boolean existsByDiscount_Id(UUID discountId);
    boolean existsByCoursier_Id(UUID coursierId);

    Page<Order> findByRestaurant_Id(UUID restaurantId, Pageable pageable);
    Page<Order> findByConsumer_Id(UUID consumerId, Pageable pageable);
}

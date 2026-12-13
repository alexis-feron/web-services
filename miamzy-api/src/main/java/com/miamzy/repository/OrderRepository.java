package com.miamzy.repository;

import com.miamzy.enumeration.OrderStatus;
import com.miamzy.model.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Les lectures « côté client » et « côté livreur » prennent toujours l'identifiant du jeton en paramètre :
 * le filtre par propriétaire est dans la requête SQL, pas appliqué après coup en Java.
 */
public interface OrderRepository extends JpaRepository<Order, UUID> {
    boolean existsByConsumer_Id(UUID consumerId);
    boolean existsByRestaurant_Id(UUID restaurantId);
    boolean existsByDiscount_Id(UUID discountId);
    boolean existsByCoursier_Id(UUID coursierId);

    Page<Order> findAllByConsumer_Id(UUID consumerId, Pageable pageable);
    Page<Order> findAllByCoursier_Id(UUID coursierId, Pageable pageable);
    Page<Order> findAllByStatus(OrderStatus status, Pageable pageable);
    Page<Order> findAllByRestaurant_Id(UUID restaurantId, Pageable pageable);

    Optional<Order> findByIdAndConsumer_Id(UUID id, UUID consumerId);
    Optional<Order> findByIdAndCoursier_Id(UUID id, UUID coursierId);

    /** Un client peut suivre un livreur seulement pendant que celui-ci lui livre une commande. */
    boolean existsByConsumer_IdAndCoursier_IdAndStatus(UUID consumerId, UUID coursierId, OrderStatus status);
}

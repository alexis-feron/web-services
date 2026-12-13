package com.miamzy.repository;

import com.miamzy.model.entity.Consumer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ConsumerRepository extends JpaRepository<Consumer, UUID> {
    boolean existsByEmailIgnoreCase(String email);
    Optional<Consumer> findByEmailIgnoreCase(String email);
}

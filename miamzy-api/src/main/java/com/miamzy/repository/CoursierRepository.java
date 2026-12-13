package com.miamzy.repository;

import com.miamzy.model.entity.Coursier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CoursierRepository extends JpaRepository<Coursier, UUID> {
    boolean existsByEmailIgnoreCase(String email);
    Optional<Coursier> findByEmailIgnoreCase(String email);
}

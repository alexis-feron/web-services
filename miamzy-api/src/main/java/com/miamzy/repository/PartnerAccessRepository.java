package com.miamzy.repository;

import com.miamzy.model.entity.PartnerAccess;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartnerAccessRepository extends JpaRepository<PartnerAccess, UUID> {
    boolean existsByIdAndRevokedFalse(UUID id);
    List<PartnerAccess> findByConsumerIdAndRevokedFalse(UUID consumerId);
    Optional<PartnerAccess> findByIdAndConsumerId(UUID id, UUID consumerId);
}

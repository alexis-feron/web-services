package com.miamzy.service;

import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.PartnerAccessDTO;
import com.miamzy.model.dto.PartnerTokenResponse;
import com.miamzy.model.entity.PartnerAccess;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.PartnerAccessRepository;
import com.miamzy.repository.RestaurantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PartnerTokenService {

    private final PartnerAccessRepository partnerAccesses;
    private final RestaurantRepository restaurants;
    private final ConsumerRepository consumers;
    private final JwtService jwtService;

    public PartnerTokenService(PartnerAccessRepository partnerAccesses,
                               RestaurantRepository restaurants,
                               ConsumerRepository consumers,
                               JwtService jwtService) {
        this.partnerAccesses = partnerAccesses;
        this.restaurants = restaurants;
        this.consumers = consumers;
        this.jwtService = jwtService;
    }

    /** Étape 10 : Jeton en lecture seule limité aux commandes d'un restaurant */
    @Transactional
    public PartnerTokenResponse createRestaurantReadToken(String partnerName, UUID restaurantId) {
        if (!restaurants.existsById(restaurantId)) {
            throw new ResourceNotFoundException("Restaurant", restaurantId);
        }
        PartnerAccess access = new PartnerAccess();
        access.setPartnerName(partnerName.trim());
        access.setScope("orders:read");
        access.setRestaurantId(restaurantId);
        partnerAccesses.save(access);

        String jwt = jwtService.generatePartnerRestaurantToken(access.getId(), restaurantId, "orders:read");
        return new PartnerTokenResponse(
                access.getId(), access.getPartnerName(), access.getScope(),
                restaurantId, null, jwt, access.getCreatedAt()
        );
    }

    /** Étape 12 (Bonus) : Jeton en lecture seule autorisé par un client */
    @Transactional
    public String createConsumerReadToken(String partnerName, UUID consumerId, String scope) {
        if (!consumers.existsById(consumerId)) {
            throw new ResourceNotFoundException("Consommateur", consumerId);
        }
        PartnerAccess access = new PartnerAccess();
        access.setPartnerName(partnerName.trim());
        access.setScope(scope);
        access.setConsumerId(consumerId);
        partnerAccesses.save(access);

        return jwtService.generatePartnerConsumerToken(access.getId(), consumerId, scope);
    }

    /** Révocation par l'admin (étape 10) */
    @Transactional
    public void revoke(UUID tokenId) {
        PartnerAccess access = partnerAccesses.findById(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Jeton partenaire", tokenId));
        access.setRevoked(true);
    }

    /** Liste des accès actifs d'un client (étape 12) */
    @Transactional(readOnly = true)
    public List<PartnerAccessDTO> listForConsumer(UUID consumerId) {
        return partnerAccesses.findByConsumerIdAndRevokedFalse(consumerId).stream()
                .map(DtoMapper::toDto)
                .toList();
    }

    /** Révocation par le client lui-même (étape 12) */
    @Transactional
    public void revokeForConsumer(UUID consumerId, UUID authorizationId) {
        PartnerAccess access = partnerAccesses.findByIdAndConsumerId(authorizationId, consumerId)
                .orElseThrow(() -> new ResourceNotFoundException("Autorisation", authorizationId));
        access.setRevoked(true);
    }
}
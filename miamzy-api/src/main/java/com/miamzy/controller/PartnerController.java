package com.miamzy.controller;

import com.miamzy.model.dto.PartnerTokenResponse;
import com.miamzy.service.PartnerTokenService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping(ApiDocs.API_V1)
public class PartnerController {

    private final PartnerTokenService partnerService;

    public PartnerController(PartnerTokenService partnerService) {
        this.partnerService = partnerService;
    }

    /** Émission d'un jeton partenaire limité à la lecture des commandes d'un restaurant (Admin uniquement) */
    @PostMapping("/admin/partners/tokens")
    @PreAuthorize("hasRole('ADMIN')")
    public PartnerTokenResponse issueRestaurantToken(@RequestParam String partnerName,
                                                     @RequestParam UUID restaurantId) {
        return partnerService.createRestaurantReadToken(partnerName, restaurantId);
    }

    /** Révocation immédiate d'un jeton partenaire sans affecter les autres */
    @DeleteMapping("/admin/partners/tokens/{tokenId}")
    @PreAuthorize("hasRole('ADMIN')")
    public void revokeToken(@PathVariable UUID tokenId) {
        partnerService.revoke(tokenId);
    }
}

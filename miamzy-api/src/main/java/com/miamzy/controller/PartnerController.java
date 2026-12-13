package com.miamzy.controller;

import com.miamzy.model.dto.PartnerTokenResponse;
import com.miamzy.service.PartnerTokenService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping(ApiDocs.API_V1)
public class PartnerController {

    private final PartnerTokenService partnerService;

    public PartnerController(PartnerTokenService partnerService) {
        this.partnerService = partnerService;
    }

    /** Émission d'un jeton partenaire limité à la lecture des commandes d'un restaurant (admin : règle /admin/**) */
    @PostMapping("/admin/partners/tokens")
    public PartnerTokenResponse issueRestaurantToken(@RequestParam String partnerName,
                                                     @RequestParam UUID restaurantId) {
        return partnerService.createRestaurantReadToken(partnerName, restaurantId);
    }

    /** Révocation immédiate d'un jeton partenaire sans affecter les autres */
    @DeleteMapping("/admin/partners/tokens/{tokenId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeToken(@PathVariable UUID tokenId) {
        partnerService.revoke(tokenId);
    }
}

package com.miamzy.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationSeconds;

    public JwtService(
            @Value("${miamzy.security.jwt-secret}") String secret,
            @Value("${miamzy.security.jwt-expiration-seconds:900}") long expirationSeconds) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationSeconds = expirationSeconds;
    }

    /** Étape 2 : Jeton utilisateur classique (CONSUMER, COURSIER, ADMIN) */
    public String generateToken(UUID userId, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(signingKey)
                .compact();
    }

    /** Étape 10 : Jeton partenaire limité aux commandes d'un restaurant */
    public String generatePartnerRestaurantToken(UUID tokenId, UUID restaurantId, String scope) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(tokenId.toString())
                .subject("partner")
                .claims(Map.of(
                        "role", "PARTNER",
                        "scope", scope,
                        "restaurantId", restaurantId.toString()
                ))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(signingKey)
                .compact();
    }

    /** Étape 12 (Bonus) : Jeton partenaire limité aux commandes d'un consommateur */
    public String generatePartnerConsumerToken(UUID tokenId, UUID consumerId, String scope) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(tokenId.toString())
                .subject("partner")
                .claims(Map.of(
                        "role", "PARTNER",
                        "scope", scope,
                        "consumerId", consumerId.toString()
                ))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(signingKey)
                .compact();
    }

    /** Étape 3 : Vérifie la signature et l'expiration, lève JwtException si invalide/falsifié */
    public Claims parseAndValidate(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}

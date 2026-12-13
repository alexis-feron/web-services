package com.miamzy.config;

import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

/**
 * Limite par adresse IP sur toutes les routes /api/** : un client qui s'emballe ne freine pas les autres.
 * Exception : l'envoi de position des livreurs, limité par livreur ({@link CoursierPositionRateLimitFilter}),
 * car plusieurs livreurs sur le même réseau mobile peuvent partager une adresse IP.
 * <p>Bloc 2 : ce filtre passe <b>avant</b> Spring Security (ordre -100) : une adresse qui inonde l'API de jetons
 * invalides est freinée sans qu'on dépense de calcul à vérifier ses signatures.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 50)
public class RateLimitFilter extends AbstractRateLimitFilter {

    private final int requestsPerMinute;

    public RateLimitFilter(ObjectMapper objectMapper,
                           @Value("${miamzy.rate-limit.requests-per-minute:60}") int requestsPerMinute) {
        super(objectMapper);
        this.requestsPerMinute = requestsPerMinute;
    }

    @Override
    protected String bucketKey(HttpServletRequest request) {
        if (!request.getRequestURI().startsWith("/api/") || CoursierPositionRateLimitFilter.isPositionUpdate(request)) {
            return null;
        }
        // Adresse de la connexion TCP, pas X-Forwarded-For : ce header se falsifie facilement.
        return request.getRemoteAddr();
    }

    /** Jusqu'à N requêtes d'un coup, puis le seau se remplit en continu de N jetons par minute. */
    @Override
    protected Bucket newBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(requestsPerMinute).refillGreedy(requestsPerMinute, Duration.ofMinutes(1)))
                .build();
    }

    @Override
    protected String limitDescription() {
        return requestsPerMinute + " requêtes par minute";
    }
}

package com.miamzy.config;

import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

/**
 * Limite par adresse IP sur toutes les routes /api/** : un client qui s'emballe ne freine pas les autres.
 */
@Component
public class RateLimitFilter extends AbstractRateLimitFilter {

    private final int requestsPerMinute;

    public RateLimitFilter(ObjectMapper objectMapper,
                           @Value("${miamzy.rate-limit.requests-per-minute:60}") int requestsPerMinute) {
        super(objectMapper);
        this.requestsPerMinute = requestsPerMinute;
    }

    @Override
    protected String bucketKey(HttpServletRequest request) {
        if (!request.getRequestURI().startsWith("/api/")) {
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

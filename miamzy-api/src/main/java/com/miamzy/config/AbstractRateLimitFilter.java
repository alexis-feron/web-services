package com.miamzy.config;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Limite de débit générique (seau à jetons Bucket4j) : un seau par clé, la clé dépend de la règle
 * (adresse IP, identifiant du livreur...). C'est un filtre servlet : il passe avant le DispatcherServlet,
 * donc une requête refusée ne touche jamais la base. Les seaux sont en mémoire : avec plusieurs instances
 * de l'API, il faudrait les partager (ex. Redis, supporté par Bucket4j).
 */
public abstract class AbstractRateLimitFilter extends OncePerRequestFilter {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    protected AbstractRateLimitFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Clé du seau pour cette requête, ou {@code null} si la règle ne s'applique pas à cette requête. */
    protected abstract String bucketKey(HttpServletRequest request);

    /** Nouveau seau, créé au premier passage d'une clé. */
    protected abstract Bucket newBucket();

    /** Limite lisible, reprise dans le message d'erreur (ex. « 60 requêtes par minute »). */
    protected abstract String limitDescription();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return bucketKey(request) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Bucket bucket = buckets.computeIfAbsent(bucketKey(request), key -> newBucket());
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
            chain.doFilter(request, response);
            return;
        }
        long retryAfterSeconds = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill() + 999_999_999L));
        writeTooManyRequests(request, response, retryAfterSeconds);
    }

    /** Même forme que toutes les autres erreurs de l'API (RFC 9457). */
    private void writeTooManyRequests(HttpServletRequest request, HttpServletResponse response, long retryAfterSeconds)
            throws IOException {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("detail", "Trop de requêtes : limite de " + limitDescription()
                + " dépassée, réessayez dans " + retryAfterSeconds + " s");
        problem.put("instance", request.getRequestURI());
        problem.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
        problem.put("title", HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase());

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}

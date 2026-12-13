package com.miamzy.config;

import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import com.miamzy.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Limite par livreur sur PUT /api/v1/coursiers/{id}/position. Usage normal : une position toutes les 5 secondes.
 * On tolère une rafale de quelques positions (réseau qui revient), puis une par seconde au maximum.
 * Un téléphone qui envoie 50 positions par seconde reçoit des 429 ; les autres livreurs ont chacun leur seau.
 * <p>Bloc 2 : le seau est celui du livreur <b>connecté</b> (identifiant du jeton), pas celui de l'URL. Sinon, n'importe
 * qui pourrait vider le seau d'un autre livreur en envoyant des requêtes refusées sur son URL. Ce filtre passe donc
 * après Spring Security (pas d'{@code @Order} : dernier), quand le jeton a été vérifié.
 */
@Component
public class CoursierPositionRateLimitFilter extends AbstractRateLimitFilter {

    private static final Pattern POSITION_PATH =
            Pattern.compile("^/api/v1/coursiers/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/position$");

    private final int burst;
    private final int perSecond;

    public CoursierPositionRateLimitFilter(ObjectMapper objectMapper,
                                           @Value("${miamzy.rate-limit.coursier-position.burst:3}") int burst,
                                           @Value("${miamzy.rate-limit.coursier-position.per-second:1}") int perSecond) {
        super(objectMapper);
        this.burst = burst;
        this.perSecond = perSecond;
    }

    static boolean isPositionUpdate(HttpServletRequest request) {
        return "PUT".equals(request.getMethod()) && POSITION_PATH.matcher(request.getRequestURI()).matches();
    }

    @Override
    protected String bucketKey(HttpServletRequest request) {
        if (!isPositionUpdate(request)) {
            return null;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof CurrentUser user ? user.id().toString() : null;
    }

    @Override
    protected Bucket newBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(burst).refillGreedy(perSecond, Duration.ofSeconds(1)))
                .build();
    }

    @Override
    protected String limitDescription() {
        return perSecond + " position(s) par seconde pour ce livreur";
    }
}

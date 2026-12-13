package com.miamzy.security;

import com.miamzy.enumeration.Role;
import com.miamzy.model.entity.PartnerAccess;
import com.miamzy.model.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Fabrique les jetons d'accès (JWT signés HS256).
 * Dans le jeton : l'émetteur, l'identifiant du compte (sub), le rôle, les dates d'émission et d'expiration, un
 * identifiant unique (jti). <b>Jamais</b> : mot de passe ou empreinte, email, téléphone, adresse. Le contenu d'un JWT
 * se lit sans clé (simple Base64) : la signature empêche de le modifier, pas de le lire.
 */
@Service
public class JwtTokenService {

    public static final String ROLE_CLAIM = "role";
    static final Duration MAX_TTL = Duration.ofMinutes(15);
    /** Sans unité, Spring lit des millisecondes : « 900 » ferait des jetons de 0,9 s. On l'arrête au démarrage. */
    static final Duration MIN_TTL = Duration.ofSeconds(1);

    private final JwtEncoder encoder;
    private final String issuer;
    private final Duration ttl;

    public JwtTokenService(JwtEncoder encoder,
                           @Value("${miamzy.jwt.issuer}") String issuer,
                           @Value("${miamzy.jwt.ttl}") Duration ttl) {
        if (ttl.compareTo(MIN_TTL) < 0 || ttl.compareTo(MAX_TTL) > 0) {
            throw new IllegalStateException("miamzy.jwt.ttl doit être compris entre 1 s et 15 min, avec une unité "
                    + "(ex. 15m, 900s ; un nombre seul compte en millisecondes) : reçu " + ttl);
        }
        this.encoder = encoder;
        this.issuer = issuer;
        this.ttl = ttl;
    }

    public IssuedToken issue(User user) {
        return sign(user.getId(), user.getRole(), UUID.randomUUID());
    }

    /**
     * Jeton d'une application partenaire : le sujet et le jti sont l'identifiant de l'autorisation en base. Le jeton ne
     * porte ni le restaurant ni le droit accordé : à chaque requête, on relit l'autorisation (révocable à tout moment).
     */
    public IssuedToken issuePartner(PartnerAccess access) {
        return sign(access.getId(), Role.PARTNER, access.getId());
    }

    private IssuedToken sign(UUID subject, Role role, UUID tokenId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject.toString())
                .claim(ROLE_CLAIM, role.name())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .id(tokenId.toString())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, ttl.toSeconds());
    }

    public record IssuedToken(String value, long expiresInSeconds) {}
}

package com.miamzy.security;

import com.miamzy.enumeration.Role;
import com.miamzy.repository.PartnerAccessRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.util.List;
import java.util.UUID;

/**
 * Authentification construite à partir d'un jeton <b>déjà vérifié</b> (signature, algorithme, expiration, émetteur) :
 * le principal est un {@link CurrentUser}, l'autorité est {@code ROLE_<rôle>} (utilisée par les règles de
 * {@link SecurityConfig}).
 */
public final class CurrentUserAuthentication extends AbstractAuthenticationToken {

    private final CurrentUser user;
    private final Jwt jwt;

    private CurrentUserAuthentication(CurrentUser user, Jwt jwt) {
        super(List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
        this.user = user;
        this.jwt = jwt;
        setAuthenticated(true);
    }

    @Override
    public CurrentUser getPrincipal() {
        return user;
    }

    @Override
    public Jwt getCredentials() {
        return jwt;
    }

    @Override
    public String getName() {
        return user.id().toString();
    }

    /**
     * Jeton vérifié → identité. Un jeton signé par nous mais au contenu incohérent reste un 401, jamais un 500.
     * Un jeton partenaire dont l'autorisation a été révoquée (ou supprimée) est refusé tout de suite, sans attendre
     * son expiration.
     */
    static Converter<Jwt, CurrentUserAuthentication> converter(PartnerAccessRepository partnerAccesses) {
        return jwt -> {
            CurrentUser user;
            try {
                Role role = Role.valueOf(jwt.getClaimAsString(JwtTokenService.ROLE_CLAIM));
                user = new CurrentUser(UUID.fromString(jwt.getSubject()), role);
            } catch (IllegalArgumentException | NullPointerException e) {
                throw new InvalidBearerTokenException("Jeton sans sujet ou sans rôle valide");
            }
            if (user.is(Role.PARTNER) && !partnerAccesses.existsByIdAndRevokedFalse(user.id())) {
                throw new InvalidBearerTokenException("Jeton partenaire révoqué");
            }
            return new CurrentUserAuthentication(user, jwt);
        };
    }
}

package com.miamzy.security;

import jakarta.servlet.DispatcherType;
import com.miamzy.repository.PartnerAccessRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Objects;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

/**
 * Toute la politique d'accès de l'API est dans cette classe, en un seul tableau de règles.
 * <ul>
 *   <li><b>Refus par défaut</b> : la dernière règle est {@code anyRequest().denyAll()}. Une route ajoutée demain sans
 *       règle ici répond 401 (sans jeton) ou 403 (avec jeton) : fermée, jamais ouverte par oubli.</li>
 *   <li><b>Ici, le rôle</b> (« un CLIENT peut-il appeler cette route ? »). <b>Dans les services, la propriété</b>
 *       (« cette commande est-elle à lui ? ») : les requêtes en base filtrent avec l'identifiant du jeton.</li>
 * </ul>
 * Codes : 401 = pas de jeton ou jeton refusé ; 403 = rôle non autorisé sur la route ; 404 = la ressource n'existe pas
 * <i>ou n'est pas à vous</i> (on ne confirme pas son existence).
 */
@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final String API = "/api/v1";
    private static final String CLIENT = "CLIENT";
    private static final String COURSIER = "COURSIER";
    private static final String ADMIN = "ADMIN";
    private static final String PARTNER = "PARTNER";
    /** Les comptes (pas les jetons partenaires, qui n'ont droit qu'aux routes qui les nomment). */
    private static final String[] ACCOUNTS = {CLIENT, COURSIER, ADMIN};

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ProblemJsonSecurityHandlers handlers,
                                    PartnerAccessRepository partnerAccesses) throws Exception {
        http
                // API sans état, jeton dans l'en-tête Authorization (pas de cookie) : pas de session, pas de CSRF.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        // Suite interne d'une requête déjà autorisée (flux SSE, page d'erreur)
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()

                        // ---- Public : documentation, inscription d'un client, connexion -------------------------
                        .requestMatchers(GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/**").permitAll()
                        .requestMatchers(POST, API + "/tokens").permitAll()
                        .requestMatchers(POST, API + "/consumers").permitAll()

                        // ---- Back-office ----------------------------------------------------------------------
                        .requestMatchers(API + "/admin/**").hasRole(ADMIN)

                        // ---- Comptes clients : chacun le sien (vérifié dans le service), l'admin tous -----------
                        .requestMatchers(GET, API + "/consumers/*").hasAnyRole(CLIENT, ADMIN)
                        .requestMatchers(PATCH, API + "/consumers/*").hasAnyRole(CLIENT, ADMIN)
                        .requestMatchers(DELETE, API + "/consumers/*").hasAnyRole(CLIENT, ADMIN)

                        // ---- Livreurs ------------------------------------------------------------------------
                        .requestMatchers(POST, API + "/coursiers").hasRole(ADMIN)
                        .requestMatchers(DELETE, API + "/coursiers/*").hasRole(ADMIN)
                        .requestMatchers(PATCH, API + "/coursiers/*").hasAnyRole(COURSIER, ADMIN)
                        .requestMatchers(PUT, API + "/coursiers/*/position").hasRole(COURSIER)
                        .requestMatchers(GET, API + "/coursiers/*", API + "/coursiers/*/position",
                                API + "/coursiers/*/position-events").hasAnyRole(ACCOUNTS)

                        // ---- Catalogue : tout le monde lit, l'admin gère -----------------------------------------
                        .requestMatchers(POST, API + "/restaurants/*/orders").hasRole(CLIENT)
                        .requestMatchers(GET, API + "/restaurants", API + "/restaurants/*").hasAnyRole(ACCOUNTS)
                        // Restaurant visé par le jeton partenaire : vérifié dans le service (autorisation en base)
                        .requestMatchers(GET, API + "/restaurants/*/orders").hasAnyRole(ADMIN, PARTNER)
                        .requestMatchers(GET, API + "/restaurants/*/dishes").hasAnyRole(ACCOUNTS)
                        .requestMatchers(POST, API + "/restaurants/*/dishes").hasRole(ADMIN)
                        .requestMatchers(POST, API + "/restaurants").hasRole(ADMIN)
                        .requestMatchers(PATCH, API + "/restaurants/*").hasRole(ADMIN)
                        .requestMatchers(DELETE, API + "/restaurants/*").hasRole(ADMIN)
                        .requestMatchers(API + "/discounts", API + "/discounts/*").hasRole(ADMIN)

                        // ---- Commandes : la liste et le détail sont filtrés par propriétaire dans le service ---
                        .requestMatchers(GET, API + "/orders", API + "/orders/*").hasAnyRole(ACCOUNTS)
                        .requestMatchers(POST, API + "/orders/*/payments").hasRole(CLIENT)
                        .requestMatchers(GET, API + "/orders/*/payments/*").hasAnyRole(CLIENT, ADMIN)
                        .requestMatchers(PATCH, API + "/orders/*").hasAnyRole(COURSIER, ADMIN)

                        // ---- Tout le reste : fermé --------------------------------------------------------------
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(CurrentUserAuthentication.converter(partnerAccesses)))
                        .authenticationEntryPoint(handlers.unauthorized())
                        .accessDeniedHandler(handlers.forbidden()))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(handlers.unauthorized())
                        .accessDeniedHandler(handlers.forbidden()));
        return http.build();
    }

    /**
     * Clé HMAC de 256 bits au moins, lue dans {@code MIAMZY_JWT_SECRET} (Base64), jamais écrite dans le dépôt.
     * Absente : clé aléatoire générée au démarrage (pratique en développement, mais les jetons ne survivent pas à un
     * redémarrage et deux instances ne se comprendraient pas).
     */
    @Bean
    SecretKey jwtSigningKey(@Value("${miamzy.jwt.secret:}") String base64Secret) {
        byte[] secret;
        if (base64Secret == null || base64Secret.isBlank()) {
            secret = new byte[32];
            new SecureRandom().nextBytes(secret);
            log.warn("MIAMZY_JWT_SECRET absent : clé de signature aléatoire générée pour cette exécution "
                    + "(les jetons émis seront refusés après un redémarrage)");
        } else {
            secret = Base64.getDecoder().decode(base64Secret.trim());
            if (secret.length < 32) {
                throw new IllegalStateException("MIAMZY_JWT_SECRET doit faire au moins 256 bits (32 octets encodés en Base64)");
            }
        }
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    /**
     * Vérification d'un jeton, dans cet ordre : algorithme imposé (HS256 seulement : « none » et tout autre algorithme
     * sont refusés), signature avec notre clé, puis le contenu : émetteur, expiration obligatoire et dépassée de 0 s
     * (pas de tolérance : un seul serveur signe et vérifie, il n'y a pas d'horloges à réconcilier), sujet et rôle présents.
     */
    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey, @Value("${miamzy.jwt.issuer}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(issuer),
                new JwtClaimValidator<>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<>(JwtClaimNames.SUB, Objects::nonNull),
                new JwtClaimValidator<>(JwtTokenService.ROLE_CLAIM, Objects::nonNull)));
        return decoder;
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSigningKey).algorithm(MacAlgorithm.HS256).build();
    }

    /** BCrypt, coût 12 (2^12 tours, environ 0,2 s par essai) : lent exprès, avec un sel aléatoire par mot de passe. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}

package com.miamzy.service;

import com.miamzy.exception.InvalidCredentialsException;
import com.miamzy.model.dto.TokenDTO;
import com.miamzy.model.entity.User;
import com.miamzy.repository.UserRepository;
import com.miamzy.security.JwtTokenService;
import com.miamzy.security.LoginAttemptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Connexion : email + mot de passe → jeton d'accès.
 * <ol>
 *   <li>compte ou adresse IP bloqué ? → 429, sans même regarder le mot de passe ;</li>
 *   <li>vérification BCrypt, <b>y compris quand le compte n'existe pas</b> (contre une empreinte factice) : la réponse
 *       prend le même temps, l'attaquant ne peut pas deviner les comptes existants au chronomètre ;</li>
 *   <li>échec → 401, toujours le même message, et une ligne dans les journaux (jamais le mot de passe tenté).</li>
 * </ol>
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokens;
    private final LoginAttemptService attempts;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtTokenService tokens,
                       LoginAttemptService attempts) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.attempts = attempts;
        this.dummyHash = passwordEncoder.encode("empreinte-factice-pour-un-temps-de-reponse-constant");
    }

    @Transactional(readOnly = true)
    public TokenDTO login(String rawEmail, String password, String ip) {
        String email = Passwords.normalizeEmail(rawEmail);
        try {
            attempts.checkNotBlocked(email, ip);
        } catch (RuntimeException blocked) {
            log.warn("Connexion refusée (bloquée) : compte={} ip={}", mask(email), ip);
            throw blocked;
        }

        Optional<User> user = users.findByEmail(email);
        boolean passwordMatches = false;
        if (Passwords.fitsBcrypt(password)) {
            passwordMatches = passwordEncoder.matches(password, user.map(User::getPasswordHash).orElse(dummyHash));
        } else {
            passwordEncoder.matches("", dummyHash); // trop long pour BCrypt : refusé, mais avec le même coût
        }
        if (user.isEmpty() || !passwordMatches) {
            LoginAttemptService.Failure failure = attempts.recordFailure(email, ip);
            log.warn("Échec de connexion : compte={} ip={} échec {}/{}{}", mask(email), ip,
                    failure.accountFailures(), failure.maxAccountFailures(), user.isEmpty() ? " (compte inconnu)" : "");
            if (failure.accountLocked() || failure.ipLocked()) {
                log.warn("Connexion bloquée {} min pour {}", failure.lockDuration().toMinutes(),
                        failure.accountLocked() ? "le compte " + mask(email) : "l'adresse " + ip);
            }
            throw new InvalidCredentialsException();
        }

        attempts.recordSuccess(email);
        User account = user.get();
        log.info("Connexion réussie : utilisateur={} rôle={} ip={}", account.getId(), account.getRole(), ip);
        JwtTokenService.IssuedToken token = tokens.issue(account);
        return new TokenDTO(token.value(), "Bearer", token.expiresInSeconds());
    }

    /** Email masqué pour les journaux : assez pour enquêter, pas une liste d'adresses en clair. c***@example.com */
    static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}

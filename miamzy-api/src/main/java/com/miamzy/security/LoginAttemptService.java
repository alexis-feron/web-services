package com.miamzy.security;

import com.miamzy.exception.TooManyLoginAttemptsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Anti force brute sur la connexion, deux compteurs d'échecs :
 * <ul>
 *   <li><b>par compte</b> (l'email tenté, qu'il existe ou non) : 5 échecs en 15 min bloquent ce compte 15 min.
 *       Contre l'attaque d'un compte depuis beaucoup d'adresses IP.</li>
 *   <li><b>par adresse IP</b> : 20 échecs en 15 min, tous comptes confondus, bloquent cette adresse 15 min.
 *       Contre une adresse qui essaie un mot de passe courant sur des milliers de comptes.</li>
 * </ul>
 * Pendant un blocage, la connexion est refusée <b>avant</b> de regarder le mot de passe : même le bon est refusé.
 * Un succès remet le compteur du compte à zéro. Le blocage n'est pas prolongé par les essais faits pendant le blocage
 * (sinon un attaquant pourrait bloquer un compte indéfiniment).
 * Compteurs en mémoire : avec plusieurs instances, il faudrait un stockage partagé (Redis).
 */
@Component
public class LoginAttemptService {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final int maxFailuresPerAccount;
    private final int maxFailuresPerIp;
    private final Duration window;
    private final Duration lockDuration;
    private final Map<String, Attempts> byAccount = new ConcurrentHashMap<>();
    private final Map<String, Attempts> byIp = new ConcurrentHashMap<>();

    public LoginAttemptService(@Value("${miamzy.login.max-failures-per-account:5}") int maxFailuresPerAccount,
                               @Value("${miamzy.login.max-failures-per-ip:20}") int maxFailuresPerIp,
                               @Value("${miamzy.login.window:15m}") Duration window,
                               @Value("${miamzy.login.lock-duration:15m}") Duration lockDuration) {
        this.maxFailuresPerAccount = maxFailuresPerAccount;
        this.maxFailuresPerIp = maxFailuresPerIp;
        this.window = window;
        this.lockDuration = lockDuration;
    }

    /** Refuse (429) si le compte ou l'adresse IP est bloqué, sans rien compter de plus. */
    public void checkNotBlocked(String account, String ip) {
        Instant now = Instant.now();
        long retryAfter = Math.max(secondsLeft(byAccount.get(account), now), secondsLeft(byIp.get(ip), now));
        if (retryAfter > 0) {
            throw new TooManyLoginAttemptsException(retryAfter);
        }
    }

    /** Note un échec. Renvoie le nombre d'échecs du compte et s'il vient d'être bloqué (pour les journaux). */
    public Failure recordFailure(String account, String ip) {
        Instant now = Instant.now();
        Attempts accountAttempts = byAccount.compute(account, (key, current) -> next(current, now, maxFailuresPerAccount));
        Attempts ipAttempts = byIp.compute(ip, (key, current) -> next(current, now, maxFailuresPerIp));
        cleanUpIfLarge(now);
        return new Failure(accountAttempts.failures(), maxFailuresPerAccount, accountAttempts.isLocked(now),
                ipAttempts.isLocked(now), lockDuration);
    }

    public void recordSuccess(String account) {
        byAccount.remove(account);
    }

    private Attempts next(Attempts current, Instant now, int max) {
        Attempts base = current == null || current.isExpired(now, window) ? new Attempts(0, now, null) : current;
        int failures = base.failures() + 1;
        return new Attempts(failures, base.windowStart(), failures >= max ? now.plus(lockDuration) : null);
    }

    private static long secondsLeft(Attempts attempts, Instant now) {
        if (attempts == null || !attempts.isLocked(now)) {
            return 0;
        }
        long millis = Duration.between(now, attempts.lockedUntil()).toMillis();
        return Math.max(1, (millis + 999) / 1000); // arrondi au-dessus : on ne dit jamais de revenir trop tôt
    }

    private void cleanUpIfLarge(Instant now) {
        if (byAccount.size() + byIp.size() > CLEANUP_THRESHOLD) {
            byAccount.values().removeIf(a -> a.isExpired(now, window));
            byIp.values().removeIf(a -> a.isExpired(now, window));
        }
    }

    /** Échecs depuis {@code windowStart}, et fin du blocage s'il y en a un. */
    private record Attempts(int failures, Instant windowStart, Instant lockedUntil) {
        boolean isLocked(Instant now) {
            return lockedUntil != null && lockedUntil.isAfter(now);
        }

        /** Fenêtre terminée et pas de blocage en cours, ou blocage terminé : on repart de zéro. */
        boolean isExpired(Instant now, Duration window) {
            if (lockedUntil != null) {
                return !lockedUntil.isAfter(now);
            }
            return windowStart.plus(window).isBefore(now);
        }
    }

    public record Failure(int accountFailures, int maxAccountFailures, boolean accountLocked, boolean ipLocked,
                          Duration lockDuration) {}
}

package com.miamzy.exception;

/** Trop d'échecs de connexion pour ce compte ou cette adresse IP : traduite en 429 avec l'en-tête Retry-After. */
public class TooManyLoginAttemptsException extends RuntimeException {
    private final long retryAfterSeconds;

    public TooManyLoginAttemptsException(long retryAfterSeconds) {
        super("Trop de tentatives de connexion : réessayez dans " + retryAfterSeconds + " s");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}

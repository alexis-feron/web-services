package com.miamzy.service;

import com.miamzy.exception.InvalidFieldException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Règles communes aux mots de passe et aux emails de connexion. */
final class Passwords {

    /** BCrypt ne lit que les 72 premiers octets : au-delà, deux mots de passe différents auraient la même empreinte. */
    static final int BCRYPT_MAX_BYTES = 72;

    private Passwords() {}

    static boolean fitsBcrypt(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES;
    }

    static void requireBcryptCompatible(String password) {
        if (!fitsBcrypt(password)) {
            throw new InvalidFieldException("password", "ne doit pas dépasser " + BCRYPT_MAX_BYTES + " octets (UTF-8)");
        }
    }

    static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}

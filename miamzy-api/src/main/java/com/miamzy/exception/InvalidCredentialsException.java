package com.miamzy.exception;

/**
 * Connexion refusée : traduite en 401. Un seul message, que le compte existe ou non, et que ce soit l'email ou le
 * mot de passe qui soit faux : la réponse ne doit pas permettre de deviner quels emails ont un compte.
 */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Email ou mot de passe incorrect");
    }
}

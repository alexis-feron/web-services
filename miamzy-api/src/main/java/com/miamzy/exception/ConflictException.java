package com.miamzy.exception;

/** L'état actuel des données empêche l'opération (email déjà pris, ressource encore utilisée) : traduite en 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}

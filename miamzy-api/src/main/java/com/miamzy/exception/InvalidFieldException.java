package com.miamzy.exception;

/** Un champ est syntaxiquement valide mais viole une règle métier (ex. pourcentage > 100) : traduite en 400. */
public class InvalidFieldException extends RuntimeException {
    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}

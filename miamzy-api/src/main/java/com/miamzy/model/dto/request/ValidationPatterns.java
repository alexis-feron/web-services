package com.miamzy.model.dto.request;

/** Règles de validation partagées par les corps de requête. */
final class ValidationPatterns {

    /** Chiffres, espaces, points, tirets, + initial optionnel : 6 à 20 caractères. */
    static final String PHONE = "^\\+?[0-9 .\\-]{6,20}$";
    static final String PHONE_MESSAGE = "doit être un numéro de téléphone (chiffres, espaces, + initial), 6 à 20 caractères";

    /** Pour les mises à jour partielles : le champ peut être absent, mais pas vide. */
    static final String NOT_BLANK = "^(?!\\s*$).+";
    static final String NOT_BLANK_MESSAGE = "ne doit pas être vide";

    private ValidationPatterns() {}
}

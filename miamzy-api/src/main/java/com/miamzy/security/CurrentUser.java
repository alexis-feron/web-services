package com.miamzy.security;

import com.miamzy.enumeration.Role;

import java.util.UUID;

/**
 * Qui fait la requête, tel que le dit un jeton dont la signature a été vérifiée.
 * C'est la seule source d'identité de l'API : jamais un identifiant lu dans le corps ou l'URL.
 * Dans un controller : {@code @AuthenticationPrincipal CurrentUser me}.
 */
public record CurrentUser(UUID id, Role role) {

    public boolean is(Role expected) {
        return role == expected;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}

package com.miamzy.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Les refus de Spring Security (401, 403) ont la même forme que toutes les autres erreurs de l'API (RFC 9457).
 * Le message ne dit jamais <i>pourquoi</i> un jeton est invalide (signature, algorithme, clé...) : ça n'aiderait
 * qu'un attaquant. Le client sait seulement qu'il doit se reconnecter.
 */
@Component
public class ProblemJsonSecurityHandlers {

    private final ObjectMapper objectMapper;

    public ProblemJsonSecurityHandlers(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 401 : pas de jeton, ou jeton refusé (modifié, non signé, autre clé, expiré...). */
    public AuthenticationEntryPoint unauthorized() {
        return (request, response, exception) -> {
            boolean tokenSent = request.getHeader(HttpHeaders.AUTHORIZATION) != null;
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, tokenSent ? "Bearer error=\"invalid_token\"" : "Bearer");
            write(request, response, HttpStatus.UNAUTHORIZED, tokenSent
                    ? "Jeton invalide ou expiré : connectez-vous (POST /api/v1/tokens) pour en obtenir un nouveau"
                    : "Authentification requise : envoyez un jeton dans l'en-tête « Authorization: Bearer <jeton> »");
        };
    }

    /** 403 : jeton valide, mais le rôle ne permet pas d'utiliser cette route. */
    public AccessDeniedHandler forbidden() {
        return (request, response, exception) -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String role = auth != null && auth.getPrincipal() instanceof CurrentUser user ? user.role().name() : "inconnu";
            write(request, response, HttpStatus.FORBIDDEN, "Accès refusé : le rôle " + role + " ne permet pas d'utiliser cette route");
        };
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String detail)
            throws IOException {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("detail", detail);
        problem.put("instance", request.getRequestURI());
        problem.put("status", status.value());
        problem.put("title", status.getReasonPhrase());
        response.setStatus(status.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}

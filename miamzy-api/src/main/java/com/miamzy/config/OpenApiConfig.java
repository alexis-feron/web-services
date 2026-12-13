package com.miamzy.config;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    static final String BEARER = "bearerAuth";
    private static final String PROBLEM_JSON = "application/problem+json";

    @Bean
    OpenAPI miamzyOpenApi() {
        return new OpenAPI()
                .servers(List.of(new Server().url("/").description("Serveur qui sert cette documentation")))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Jeton obtenu avec POST /api/v1/tokens, valable 15 minutes")))
                // Par défaut, toute route demande un jeton ; les routes publiques le disent avec @SecurityRequirements.
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .info(new Info()
                .title("API Miamzy")
                .version("v1")
                .description("""
                        API de la startup de livraison de repas Miamzy.

                        Authentification (bloc 2) :
                        - se connecter avec POST /api/v1/tokens (email + mot de passe) : on reçoit un jeton valable 15 minutes ;
                        - l'envoyer à chaque requête dans l'en-tête `Authorization: Bearer <jeton>` (bouton Authorize) ;
                        - routes publiques : inscription (POST /api/v1/consumers), connexion, cette documentation ;
                        - 401 : pas de jeton, ou jeton invalide ou expiré ; 403 : votre rôle ne permet pas cette route ;
                          404 : la ressource n'existe pas, ou n'est pas à vous ;
                        - rôles : CLIENT, COURSIER (livreur), ADMIN.

                        Conventions :
                        - toutes les routes sont sous /api/v1 ;
                        - montants en euros, nombres décimaux à 2 décimales max (ex. 12.50) ;
                        - dates au format ISO 8601 en UTC (ex. 2026-12-10T12:30:00Z) ;
                        - identifiants : UUID ;
                        - listes paginées : page (à partir de 0), size (20 par défaut, 100 max), sort ;
                        - toutes les erreurs ont la même forme : RFC 9457, application/problem+json (schéma Error).
                        """));
    }

    /** Ajoute 401 et 403 à chaque route protégée, sans les répéter à la main dans chaque controller. */
    @Bean
    OperationCustomizer securityResponses() {
        return (operation, handlerMethod) -> {
            if (handlerMethod.hasMethodAnnotation(SecurityRequirements.class)) {
                return operation; // route publique
            }
            Content problem = new Content().addMediaType(PROBLEM_JSON,
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/Error")));
            operation.getResponses().putIfAbsent("401", new ApiResponse().content(problem)
                    .description("Pas de jeton, ou jeton invalide (modifié, non signé, signé avec une autre clé) ou expiré"));
            operation.getResponses().putIfAbsent("403", new ApiResponse().content(problem)
                    .description("Jeton valide, mais votre rôle ne permet pas cette action"));
            return operation;
        };
    }
}

package com.miamzy.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI miamzyOpenApi() {
        return new OpenAPI()
                .servers(List.of(new Server().url("/").description("Serveur qui sert cette documentation")))
                .info(new Info()
                .title("API Miamzy")
                .version("v1")
                .description("""
                        API de la startup de livraison de repas Miamzy.

                        Conventions :
                        - toutes les routes sont sous /api/v1 ;
                        - montants en euros, nombres décimaux à 2 décimales max (ex. 12.50) ;
                        - dates au format ISO 8601 en UTC (ex. 2026-12-10T12:30:00Z) ;
                        - identifiants : UUID ;
                        - listes paginées : page (à partir de 0), size (20 par défaut, 100 max), sort ;
                        - toutes les erreurs ont la même forme : RFC 9457, application/problem+json (schéma Error).
                        """));
    }
}

package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(name = "TokenRequest", description = "Identifiants de connexion")
public record TokenRequest(
        @Schema(example = "admin@miamzy.fr")
        @NotBlank @Size(max = 255) String email,

        @Schema(description = "Mot de passe en clair (HTTPS obligatoire en production). Jamais journalisé.",
                example = "miamzy-demo", accessMode = Schema.AccessMode.WRITE_ONLY)
        @NotBlank @Size(max = 255) String password
) {}

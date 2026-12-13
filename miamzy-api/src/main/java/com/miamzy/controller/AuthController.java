package com.miamzy.controller;

import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.TokenDTO;
import com.miamzy.model.dto.request.TokenRequest;
import com.miamzy.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.miamzy.controller.ApiDocs.PROBLEM_JSON;

@RestController
@RequestMapping(ApiDocs.API_V1)
@Tag(name = "Authentification", description = "Connexion : on échange ses identifiants contre un jeton, une fois")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/tokens")
    @SecurityRequirements
    @Operation(operationId = "createToken", summary = "Se connecter (obtenir un jeton d'accès)",
            description = "Renvoie un JWT valable 15 minutes, à présenter ensuite à chaque requête dans l'en-tête "
                    + "`Authorization: Bearer <jeton>`. Expiré : se reconnecter. Après 5 échecs sur le même compte "
                    + "(ou 20 depuis la même adresse IP) en 15 minutes, la connexion est bloquée 15 minutes, "
                    + "même avec le bon mot de passe.")
    @ApiResponse(responseCode = "200", description = "Identifiants corrects : jeton d'accès")
    @ApiResponse(responseCode = "400", description = "JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Email ou mot de passe absent",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "401", description = "Email ou mot de passe incorrect (même message que le compte existe ou non)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "429", description = "Trop d'échecs : connexion bloquée pour ce compte ou cette adresse IP",
            headers = @Header(name = "Retry-After", description = "Secondes à attendre avant de réessayer"),
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<TokenDTO> login(@Valid @RequestBody TokenRequest request, HttpServletRequest http) {
        TokenDTO token = service.login(request.email(), request.password(), http.getRemoteAddr());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(token);
    }
}

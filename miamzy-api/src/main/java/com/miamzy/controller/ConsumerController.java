package com.miamzy.controller;

import com.miamzy.model.dto.ConsumerDTO;
import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.request.ConsumerCreateRequest;
import com.miamzy.model.dto.request.ConsumerUpdateRequest;
import com.miamzy.service.ConsumerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.miamzy.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

import static com.miamzy.controller.ApiDocs.PROBLEM_JSON;

@RestController
@RequestMapping(ApiDocs.API_V1 + "/consumers")
@Tag(name = "Consumers", description = "Comptes et profils des consommateurs (appli mobile)")
public class ConsumerController {

    private final ConsumerService service;

    public ConsumerController(ConsumerService service) {
        this.service = service;
    }

    @PostMapping
    @SecurityRequirements
    @Operation(operationId = "createConsumer", summary = "S'inscrire (créer un compte client)",
            description = "Route publique d'inscription. Le compte créé a toujours le rôle CLIENT, quoi qu'on envoie "
                    + "(un champ « role » est ignoré). Le mot de passe est haché (BCrypt) avant stockage. "
                    + "La réponse ne contient ni email, ni téléphone, ni mot de passe.")
    @ApiResponse(responseCode = "201", description = "Compte créé",
            headers = @Header(name = "Location", description = "URL du profil créé"))
    @ApiResponse(responseCode = "400", description = "JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Champ manquant ou invalide (voir errors)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Un compte existe déjà avec cet email",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<ConsumerDTO> create(@Valid @RequestBody ConsumerCreateRequest request) {
        ConsumerDTO created = service.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.getId()).toUri())
                .body(created);
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getConsumer", summary = "Consulter son profil",
            description = "Un client ne voit que son propre profil (celui d'un autre répond 404, comme un profil "
                    + "inexistant), l'admin tous. Ne renvoie que les champs affichables : jamais l'email, le téléphone "
                    + "ni le mot de passe.")
    @ApiResponse(responseCode = "200", description = "Profil trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Consommateur introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ConsumerDTO get(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser me) {
        return service.get(id, me);
    }

    @PatchMapping("/{id}")
    @Operation(operationId = "updateConsumer", summary = "Modifier son profil",
            description = "Mise à jour partielle : seuls les champs envoyés sont modifiés. L'email et le mot de passe ne se changent pas ici.")
    @ApiResponse(responseCode = "200", description = "Profil mis à jour")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID, ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Champ invalide (voir errors)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Consommateur introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ConsumerDTO update(@PathVariable UUID id, @Valid @RequestBody ConsumerUpdateRequest request, @AuthenticationPrincipal CurrentUser me) {
        return service.update(id, request, me);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteConsumer", summary = "Supprimer son compte",
            description = "Refusé si le consommateur a déjà passé des commandes (historique à conserver).")
    @ApiResponse(responseCode = "204", description = "Compte supprimé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Consommateur introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Le consommateur a des commandes",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser me) {
        service.delete(id, me);
    }
}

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
import io.swagger.v3.oas.annotations.tags.Tag;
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
    @Operation(operationId = "createConsumer", summary = "Créer un compte consommateur",
            description = "Le mot de passe est haché (BCrypt) avant stockage. La réponse ne contient ni email, ni téléphone, ni mot de passe.")
    @ApiResponse(responseCode = "201", description = "Compte créé",
            headers = @Header(name = "Location", description = "URL du profil créé"))
    @ApiResponse(responseCode = "400", description = "Champ manquant ou invalide, ou JSON illisible",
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
    @Operation(operationId = "getConsumer", summary = "Consulter le profil d'un consommateur",
            description = "Ne renvoie que les champs affichables : jamais l'email, le téléphone ni le mot de passe.")
    @ApiResponse(responseCode = "200", description = "Profil trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Consommateur introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ConsumerDTO get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PatchMapping("/{id}")
    @Operation(operationId = "updateConsumer", summary = "Modifier son profil",
            description = "Mise à jour partielle : seuls les champs envoyés sont modifiés. L'email et le mot de passe ne se changent pas ici.")
    @ApiResponse(responseCode = "200", description = "Profil mis à jour")
    @ApiResponse(responseCode = "400", description = "Champ invalide, identifiant invalide ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Consommateur introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ConsumerDTO update(@PathVariable UUID id, @Valid @RequestBody ConsumerUpdateRequest request) {
        return service.update(id, request);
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
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}

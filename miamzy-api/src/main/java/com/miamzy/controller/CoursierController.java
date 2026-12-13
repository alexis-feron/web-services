package com.miamzy.controller;

import com.miamzy.model.dto.CoursierDTO;
import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.request.CoursierCreateRequest;
import com.miamzy.model.dto.request.CoursierUpdateRequest;
import com.miamzy.service.CoursierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
@RequestMapping(ApiDocs.API_V1 + "/coursiers")
@Tag(name = "Coursiers", description = "Comptes et profils des coursiers (appli mobile)")
public class CoursierController {

    private final CoursierService service;

    public CoursierController(CoursierService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(operationId = "createCoursier", summary = "Créer un compte coursier (admin)",
            description = "Le mot de passe est haché (BCrypt) avant stockage. La réponse ne contient ni email, ni téléphone, ni mot de passe.")
    @ApiResponse(responseCode = "201", description = "Compte créé",
            headers = @Header(name = "Location", description = "URL du profil créé"))
    @ApiResponse(responseCode = "400", description = "JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Champ manquant ou invalide (voir errors)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Un compte existe déjà avec cet email",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<CoursierDTO> create(@Valid @RequestBody CoursierCreateRequest request) {
        CoursierDTO created = service.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.getId()).toUri())
                .body(created);
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getCoursier", summary = "Consulter le profil d'un coursier",
            description = "Ne renvoie que les champs affichables : jamais l'email, le téléphone ni le mot de passe.")
    @ApiResponse(responseCode = "200", description = "Profil trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Coursier introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public CoursierDTO get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PatchMapping("/{id}")
    @Operation(operationId = "updateCoursier", summary = "Modifier son profil",
            description = "Mise à jour partielle : seuls les champs envoyés sont modifiés. L'email et le mot de passe ne se changent pas ici.")
    @ApiResponse(responseCode = "200", description = "Profil mis à jour")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID, ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Champ invalide (voir errors)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Coursier introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public CoursierDTO update(@PathVariable UUID id, @Valid @RequestBody CoursierUpdateRequest request, @AuthenticationPrincipal CurrentUser me) {
        return service.update(id, request, me);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteCoursier", summary = "Supprimer un compte coursier (admin)",
            description = "Refusé si le coursier a déjà passé des commandes (historique à conserver).")
    @ApiResponse(responseCode = "204", description = "Compte supprimé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Coursier introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Le coursier a des commandes",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
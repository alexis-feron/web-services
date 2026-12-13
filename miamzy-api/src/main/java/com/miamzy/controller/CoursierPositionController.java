package com.miamzy.controller;

import com.miamzy.model.dto.CoursierPositionDTO;
import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.request.PositionUpdateRequest;
import com.miamzy.service.CoursierPositionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.miamzy.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

import static com.miamzy.controller.ApiDocs.PROBLEM_JSON;

@RestController
@RequestMapping(ApiDocs.API_V1 + "/coursiers/{id}")
@Tag(name = "Positions des coursiers", description = "Suivi en temps réel des livreurs (bonus)")
public class CoursierPositionController {

    private final CoursierPositionService service;

    public CoursierPositionController(CoursierPositionService service) {
        this.service = service;
    }

    @PutMapping("/position")
    @Operation(operationId = "updateCoursierPosition", summary = "Envoyer sa position (livreur)",
            description = "Remplace la position courante du livreur : seule la dernière est gardée. Prévu pour un envoi "
                    + "toutes les 5 secondes. Limite par livreur : rafale de 3, puis 1 position par seconde. "
                    + "Un livreur n'envoie que sa propre position (403 sinon).")
    @ApiResponse(responseCode = "200", description = "Position enregistrée et diffusée aux clients abonnés")
    @ApiResponse(responseCode = "400", description = "JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Latitude ou longitude absente ou hors limites",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Coursier introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "429", description = "Trop de positions envoyées par ce livreur",
            headers = @Header(name = "Retry-After", description = "Secondes à attendre avant de réessayer"),
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public CoursierPositionDTO update(@PathVariable UUID id, @Valid @RequestBody PositionUpdateRequest request, @AuthenticationPrincipal CurrentUser me) {
        return service.update(id, request, me);
    }

    @GetMapping("/position")
    @Operation(operationId = "getCoursierPosition", summary = "Lire la dernière position d'un livreur (client)",
            description = "Visible par le livreur lui-même, l'admin, et un client seulement pendant que ce livreur lui "
                    + "livre une commande (DELIVERING). Sinon 404.")
    @ApiResponse(responseCode = "200", description = "Dernière position connue")
    @ApiResponse(responseCode = "404", description = "Coursier introuvable ou position encore inconnue",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public CoursierPositionDTO get(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser me) {
        return service.get(id, me);
    }

    @GetMapping(value = "/position-events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(operationId = "streamCoursierPosition", summary = "Suivre un livreur en temps réel (Server-Sent Events)",
            description = "Flux text/event-stream : un événement « position » tout de suite (dernière position connue), "
                    + "puis un à chaque nouvelle position du livreur. Connexion fermée par le serveur après 30 minutes : "
                    + "le client se reconnecte (EventSource le fait automatiquement).")
    @ApiResponse(responseCode = "200", description = "Flux d'événements « position » (données au format CoursierPosition)",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                    schema = @Schema(implementation = CoursierPositionDTO.class)))
    @ApiResponse(responseCode = "404", description = "Coursier introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public SseEmitter stream(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser me) {
        return service.subscribe(id, me);
    }
}

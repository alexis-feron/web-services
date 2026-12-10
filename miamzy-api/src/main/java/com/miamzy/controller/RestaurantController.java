package com.miamzy.controller;

import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.RestaurantDTO;
import com.miamzy.model.dto.request.RestaurantCreateRequest;
import com.miamzy.model.dto.request.RestaurantUpdateRequest;
import com.miamzy.service.RestaurantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

import static com.miamzy.controller.ApiDocs.PROBLEM_JSON;

@RestController
@RequestMapping(ApiDocs.API_V1 + "/restaurants")
@Tag(name = "Restaurants", description = "Restaurants partenaires : consultation (appli) et gestion (back-office)")
public class RestaurantController {

    private final RestaurantService service;

    public RestaurantController(RestaurantService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "listRestaurants", summary = "Lister les restaurants",
            description = "Paginé : 20 par page par défaut, 100 maximum (une taille supérieure est ramenée à 100). "
                    + "Pages numérotées à partir de 0. Tri par nom par défaut, ex. sort=name,desc.")
    @ApiResponse(responseCode = "200", description = "Une page de restaurants")
    @ApiResponse(responseCode = "400", description = "Paramètre de tri ou de pagination invalide",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public PagedModel<RestaurantDTO> list(@ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return new PagedModel<>(service.list(pageable));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getRestaurant", summary = "Consulter un restaurant")
    @ApiResponse(responseCode = "200", description = "Restaurant trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Restaurant introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public RestaurantDTO get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(operationId = "createRestaurant", summary = "Créer un restaurant (back-office)")
    @ApiResponse(responseCode = "201", description = "Restaurant créé",
            headers = @Header(name = "Location", description = "URL du restaurant créé"))
    @ApiResponse(responseCode = "400", description = "Champ manquant ou invalide, ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<RestaurantDTO> create(@Valid @RequestBody RestaurantCreateRequest request) {
        RestaurantDTO created = service.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.getId()).toUri())
                .body(created);
    }

    @PatchMapping("/{id}")
    @Operation(operationId = "updateRestaurant", summary = "Modifier un restaurant (back-office)",
            description = "Mise à jour partielle : seuls les champs envoyés sont modifiés.")
    @ApiResponse(responseCode = "200", description = "Restaurant mis à jour")
    @ApiResponse(responseCode = "400", description = "Champ invalide, identifiant invalide ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Restaurant introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public RestaurantDTO update(@PathVariable UUID id, @Valid @RequestBody RestaurantUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteRestaurant", summary = "Supprimer un restaurant (back-office)",
            description = "Refusé si le restaurant a déjà des commandes (historique à conserver).")
    @ApiResponse(responseCode = "204", description = "Restaurant supprimé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Restaurant introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Le restaurant a des commandes",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}

package com.miamzy.controller;

import com.miamzy.model.dto.DishDTO;
import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.request.DishCreateRequest;
import com.miamzy.service.DishService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.miamzy.controller.ApiDocs.PROBLEM_JSON;

@RestController
@RequestMapping(ApiDocs.API_V1 + "/restaurants/{restaurantId}/dishes")
@Tag(name = "Restaurants", description = "Restaurants partenaires : consultation (appli) et gestion (back-office)")
public class DishController {

    private final DishService service;

    public DishController(DishService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "listDishes", summary = "Consulter la carte d'un restaurant",
            description = "Les plats et leurs prix. Pour commander, envoyer leurs identifiants dans items[].dishId.")
    @ApiResponse(responseCode = "200", description = "La carte, triée par nom")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Restaurant introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public List<DishDTO> menu(@PathVariable UUID restaurantId) {
        return service.menu(restaurantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "addDish", summary = "Ajouter un plat à la carte (back-office)")
    @ApiResponse(responseCode = "201", description = "Plat ajouté")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID, ou JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Nom absent, prix absent, négatif ou à plus de 2 décimales",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Restaurant introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public DishDTO add(@PathVariable UUID restaurantId, @Valid @RequestBody DishCreateRequest request) {
        return service.add(restaurantId, request);
    }
}

package com.miamzy.controller;

import com.miamzy.model.dto.DiscountDTO;
import com.miamzy.model.dto.ErrorDTO;
import com.miamzy.model.dto.request.DiscountCreateRequest;
import com.miamzy.service.DiscountService;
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

/**
 * Pas de modification d'une remise : on en crée une nouvelle, pour qu'une remise déjà appliquée
 * à des commandes garde le sens qu'elle avait.
 */
@RestController
@RequestMapping(ApiDocs.API_V1 + "/discounts")
@Tag(name = "Discounts", description = "Remises (gestion back-office)")
public class DiscountController {

    private final DiscountService service;

    public DiscountController(DiscountService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "listDiscounts", summary = "Lister les remises",
            description = "Paginé : 20 par page par défaut, 100 maximum (une taille supérieure est ramenée à 100). "
                    + "Pages numérotées à partir de 0.")
    @ApiResponse(responseCode = "200", description = "Une page de remises")
    @ApiResponse(responseCode = "400", description = "Paramètre de tri ou de pagination invalide",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public PagedModel<DiscountDTO> list(
            @ParameterObject @PageableDefault(size = 20, sort = {"discountType", "discount"}) Pageable pageable) {
        return new PagedModel<>(service.list(pageable));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getDiscount", summary = "Consulter une remise")
    @ApiResponse(responseCode = "200", description = "Remise trouvée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Remise introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public DiscountDTO get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(operationId = "createDiscount", summary = "Créer une remise (back-office)",
            description = "PERCENTAGE : discount entre 0 (exclu) et 100. FIXED : discount en euros, 2 décimales max.")
    @ApiResponse(responseCode = "201", description = "Remise créée",
            headers = @Header(name = "Location", description = "URL de la remise créée"))
    @ApiResponse(responseCode = "400", description = "JSON illisible",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Champ manquant ou invalide (ex. pourcentage > 100)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<DiscountDTO> create(@Valid @RequestBody DiscountCreateRequest request) {
        DiscountDTO created = service.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.getId()).toUri())
                .body(created);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteDiscount", summary = "Supprimer une remise (back-office)",
            description = "Refusé si la remise a déjà été appliquée à des commandes.")
    @ApiResponse(responseCode = "204", description = "Remise supprimée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un UUID",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Remise introuvable",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "La remise est utilisée par des commandes",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ErrorDTO.class)))
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}

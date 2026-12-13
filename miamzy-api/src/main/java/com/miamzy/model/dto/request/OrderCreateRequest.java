package com.miamzy.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Le client choisit des plats et des quantités ; le nom et le prix de la commande sont calculés par le serveur à partir
 * de la carte. Un champ {@code name}, {@code price}, {@code totalPrice} ou {@code status} envoyé quand même est ignoré.
 */
@Schema(name = "OrderCreate", description = "Création d'une commande dans un restaurant. Le prix est calculé par le "
        + "serveur à partir de la carte : un prix envoyé par le client est ignoré.")
public record OrderCreateRequest(
        @Schema(description = "Les plats commandés (1 à 10 lignes)")
        @NotEmpty @Size(max = 10) List<@NotNull @Valid OrderItemRequest> items,

        @Schema(description = "Déprécié (bloc 2) : le client qui commande est celui du jeton. Facultatif ; s'il est envoyé, "
                + "il doit être égal à l'identifiant du client connecté (sinon 403).",
                example = "3f6c1d2e-8b4a-4c1e-9f0a-2b7d5e6a9c10", nullable = true, deprecated = true)
        UUID consumerId,

        @Schema(description = "Identifiant d'une remise optionnelle à appliquer", nullable = true)
        UUID discountId,

        @Schema(description = "Code promo optionnel saisi par l'utilisateur (insensible à la casse). "
                + "Ajouté sans casser la v1 : une commande sans code se crée exactement comme avant.",
                example = "MIAMZY20", nullable = true)
        @Size(max = 30) String promoCode
) {}
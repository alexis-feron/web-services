package com.miamzy;

import com.miamzy.enumeration.OrderStatus;
import com.miamzy.enumeration.Role;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Coursier;
import com.miamzy.model.entity.Dish;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.PartnerAccess;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.model.entity.User;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.PartnerAccessRepository;
import com.miamzy.repository.RestaurantRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Attaques classiques rejouées contre l'API (authentification, intégrité du jeton, BOLA, RBAC, force brute,
 * mass assignment, injection SQL, jetons partenaires).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAttackTests extends ApiTestSupport {

    private static final String PASSWORD = "test-demo-password";

    @Autowired private MockMvc mockMvc;
    @Autowired private RestaurantRepository restaurants;
    @Autowired private OrderRepository orders;
    @Autowired private PartnerAccessRepository partnerAccesses;
    @Autowired private PasswordEncoder passwordEncoder;

    private Consumer alice;
    private Consumer bob;
    private Restaurant restaurantA;
    private Restaurant restaurantB;
    private Order bobOrder;
    private Dish margherita;
    private Coursier coursier;

    @BeforeEach
    void setUp() {
        alice = newClient("Alice", passwordEncoder.encode(PASSWORD));
        bob = newClient("Bob");

        restaurantA = new Restaurant();
        restaurantA.setName("Pizzeria Napoli");
        restaurantA.setAddress("45 cours Vitton, Lyon");
        restaurantA = restaurants.save(restaurantA);

        restaurantB = new Restaurant();
        restaurantB.setName("Sushi Kaito");
        restaurantB.setAddress("8 rue de la République, Lyon");
        restaurantB = restaurants.save(restaurantB);

        margherita = newDish(restaurantA, "Pizza Margherita", "11.50");
        coursier = newCoursier();

        bobOrder = new Order();
        bobOrder.setName("1x Pizza Margherita");
        bobOrder.setPrice(new BigDecimal("12.00"));
        bobOrder.setTotalPrice(new BigDecimal("12.00"));
        bobOrder.setStatus(OrderStatus.PENDING);
        bobOrder.setConsumer(bob);
        bobOrder.setRestaurant(restaurantA);
        bobOrder = orders.save(bobOrder);
    }

    @Test
    @DisplayName("Attaque 1 (Authentification) : Accès refusé sans jeton (401)")
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get(API + "/orders").with(anonymous()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Attaque 2 (Intégrité JWT) : Jeton falsifié en rôle ADMIN rejeté (401)")
    void tamperedJwtRoleReturns401() throws Exception {
        String validToken = tokens.issue(alice.getUser()).value();
        String[] parts = validToken.split("\\.");

        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"iss\":\"miamzy-api\",\"sub\":\"" + alice.getId() + "\",\"role\":\"ADMIN\",\"exp\":4102444800}")
                        .getBytes(StandardCharsets.UTF_8));
        String forgedToken = parts[0] + "." + forgedPayload + "." + parts[2];

        mockMvc.perform(get(API + "/admin/orders").with(bearer(forgedToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Attaque 3 (IDOR / BOLA) : Alice ne peut pas lire ni payer la commande de Bob (404)")
    void consumerCannotAccessOrPayAnotherConsumerOrder() throws Exception {
        mockMvc.perform(get(API + "/orders/" + bobOrder.getId()).with(as(alice)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post(API + "/orders/" + bobOrder.getId() + "/payments").with(as(alice))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isNotFound());

        assertThat(orders.findById(bobOrder.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    @DisplayName("Attaque 4 (RBAC) : Un client ne peut pas appeler une route admin (403)")
    void consumerCannotAccessAdminRoute() throws Exception {
        mockMvc.perform(get(API + "/admin/orders").with(as(alice)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Attaque 5 (Brute-force) : Blocage 429 avec Retry-After après 5 échecs de connexion")
    void loginBruteForceTriggers429() throws Exception {
        String ip = randomIpAddress();
        String email = alice.getUser().getEmail();
        String badLoginPayload = "{\"email\":\"" + email + "\",\"password\":\"mauvais-mdp\"}";

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post(API + "/tokens").with(fromIp(ip))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badLoginPayload))
                    .andExpect(status().isUnauthorized());
        }

        // 6e tentative bloquée même avec le bon mot de passe
        mockMvc.perform(post(API + "/tokens").with(fromIp(ip))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Attaque 6a (Mass Assignment) : modifier son profil en envoyant role=admin ne change pas le rôle")
    void roleInProfileUpdateIsIgnored() throws Exception {
        mockMvc.perform(patch(API + "/consumers/" + alice.getId()).with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstname\":\"Alice-Modifie\",\"role\":\"admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstname").value("Alice-Modifie"))
                .andExpect(jsonPath("$.role").doesNotExist());
        User account = users.findById(alice.getId()).orElseThrow();
        assertThat(account.getRole()).isEqualTo(Role.CLIENT);
        // Un nouveau jeton (émis d'après la base) ne donne toujours pas accès au back-office
        mockMvc.perform(get(API + "/admin/orders").with(as(account)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Attaque 6b (Validation) : une quantité négative ou nulle est refusée (422), rien n'est créé")
    void negativeQuantityIsRejected() throws Exception {
        long before = orders.count();
        mockMvc.perform(post(API + "/restaurants/" + restaurantA.getId() + "/orders").with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderOf(margherita, -2)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors[0].field").value("items[0].quantity"));
        mockMvc.perform(post(API + "/restaurants/" + restaurantA.getId() + "/orders").with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderOf(margherita, 0)))
                .andExpect(status().is(422));
        assertThat(orders.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("Attaque 6c (Mass Assignment) : le prix, le total et le statut envoyés par le client sont ignorés")
    void clientSidePriceIsIgnored() throws Exception {
        mockMvc.perform(post(API + "/restaurants/" + restaurantA.getId() + "/orders").with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderOf(margherita, 2, "\"name\":\"Cadeau\"", "\"price\":0.01",
                                "\"totalPrice\":0.01", "\"status\":\"DELIVERED\"")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("2x Pizza Margherita"))
                .andExpect(jsonPath("$.price").value(23.00))
                .andExpect(jsonPath("$.totalPrice").value(23.00))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("Attaque 6d (Validation) : un plat d'un autre restaurant (422) ou un statut qui n'existe pas (422)")
    void unknownDishOrStatusIsRejected() throws Exception {
        Dish sushi = newDish(restaurantB, "Plateau Sushi", "18.00");
        mockMvc.perform(post(API + "/restaurants/" + restaurantA.getId() + "/orders").with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderOf(sushi, 1)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors[0].field").value("items[0].dishId"));

        bobOrder.setStatus(OrderStatus.DELIVERING);
        bobOrder.setCoursier(coursier);
        orders.save(bobOrder);
        mockMvc.perform(patch(API + "/orders/" + bobOrder.getId()).with(as(coursier))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"TELEPORTED\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors[0].field").value("status"));
        assertThat(orders.findById(bobOrder.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.DELIVERING);
    }

    @Test
    @DisplayName("Attaque 7 (Injection SQL) : ?q=piz trouve la pizzeria, ?q=' OR '1'='1 ne renvoie rien")
    void searchIsNotInjectable() throws Exception {
        mockMvc.perform(get(API + "/restaurants").with(as(alice)).param("q", "piz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", hasItem("Pizzeria Napoli")))
                .andExpect(jsonPath("$.content[*].name", not(hasItem("Sushi Kaito"))));

        mockMvc.perform(get(API + "/restaurants").with(as(alice)).param("q", "' OR '1'='1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    @DisplayName("Attaque 7b (Jeton partenaire) : lecture du restaurant autorisé, 403 pour un autre, pour créer ou payer")
    void partnerTokenIsReadOnlyAndLimitedToItsRestaurant() throws Exception {
        // Enregistrement de l'accès partenaire en base : le jeton n'est valable que tant qu'il existe
        PartnerAccess access = new PartnerAccess();
        access.setPartnerName("StatsResto");
        access.setScope("orders:read");
        access.setRestaurantId(restaurantA.getId());
        access = partnerAccesses.save(access);
        String partnerToken = tokens.issuePartner(access).value();

        // Lecture restaurantA -> 200
        mockMvc.perform(get(API + "/restaurants/" + restaurantA.getId() + "/orders").with(bearer(partnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(bobOrder.getId().toString()));

        // Lecture restaurantB -> 403
        mockMvc.perform(get(API + "/restaurants/" + restaurantB.getId() + "/orders").with(bearer(partnerToken)))
                .andExpect(status().isForbidden());

        // Créer ou payer une commande avec un jeton en lecture seule -> 403, rien ne change
        long before = orders.count();
        mockMvc.perform(post(API + "/restaurants/" + restaurantA.getId() + "/orders").with(bearer(partnerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderOf(margherita, 1)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(API + "/orders/" + bobOrder.getId() + "/payments").with(bearer(partnerToken))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isForbidden());
        assertThat(orders.count()).isEqualTo(before);
        assertThat(orders.findById(bobOrder.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING);

        // Les autres lectures ne lui sont pas ouvertes non plus
        mockMvc.perform(get(API + "/orders").with(bearer(partnerToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(API + "/orders/" + bobOrder.getId()).with(bearer(partnerToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Attaque 8 (Révocation) : un jeton partenaire révoqué par l'admin est refusé tout de suite (401)")
    void revokedPartnerTokenIsRejectedImmediately() throws Exception {
        User admin = newAdmin();
        String body = mockMvc.perform(post(API + "/admin/partners/tokens").with(as(admin))
                        .param("partnerName", "NutriStats")
                        .param("restaurantId", restaurantA.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("orders:read"))
                .andReturn().getResponse().getContentAsString();
        String tokenId = JsonPath.read(body, "$.tokenId");
        String partnerToken = JsonPath.read(body, "$.token");

        // Un client ne peut pas émettre de jeton partenaire
        mockMvc.perform(post(API + "/admin/partners/tokens").with(as(alice))
                        .param("partnerName", "Pirate")
                        .param("restaurantId", restaurantA.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(API + "/restaurants/" + restaurantA.getId() + "/orders").with(bearer(partnerToken)))
                .andExpect(status().isOk());

        mockMvc.perform(delete(API + "/admin/partners/tokens/" + tokenId).with(as(admin)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(API + "/restaurants/" + restaurantA.getId() + "/orders").with(bearer(partnerToken)))
                .andExpect(status().isUnauthorized());
    }

    private static RequestPostProcessor bearer(String token) {
        String ip = randomIpAddress();
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            request.setRemoteAddr(ip);
            return request;
        };
    }
}

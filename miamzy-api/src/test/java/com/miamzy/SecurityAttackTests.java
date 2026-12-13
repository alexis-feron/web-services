package com.miamzy;

import com.miamzy.enumeration.OrderStatus;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.PartnerAccess;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.*;
import com.miamzy.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAttackTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private ConsumerRepository consumers;
    @Autowired private RestaurantRepository restaurants;
    @Autowired private OrderRepository orders;
    @Autowired private PaymentRepository payments;
    @Autowired private PartnerAccessRepository partnerAccesses;

    private Consumer alice;
    private Consumer bob;
    private Restaurant restaurantA;
    private Restaurant restaurantB;
    private Order bobOrder;

    @BeforeEach
    void setUp() {
        payments.deleteAll();
        orders.deleteAll();
        partnerAccesses.deleteAll();
        consumers.deleteAll();
        restaurants.deleteAll();

        String hash = new BCryptPasswordEncoder().encode("test-demo-password");

        alice = new Consumer();
        alice.setFirstname("Alice");
        alice.setLastname("Martin");
        alice.setEmail("alice@test.fr");
        alice.setPassword(hash);
        alice.setAddress("1 rue de la Paix, Lyon");
        alice = consumers.save(alice);

        bob = new Consumer();
        bob.setFirstname("Bob");
        bob.setLastname("Dupont");
        bob.setEmail("bob@test.fr");
        bob.setPassword(hash);
        bob.setAddress("2 rue Mercière, Lyon");
        bob = consumers.save(bob);

        restaurantA = new Restaurant();
        restaurantA.setName("Pizzeria Napoli");
        restaurantA.setAddress("45 cours Vitton, Lyon");
        restaurantA = restaurants.save(restaurantA);

        restaurantB = new Restaurant();
        restaurantB.setName("Sushi Kaito");
        restaurantB.setAddress("8 rue de la République, Lyon");
        restaurantB = restaurants.save(restaurantB);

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
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Attaque 2 (Intégrité JWT) : Jeton falsifié en rôle ADMIN rejeté (401)")
    void tamperedJwtRoleReturns401() throws Exception {
        String validToken = jwtService.generateToken(alice.getId(), "CONSUMER");
        String[] parts = validToken.split("\\.");

        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"sub\":\"" + alice.getId() + "\",\"role\":\"ADMIN\"}")
                        .getBytes(StandardCharsets.UTF_8));
        String forgedToken = parts[0] + "." + forgedPayload + "." + parts[2];

        mockMvc.perform(get("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + forgedToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Attaque 3 (IDOR / BOLA) : Alice ne peut pas lire ni payer la commande de Bob (404)")
    void consumerCannotAccessOrPayAnotherConsumerOrder() throws Exception {
        String aliceToken = jwtService.generateToken(alice.getId(), "CONSUMER");

        mockMvc.perform(get("/api/v1/orders/" + bobOrder.getId())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/orders/" + bobOrder.getId() + "/payments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Attaque 4 (RBAC) : Un client ne peut pas appeler une route admin (403)")
    void consumerCannotAccessAdminRoute() throws Exception {
        String aliceToken = jwtService.generateToken(alice.getId(), "CONSUMER");

        mockMvc.perform(get("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Attaque 5 (Brute-force) : Blocage 429 avec Retry-After après 5 échecs de connexion")
    void loginBruteForceTriggers429() throws Exception {
        String badLoginPayload = "{\"email\":\"" + alice.getEmail() + "\",\"password\":\"mauvais-mdp\"}";

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badLoginPayload))
                    .andExpect(status().isUnauthorized());
        }

        // 6ème tentative bloquée même avec le bon mot de passe
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + alice.getEmail() + "\",\"password\":\"test-demo-password\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Attaque 6 (Mass Assignment & Validation) : Élévation de rôle ignorée et quantité négative rejetée (422)")
    void massAssignmentAndInvalidValuesAreBlocked() throws Exception {
        String aliceToken = jwtService.generateToken(alice.getId(), "CONSUMER");

        // Tentative de passer ADMIN via PATCH profil -> ignorée, le jeton d'Alice reste rejeté sur /admin
        mockMvc.perform(patch("/api/v1/consumers/" + alice.getId())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstname\":\"Alice-Modifie\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstname").value("Alice-Modifie"))
                .andExpect(jsonPath("$.role").doesNotExist());

        // Tentative de commande avec quantité négative -> 422
        mockMvc.perform(post("/api/v1/restaurants/" + restaurantA.getId() + "/orders")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Burger\",\"quantity\":-2,\"unitPrice\":10.00}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Attaque 7 (Injection SQL & Scope Partenaire) : Injection neutralisée et écriture partenaire refusée (403)")
    void sqlInjectionAndPartnerWriteAreBlocked() throws Exception {
        String aliceToken = jwtService.generateToken(alice.getId(), "CONSUMER");

        // Injection SQL dans la recherche -> 0 résultat
        mockMvc.perform(get("/api/v1/restaurants")
                        .param("q", "' OR '1'='1")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        // Enregistrement de l'accès partenaire en base pour que le jti soit valide
        PartnerAccess access = new PartnerAccess();
        access.setPartnerName("StatsResto");
        access.setScope("orders:read");
        access.setRestaurantId(restaurantA.getId());
        access = partnerAccesses.save(access);

        String partnerToken = jwtService.generatePartnerRestaurantToken(
                access.getId(), restaurantA.getId(), "orders:read");

        // Lecture restaurantA -> 200
        mockMvc.perform(get("/api/v1/restaurants/" + restaurantA.getId() + "/orders")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk());

        // Lecture restaurantB -> 403
        mockMvc.perform(get("/api/v1/restaurants/" + restaurantB.getId() + "/orders")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());

        // Création commande avec jeton lecture seule -> 403
        mockMvc.perform(post("/api/v1/restaurants/" + restaurantA.getId() + "/orders")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"Pizza\",\"price\":12.00,\"consumerId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isForbidden());
    }
}
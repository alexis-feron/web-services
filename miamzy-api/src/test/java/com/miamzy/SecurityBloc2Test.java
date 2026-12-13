package com.miamzy;

import com.jayway.jsonpath.JsonPath;
import com.miamzy.enumeration.OrderStatus;
import com.miamzy.enumeration.Role;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Coursier;
import com.miamzy.model.entity.Dish;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.model.entity.User;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.PaymentRepository;
import com.miamzy.repository.RestaurantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bloc 2 : un test (au moins) par « Résultat attendu » de chaque étape. Si une protection disparaît, un test rougit.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class SecurityBloc2Test extends ApiTestSupport {

    private static final String PASSWORD = "Bon-Mot-De-Passe-42";

    @Autowired MockMvc mvc;
    @Autowired RestaurantRepository restaurants;
    @Autowired OrderRepository orders;
    @Autowired PaymentRepository payments;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping;

    private Restaurant restaurant;

    @BeforeEach
    void setUp() {
        payments.deleteAll();
        orders.deleteAll();
        restaurant = new Restaurant();
        restaurant.setName("Chez Test");
        restaurant.setAddress("1 rue du Test, 69001 Lyon");
        restaurant = restaurants.save(restaurant);
    }

    // ---- Étape 1 : comptes et rôles --------------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 1 — l'inscription crée un CLIENT même si on envoie role=ADMIN ; mot de passe haché, jamais renvoyé")
    void registrationAlwaysCreatesAClient() throws Exception {
        String email = "pirate." + UUID.randomUUID() + "@example.com";
        String body = mvc.perform(post(API + "/consumers").with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstname":"Eve","lastname":"Pirate","email":"%s","password":"%s",
                                 "role":"ADMIN","roles":["ADMIN"],"isAdmin":true}""".formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.role").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain(PASSWORD).doesNotContain("$2a$");
        User saved = users.findByEmail(email).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.CLIENT);
        assertThat(saved.getPasswordHash()).startsWith("$2a$12$").doesNotContain(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, saved.getPasswordHash())).isTrue();
    }

    // ---- Étape 2 : connexion et jeton -----------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 2 — bons identifiants : 200 et un jeton signé valable 15 min au plus, sans donnée personnelle")
    void loginReturnsAShortLivedSignedToken() throws Exception {
        Consumer camille = newClient("Camille", passwordEncoder.encode(PASSWORD));
        String body = mvc.perform(login(camille.getUser().getEmail(), PASSWORD).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(body, "$.accessToken");
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        assertThat(decode(parts[0])).contains("\"alg\":\"HS256\"");
        String payload = decode(parts[1]);
        assertThat(payload).contains("\"sub\":\"" + camille.getId() + "\"", "\"role\":\"CLIENT\"");
        assertThat(payload).doesNotContain(camille.getUser().getEmail(), PASSWORD, "$2a$", camille.getPhone());
        long iat = ((Number) JsonPath.read(payload, "$.iat")).longValue();
        long exp = ((Number) JsonPath.read(payload, "$.exp")).longValue();
        assertThat(exp - iat).isLessThanOrEqualTo(15 * 60);

        mvc.perform(get(API + "/orders").with(bearer(token))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Étape 2 — mauvais mot de passe et compte inconnu : 401, exactement la même réponse")
    void wrongCredentialsGiveTheSameAnswerWhetherTheAccountExistsOrNot() throws Exception {
        Consumer camille = newClient("Camille", passwordEncoder.encode(PASSWORD));
        String wrongPassword = mvc.perform(login(camille.getUser().getEmail(), "pas-le-bon").with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String unknownAccount = mvc.perform(login("personne." + UUID.randomUUID() + "@example.com", "pas-le-bon").with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(wrongPassword).isEqualTo(unknownAccount).contains("Email ou mot de passe incorrect");
    }

    @Test
    @DisplayName("Étape 2 — chaque route de l'API répond 401 sans jeton (sauf l'inscription et la connexion)")
    void everyRouteRequiresAToken() throws Exception {
        Set<String> publicRoutes = Set.of("POST " + API + "/consumers", "POST " + API + "/tokens");
        List<String> checked = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, ?> entry : handlerMapping.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith(API)) {
                    continue;
                }
                for (var method : info.getMethodsCondition().getMethods()) {
                    String route = method.name() + " " + pattern;
                    if (publicRoutes.contains(route)) {
                        continue;
                    }
                    String url = pattern.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
                    mvc.perform(MockMvcRequestBuilders.request(HttpMethod.valueOf(method.name()), url).with(anonymous()))
                            .andExpect(status().isUnauthorized())
                            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                            .andExpect(jsonPath("$.status").value(401));
                    checked.add(route);
                }
            }
        }
        // Toutes les routes du TP 1 sont là (si une route disparaît du balayage, le test le voit).
        assertThat(checked).contains("GET " + API + "/orders", "GET " + API + "/orders/{id}",
                "POST " + API + "/restaurants/{restaurantId}/orders", "POST " + API + "/orders/{id}/payments",
                "GET " + API + "/consumers/{id}", "GET " + API + "/restaurants", "GET " + API + "/admin/orders");
        assertThat(checked.size()).isGreaterThanOrEqualTo(25);
    }

    @Test
    @DisplayName("Étape 2 — un jeton expiré (signé avec la bonne clé) : 401")
    void expiredTokenIsRejected() throws Exception {
        Consumer camille = newClient("Camille");
        Instant past = Instant.now().minusSeconds(3600);
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("miamzy-api").subject(camille.getId().toString())
                .claim("role", "CLIENT").issuedAt(past).expiresAt(past.plusSeconds(900)).build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mvc.perform(get(API + "/orders").with(bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""));
    }

    @Test
    @DisplayName("Étape 2 — une durée de vie de jeton au-delà de 15 min, ou sous 1 s (ex. « 900 » sans unité), est refusée au démarrage")
    void tokenLifetimeAbove15MinutesIsRefused() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> new com.miamzy.security.JwtTokenService(jwtEncoder, "miamzy-api", java.time.Duration.ofMinutes(16)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("15 min");
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> new com.miamzy.security.JwtTokenService(jwtEncoder, "miamzy-api", java.time.Duration.ofMillis(900)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("millisecondes");
    }

    @Test
    @DisplayName("Étape 2 — la documentation (Swagger UI, contrat JSON et YAML) reste publique")
    void documentationIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs").with(anonymous())).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs.yaml").with(anonymous())).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui.html").with(anonymous())).andExpect(status().is3xxRedirection());
    }

    // ---- Étape 3 : un jeton qu'on ne peut pas modifier -----------------------------------------------------------

    @Test
    @DisplayName("Étape 3 — jeton dont on a changé le rôle à la main (CLIENT → ADMIN), signature d'origine : 401")
    void tokenWithEditedRoleIsRejected() throws Exception {
        Consumer camille = newClient("Camille");
        String[] parts = tokens.issue(camille.getUser()).value().split("\\.");
        String editedPayload = encode(decode(parts[1]).replace("\"role\":\"CLIENT\"", "\"role\":\"ADMIN\""));
        assertThat(decode(editedPayload)).contains("\"role\":\"ADMIN\"");

        mvc.perform(get(API + "/admin/orders").with(bearer(parts[0] + "." + editedPayload + "." + parts[2])))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Étape 3 — jeton sans signature (alg: none) : 401")
    void unsignedTokenIsRejected() throws Exception {
        Consumer camille = newClient("Camille");
        String payload = tokens.issue(camille.getUser()).value().split("\\.")[1];
        String unsigned = encode("{\"alg\":\"none\",\"typ\":\"JWT\"}") + "." + payload + ".";

        mvc.perform(get(API + "/orders").with(bearer(unsigned))).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Étape 3 — jeton signé avec une autre clé (rôle ADMIN) : 401")
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        byte[] otherKey = new byte[32];
        new SecureRandom().nextBytes(otherKey);
        JwtEncoder attacker = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(otherKey, "HmacSHA256")).build();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("miamzy-api").subject(UUID.randomUUID().toString())
                .claim("role", "ADMIN").issuedAt(now).expiresAt(now.plusSeconds(900)).build();
        String forged = attacker.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mvc.perform(get(API + "/admin/orders").with(bearer(forged))).andExpect(status().isUnauthorized());
    }

    // ---- Étape 4 : chacun ses commandes ---------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 4 — la liste ne contient que les commandes du client connecté")
    void clientListsOnlyHisOwnOrders() throws Exception {
        Consumer alice = newClient("Alice");
        Consumer bob = newClient("Bob");
        order(alice, OrderStatus.PENDING, null);
        order(alice, OrderStatus.DELIVERED, null);
        order(bob, OrderStatus.PENDING, null);

        mvc.perform(get(API + "/orders").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].consumerId").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(alice.getId().toString()))));
        mvc.perform(get(API + "/orders").with(as(bob)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].consumerId").value(bob.getId().toString()));
    }

    @Test
    @DisplayName("Étape 4 — commande ou profil d'un autre : 404, la même réponse que s'ils n'existaient pas")
    void otherClientsOrderAndProfileLookLikeTheyDoNotExist() throws Exception {
        Consumer alice = newClient("Alice");
        Consumer bob = newClient("Bob");
        Order bobsOrder = order(bob, OrderStatus.PENDING, null);

        mvc.perform(get(API + "/orders/" + bobsOrder.getId()).with(as(alice)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Commande " + bobsOrder.getId() + " introuvable"));
        mvc.perform(get(API + "/orders/" + bobsOrder.getId()).with(as(bob))).andExpect(status().isOk());

        mvc.perform(get(API + "/consumers/" + bob.getId()).with(as(alice)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Consommateur " + bob.getId() + " introuvable"));
        mvc.perform(get(API + "/consumers/" + alice.getId()).with(as(alice))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Étape 4 — payer la commande d'un autre : refusé (404), rien n'est débité")
    void payingSomeoneElsesOrderIsRefused() throws Exception {
        Consumer alice = newClient("Alice");
        Order bobsOrder = order(newClient("Bob"), OrderStatus.PENDING, null);

        mvc.perform(post(API + "/orders/" + bobsOrder.getId() + "/payments").with(as(alice))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isNotFound());

        assertThat(payments.count()).isZero();
        assertThat(orders.findById(bobsOrder.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    @DisplayName("Étape 4 — commander au nom d'un autre client (consumerId dans le corps) : 403")
    void orderingForSomeoneElseIsForbidden() throws Exception {
        Consumer alice = newClient("Alice");
        Consumer bob = newClient("Bob");
        Dish pizza = newDish(restaurant, "Pizza", "12.00");
        mvc.perform(post(API + "/restaurants/" + restaurant.getId() + "/orders").with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderOf(pizza, 1, "\"consumerId\":\"" + bob.getId() + "\"")))
                .andExpect(status().isForbidden());
        // Sans consumerId : la commande est au nom du client du jeton.
        mvc.perform(post(API + "/restaurants/" + restaurant.getId() + "/orders").with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON).content(orderOf(pizza, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.consumerId").value(alice.getId().toString()));
        assertThat(orders.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Étape 4 — un livreur ne voit que les commandes qu'il livre")
    void coursierSeesOnlyTheOrdersHeDelivers() throws Exception {
        Coursier yanis = newCoursier();
        Consumer alice = newClient("Alice");
        Order mine = order(alice, OrderStatus.DELIVERING, yanis);
        Order notMine = order(alice, OrderStatus.DELIVERING, newCoursier());

        mvc.perform(get(API + "/orders").with(as(yanis)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(mine.getId().toString()));
        mvc.perform(get(API + "/orders/" + notMine.getId()).with(as(yanis))).andExpect(status().isNotFound());
    }

    // ---- Étape 5 : des routes réservées ---------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 5 — route admin : toutes les commandes pour l'admin, 403 pour un client ou un livreur, 401 sans jeton")
    void adminRouteIsReservedToAdmins() throws Exception {
        order(newClient("Alice"), OrderStatus.PENDING, null);
        order(newClient("Bob"), OrderStatus.PAID, null);

        mvc.perform(get(API + "/admin/orders").with(as(newAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
        mvc.perform(get(API + "/admin/orders").with(as(newClient("Eve"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mvc.perform(get(API + "/admin/orders").with(as(newCoursier()))).andExpect(status().isForbidden());
        mvc.perform(get(API + "/admin/orders").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Étape 5 — un livreur passe sa commande à « livrée » ; un client ne peut pas (403)")
    void onlyTheCoursierMarksAnOrderDelivered() throws Exception {
        Coursier yanis = newCoursier();
        Consumer alice = newClient("Alice");
        Order order = order(alice, OrderStatus.DELIVERING, yanis);

        mvc.perform(markDelivered(order).with(as(alice))).andExpect(status().isForbidden());
        mvc.perform(markDelivered(order).with(as(newCoursier()))).andExpect(status().isNotFound());
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.DELIVERING);

        mvc.perform(markDelivered(order).with(as(yanis)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));
        mvc.perform(markDelivered(order).with(as(yanis))).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Étape 5 — refus par défaut : une route sans règle est fermée (401 sans jeton, 403 avec)")
    void routeWithoutRuleIsClosed() throws Exception {
        mvc.perform(get(API + "/route-ajoutee-sans-regle").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get(API + "/route-ajoutee-sans-regle").with(as(newAdmin()))).andExpect(status().isForbidden());
    }

    // ---- Étape 6 : une connexion qu'on ne peut pas forcer --------------------------------------------------------

    @Test
    @DisplayName("Étape 6 — 5 échecs sur un compte : 429 + Retry-After, même avec le bon mot de passe, et rien du mot de passe dans les journaux")
    void accountIsLockedAfterFiveFailures(CapturedOutput output) throws Exception {
        Consumer camille = newClient("Camille", passwordEncoder.encode(PASSWORD));
        String email = camille.getUser().getEmail();
        String attempted = "essai-" + UUID.randomUUID();
        RequestPostProcessor attacker = anonymous();

        for (int i = 1; i <= 5; i++) {
            mvc.perform(login(email, attempted + i).with(attacker)).andExpect(status().isUnauthorized());
        }
        mvc.perform(login(email, attempted + 6).with(attacker))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429));
        MvcResult rightPassword = mvc.perform(login(email, PASSWORD).with(anonymous()))
                .andExpect(status().isTooManyRequests())
                .andReturn();
        long retryAfter = Long.parseLong(rightPassword.getResponse().getHeader(HttpHeaders.RETRY_AFTER));
        assertThat(retryAfter).isBetween(1L, 15 * 60L);

        assertThat(output.getOut()).contains("Échec de connexion", "échec 5/5", "Connexion bloquée 15 min")
                .doesNotContain(attempted).doesNotContain(PASSWORD).doesNotContain(email);
    }

    @Test
    @DisplayName("Étape 6 — un compte qui n'existe pas se bloque aussi : le 429 ne révèle pas quels comptes existent")
    void unknownAccountIsLockedTheSameWay() throws Exception {
        String email = "inconnu." + UUID.randomUUID() + "@example.com";
        RequestPostProcessor attacker = anonymous();
        for (int i = 0; i < 5; i++) {
            mvc.perform(login(email, "x" + i).with(attacker)).andExpect(status().isUnauthorized());
        }
        mvc.perform(login(email, "x").with(attacker)).andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Étape 6 — une adresse IP qui essaie 20 comptes différents est bloquée (pulvérisation de mots de passe)")
    void ipTryingManyAccountsIsLocked() throws Exception {
        String ip = randomIpAddress();
        for (int i = 0; i < 20; i++) {
            mvc.perform(login("cible" + i + "." + UUID.randomUUID() + "@example.com", "Azerty123").with(fromIp(ip)))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(login("cible-21." + UUID.randomUUID() + "@example.com", "Azerty123").with(fromIp(ip)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        // Une autre adresse n'est pas gênée.
        mvc.perform(login("cible-22." + UUID.randomUUID() + "@example.com", "Azerty123").with(anonymous()))
                .andExpect(status().isUnauthorized());
    }

    // ---- Outils ----------------------------------------------------------------------------------------------------

    private Order order(Consumer consumer, OrderStatus status, Coursier coursier) {
        Order o = new Order();
        o.setName("1x Bò bún");
        o.setPrice(new BigDecimal("13.90"));
        o.setTotalPrice(new BigDecimal("13.90"));
        o.setConsumer(consumer);
        o.setRestaurant(restaurant);
        o.setStatus(status);
        o.setCoursier(coursier);
        return orders.save(o);
    }

    private static MockHttpServletRequestBuilder login(String email, String password) {
        return post(API + "/tokens").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private static MockHttpServletRequestBuilder markDelivered(Order order) {
        return patch(API + "/orders/" + order.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DELIVERED\"}");
    }

    private static RequestPostProcessor bearer(String token) {
        String ip = randomIpAddress();
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private static String decode(String base64Url) {
        return new String(Base64.getUrlDecoder().decode(base64Url), StandardCharsets.UTF_8);
    }

    private static String encode(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}

package com.miamzy;

import com.jayway.jsonpath.JsonPath;
import com.miamzy.enumeration.DiscountType;
import com.miamzy.enumeration.OrderStatus;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Coursier;
import com.miamzy.model.entity.Discount;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.repository.DiscountRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.PaymentRepository;
import com.miamzy.repository.RestaurantRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Le filet de sécurité : chaque test vérifie une protection de l'API, au-delà du code de statut.
 * Si quelqu'un retire une protection, le test correspondant devient rouge.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiProtectionsTest {

    private static final String API = "/api/v1";
    private static final MediaType PROBLEM_JSON = MediaType.valueOf("application/problem+json");
    private static final String RAW_PASSWORD = "TestPassword123!";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder().encode(RAW_PASSWORD);

    @Autowired MockMvc mvc;
    @Autowired RestaurantRepository restaurants;
    @Autowired ConsumerRepository consumers;
    @Autowired CoursierRepository coursiers;
    @Autowired DiscountRepository discounts;
    @Autowired OrderRepository orders;
    @Autowired PaymentRepository payments;

    private Restaurant restaurant;
    private Consumer consumer;
    private String consumerToken;
    /** Chaque test parle depuis sa propre adresse IP : la limite de débit d'un test ne gêne pas les autres. */
    private RequestPostProcessor client;

    @BeforeEach
    void setUp() throws Exception {
        payments.deleteAll();
        orders.deleteAll();

        restaurant = new Restaurant();
        restaurant.setName("Chez Test");
        restaurant.setAddress("1 rue du Test, 69001 Lyon");
        restaurant = restaurants.save(restaurant);

        consumer = new Consumer();
        consumer.setFirstname("Camille");
        consumer.setLastname("Martin");
        consumer.setEmail("camille." + UUID.randomUUID() + "@example.com");
        consumer.setPhone("+33 6 12 34 56 78");
        consumer.setPassword(PASSWORD_HASH);
        consumer.setAddress("12 rue de la Paix, 75002 Paris");
        consumer = consumers.save(consumer);

        consumerToken = login(consumer.getEmail());
        client = randomIp();
    }

    // ---- Étape 4 : paiement rejouable -------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 4 — le même paiement envoyé 3 fois avec la même clé ne débite qu'une fois, 3 réponses identiques")
    void samePaymentSentThreeTimesIsChargedOnce() throws Exception {
        String orderId = createOrder("2x Tacos XL", "24.50", null);
        String key = UUID.randomUUID().toString();

        List<String> bodies = new ArrayList<>();
        List<String> locations = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            MvcResult result = mvc.perform(pay(orderId, key, "CARD"))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.orderStatus").value("PAID"))
                    .andExpect(jsonPath("$.amount").value(24.50))
                    .andReturn();
            locations.add(result.getResponse().getHeader("Location"));
            bodies.add(result.getResponse().getContentAsString());
        }

        assertThat(bodies.get(1)).isEqualTo(bodies.get(0));
        assertThat(bodies.get(2)).isEqualTo(bodies.get(0));
        assertThat(locations).containsOnly(locations.get(0));
        assertThat(payments.countByOrder_Id(UUID.fromString(orderId))).isEqualTo(1);
    }

    @Test
    @DisplayName("Étape 4 — une clé différente crée bien un nouveau paiement")
    void differentKeyCreatesNewPayment() throws Exception {
        String first = createOrder("1x Pizza Margherita", "12.00", null);
        String second = createOrder("1x Pizza Regina", "13.50", null);

        mvc.perform(pay(first, UUID.randomUUID().toString(), "CARD")).andExpect(status().isCreated());
        mvc.perform(pay(second, UUID.randomUUID().toString(), "APPLE_PAY")).andExpect(status().isCreated());

        assertThat(payments.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Étape 4 — un paiement sans clé est refusé avec un message clair, et rien n'est débité")
    void paymentWithoutKeyIsRejected() throws Exception {
        String orderId = createOrder("1x Bò bún", "13.90", null);

        mvc.perform(post(API + "/orders/" + orderId + "/payments").with(client).with(bearer(consumerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[0].field").value("Idempotency-Key"));

        assertThat(payments.count()).isZero();
        assertThat(orders.findById(UUID.fromString(orderId)).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    // ---- Étape 3 : liste plafonnée ----------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 3 — demander 100 000 commandes n'en renvoie jamais plus que le maximum (100)")
    void orderListIsCapped() throws Exception {
        List<Order> many = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            Order o = new Order();
            o.setName("Commande " + i);
            o.setPrice(new BigDecimal("10.00"));
            o.setTotalPrice(new BigDecimal("10.00"));
            o.setConsumer(consumer);
            o.setRestaurant(restaurant);
            many.add(o);
        }
        orders.saveAll(many);

        mvc.perform(get(API + "/orders?size=100000").with(client).with(bearer(consumerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(100)))
                .andExpect(jsonPath("$.page.size").value(100))
                .andExpect(jsonPath("$.page.totalElements").value(120));

        mvc.perform(get(API + "/orders").with(client).with(bearer(consumerToken)))
                .andExpect(jsonPath("$.content", hasSize(20)));
    }

    // ---- Étape 5 : profil sans fuite --------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 5 — le profil et la commande ne renvoient ni email, ni téléphone, ni mot de passe")
    void profileAndOrderDoNotLeakPersonalData() throws Exception {
        mvc.perform(get(API + "/consumers/" + consumer.getId()).with(client).with(bearer(consumerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstname").value("Camille"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());

        String orderId = createOrder("1x Ramen tonkotsu", "15.00", null);
        String order = mvc.perform(get(API + "/orders/" + orderId).with(client).with(bearer(consumerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consumerId").value(consumer.getId().toString()))
                .andReturn().getResponse().getContentAsString();
        assertThat(order).doesNotContain(consumer.getEmail(), consumer.getPhone(), consumer.getPassword());
    }

    // ---- Étape 2 : des erreurs qui disent la vérité ----------------------------------------------------------

    @Test
    @DisplayName("Étape 2 — une commande qui n'existe pas renvoie 404 avec la forme d'erreur commune")
    void unknownOrderReturns404() throws Exception {
        String unknown = UUID.randomUUID().toString();
        mvc.perform(get(API + "/orders/" + unknown).with(client).with(bearer(consumerToken)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Commande " + unknown + " introuvable"))
                .andExpect(jsonPath("$.instance").value(API + "/orders/" + unknown));
    }

    @Test
    @DisplayName("Étape 2 — une commande avec un panier vide est refusée avec le champ à corriger")
    void emptyBasketIsRejected() throws Exception {
        mvc.perform(post(API + "/restaurants/" + restaurant.getId() + "/orders").with(client).with(bearer(consumerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":12.00,\"consumerId\":\"" + consumer.getId() + "\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors[0].field").value("name"));
        assertThat(orders.count()).isZero();
    }

    @Test
    @DisplayName("Étape 2 — du JSON illisible donne une erreur 4xx, jamais un 500")
    void malformedJsonIsAClientError() throws Exception {
        mvc.perform(post(API + "/restaurants/" + restaurant.getId() + "/orders").with(client).with(bearer(consumerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Tacos\", \"price\": "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---- Étape 6 : limite de débit ---------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 6 — au-delà de 60 requêtes/minute : 429 + Retry-After, sans bloquer un autre client")
    void rateLimitBlocksOnlyTheGreedyClient() throws Exception {
        RequestPostProcessor greedy = randomIp();
        for (int i = 0; i < 60; i++) {
            mvc.perform(get(API + "/restaurants").with(greedy).with(bearer(consumerToken))).andExpect(status().isOk());
        }
        mvc.perform(get(API + "/restaurants").with(greedy).with(bearer(consumerToken)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429));

        mvc.perform(get(API + "/restaurants").with(randomIp()).with(bearer(consumerToken))).andExpect(status().isOk());
    }

    // ---- Étape 7 : remise ------------------------------------------------------------------------------------

    @Test
    @DisplayName("Étape 7 — la remise est appliquée au prix, et une commande sans remise ne change pas")
    void discountIsAppliedAndOrderWithoutDiscountIsUnchanged() throws Exception {
        Discount tenPercent = new Discount();
        tenPercent.setDiscount(new BigDecimal("10"));
        tenPercent.setDiscountType(DiscountType.PERCENTAGE);
        tenPercent = discounts.save(tenPercent);

        String withDiscount = createOrder("1x Couscous royal", "20.00", tenPercent.getId());
        String without = createOrder("1x Couscous royal", "20.00", null);

        mvc.perform(get(API + "/orders/" + withDiscount).with(client).with(bearer(consumerToken)))
                .andExpect(jsonPath("$.price").value(20.00))
                .andExpect(jsonPath("$.totalPrice").value(18.00));
        mvc.perform(get(API + "/orders/" + without).with(client).with(bearer(consumerToken)))
                .andExpect(jsonPath("$.price").value(20.00))
                .andExpect(jsonPath("$.totalPrice").value(20.00))
                .andExpect(jsonPath("$.discountId").doesNotExist());
    }

    @Test
    @DisplayName("Étape 7 — un code promo s'applique au prix ; un code inconnu est refusé avec le champ à corriger")
    void promoCodeIsAppliedAndUnknownCodeIsRejected() throws Exception {
        Discount fiveEuros = new Discount();
        fiveEuros.setDiscount(new BigDecimal("5.00"));
        fiveEuros.setDiscountType(DiscountType.FIXED);
        fiveEuros.setCode("TEST" + ThreadLocalRandom.current().nextInt(1_000_000));
        fiveEuros = discounts.save(fiveEuros);

        mvc.perform(post(API + "/restaurants/" + restaurant.getId() + "/orders").with(client).with(bearer(consumerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"1x Tartiflette\",\"price\":18.00,\"consumerId\":\"" + consumer.getId()
                                + "\",\"promoCode\":\"" + fiveEuros.getCode().toLowerCase() + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price").value(18.00))
                .andExpect(jsonPath("$.totalPrice").value(13.00))
                .andExpect(jsonPath("$.discountId").value(fiveEuros.getId().toString()));

        mvc.perform(post(API + "/restaurants/" + restaurant.getId() + "/orders").with(client).with(bearer(consumerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"1x Tartiflette\",\"price\":18.00,\"consumerId\":\"" + consumer.getId()
                                + "\",\"promoCode\":\"CODEQUINEXISTEPAS\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors[0].field").value("promoCode"));
        assertThat(orders.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Étape 5 — le profil d'un coursier ne renvoie ni email, ni téléphone, ni mot de passe")
    void coursierProfileDoesNotLeakPersonalData() throws Exception {
        Coursier coursier = newCoursier();
        String coursierToken = login(coursier.getEmail());

        mvc.perform(get(API + "/coursiers/" + coursier.getId()).with(client).with(bearer(coursierToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstname").value("Yanis"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    // ---- Étape 9 (bonus) : position des livreurs ---------------------------------------------------------------

    @Test
    @DisplayName("Étape 9 — un livreur qui envoie 50 positions d'affilée reçoit des 429, un autre livreur n'est pas freiné")
    void floodingCoursierIsLimitedWithoutSlowingOthers() throws Exception {
        Coursier buggy = newCoursier();
        String buggyToken = login(buggy.getEmail());
        Coursier normal = newCoursier();
        String normalToken = login(normal.getEmail());

        int ok = 0;
        int limited = 0;
        for (int i = 0; i < 50; i++) {
            int code = mvc.perform(putPosition(buggy, buggyToken, 45.76, 4.83)).andReturn().getResponse().getStatus();
            if (code == 200) ok++;
            if (code == 429) limited++;
        }
        assertThat(ok).isBetween(3, 5);
        assertThat(limited).isEqualTo(50 - ok);

        mvc.perform(putPosition(buggy, buggyToken, 45.76, 4.83))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        mvc.perform(putPosition(normal, normalToken, 45.75, 4.85))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(45.75));
        mvc.perform(get(API + "/coursiers/" + normal.getId() + "/position").with(client).with(bearer(consumerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.longitude").value(4.85));
    }

    @Test
    @DisplayName("Étape 9 — un client abonné en SSE reçoit la nouvelle position du livreur")
    void clientReceivesPositionThroughServerSentEvents() throws Exception {
        Coursier coursier = newCoursier();
        String coursierToken = login(coursier.getEmail());

        MvcResult stream = mvc.perform(get(API + "/coursiers/" + coursier.getId() + "/position-events")
                        .with(client)
                        .with(bearer(consumerToken))
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted())
                .andReturn();

        mvc.perform(putPosition(coursier, coursierToken, 45.7578, 4.8320)).andExpect(status().isOk());

        String events = "";
        for (int i = 0; i < 50 && !events.contains("4.832"); i++) {
            Thread.sleep(20);
            events = stream.getResponse().getContentAsString();
        }
        assertThat(events).contains("event:position").contains("\"latitude\":45.7578").contains("\"longitude\":4.832");
    }

    @Test
    @DisplayName("Étape 9 — une position hors limites est refusée avec le champ à corriger")
    void invalidPositionIsRejected() throws Exception {
        Coursier coursier = newCoursier();
        String coursierToken = login(coursier.getEmail());

        mvc.perform(putPosition(coursier, coursierToken, 123.0, 4.83))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errors[0].field").value("latitude"));
    }

    // ---- Outils ----------------------------------------------------------------------------------------------

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post(API + "/auth/login").with(randomIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + RAW_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private String createOrder(String name, String price, UUID discountId) throws Exception {
        String discount = discountId == null ? "" : ",\"discountId\":\"" + discountId + "\"";
        MvcResult result = mvc.perform(post(API + "/restaurants/" + restaurant.getId() + "/orders")
                        .with(client)
                        .with(bearer(consumerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"price\":" + price
                                + ",\"consumerId\":\"" + consumer.getId() + "\"" + discount + "}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private MockHttpServletRequestBuilder pay(String orderId, String key, String method) {
        return post(API + "/orders/" + orderId + "/payments")
                .with(client)
                .with(bearer(consumerToken))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"paymentMethod\":\"" + method + "\"}");
    }

    private Coursier newCoursier() {
        Coursier c = new Coursier();
        c.setFirstname("Yanis");
        c.setLastname("Petit");
        c.setEmail("yanis." + UUID.randomUUID() + "@miamzy.fr");
        c.setPhone("+33 7 11 22 33 44");
        c.setPassword(PASSWORD_HASH);
        return coursiers.save(c);
    }

    private MockHttpServletRequestBuilder putPosition(Coursier coursier, String token, double latitude, double longitude) {
        return put(API + "/coursiers/" + coursier.getId() + "/position")
                .with(client)
                .with(bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\":" + latitude + ",\"longitude\":" + longitude + "}");
    }

    private static RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }

    private static RequestPostProcessor randomIp() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String ip = "10." + r.nextInt(256) + "." + r.nextInt(256) + "." + r.nextInt(1, 255);
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}

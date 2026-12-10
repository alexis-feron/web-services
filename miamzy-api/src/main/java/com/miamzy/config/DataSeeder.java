package com.miamzy.config;

import com.miamzy.enumeration.DiscountType;
import com.miamzy.enumeration.OrderStatus;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Coursier;
import com.miamzy.model.entity.Discount;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.Payment;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.repository.DiscountRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.PaymentRepository;
import com.miamzy.repository.RestaurantRepository;
import com.miamzy.service.PriceCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Remplit une base vide avec des données réalistes : 24 restaurants, 40 consommateurs, 8 coursiers,
 * 4 remises et 5 000 commandes (avec leurs paiements). Tirage aléatoire à graine fixe : la même base à chaque fois.
 * Ne fait rien si la base contient déjà des restaurants, des consommateurs ou des commandes.
 * Désactivable avec {@code miamzy.seed.enabled=false} (c'est le cas dans les tests).
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final int ORDER_COUNT = 5_000;
    /** Mot de passe commun aux comptes de démo, haché une seule fois (BCrypt est volontairement lent). */
    private static final String DEMO_PASSWORD = "miamzy-demo";

    private static final String[][] RESTAURANTS = {
            {"Le Bouchon Lyonnais", "12 rue Mercière, 69002 Lyon"},
            {"Sushi Kaito", "8 rue de la République, 69001 Lyon"},
            {"Pizzeria Napoli", "45 cours Vitton, 69006 Lyon"},
            {"Burger Factory", "3 quai Saint-Antoine, 69002 Lyon"},
            {"Le Petit Bistrot", "27 rue Paul Bert, 69003 Lyon"},
            {"Tacos & Co", "90 avenue Jean Jaurès, 69007 Lyon"},
            {"Pho Saigon", "14 rue Pasteur, 69007 Lyon"},
            {"La Crêperie du Vieux Lyon", "5 rue Saint-Jean, 69005 Lyon"},
            {"Curry House", "61 cours de la Liberté, 69003 Lyon"},
            {"Green Bowl", "22 rue de Brest, 69002 Lyon"},
            {"Kebab Istanbul", "118 grande rue de la Guillotière, 69007 Lyon"},
            {"Trattoria Roma", "9 place Sathonay, 69001 Lyon"},
            {"Le Comptoir du Sud", "33 rue Victor Hugo, 69002 Lyon"},
            {"Bao Bar", "40 rue d'Algérie, 69001 Lyon"},
            {"Poulet Braisé Chez Awa", "77 rue Marietton, 69009 Lyon"},
            {"La Table Libanaise", "18 rue Mercière, 69002 Lyon"},
            {"Smash Brothers", "4 rue Childebert, 69002 Lyon"},
            {"Ramen Ichiban", "26 rue de Marseille, 69007 Lyon"},
            {"Le Gratin Savoyard", "11 montée du Gourguillon, 69005 Lyon"},
            {"Poke Island", "52 cours Lafayette, 69003 Lyon"},
            {"Mama Thaï", "6 rue Montesquieu, 69007 Lyon"},
            {"Fish & Chips Corner", "15 quai Pierre Scize, 69005 Lyon"},
            {"Couscous Tlemcen", "88 cours Gambetta, 69007 Lyon"},
            {"Bagel Street", "2 rue Neuve, 69001 Lyon"},
    };

    private static final String[] FIRSTNAMES = {"Camille", "Lucas", "Léa", "Hugo", "Chloé", "Louis", "Manon", "Nathan",
            "Inès", "Jules", "Sarah", "Adam", "Emma", "Yanis", "Jade", "Mathis", "Lina", "Rayan", "Zoé", "Tom"};
    private static final String[] LASTNAMES = {"Martin", "Bernard", "Dubois", "Thomas", "Robert", "Richard", "Petit",
            "Durand", "Leroy", "Moreau", "Simon", "Laurent", "Lefebvre", "Michel", "Garcia", "David"};
    private static final String[] STREETS = {"rue de la République", "avenue Berthelot", "cours Charlemagne",
            "rue Garibaldi", "boulevard des Belges", "rue de Créqui", "avenue Lacassagne", "rue Duguesclin"};
    private static final String[] DISHES = {"Menu Burger Classique", "Plateau Sushi 18 pièces", "Pizza Margherita",
            "Tacos XL", "Bò bún", "Pad thaï", "Couscous royal", "Poke saumon", "Ramen tonkotsu", "Galette complète",
            "Curry de légumes", "Kebab assiette", "Bagel pastrami", "Fish & chips", "Tartiflette", "Mezzé libanais"};
    private static final String[] EXTRAS = {"Frites", "Tiramisu", "Coca-Cola", "Salade", "Cookie", "Thé glacé",
            "Mochi", "Limonade maison"};
    private static final String[] PAYMENT_METHODS = {"CARD", "APPLE_PAY", "GOOGLE_PAY"};

    private final RestaurantRepository restaurants;
    private final ConsumerRepository consumers;
    private final CoursierRepository coursiers;
    private final DiscountRepository discounts;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public DataSeeder(RestaurantRepository restaurants, ConsumerRepository consumers, CoursierRepository coursiers,
                      DiscountRepository discounts, OrderRepository orders, PaymentRepository payments,
                      ObjectMapper objectMapper, @Value("${miamzy.seed.enabled:true}") boolean enabled) {
        this.restaurants = restaurants;
        this.consumers = consumers;
        this.coursiers = coursiers;
        this.discounts = discounts;
        this.orders = orders;
        this.payments = payments;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled || restaurants.count() > 0 || consumers.count() > 0 || orders.count() > 0) {
            return;
        }
        log.info("Base vide : génération des données de démo ({} commandes)...", ORDER_COUNT);
        Random random = new Random(42);
        String passwordHash = new BCryptPasswordEncoder().encode(DEMO_PASSWORD);

        List<Restaurant> savedRestaurants = restaurants.saveAll(buildRestaurants(random));
        List<Consumer> savedConsumers = consumers.saveAll(buildConsumers(random, passwordHash));
        List<Coursier> savedCoursiers = coursiers.saveAll(buildCoursiers(random, passwordHash));
        List<Discount> savedDiscounts = discounts.saveAll(List.of(
                discount("10", DiscountType.PERCENTAGE, "BIENVENUE10"), discount("20", DiscountType.PERCENTAGE, "MIAMZY20"),
                discount("5.00", DiscountType.FIXED, "CINQEUROS"), discount("3.50", DiscountType.FIXED, "DESSERT")));

        List<Order> builtOrders = new ArrayList<>(ORDER_COUNT);
        for (int i = 0; i < ORDER_COUNT; i++) {
            builtOrders.add(buildOrder(random, savedRestaurants, savedConsumers, savedCoursiers, savedDiscounts));
        }
        List<Order> savedOrders = orders.saveAll(builtOrders);

        List<Payment> builtPayments = new ArrayList<>();
        for (Order order : savedOrders) {
            if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.CANCELLED) {
                Payment payment = new Payment();
                payment.setOrder(order);
                payment.setIdempotencyKey("seed-" + order.getId());
                payment.setPaymentMethod(PAYMENT_METHODS[random.nextInt(PAYMENT_METHODS.length)]);
                payment.setAmount(order.getTotalPrice());
                payment.setCreatedAt(order.getCreatedAt().plus(Duration.ofMinutes(1)));
                payment.setResponseBody("");
                builtPayments.add(payment);
            }
        }
        payments.saveAll(builtPayments);
        // Les identifiants sont attribués : on enregistre la réponse rejouable de chaque paiement.
        for (Payment payment : builtPayments) {
            payment.setResponseBody(objectMapper.writeValueAsString(DtoMapper.toDto(payment)));
        }
        log.info("Données de démo : {} restaurants, {} consommateurs, {} coursiers, {} remises, {} commandes, {} paiements",
                savedRestaurants.size(), savedConsumers.size(), savedCoursiers.size(), savedDiscounts.size(),
                savedOrders.size(), builtPayments.size());
    }

    private List<Restaurant> buildRestaurants(Random random) {
        List<Restaurant> list = new ArrayList<>();
        for (String[] data : RESTAURANTS) {
            Restaurant r = new Restaurant();
            r.setName(data[0]);
            r.setAddress(data[1]);
            r.setPhone(String.format("+33 4 7%d %02d %02d %02d", random.nextInt(3) + 2,
                    random.nextInt(100), random.nextInt(100), random.nextInt(100)));
            r.setEmail("contact@" + ascii(data[0]).replaceAll("[^a-z]", "") + ".fr");
            list.add(r);
        }
        return list;
    }

    private List<Consumer> buildConsumers(Random random, String passwordHash) {
        List<Consumer> list = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            String firstname = pick(random, FIRSTNAMES);
            String lastname = pick(random, LASTNAMES);
            Consumer c = new Consumer();
            c.setFirstname(firstname);
            c.setLastname(lastname);
            c.setEmail(ascii(firstname) + "." + ascii(lastname) + i + "@example.com");
            c.setPassword(passwordHash);
            c.setPhone(String.format("+33 6 %02d %02d %02d %02d", random.nextInt(100), random.nextInt(100),
                    random.nextInt(100), random.nextInt(100)));
            c.setAddress((random.nextInt(150) + 1) + " " + pick(random, STREETS) + ", 6900" + (random.nextInt(9) + 1) + " Lyon");
            list.add(c);
        }
        return list;
    }

    private List<Coursier> buildCoursiers(Random random, String passwordHash) {
        List<Coursier> list = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String firstname = pick(random, FIRSTNAMES);
            String lastname = pick(random, LASTNAMES);
            Coursier c = new Coursier();
            c.setFirstname(firstname);
            c.setLastname(lastname);
            c.setEmail("coursier." + ascii(firstname) + i + "@miamzy.fr");
            c.setPassword(passwordHash);
            c.setPhone(String.format("+33 7 %02d %02d %02d %02d", random.nextInt(100), random.nextInt(100),
                    random.nextInt(100), random.nextInt(100)));
            list.add(c);
        }
        return list;
    }

    private Order buildOrder(Random random, List<Restaurant> restaurantList, List<Consumer> consumerList,
                             List<Coursier> coursierList, List<Discount> discountList) {
        Order order = new Order();
        String name = (random.nextInt(2) + 1) + "x " + pick(random, DISHES);
        if (random.nextBoolean()) {
            name += ", 1x " + pick(random, EXTRAS);
        }
        order.setName(name);
        BigDecimal price = BigDecimal.valueOf(800 + random.nextInt(4200), 2); // entre 8,00 € et 49,99 €
        order.setPrice(price);
        Discount discount = random.nextInt(5) == 0 ? discountList.get(random.nextInt(discountList.size())) : null;
        order.setDiscount(discount);
        order.setTotalPrice(PriceCalculator.totalPrice(price, discount));
        order.setConsumer(consumerList.get(random.nextInt(consumerList.size())));
        order.setRestaurant(restaurantList.get(random.nextInt(restaurantList.size())));

        // Commandes réparties sur les 90 derniers jours : les plus anciennes sont livrées.
        long ageMinutes = random.nextInt(90 * 24 * 60);
        order.setCreatedAt(Instant.now().minus(Duration.ofMinutes(ageMinutes)));
        OrderStatus status;
        if (ageMinutes > 120) {
            status = random.nextInt(20) == 0 ? OrderStatus.CANCELLED : OrderStatus.DELIVERED;
        } else {
            status = OrderStatus.values()[random.nextInt(OrderStatus.values().length)];
        }
        order.setStatus(status);
        if (status == OrderStatus.DELIVERING || status == OrderStatus.DELIVERED) {
            order.setCoursier(coursierList.get(random.nextInt(coursierList.size())));
        }
        return order;
    }

    private static Discount discount(String value, DiscountType type, String code) {
        Discount d = new Discount();
        d.setDiscount(new BigDecimal(value));
        d.setDiscountType(type);
        d.setCode(code);
        return d;
    }

    private static String pick(Random random, String[] values) {
        return values[random.nextInt(values.length)];
    }

    private static String ascii(String value) {
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase();
    }
}

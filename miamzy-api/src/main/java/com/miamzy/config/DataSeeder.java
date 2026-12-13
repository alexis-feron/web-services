package com.miamzy.config;

import com.miamzy.enumeration.DiscountType;
import com.miamzy.enumeration.OrderStatus;
import com.miamzy.enumeration.Role;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Coursier;
import com.miamzy.model.entity.Discount;
import com.miamzy.model.entity.Dish;
import com.miamzy.model.entity.Order;
import com.miamzy.model.entity.Payment;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.model.entity.User;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.repository.DiscountRepository;
import com.miamzy.repository.DishRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.PaymentRepository;
import com.miamzy.repository.RestaurantRepository;
import com.miamzy.repository.UserRepository;
import com.miamzy.service.PriceCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Remplit une base vide avec des données réalistes : 24 restaurants, 40 consommateurs, 8 coursiers, 1 admin,
 * 4 remises et 5 000 commandes (avec leurs paiements). Tirage aléatoire à graine fixe : la même base à chaque fois.
 * Ne fait rien si la base contient déjà des comptes, des restaurants ou des commandes.
 * Désactivable avec {@code miamzy.seed.enabled=false} (c'est le cas dans les tests).
 * <p><b>Données de démonstration seulement</b> : tous les comptes ont le même mot de passe, connu. En production,
 * {@code miamzy.seed.enabled=false}, et l'admin est créé par l'équipe d'exploitation, jamais par l'API.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final int ORDER_COUNT = 5_000;
    private static final int CONSUMER_COUNT = 40;
    private static final int COURSIER_COUNT = 8;
    public static final String DEMO_ADMIN_EMAIL = "admin@miamzy.fr";
    /** Comptes de démo faciles à retenir : les 2 premiers clients et le premier livreur. */
    public static final String[] DEMO_CLIENT_EMAILS = {"client1@example.com", "client2@example.com"};
    public static final String DEMO_COURSIER_EMAIL = "livreur@miamzy.fr";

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
    private final UserRepository users;
    private final DishRepository dishes;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    /** Mot de passe commun aux comptes de démo (MIAMZY_DEMO_PASSWORD, « miamzy-demo » par défaut). */
    private final String demoPassword;

    public DataSeeder(RestaurantRepository restaurants, ConsumerRepository consumers, CoursierRepository coursiers,
                      DiscountRepository discounts, OrderRepository orders, PaymentRepository payments,
                      UserRepository users, DishRepository dishes, PasswordEncoder passwordEncoder,
                      ObjectMapper objectMapper, @Value("${miamzy.seed.enabled:true}") boolean enabled,
                      @Value("${miamzy.seed.demo-password:miamzy-demo}") String demoPassword) {
        this.restaurants = restaurants;
        this.consumers = consumers;
        this.coursiers = coursiers;
        this.discounts = discounts;
        this.orders = orders;
        this.payments = payments;
        this.users = users;
        this.dishes = dishes;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        // Une variable présente mais vide (MIAMZY_DEMO_PASSWORD= dans un .env copié de l'exemple) compte comme absente.
        this.demoPassword = demoPassword == null || demoPassword.isBlank() ? "miamzy-demo" : demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled || users.count() > 0 || restaurants.count() > 0 || orders.count() > 0) {
            return;
        }
        log.info("Base vide : génération des données de démo ({} commandes)...", ORDER_COUNT);
        Random random = new Random(42);
        // Une empreinte par compte, même si le mot de passe de démo est le même : chaque empreinte a son propre sel.
        // Réutiliser une seule empreinte montrerait en base que ces comptes partagent le même mot de passe.
        // BCrypt est lent exprès (~0,2 s) : les 49 empreintes sont calculées en parallèle.
        Iterator<String> passwordHashes = IntStream.range(0, 1 + CONSUMER_COUNT + COURSIER_COUNT).parallel()
                .mapToObj(i -> passwordEncoder.encode(demoPassword)).toList().iterator();
        users.save(new User(DEMO_ADMIN_EMAIL, passwordHashes.next(), Role.ADMIN));
        // Jamais de mot de passe dans les journaux, même celui de démo (il est dans le README).
        log.warn("Comptes de démo créés avec un mot de passe connu (voir README, admin : {}) : ne jamais activer "
                + "miamzy.seed.enabled en production", DEMO_ADMIN_EMAIL);

        List<Restaurant> savedRestaurants = restaurants.saveAll(buildRestaurants(random));
        Map<Restaurant, List<Dish>> menus = new LinkedHashMap<>();
        for (int i = 0; i < savedRestaurants.size(); i++) {
            menus.put(savedRestaurants.get(i), dishes.saveAll(buildMenu(i, savedRestaurants.get(i))));
        }
        List<Consumer> savedConsumers = consumers.saveAll(buildConsumers(random, passwordHashes));
        List<Coursier> savedCoursiers = coursiers.saveAll(buildCoursiers(random, passwordHashes));
        List<Discount> savedDiscounts = discounts.saveAll(List.of(
                discount("10", DiscountType.PERCENTAGE, "BIENVENUE10"), discount("20", DiscountType.PERCENTAGE, "MIAMZY20"),
                discount("5.00", DiscountType.FIXED, "CINQEUROS"), discount("3.50", DiscountType.FIXED, "DESSERT")));

        List<Order> builtOrders = new ArrayList<>(ORDER_COUNT);
        for (int i = 0; i < ORDER_COUNT; i++) {
            builtOrders.add(buildOrder(random, savedRestaurants, menus, savedConsumers, savedCoursiers, savedDiscounts));
        }
        // Le livreur de démo a toujours 2 commandes en cours de livraison (pour montrer le passage à « livrée »).
        for (int i = 0; i < 2; i++) {
            Order delivering = builtOrders.get(i);
            delivering.setStatus(OrderStatus.DELIVERING);
            delivering.setCoursier(savedCoursiers.get(0));
            delivering.setCreatedAt(Instant.now().minus(Duration.ofMinutes(20L + 5L * i)));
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

    private List<Consumer> buildConsumers(Random random, Iterator<String> passwordHashes) {
        List<Consumer> list = new ArrayList<>();
        for (int i = 0; i < CONSUMER_COUNT; i++) {
            String firstname = pick(random, FIRSTNAMES);
            String lastname = pick(random, LASTNAMES);
            Consumer c = new Consumer();
            String email = i < DEMO_CLIENT_EMAILS.length ? DEMO_CLIENT_EMAILS[i]
                    : ascii(firstname) + "." + ascii(lastname) + i + "@example.com";
            c.setUser(users.save(new User(email, passwordHashes.next(), Role.CLIENT)));
            c.setFirstname(firstname);
            c.setLastname(lastname);
            c.setPhone(String.format("+33 6 %02d %02d %02d %02d", random.nextInt(100), random.nextInt(100),
                    random.nextInt(100), random.nextInt(100)));
            c.setAddress((random.nextInt(150) + 1) + " " + pick(random, STREETS) + ", 6900" + (random.nextInt(9) + 1) + " Lyon");
            list.add(c);
        }
        return list;
    }

    private List<Coursier> buildCoursiers(Random random, Iterator<String> passwordHashes) {
        List<Coursier> list = new ArrayList<>();
        for (int i = 0; i < COURSIER_COUNT; i++) {
            String firstname = pick(random, FIRSTNAMES);
            String lastname = pick(random, LASTNAMES);
            Coursier c = new Coursier();
            String email = i == 0 ? DEMO_COURSIER_EMAIL : "coursier." + ascii(firstname) + i + "@miamzy.fr";
            c.setUser(users.save(new User(email, passwordHashes.next(), Role.COURSIER)));
            c.setFirstname(firstname);
            c.setLastname(lastname);
            c.setPhone(String.format("+33 7 %02d %02d %02d %02d", random.nextInt(100), random.nextInt(100),
                    random.nextInt(100), random.nextInt(100)));
            list.add(c);
        }
        return list;
    }

    /**
     * Carte d'un restaurant : 3 plats et 2 extras, prix fixes. Le 1er plat du restaurant n° i est DISHES[i] (la
     * Pizzeria Napoli, 3e de la liste, sert donc une Pizza Margherita).
     */
    private static List<Dish> buildMenu(int index, Restaurant restaurant) {
        List<Dish> menu = new ArrayList<>();
        for (int k = 0; k < 3; k++) {
            int d = (index + 5 * k) % DISHES.length;
            menu.add(new Dish(restaurant, DISHES[d], BigDecimal.valueOf(950 + 75L * d, 2))); // 9,50 € à 20,75 €
        }
        for (int k = 0; k < 2; k++) {
            int e = (index + 3 * k) % EXTRAS.length;
            menu.add(new Dish(restaurant, EXTRAS[e], BigDecimal.valueOf(250 + 50L * e, 2))); // 2,50 € à 6,00 €
        }
        return menu;
    }

    private Order buildOrder(Random random, List<Restaurant> restaurantList, Map<Restaurant, List<Dish>> menus,
                             List<Consumer> consumerList, List<Coursier> coursierList, List<Discount> discountList) {
        Order order = new Order();
        Restaurant restaurant = restaurantList.get(random.nextInt(restaurantList.size()));
        List<Dish> menu = menus.get(restaurant);
        // Comme une vraie commande : le nom et le prix viennent de la carte (1 ou 2 plats, puis parfois un extra).
        Dish main = menu.get(random.nextInt(3));
        int quantity = random.nextInt(2) + 1;
        String name = quantity + "x " + main.getName();
        BigDecimal price = main.getPrice().multiply(BigDecimal.valueOf(quantity));
        if (random.nextBoolean()) {
            Dish extra = menu.get(3 + random.nextInt(2));
            name += ", 1x " + extra.getName();
            price = price.add(extra.getPrice());
        }
        order.setName(name);
        order.setPrice(price);
        Discount discount = random.nextInt(5) == 0 ? discountList.get(random.nextInt(discountList.size())) : null;
        order.setDiscount(discount);
        order.setTotalPrice(PriceCalculator.totalPrice(price, discount));
        order.setConsumer(consumerList.get(random.nextInt(consumerList.size())));
        order.setRestaurant(restaurant);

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

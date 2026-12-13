package com.miamzy;

import com.miamzy.enumeration.Role;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.Coursier;
import com.miamzy.model.entity.Dish;
import com.miamzy.model.entity.Restaurant;
import com.miamzy.model.entity.User;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.repository.DishRepository;
import com.miamzy.repository.UserRepository;
import com.miamzy.security.JwtTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Outils communs aux tests d'API : comptes de test et requêtes « en tant que » un utilisateur. */
abstract class ApiTestSupport {

    static final String API = "/api/v1";
    /** Empreinte factice : les tests qui ne se connectent pas n'ont pas besoin d'un vrai hachage (lent). */
    static final String FAKE_HASH = "$2a$12$hashDeTestQuiNeDoitJamaisSortirDeLaBase";

    @Autowired UserRepository users;
    @Autowired ConsumerRepository consumers;
    @Autowired CoursierRepository coursiers;
    @Autowired JwtTokenService tokens;
    @Autowired DishRepository dishes;

    /** Un plat à la carte de ce restaurant : c'est lui qui fixe le prix des commandes. */
    Dish newDish(Restaurant restaurant, String name, String price) {
        return dishes.save(new Dish(restaurant, name, new BigDecimal(price)));
    }

    /** Corps de commande : une ligne, ce plat en cette quantité, plus d'éventuels champs JSON en plus. */
    static String orderOf(Dish dish, int quantity, String... extraFields) {
        StringBuilder json = new StringBuilder("{\"items\":[{\"dishId\":\"" + dish.getId() + "\",\"quantity\":" + quantity + "}]");
        for (String field : extraFields) {
            json.append(',').append(field);
        }
        return json.append('}').toString();
    }

    Consumer newClient(String firstname) {
        return newClient(firstname, FAKE_HASH);
    }

    Consumer newClient(String firstname, String passwordHash) {
        User account = users.save(new User(firstname.toLowerCase() + "." + UUID.randomUUID() + "@example.com",
                passwordHash, Role.CLIENT));
        Consumer c = new Consumer();
        c.setUser(account);
        c.setFirstname(firstname);
        c.setLastname("Martin");
        c.setPhone("+33 6 12 34 56 78");
        c.setAddress("12 rue de la Paix, 75002 Paris");
        return consumers.save(c);
    }

    Coursier newCoursier() {
        User account = users.save(new User("yanis." + UUID.randomUUID() + "@miamzy.fr", FAKE_HASH, Role.COURSIER));
        Coursier c = new Coursier();
        c.setUser(account);
        c.setFirstname("Yanis");
        c.setLastname("Petit");
        c.setPhone("+33 7 11 22 33 44");
        return coursiers.save(c);
    }

    User newAdmin() {
        return users.save(new User("admin." + UUID.randomUUID() + "@miamzy.fr", FAKE_HASH, Role.ADMIN));
    }

    /** Requête avec le jeton de ce compte, depuis une adresse IP à lui (la limite de débit d'un test ne gêne pas les autres). */
    RequestPostProcessor as(User account) {
        String token = tokens.issue(account).value();
        String ip = randomIpAddress();
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            request.setRemoteAddr(ip);
            return request;
        };
    }

    RequestPostProcessor as(Consumer consumer) {
        return as(consumer.getUser());
    }

    RequestPostProcessor as(Coursier coursier) {
        return as(coursier.getUser());
    }

    /** Sans jeton, depuis une adresse IP à part. */
    static RequestPostProcessor anonymous() {
        return fromIp(randomIpAddress());
    }

    static RequestPostProcessor fromIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    static String randomIpAddress() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return "10." + r.nextInt(256) + "." + r.nextInt(256) + "." + r.nextInt(1, 255);
    }
}

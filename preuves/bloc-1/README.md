# Preuves — Groupe : Feron Alexis / Nouali Malcom

Captures prises dans Swagger UI (`/swagger-ui.html`) sur l'API lancée en local avec `./mvnw spring-boot:run`,
complétées par des sorties `curl` et `sqlite3` copiées telles quelles dans des fichiers `.txt`.
Chaque capture Swagger montre la commande curl envoyée, l'URL, le code HTTP, le corps et les en-têtes de la réponse.

> Les captures ont été prises sur le port **8081** : le port 8080 était occupé par un autre programme sur la machine.
> Avec `docker compose up`, l'API écoute sur 8080.

## Avancement

| Étape | Preuve | État |
| ----- | ------ | ---- |
| 0 — Contrat | [`docs/openapi.yaml`](../docs/openapi.yaml), capture Swagger, journal de décisions | ✅ |
| 1 — Routes | Captures Swagger + **toutes les routes appelées avec curl**, 24 restaurants et 5 000 commandes en base | ✅ |
| 2 — Erreurs | 5 erreurs différentes, même forme, liste complète des échecs dans `DECISIONS.md` | ✅ |
| 3 — Liste plafonnée | Demande à 100 000 éléments + requête SQL avec la valeur réelle du `LIMIT` | ✅ |
| 4 — Paiement rejouable | 3 réponses identiques, table des paiements, clé différente, paiement sans clé | ✅ |
| 5 — Profil sans fuite | Profils consommateur et coursier + champs en base, commande sans utilisateur complet | ✅ |
| 6 — Limite de débit | Boucle de 200 requêtes, `429` + `Retry-After`, 2ᵉ client non bloqué, base non touchée | ✅ |
| 7 — Code promo | Même commande avec et sans code promo | ✅ |
| 8 — Tests | 16 tests verts, 1 test rouge après sabotage | ✅ |
| 9 — Bonus livreur | Position en `PUT`, suivi en Server-Sent Events, deux livreurs simulés | ✅ |

---

## Étape 0 — Choisir et décrire

**Contrat** : [`docs/openapi.yaml`](../docs/openapi.yaml). Il est généré par springdoc à partir du code
(`GET /v3/api-docs.yaml`), donc il ne peut pas diverger de ce que l'API fait vraiment.
Chaque route y a ses paramètres, son corps, ses réponses et ses erreurs possibles. Pour le régénérer, l'API étant lancée :

```bash
curl -s http://localhost:8080/v3/api-docs.yaml -o docs/openapi.yaml
```

Unités précisées dans le contrat : montants en **euros** décimaux (2 décimales max), dates **ISO 8601 UTC**,
identifiants **UUID**, positions en **degrés décimaux** (WGS 84).

![Swagger : conventions du contrat](etape-0/01-swagger-conventions.jpg)

**Journal de décisions** : première ligne dans [`DECISIONS.md`](../DECISIONS.md) (langage, framework, base).

---

## Étape 1 — Les routes qui marchent

Toutes les routes sont sous `/api/v1`, sans verbe dans l'URL. Une création renvoie **201** avec un header `Location`.

### Toutes les routes, appelées avec curl

[`scripts/all-routes-demo.sh`](../scripts/all-routes-demo.sh) appelle **chacune des routes** (restaurants,
consommateurs, remises, commandes, paiements, coursiers, positions, suppressions) et affiche la requête, le code,
les en-têtes utiles et le corps. Sortie complète : [`etape-1/toutes-les-routes-curl.txt`](etape-1/toutes-les-routes-curl.txt).

### Données de test

Générées au premier démarrage, base vide, par `DataSeeder` (tirage à graine fixe : la même base à chaque fois).
Sortie de `sqlite3` ([`etape-1/comptes-en-base.txt`](etape-1/comptes-en-base.txt)) :

```text
table_name   lignes
-----------  ------
restaurants  24
consumers    40
coursiers    8
discounts    4
orders       5000
payments     4753
```

### Les 5 besoins du sujet

**1. Lister les commandes** — `GET /api/v1/orders` (5 002 commandes : 5 000 générées + 2 créées pendant les captures)

![GET orders](etape-1/10-get-orders-page-5002.jpg)

**2. Consulter une commande** — `GET /api/v1/orders/{id}`

![GET order](etape-1/11-get-order.jpg)

**3. Créer une commande dans un restaurant** — `POST /api/v1/restaurants/{restaurantId}/orders` → **201**

![POST order](etape-7/01-commande-sans-code-promo.jpg)

**4. Payer une commande** — `POST /api/v1/orders/{id}/payments` → **201** : voir l'[étape 4](#étape-4--un-paiement-quon-peut-rejouer).

**5. Consulter le profil d'un utilisateur** — `GET /api/v1/consumers/{id}` : voir l'[étape 5](#étape-5--un-profil-sans-fuite).

### Les autres routes (Swagger)

| Route | Capture |
| ----- | ------- |
| `POST /api/v1/restaurants` → 201 + `Location` | ![](etape-1/01-post-restaurant-201.jpg) |
| `GET /api/v1/restaurants?size=2` → 200 | ![](etape-1/02-get-restaurants-page.jpg) |
| `GET /api/v1/restaurants/{id}` → 200 | ![](etape-1/03-get-restaurant.jpg) |
| `PATCH /api/v1/restaurants/{id}` (seulement `name`) → 200 | ![](etape-1/04-patch-restaurant.jpg) |
| `DELETE /api/v1/restaurants/{id}` → 204 | ![](etape-1/05-delete-restaurant-204.jpg) |
| `POST /api/v1/consumers` → 201 (email, téléphone, mot de passe envoyés mais non renvoyés) | ![](etape-1/06-post-consumer-201.jpg) |
| `PATCH /api/v1/consumers/{id}` (seulement `address`) → 200 | ![](etape-1/07-patch-consumer.jpg) |
| `POST /api/v1/discounts` → 201 | ![](etape-1/08-post-discount-201.jpg) |
| `GET /api/v1/discounts` → 200 | ![](etape-1/09-get-discounts-page.jpg) |

Les routes sans capture Swagger (`GET/DELETE /discounts/{id}`, `DELETE /consumers/{id}`, coursiers,
`GET /orders/{orderId}/payments/{paymentId}`, positions) sont dans la sortie curl ci-dessus.

---

## Étape 2 — Des erreurs qui disent la vérité

Toutes les erreurs ont **exactement la même forme** (RFC 9457, `Content-Type: application/problem+json`) :
`title`, `status`, `detail`, `instance`, plus `errors` (champ par champ) pour les erreurs de validation.
La liste de toutes les façons dont les 5 routes peuvent échouer est dans [`DECISIONS.md`](../DECISIONS.md#étape-2--toutes-les-façons-dont-les-5-routes-peuvent-échouer).

| Erreur | Capture |
| ------ | ------- |
| **404** — ressource qui n'existe pas | ![](etape-2/01-erreur-404-introuvable.jpg) |
| **400** — commande avec un **panier vide** : `errors` dit quel champ corriger | ![](etape-2/05-erreur-400-panier-vide.jpg) |
| **400** — champs invalides, un message par champ | ![](etape-2/02-erreur-400-validation.jpg) |
| **400** — **JSON illisible** : une erreur 4xx, jamais un 500 | ![](etape-2/03-erreur-400-json-illisible.jpg) |
| **409** — email déjà utilisé | ![](etape-2/04-erreur-409-email-deja-pris.jpg) |

La commande inexistante (404) est aussi vérifiée par un test automatique (étape 8, `unknownOrderReturns404`).

---

## Étape 3 — Une liste qui ne déborde jamais

Sans paramètre, une page fait 20 éléments, et `page=1` donne la page suivante. Le maximum est 100 : une taille
supérieure est **ramenée à 100**.

Demande de `GET /api/v1/orders?size=100000` :

![Demande à 100 000 commandes](etape-3/03-commandes-demande-100000.jpg)

La réponse contient 100 commandes, `"size": 100`, sur 5 002 au total :

![Réponse plafonnée à 100](etape-3/04-commandes-plafonnees-a-100.jpg)

**Requête envoyée à la base** pour cette demande, avec les valeurs réellement liées
(log Hibernate + trace `org.hibernate.orm.jdbc.bind`, [`etape-3/sql-commandes-100000.txt`](etape-3/sql-commandes-100000.txt)) :

```text
select o1_0.id,o1_0.consumer_id,o1_0.coursier_id,o1_0.created_at,o1_0.discount_id,o1_0.name,o1_0.price,o1_0.restaurant_id,o1_0.status,o1_0.total_price from orders o1_0 order by o1_0.created_at desc limit ? offset ?
binding parameter (1:INTEGER) <- [100]
binding parameter (2:INTEGER) <- [0]
select count(o1_0.id) from orders o1_0
```

La base ne lit que 100 lignes (`LIMIT 100 OFFSET 0`), jamais les 5 000. Le `COUNT` remplit `page.totalElements`.

Même mécanisme sur les restaurants : [demande](etape-3/01-demande-100000-elements.jpg), [réponse](etape-3/02-reponse-plafonnee-a-100.jpg).

---

## Étape 4 — Un paiement qu'on peut rejouer

`POST /api/v1/orders/{id}/payments`. Le client génère une clé (un UUID) et l'envoie dans le header `Idempotency-Key`.
Au premier envoi, le paiement est enregistré dans la table `payments` avec sa réponse. Aux envois suivants avec la même
clé, l'API renvoie **exactement la même réponse** sans rien débiter.

**Le même paiement envoyé 3 fois avec la même clé** (`9c1f0e52-…`) : trois `201`, même corps, même identifiant de
paiement, même `Location`. Seule l'heure de l'en-tête `date` change, ce qui montre que ce sont bien 3 envois.

| Envoi 1 (16:04:58) | Envoi 2 (16:05:06) | Envoi 3 (16:05:12) |
| ------------------ | ------------------ | ------------------ |
| ![](etape-4/01-envoi-1.jpg) | ![](etape-4/02-envoi-2.jpg) | ![](etape-4/03-envoi-3.jpg) |

**Une clé différente crée bien un nouveau paiement** (autre commande, clé `4e7d2b19-…`) :

![Clé différente](etape-4/04-cle-differente-nouveau-paiement.jpg)

**Contenu de la table des paiements** ([`etape-4/table-payments.txt`](etape-4/table-payments.txt)) :
un seul paiement pour la commande payée 3 fois.

```text
payment_id                        order_id                          idempotency_key                       payment_method  amount  created_at_utc
--------------------------------  --------------------------------  ------------------------------------  --------------  ------  -----------------------
ec77abff947a4b719cf232ad728656da  62a9022296a64a668e1dcf3f37924244  9c1f0e52-3b7a-4d8e-a6f1-2e4b8c7d9f10  CARD            32      2026-12-10 16:04:58.711
84e5e78cbd1e4f93b96c32f6c4c9dd43  01d227cce00b46198c2ad828ac45a495  4e7d2b19-8a6c-4f3e-b0d5-71c9a2e8f364  CARD            25.6    2026-12-10 16:05:20.686

paiements_commande_62a90222
---------------------------
1
```

**Un paiement sans clé est refusé avec un message clair**, et la commande reste `PENDING`
([`etape-4/curl-sans-cle-et-cle-reutilisee.txt`](etape-4/curl-sans-cle-et-cle-reutilisee.txt)) :

```text
HTTP/1.1 400
Content-Type: application/problem+json

{"detail":"La requête contient des champs invalides, voir 'errors'","instance":"/api/v1/orders/df360ca8-8fbb-4b0b-a6ba-a7dd0011e9d1/payments","status":400,"title":"Bad Request","errors":[{"field":"Idempotency-Key","message":"header obligatoire pour payer : générez une clé unique (ex. un UUID) pour ce paiement et renvoyez la même clé si vous réessayez"}]}
```

Réutiliser une clé pour **un autre** paiement est refusé (`409`) : voir le même fichier.
Le double paiement, la clé différente et le paiement sans clé sont aussi vérifiés par des tests automatiques (étape 8).

---

## Étape 5 — Un profil sans fuite

`GET /api/v1/consumers/{id}` ne renvoie que `id`, `firstname`, `lastname` et `address` :

![Profil sans email, téléphone ni mot de passe](etape-5/01-profil-sans-email-telephone-mdp.jpg)

Champs en base pour le même utilisateur ([`etape-5/champs-en-base.txt`](etape-5/champs-en-base.txt)) :
la table contient bien un **email**, un **téléphone** et un **mot de passe haché** (BCrypt, `$2a$10$…`),
et aucun des trois ne sort dans la réponse.

```text
colonne    type          non_null
---------  ------------  --------
id         BLOB          1
address    varchar(255)  0
email      varchar(255)  1
firstname  varchar(255)  1
lastname   varchar(255)  1
password   varchar(255)  1
phone      varchar(255)  0

id_hex                            firstname  lastname  email                       phone              password                 address
--------------------------------  ---------  --------  --------------------------  -----------------  -----------------------  -----------------------------
1fa19e7654374ec0a33929d770423baf  Camille    Martin    camille.martin@example.com  +33 6 12 34 56 78  $2a$10$iMH6z4zFP35e8...  3 avenue Foch, 69006 Lyon
932ff3029f71412e8a4f79d8c29416ce  Lucas      Bernard   lucas.bernard@example.com   +33 6 98 76 54 32  $2a$10$1K0UboZFvpZQy...  7 rue Victor Hugo, 69002 Lyon
```

**Aucune autre route ne renvoie un utilisateur complet.** Le livreur est aussi un utilisateur : son profil ne renvoie
que `id`, `firstname`, `lastname`, alors que la base contient son email, son téléphone et son mot de passe haché
([`etape-5/champs-coursier-en-base.txt`](etape-5/champs-coursier-en-base.txt)) :

![Profil coursier sans fuite](etape-5/02-profil-coursier-sans-fuite.jpg)

```text
id_hex                            firstname  lastname  email                      phone              password
--------------------------------  ---------  --------  -------------------------  -----------------  -----------------------
440ca68647fc48769f5e7e68a578eead  Chloé      Petit     coursier.chloe0@miamzy.fr  +33 7 38 25 81 67  $2a$10$x4MRKycJjwF4s...
```

La commande ne contient que `consumerId` et `coursierId` (voir `GET /orders/{id}` à l'étape 1). C'est vérifié par
les tests `profileAndOrderDoNotLeakPersonalData` et `coursierProfileDoesNotLeakPersonalData`.

**Pourquoi une colonne ajoutée demain ne sortira pas** : les DTO de réponse sont des listes blanches, et les entités
ne sont jamais renvoyées telles quelles par les controllers (conversion explicite dans `DtoMapper`).

---

## Étape 6 — Un compteur à l'entrée

Limite : **60 requêtes par minute et par adresse IP** sur `/api/**` (seau à jetons Bucket4j, rechargé en continu).
Contrôle dans un filtre servlet, donc **avant** les controllers et la base.

Boucle de 200 requêtes : [`scripts/rate-limit-demo.sh`](../scripts/rate-limit-demo.sh).
Sortie ([`etape-6/boucle-200-requetes.txt`](etape-6/boucle-200-requetes.txt)) :

```text
$ ./scripts/rate-limit-demo.sh http://localhost:8081
Client 1 (127.0.0.1) : 200 requêtes -> 71 x 200, 129 x 429

Réponse 429 du client 1 :
HTTP/1.1 429
Retry-After: 1
Content-Type: application/problem+json;charset=UTF-8
{"detail":"Trop de requêtes : limite de 60 requêtes par minute dépassée, réessayez dans 1 s","instance":"/api/v1/restaurants","status":429,"title":"Too Many Requests"}

Client 2 (::1, autre adresse IP), pendant que le client 1 est bloqué :
HTTP 200
```

71 réponses `200` et pas 60 : le seau démarre plein (60 jetons), puis se recharge d'environ 1 jeton par seconde
pendant la boucle.

**Une requête refusée ne touche pas la base** : nombre de requêtes SQL sur `restaurants` avant et après une deuxième
boucle de 200 requêtes, lancée une minute plus tard.

```text
Requêtes SQL 'select ... from restaurants' avant la boucle : 73
200 requêtes HTTP -> 77 x 200, 123 x 429
Requêtes SQL 'select ... from restaurants' après la boucle : 150 (+77)
```

77 requêtes SQL pour 77 réponses `200` : les 123 requêtes refusées n'ont rien demandé à la base.

La réponse à la question des 3 serveurs est dans [`DECISIONS.md`](../DECISIONS.md) (étape 6).

---

## Étape 7 — Une évolution sans casse

Miamzy lance les codes promo : la création de commande accepte un champ **optionnel** `promoCode`
(insensible à la casse). La même commande de 32 €, sans puis avec le code `miamzy20` :

| Sans code promo : exactement comme avant | Avec `"promoCode": "miamzy20"` |
| ---------------------------------------- | ------------------------------ |
| ![](etape-7/01-commande-sans-code-promo.jpg) | ![](etape-7/02-meme-commande-avec-code-promo.jpg) |

32 € − 20 % = **25,60 €**. Sans code, `totalPrice` = `price` et `discountId` = `null`, comme avant.
Aucun champ existant n'a été renommé ni supprimé : `promoCode` (requête) et `code` (remise) sont des **ajouts**.
Le contrat ([`docs/openapi.yaml`](../docs/openapi.yaml)) est à jour. Vérifié aussi par les tests
`promoCodeIsAppliedAndUnknownCodeIsRejected` et `discountIsAppliedAndOrderWithoutDiscountIsUnchanged`.

---

## Étape 8 — Le filet de sécurité

16 tests automatiques, lancés par une seule commande (depuis `miamzy-api/`) :

```bash
./mvnw test
```

Ils couvrent : le double paiement, la clé différente, le paiement sans clé, la liste plafonnée, le profil et la
commande sans fuite, le profil coursier sans fuite, la commande inexistante (404), le panier vide, le JSON illisible,
la limite de débit, la remise, le code promo, et pour le bonus : la limite par livreur, le flux SSE, la position
invalide. Chaque test vérifie plus que le code de statut : nombre de paiements en base, corps et `Location`
identiques, champs absents, forme de l'erreur, header `Retry-After`, prix calculé, événement SSE reçu…
(`src/test/java/com/miamzy/ApiProtectionsTest.java`).

**Tests verts** (rapport Surefire, `./mvnw surefire-report:report-only`) :

| Résumé | Liste des tests |
| ------ | --------------- |
| ![](etape-8/01-tests-verts.jpg) | ![](etape-8/02-liste-des-tests.jpg) |

**Test rouge après sabotage volontaire** : dans `OrderService.pay`, la recherche de la clé d'idempotence est
désactivée (`if (false && existing.isPresent())`). Le 2ᵉ envoi du même paiement n'est plus reconnu comme un rejeu
et tombe sur « commande déjà payée » (409 au lieu de 201). Le test `samePaymentSentThreeTimesIsChargedOnce` devient rouge :

| Résumé | Détail de l'échec |
| ------ | ----------------- |
| ![](etape-8/03-sabotage-test-rouge.jpg) | ![](etape-8/04-sabotage-detail-echec.jpg) |

Le sabotage a ensuite été annulé, et les 16 tests repassent au vert.
Le [README](../README.md) explique comment lancer l'API et les tests.

---

## Étape 9 — Bonus : le téléphone du livreur (Server-Sent Events)

- **Le livreur envoie sa position** : `PUT /api/v1/coursiers/{id}/position` (`{"latitude": …, "longitude": …}`).
  `PUT` **remplace** la position courante : on ne garde que la dernière.
- **Le client la lit** : `GET /api/v1/coursiers/{id}/position`, ou en temps réel
  `GET /api/v1/coursiers/{id}/position-events` (flux `text/event-stream`, un événement `position` à chaque envoi).
- **Limite par livreur** : rafale de 3, puis 1 position par seconde (usage normal : 1 toutes les 5 s).

**Un client suit un livreur dans le navigateur** : trois positions envoyées à 2 s d'intervalle arrivent en direct.

![Flux SSE dans le navigateur](etape-9/01-flux-sse-dans-le-navigateur.jpg)

**Démonstration avec deux livreurs simulés** : [`scripts/livreurs-demo.sh`](../scripts/livreurs-demo.sh).
Le livreur 1 a un téléphone qui bugue (50 positions par seconde pendant 2 s), le livreur 2 envoie normalement une
position toutes les 5 s, et un client suit le livreur 2 en SSE pendant ce temps
([`etape-9/deux-livreurs-simules.txt`](etape-9/deux-livreurs-simules.txt)) :

```text
Livreur 1 : 100 envois -> 9 x 200, 91 x 429
Livreur 2 : 3 envois -> 3 x 200, 0 x 429
Livreur 2, temps de réponse (s) : 0.010750 0.005457 0.018383

Événements reçus par le client qui suit le livreur 2 (SSE) :
event:position
data: {"coursierId":"6888c58b-1e1d-4a96-9899-b709bcd6eef5","latitude":45.75,"longitude":4.85,"recordedAt":"2026-12-10T16:03:59.724167900Z"}
event:position
data: {"coursierId":"6888c58b-1e1d-4a96-9899-b709bcd6eef5","latitude":45.752,"longitude":4.85,"recordedAt":"2026-12-10T16:04:04.828819400Z"}
event:position
data: {"coursierId":"6888c58b-1e1d-4a96-9899-b709bcd6eef5","latitude":45.7545,"longitude":4.85,"recordedAt":"2026-12-10T16:04:09.944817500Z"}
```

Le livreur qui s'emballe reçoit des `429`. Le livreur normal n'est jamais refusé ni ralenti (5 à 18 ms), et son
client reçoit ses 3 positions en temps réel. Vérifié aussi par les tests `floodingCoursierIsLimitedWithoutSlowingOthers`
et `clientReceivesPositionThroughServerSentEvents`. Les décisions (ressource, méthode, historique, limite, 3 serveurs)
sont dans [`DECISIONS.md`](../DECISIONS.md) (étape 9).

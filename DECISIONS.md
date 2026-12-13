# Journal de décisions - Groupe : Feron Alexis / Nouali Malcom

Langage et framework choisis : Java 27, Spring Boot 4.2 (Spring MVC + Spring Data JPA / Hibernate)
Base de données choisie : SQLite

| Étape | Ce qu'on a décidé                                                                                                                                                                                                                                                                                                                                                                                                         | Pourquoi                                                                                                                                                                                                                                                  | Ce qu'on a écarté                                                                                                                                                                                    |
| ----- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 0     | Quel langage, quel framework, quelle base ? Pourquoi ceux-là pour une API de cette taille ?                                                                                                                                                                                                                                                                                                                               | Pour expérimenter et sa maturité. La base SQLite est adapté à la taille du projet.                                                                                                                                                                        | Python, Rust                                                                                                                                                                                         |
| 0     | Ressources : `restaurants`, `consumers`, `coursiers`, `discounts`, `orders` et leurs `payments`. Routes des 5 besoins : `GET /orders`, `GET /orders/{id}`, `POST /restaurants/{restaurantId}/orders`, `POST /orders/{id}/payments`, `GET /consumers/{id}`                                                                                                                                                                 | Des noms au pluriel, l'action dans le verbe HTTP. Une commande se crée **dans** un restaurant, d'où la route imbriquée. Un paiement est une ressource créée sur une commande                                                                              | `/getOrders`, `POST /orders/{id}/pay` (verbe dans l'URL), `POST /orders` avec le restaurant dans le corps                                                                                            |
| 0     | Succès : `200` (lecture, modification), `201` + `Location` (création, paiement), `204` (suppression). Échec : toujours la même forme d'erreur (étape 2), cas détaillés dans la section « Étape 2 » sous le tableau. Contrat complet : `docs/openapi.yaml`                                                                                                                                                                 | Le client sait ce qui s'est passé avec le code HTTP seul, sans lire le corps                                                                                                                                                                              | Toujours `200` avec un champ `success` dans le corps                                                                                                                                                 |
| 0     | Structure : une seule application, packages `controller` / `service` / `repository` / `model` (`entity`, `dto`) / `mapper` / `exception` / `config`, classe main à la racine `com.miamzy`                                                                                                                                                                                                                                 | Spring ne scanne que le package de la classe main et ses sous-packages : avec la main dans `com.miamzy.miamzy_api`, ni les entités ni les controllers n'étaient trouvés. Une seule appli suffit pour 5 routes                                             | /                                                                                                                                                                                                    |
| 0     | Contrat OpenAPI généré par springdoc à partir des annotations du code. Swagger UI sur `/swagger-ui.html`, contrat sur `/v3/api-docs.yaml`                                                                                                                                                                                                                                                                                 | Le contrat ne peut pas diverger du code, Swagger sert directement pour tester                                                                                                                                                                             | Fichier `openapi.yaml` écrit à la main (contract-first)                                                                                                                                              |
| 0     | Unités : montants en euros, nombres décimaux à 2 décimales max (ex. `12.50`). Remise `PERCENTAGE` : pourcentage dans ]0, 100]. Remise `FIXED` : euros. Dates ISO 8601 en UTC. Identifiants : UUID                                                                                                                                                                                                                         | Lisible directement par l'appli, pas de conversion                                                                                                                                                                                                        | Montants en centimes entiers                                                                                                                                                                         |
| 0     | Routes uniquement utiles à l'appli et au back-office : `POST/GET/PATCH/DELETE /consumers(/{id})`, `GET/POST /restaurants`, `GET/PATCH/DELETE /restaurants/{id}`, `GET/POST /discounts`, `GET/DELETE /discounts/{id}`                                                                                                                                                                                                      | Ce qu'il faut pour s'inscrire, voir son profil, choisir un restaurant et gérer le catalogue                                                                                                                                                               | Liste de tous les consommateurs (sans authentification, ce serait une fuite de données). Modification d'une remise (on en crée une nouvelle pour ne pas changer le sens d'une remise déjà appliquée) |
| 0     | Mises à jour en `PATCH` partiel : un champ absent n'est pas modifié. L'email et le mot de passe ne se changent pas par `PATCH /consumers/{id}`                                                                                                                                                                                                                                                                            | L'appli n'envoie que ce qui change. Changer email ou mot de passe demandera une authentification (bloc 2)                                                                                                                                                 | `PUT` qui remplace tout l'objet                                                                                                                                                                      |
| 0     | `DELETE` refusé avec un `409` si la ressource est liée à des commandes                                                                                                                                                                                                                                                                                                                                                    | Garder l'historique des commandes cohérent                                                                                                                                                                                                                | Suppression en cascade des commandes                                                                                                                                                                 |
| 1     | Version dans l'URL : toutes les routes sont sous `/api/v1`                                                                                                                                                                                                                                                                                                                                                                | Visible, se devine sans doc, testable depuis un navigateur ou curl                                                                                                                                                                                        | Version dans un header (`Accept`), version en paramètre de requête                                                                                                                                   |
| 1     | Une création renvoie `201 Created`, avec un header `Location` vers la ressource créée et la ressource dans le corps                                                                                                                                                                                                                                                                                                       | Le client connaît l'URL de la nouvelle ressource sans deviner                                                                                                                                                                                             | `200` simple                                                                                                                                                                                         |
| 1     | Données de test générées en Java au premier démarrage (`DataSeeder`), seulement si la base est vide : 24 restaurants, 40 consommateurs, 8 coursiers, 4 remises, 5 000 commandes réparties sur 90 jours et leurs paiements. Tirage aléatoire à graine fixe (`new Random(42)`). Désactivé dans les tests (`miamzy.seed.enabled=false`)                                                                                      | Même base à chaque lancement, donc des démos reproductibles. Passe par les entités : le schéma et les règles de prix sont les mêmes que pour l'API                                                                                                        | Script `data.sql` (5 000 lignes à maintenir à la main), données aléatoires différentes à chaque lancement                                                                                            |
| 1     | Les URL se devinent sans documentation : noms au pluriel, sous-ressources imbriquées (`/restaurants/{id}/orders`, `/orders/{id}/payments`, `/coursiers/{id}/position`), aucun verbe, identifiants UUID                                                                                                                                                                                                                    | Le client devine `GET /orders/{id}` après avoir vu `GET /orders`                                                                                                                                                                                          | Routes d'action (`/pay`, `/cancel`), identifiants dans la query string                                                                                                                               |
| 2     | Une seule forme d'erreur : RFC 9457 « Problem Details » (`application/problem+json` : `title`, `status`, `detail`, `instance`) avec un tableau `errors` (`field`, `message`) pour la validation. Gérée en un seul endroit (`ApiExceptionHandler`)                                                                                                                                                                         | Standard, supporté nativement par Spring (`ProblemDetail`)                                                                                                                                                                                                | Format d'erreur maison                                                                                                                                                                               |
| 2     | Codes : `400` pour un champ invalide, un JSON illisible, un UUID mal formé ou un tri inconnu. `404` pour une ressource introuvable. `409` pour un email déjà pris ou une suppression impossible. `500` générique sans trace Java                                                                                                                                                                                          | Le client sait quoi corriger. Un JSON illisible ne doit jamais donner un `500`                                                                                                                                                                            | `422` pour la validation                                                                                                                                                                             |
| 3     | Listes des restaurants et des remises paginées par numéro de page (`page` à partir de 0, `size`, `sort`) : 20 par défaut, 100 max, une taille supérieure est ramenée à 100. La base ne lit que la page demandée. Requête envoyée pour `GET /restaurants?size=100000` : `select r1_0.id,r1_0.address,r1_0.email,r1_0.name,r1_0.phone from restaurants r1_0 order by r1_0.name limit ? offset ?` (voir `preuves/README.md`) | Peu de restaurants : le numéro de page suffit et permet d'aller à une page précise. Plafonner évite de casser un client qui demande trop                                                                                                                  | Curseur (à décider pour la liste des commandes), refus avec erreur au-delà du max                                                                                                                    |
| 3     | Liste des commandes : même pagination par numéro de page (20 par défaut, 100 max, plafonnée), tri par date de création décroissante. Requête envoyée pour `GET /orders?size=100000` : `select o1_0.id,…,o1_0.total_price from orders o1_0 order by o1_0.created_at desc limit ? offset ?` avec `LIMIT` = **100** et `OFFSET` = 0 (valeurs tracées, voir `preuves/README.md`)                                              | La base ne lit que la page demandée. Le numéro de page reste simple pour un back-office qui veut aller à la page N                                                                                                                                        | Curseur (plus robuste si des commandes arrivent entre deux pages, mais pas de saut à une page précise), refus avec erreur au-delà du max                                                             |
| 4     | La clé d'idempotence est fabriquée par le **client** (un UUID par tentative de paiement) et envoyée dans le header `Idempotency-Key`. Route : `POST /orders/{id}/payments` → `201` + `Location`. D'abord gardée en `/pay`, renommée car le sujet interdit les verbes dans l'URL                                                                                                                                           | Seul le client sait si deux envois sont le même paiement (réseau coupé, bouton cliqué deux fois). Un header ne change pas le corps de la requête                                                                                                          | Clé fabriquée par le serveur (il ne peut pas reconnaître un renvoi), `POST /orders/{id}/pay` (verbe dans l'URL)                                                                                      |
| 4     | La clé est rangée dans la table `payments` (colonne `idempotency_key` **unique**) avec le corps de la réponse, et gardée aussi longtemps que le paiement                                                                                                                                                                                                                                                                  | Un seul endroit, la contrainte unique empêche deux paiements avec la même clé même si deux requêtes arrivent en même temps                                                                                                                                | Expiration au bout de 24 h (inutile ici : une commande déjà payée renvoie de toute façon `409`), cache en mémoire (perdu au redémarrage)                                                             |
| 4     | Au 2ᵉ envoi avec la même clé : **la même réponse** (`201`, même corps, même `Location`). Même clé pour un autre paiement : `409`. Pas de clé : `400` avec un message qui dit quoi faire                                                                                                                                                                                                                                   | Le client qui réessaie ne sait pas si le 1er envoi est passé : il doit recevoir le résultat, pas une erreur                                                                                                                                               | Erreur au 2ᵉ envoi, accepter un paiement sans clé                                                                                                                                                    |
| 5     | `ConsumerDTO` est une liste blanche : `id`, `firstname`, `lastname`, `address`. Jamais `email`, `phone` ni `password`. Création via un DTO d'entrée séparé (`ConsumerCreateRequest`). Mot de passe haché en BCrypt (`spring-security-crypto`)                                                                                                                                                                             | Une colonne ajoutée demain à l'entité ne sort que si on l'ajoute explicitement au DTO                                                                                                                                                                     | Renvoyer l'entité en masquant des champs avec `@JsonIgnore` (liste noire : un oubli suffit pour fuiter)                                                                                              |
| 5     | Même liste blanche pour les coursiers : `CoursierDTO` = `id`, `firstname`, `lastname`. La commande ne contient que `consumerId` et `coursierId`, jamais l'utilisateur                                                                                                                                                                                                                                                     | Un livreur est aussi un utilisateur : son email et son téléphone ne sortent pas plus que ceux d'un client                                                                                                                                                 | Renvoyer le téléphone du livreur au client (à prévoir plus tard via un numéro masqué, avec authentification)                                                                                         |
| 6     | Limite par **adresse IP** (adresse de la connexion TCP), 60 requêtes par minute sur `/api/**`, seau à jetons Bucket4j qui se recharge en continu. Réponse `429` avec `Retry-After` et la forme d'erreur commune                                                                                                                                                                                                           | Pas encore d'authentification (bloc 2) : l'IP est le seul identifiant. 60/min couvre largement l'usage normal d'une appli (quelques appels par écran)                                                                                                     | Par utilisateur ou clé d'API (pas d'authentification), `X-Forwarded-For` (falsifiable), compteur à fenêtre fixe écrit à la main                                                                      |
| 6     | Contrôle dans un filtre servlet (`RateLimitFilter`), **avant** le DispatcherServlet : une requête refusée ne touche jamais la base                                                                                                                                                                                                                                                                                        | Refuser coûte presque rien, même sous attaque                                                                                                                                                                                                             | Contrôle dans les controllers ou les services (après l'ouverture de la session base)                                                                                                                 |
| 6     | **Sur 3 serveurs** : chaque serveur aurait son propre compteur en mémoire, donc un client pourrait faire 3 × 60 requêtes. Il faudrait partager les seaux dans un stockage commun (Redis, que Bucket4j supporte) ou limiter au niveau de la passerelle / du load balancer                                                                                                                                                  | Un seul serveur pour ce TP : la mémoire locale suffit                                                                                                                                                                                                     | -                                                                                                                                                                                                    |
| 7     | Ajouts pour les codes promo : champ `code` (optionnel, unique, en majuscules) sur la remise, champ `promoCode` (optionnel) à la création d'une commande. `discountId`, `price` et `totalPrice` restent tels quels                                                                                                                                                                                                         | Que des champs **ajoutés** et optionnels : une appli déjà installée qui n'envoie pas `promoCode` reçoit exactement la même réponse qu'avant. Aucun champ renommé ni supprimé                                                                              | Renommer `discountId` en `promoCode` (cassant), rendre le code obligatoire                                                                                                                           |
| 7     | Pas de version 2 : la v1 reste la seule version. Code inconnu : `400` sur le champ `promoCode`. `promoCode` et `discountId` ensemble : `400`                                                                                                                                                                                                                                                                              | Aucun changement cassant, donc rien qui justifie une v2. Si un jour il en faut une, la v1 restera servie le temps que les 40 000 applis se mettent à jour                                                                                                 | `/api/v2/orders` pour un simple champ en plus                                                                                                                                                        |
| 8     | 15 tests d'API avec MockMvc (`ApiProtectionsTest`) + le test de démarrage, lancés par `./mvnw test` sur une base de test séparée (`target/test-miamzy.db`). Ils vérifient au-delà du statut : nombre de paiements en base, corps identiques, champs absents, forme d'erreur, `Retry-After`, prix calculé. Chaque test a sa propre adresse IP pour ne pas consommer la limite des autres                                   | Si on retire une protection, un test devient rouge (vérifié par sabotage de l'idempotence)                                                                                                                                                                | Tests unitaires des services seuls (ne voient ni les filtres, ni la sérialisation, ni les codes HTTP)                                                                                                |
| 9     | Ressource `position` sous le livreur : `PUT /coursiers/{id}/position` **remplace** la position courante. Lecture : `GET /coursiers/{id}/position`, et en temps réel `GET /coursiers/{id}/position-events` (Server-Sent Events)                                                                                                                                                                                            | Une position toutes les 5 s n'est pas une nouvelle ressource à chaque fois : `PUT` est idempotent, renvoyer la même position ne change rien. SSE : simple (HTTP normal, reconnexion automatique d'`EventSource`), et le client n'a besoin que de recevoir | `POST` d'une nouvelle position à chaque envoi, client qui interroge toutes les secondes (polling), WebSocket (bidirectionnel, inutile ici)                                                           |
| 9     | On ne garde que la **dernière** position de chaque livreur, en mémoire                                                                                                                                                                                                                                                                                                                                                    | Le client veut savoir où est son livreur maintenant. Garder l'historique (17 280 lignes par livreur et par jour) ne sert à aucun besoin du sujet                                                                                                          | Historique complet en base                                                                                                                                                                           |
| 9     | Limite **par livreur** sur l'envoi de position : rafale de 3, puis 1 par seconde (usage normal : 1 toutes les 5 s). Cette route n'est pas comptée dans la limite par IP. Diffusion SSE sur des threads virtuels                                                                                                                                                                                                           | Plusieurs livreurs sur le même réseau mobile partagent souvent une adresse IP : une limite par IP freinerait les autres. Un client SSE lent ne ralentit ni le livreur ni les autres clients                                                               | Limite par IP seule, limite de 1 toutes les 5 s (trop stricte si le réseau revient d'un coup)                                                                                                        |
| 9     | Sur 3 serveurs : positions et abonnés SSE sont en mémoire, donc il faudrait un stockage et un canal partagés (ex. Redis pub/sub) pour qu'un client connecté au serveur A voie un livreur qui envoie au serveur B                                                                                                                                                                                                          | Un seul serveur pour ce TP                                                                                                                                                                                                                                | -                                                                                                                                                                                                    |

## Étape 2 - Toutes les façons dont les 5 routes peuvent échouer

Toutes les erreurs ont la même forme (RFC 9457, `application/problem+json`) : `title`, `status`, `detail`, `instance`,
plus `errors` (`field`, `message`) quand un champ est en cause. Partout : `400` si un identifiant n'est pas un UUID,
`429` + `Retry-After` au-delà de la limite de débit, `500` générique sans trace Java si un bug survient.

| Route                                     | Échec                                                                                    | Code                        |
| ----------------------------------------- | ---------------------------------------------------------------------------------------- | --------------------------- |
| `GET /orders`                             | `page` ou `size` qui n'est pas un nombre, tri sur un champ inconnu                       | `400`                       |
| `GET /orders`                             | `size` au-delà de 100                                                                    | pas d'erreur : ramené à 100 |
| `GET /orders/{id}`                        | commande inconnue                                                                        | `404`                       |
| `POST /restaurants/{restaurantId}/orders` | JSON illisible                                                                           | `400`                       |
| `POST /restaurants/{restaurantId}/orders` | panier vide (`name`), prix absent, négatif ou à plus de 2 décimales, `consumerId` absent | `400` + `errors`            |
| `POST /restaurants/{restaurantId}/orders` | code promo inconnu, ou `promoCode` et `discountId` envoyés ensemble                      | `400` + `errors`            |
| `POST /restaurants/{restaurantId}/orders` | restaurant, consommateur ou remise (`discountId`) inconnus                               | `404`                       |
| `POST /orders/{id}/payments`              | header `Idempotency-Key` absent ou trop long, moyen de paiement inconnu, JSON illisible  | `400`                       |
| `POST /orders/{id}/payments`              | commande inconnue                                                                        | `404`                       |
| `POST /orders/{id}/payments`              | commande déjà payée ou annulée, clé déjà utilisée pour un autre paiement                 | `409`                       |
| `GET /consumers/{id}`                     | consommateur inconnu                                                                     | `404`                       |

# Journal de décisions, bloc 2 - Groupe : Feron Alexis / Nouali Malcom

Ajouté au projet : Spring Security 7 (starter `spring-boot-starter-security-oauth2-resource-server` : chaîne de filtres,
règles d'accès, vérification des JWT avec Nimbus JOSE). BCrypt était déjà là depuis le TP 1 (`spring-security-crypto`).

Dans quel ordre une requête est contrôlée :

1. limite de débit par adresse IP du TP 1 (60/min), **avant** Spring Security : un flot de jetons invalides ne coûte
   aucun calcul de signature ;
2. Spring Security : jeton vérifié (sinon 401), puis règle de rôle de la route (sinon 403) ;
3. limite par livreur sur l'envoi de position (bonus du TP 1), qui compte maintenant avec l'identifiant **du jeton** ;
4. controller, puis service : le filtre par propriétaire est dans la requête SQL (sinon 404).

## Étape 1 - Comptes et rôles

**Les questions**

1. *Quels rôles, et que peut faire chacun ?* Trois rôles, `CLIENT`, `COURSIER` (le livreur, même nom que dans le
   code) et `ADMIN`. Le tableau ci-dessous a été écrit avant le code, puis recopié tel quel dans `SecurityConfig`.
2. *Comment stocke-t-on le mot de passe ?* Avec BCrypt, coût 12 (`new BCryptPasswordEncoder(12)`, environ 0,2 s par
   calcul sur nos machines), une empreinte par compte avec son propre sel. *Pourquoi pas SHA-256 ?* SHA-256 est conçu
   pour être rapide : une carte graphique en calcule des milliards par seconde, donc une base volée se casse par
   dictionnaire en quelques heures. Il n'a pas de sel non plus : deux mots de passe identiques donnent la même
   empreinte, et les tables précalculées marchent. BCrypt est lent exprès, avec un coût réglable qu'on pourra augmenter
   quand les machines iront plus vite, et il tire un sel aléatoire pour chaque mot de passe.
3. *Qui a le droit de créer un administrateur ?* Personne, par l'API. L'inscription publique crée toujours un `CLIENT`,
   et `POST /coursiers` (réservé à l'admin) crée toujours un `COURSIER`. Aucune route ne crée d'`ADMIN` : une telle route
   serait la première cible d'un attaquant. Le premier admin est créé hors de l'API : ici par les données de démo, et en
   production par l'équipe d'exploitation, directement en base, avec `miamzy.seed.enabled=false`.

**Tableau rôles / droits** (✅ autorisé, « 403 » rôle refusé sur la route, « 404 » ressource d'un autre)

| Route                                                     | Sans jeton | CLIENT                     | COURSIER                    | ADMIN |
| --------------------------------------------------------- | ---------- | -------------------------- | --------------------------- | ----- |
| `POST /tokens` (connexion)                                | ✅         | ✅                         | ✅                          | ✅    |
| `POST /consumers` (inscription, crée toujours un CLIENT)  | ✅         | ✅                         | ✅                          | ✅    |
| `GET` / `PATCH` / `DELETE /consumers/{id}`                | 401        | le sien (autre : 404)      | 403                         | ✅    |
| `GET /restaurants`, `GET /restaurants/{id}`               | 401        | ✅                         | ✅                          | ✅    |
| `POST /restaurants`, `PATCH` / `DELETE /restaurants/{id}` | 401        | 403                        | 403                         | ✅    |
| `POST /restaurants/{id}/orders` (commander)               | 401        | pour lui-même              | 403                         | 403   |
| `GET /orders`, `GET /orders/{id}`                         | 401        | les siennes (autre : 404)  | celles qu'il livre          | ✅    |
| `POST /orders/{id}/payments` (payer)                      | 401        | les siennes (autre : 404)  | 403                         | 403   |
| `GET /orders/{id}/payments/{paymentId}`                   | 401        | les siennes (autre : 404)  | 403                         | ✅    |
| `PATCH /orders/{id}` (passer à « livrée »)                | 401        | 403                        | celles qu'il livre          | ✅    |
| `GET /admin/orders` (toutes les commandes)                | 401        | 403                        | 403                         | ✅    |
| `/discounts`, `/discounts/{id}` (remises, codes promo)    | 401        | 403                        | 403                         | ✅    |
| `POST /coursiers`, `DELETE /coursiers/{id}`               | 401        | 403                        | 403                         | ✅    |
| `GET /coursiers/{id}` (prénom, nom)                       | 401        | ✅                         | ✅                          | ✅    |
| `PATCH /coursiers/{id}`                                   | 401        | 403                        | le sien (autre : 403)       | ✅    |
| `PUT /coursiers/{id}/position`                            | 401        | 403                        | la sienne (autre : 403)     | 403   |
| `GET /coursiers/{id}/position`, `.../position-events`     | 401        | son livreur en cours (404) | la sienne (404)             | ✅    |
| toute autre route                                         | 401        | 403                        | 403                         | 403   |

- **Ce qu'on a décidé :** une table `users` (`id`, `email` unique, `password_hash`, `role`, `created_at`) pour tous
  les comptes. Le profil (`consumers`, `coursiers`) partage l'identifiant de son compte (`@MapsId`). L'email et le mot
  de passe ont quitté `consumers` et `coursiers`. Le rôle est une énumération stockée en texte, avec un `CHECK` en base.
  L'inscription reste la route du TP 1 (`POST /consumers`) : son corps n'a pas de champ rôle, et un champ `role` envoyé
  quand même est ignoré. Un mot de passe de plus de 72 octets est refusé (`422`), parce que BCrypt ignorerait la suite.
  Données de démo : 40 clients (dont `client1@example.com` et `client2@example.com`), 8 livreurs (dont
  `livreur@miamzy.fr`), 1 admin (`admin@miamzy.fr`), tous avec le mot de passe `miamzy-demo` mais chacun avec sa
  propre empreinte.
- **Pourquoi :** un seul endroit pour se connecter (une requête, un email unique tous rôles confondus). L'identifiant
  du jeton est aussi celui du profil, donc on filtre par propriétaire sans jointure. L'admin n'a pas besoin de profil.
- **Ce qu'on a écarté, et pourquoi :**
  - garder email et mot de passe dans `consumers` et `coursiers`, plus une table `admins` : trois tables à interroger
    à la connexion, et le même email possible dans deux tables ;
  - un champ rôle dans le corps de l'inscription : n'importe qui se déclarerait admin ;
  - SHA-256 ou MD5 : rapides et sans sel (voir plus haut) ;
  - Argon2id, premier choix de l'OWASP : il demande une dépendance de plus (Bouncy Castle), alors que BCrypt est déjà
    dans le projet et suffit. On pourra migrer plus tard sans réinitialiser les mots de passe, avec
    `DelegatingPasswordEncoder` ;
  - réutiliser une seule empreinte pour tous les comptes de démo (c'était notre première version) : la capture de la
    table montrait quatre fois la même empreinte, ce qui révèle que ces comptes ont le même mot de passe.
- **Conséquence :** la base du TP 1 doit être recréée (supprimer `miamzy.db`, ou faire `docker compose down -v`). Les
  données de démo sont regénérées au démarrage.

## Étape 2 - Une connexion qui rend un jeton

**Les questions**

1. *Que met-on dans le jeton ?* `iss` (`miamzy-api`), `sub` (identifiant du compte), `role`, `iat`, `exp`, et `jti`
   (identifiant unique, utile pour une future liste de révocation). *Surtout pas :* le mot de passe ou son empreinte,
   l'email, le téléphone, l'adresse, ni rien de secret. Le contenu d'un JWT se lit sans clé (c'est du Base64) : la
   signature empêche de le modifier, pas de le lire.
2. *Quel algorithme ?* HS256 (HMAC-SHA256), avec une clé de 256 bits lue dans `MIAMZY_JWT_SECRET` et jamais écrite
   dans le dépôt (sans cette variable, une clé aléatoire est tirée au démarrage, pour le développement). L'algorithme est
   **imposé** au décodage : le serveur n'accepte que HS256, quel que soit le champ `alg` du jeton. Pourquoi HS256 : un
   seul service signe et vérifie, donc une clé symétrique suffit, simple et rapide.
3. *Quelle durée de vie ?* 15 minutes (`expiresIn: 900`), réglable avec `MIAMZY_JWT_TTL` (pour tester l'expiration en
   10 s), et refusée au démarrage au-delà de 15 minutes. Aucune tolérance d'horloge (0 s) : un seul serveur signe et
   vérifie. *Quand le jeton expire :* `401` avec `WWW-Authenticate: Bearer error="invalid_token"`, et l'appli demande
   un nouveau jeton.

- **Ce qu'on a décidé :**
  - `POST /api/v1/tokens` (email + mot de passe) répond `200` avec `{accessToken, tokenType: "Bearer", expiresIn}` et
    `Cache-Control: no-store`. `200` et pas `201`, parce qu'un jeton n'est pas une ressource qu'on peut relire ensuite.
    Pas de verbe dans l'URL (`/login`), comme au TP 1 ;
  - mauvais identifiants : `401` avec un seul message, « Email ou mot de passe incorrect », que le compte existe ou
    non. BCrypt est aussi calculé quand le compte n'existe pas (contre une empreinte factice), pour que le temps de
    réponse ne trahisse pas les comptes existants ;
  - la vérification est faite par Spring Security (`oauth2ResourceServer().jwt()`), sans session (`STATELESS`) et
    sans CSRF, puisque le jeton passe par un en-tête et pas par un cookie ;
  - routes publiques : la connexion, l'inscription et la documentation (Swagger, contrat). Toutes les autres
    répondent `401` sans jeton. Un test parcourt **toutes** les routes déclarées pour le vérifier.
- **Pourquoi :** un jeton court limite les dégâts s'il est volé. Les messages identiques et le temps constant
  empêchent de dresser la liste des clients de Miamzy.
- **Ce qu'on a écarté, et pourquoi :**
  - RS256 ou EdDSA (une paire de clés) : utile quand d'autres services doivent vérifier sans pouvoir signer (le
    partenaire, par exemple). À reprendre à ce moment-là ;
  - un jeton de longue durée : volé, il resterait valable des jours ;
  - un jeton de rafraîchissement (*refresh token*) : plus confortable pour l'utilisateur, mais il faut le stocker et
    pouvoir le révoquer côté serveur. Prévu plus tard ;
  - écrire nous-mêmes le décodage et la vérification (ou passer par jjwt) : plus de code de sécurité à maintenir pour
    rien.
- **Conséquences assumées :**
  - un compte supprimé ou un rôle retiré garde son accès jusqu'à 15 minutes ;
  - `POST /consumers`, une route du TP 1, répond sans jeton : c'est l'inscription, sans elle personne ne pourrait créer
    de compte ;
  - le flux SSE de position demande l'en-tête `Authorization`. L'objet `EventSource` des navigateurs ne sait pas
    l'envoyer : un client web lira le flux avec `fetch` (l'appli mobile n'est pas concernée). Mettre le jeton dans
    l'URL a été écarté, parce qu'il finirait dans les journaux.

## Étape 3 - Un jeton qu'on ne peut pas modifier

1. *Notre code lit-il le jeton, ou le vérifie-t-il ?* Il le vérifie. La ligne est dans `SecurityConfig.jwtDecoder` :
   `NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build()`, suivie des validateurs
   (`JwtTimestampValidator(Duration.ZERO)`, émetteur, présence de `exp`, `sub` et `role`). Elle est branchée par
   `.oauth2ResourceServer(rs -> rs.jwt(...))`. Notre code ne décode jamais un jeton lui-même :
   `CurrentUserAuthentication.converter()` reçoit un `Jwt` dont la signature est **déjà** vérifiée, et les controllers
   reçoivent un `CurrentUser`. Il n'y a aucun `Base64.decode` de jeton dans le code de l'API (seuls les tests en font,
   pour fabriquer des jetons falsifiés).
2. *Que fait l'API d'un jeton sans signature ?* Elle le refuse avant de lire son contenu : l'algorithme est imposé à
   HS256, donc `alg: none` est rejeté (`401`).

- **Ce qu'on a décidé :** rôle changé à la main, jeton sans signature, jeton signé avec une autre clé donnent tous
  `401`, avec le même message (« Jeton invalide ou expiré »). La réponse ne dit jamais *pourquoi* le jeton est refusé.
  Les trois jetons falsifiés sont fabriqués par `scripts/forge_tokens.py` (bibliothèque standard Python, comme on le
  ferait à la main sur jwt.io), et rejoués par `scripts/bloc2-demo.sh` et par trois tests.
- **Pourquoi :** c'est exactement l'incident 3 du cours (cas 3 de nos réponses) : une API qui décode le jeton sans
  vérifier la signature croit tout ce qu'on lui envoie.
- **Ce qu'on a écarté, et pourquoi :** relire le rôle en base à chaque requête. Ça contournerait le problème, mais au
  prix d'une requête SQL par appel. Un jeton signé et court suffit.

## Étape 4 - Chacun ses commandes

1. *D'où vient l'identité du client dans nos requêtes à la base ?* Du jeton, et seulement de lui
   (`@AuthenticationPrincipal CurrentUser me`). Jamais du corps de la requête, jamais de l'URL. Les services la passent
   à la requête SQL : `findByIdAndConsumer_Id(id, me.id())`, `findAllByConsumer_Id(me.id(), page)`. Le filtre est
   donc dans le `WHERE`, pas appliqué après coup en Java. Le champ `consumerId` du corps de
   `POST /restaurants/{id}/orders` est gardé pour ne pas casser les applis de la v1, mais il est déprécié et facultatif.
   S'il est différent du client connecté : `403`.
2. *Que voit un livreur ? Un admin ?* Le livreur voit les commandes qu'il livre (`coursier_id` = lui) et peut les
   passer à « livrée ». Il ne voit ni les profils des clients, ni les paiements. L'admin voit tout.
3. *404 ou 403 quand la commande est à quelqu'un d'autre ?* `404`, avec exactement la même réponse que pour une
   commande qui n'existe pas. Un `403` confirmerait que l'identifiant existe et appartient à quelqu'un. Notre règle :
   `404` si la ressource n'est pas visible par l'appelant ; `403` si son rôle n'a pas droit à la route, ou s'il voit
   la ressource mais n'a pas le droit d'agir dessus (modifier le profil public d'un autre livreur, par exemple).

- **Ce qu'on a décidé :**
  - la liste ne contient que les commandes du client connecté ;
  - la commande ou le profil d'un autre donnent `404`, avec le même message que pour une ressource inexistante ;
  - payer la commande d'un autre donne `404`, et rien n'est débité. La vérification du propriétaire passe avant la
    relecture de la clé d'idempotence ;
  - la position d'un livreur n'est visible que par lui-même, l'admin, et le client à qui il livre une commande en ce
    moment (`DELIVERING`). Pour les autres : `404`. Au TP 1, n'importe qui pouvait suivre n'importe quel livreur.
- **Pourquoi :** c'est le contrôle d'accès au niveau de l'objet (BOLA, n°1 du Top 10 OWASP API) : vérifier le rôle ne
  suffit pas, il faut vérifier à qui appartient chaque objet.
- **Ce qu'on a écarté, et pourquoi :**
  - `403` pour la commande d'un autre : plus parlant quand on débogue, mais confirme l'existence ;
  - filtrer en Java après avoir tout lu : facile à oublier sur une nouvelle route, et lent ;
  - accepter n'importe quel `consumerId` dans le corps (le comportement du TP 1) : c'est la faille du cas 3.

## Étape 5 - Des routes réservées

1. *Quelles routes sont réservées, et à quel rôle ?* Voir le tableau de l'étape 1. Pour l'admin : `/admin/**` (dont
   `GET /admin/orders`, filtrable par `status`), la gestion du catalogue, les remises, la création et la suppression
   des livreurs. Pour le livreur : `PATCH /orders/{id}` (passer à `DELIVERED`) et l'envoi de sa position. Pour le
   client : commander et payer.
2. *Où place-t-on le contrôle pour ne jamais l'oublier ?* Dans **une seule** classe, `SecurityConfig`, sous forme d'un
   tableau de règles (méthode + chemin → rôles). La dernière règle est `anyRequest().denyAll()` : une route ajoutée
   sans règle est fermée (`401` sans jeton, `403` avec), jamais ouverte. Tout `/admin/**` est couvert par une seule
   règle. Deux tests servent de filet : l'un parcourt toutes les routes et exige `401` sans jeton, l'autre vérifie
   qu'une route sans règle est fermée. Le contrôle du propriétaire reste dans les services (étape 4).

- **Ce qu'on a décidé :** la route admin `GET /api/v1/admin/orders` liste toutes les commandes de tous les clients ;
  appelée par un client ou un livreur, elle répond `403`, et sans jeton `401`. `PATCH /orders/{id}` avec
  `{"status":"DELIVERED"}` : le livreur de la commande ou l'admin, seulement depuis `DELIVERING` (sinon `409`), et
  aucun autre statut accepté (`422`). Un client reçoit `403`, un autre livreur `404`. `GET /orders` reste « mes
  commandes » pour tout le monde (l'admin y voit tout), et `/admin/orders` est la route explicite du back-office.
- **Pourquoi :** avec le refus par défaut, oublier une règle ferme une route au lieu de l'ouvrir. Une seule classe se
  relit d'un coup d'œil en revue de code.
- **Ce qu'on a écarté, et pourquoi :**
  - `@PreAuthorize` sur chaque méthode : le contrôle serait éparpillé, et un oubli suffirait à ouvrir une route ;
  - `anyRequest().authenticated()` comme dernière règle : une nouvelle route serait ouverte à tout compte connecté ;
  - cacher les boutons dans l'appli (cas 5, « le bouton invisible ») : l'URL se devine, seul le serveur protège.

## Étape 6 - Une connexion qu'on ne peut pas forcer

1. *Compte-t-on les échecs par compte, par adresse IP, ou les deux ?* Les deux. Par compte (l'email tenté, qu'il existe
   ou non), contre une attaque ciblée menée depuis beaucoup d'adresses. Par adresse IP, contre la pulvérisation : un
   mot de passe courant essayé sur des milliers de comptes, que le compteur par compte ne voit jamais.
2. *Combien d'essais, et quel blocage ?* 5 échecs sur un compte en 15 minutes bloquent ce compte 15 minutes. 20 échecs
   depuis une adresse IP en 15 minutes bloquent cette adresse 15 minutes. Réponse : `429` avec `Retry-After` (secondes
   restantes). Pendant le blocage, la connexion est refusée **avant** de regarder le mot de passe, donc même le bon est
   refusé. Un succès remet le compteur du compte à zéro. Les essais faits pendant le blocage ne le prolongent pas. Un
   compte inexistant se bloque de la même façon (sinon le `429` dirait quels comptes existent).
3. *La limite du TP 1 suffit-elle pour cette route ?* Non. 60 requêtes par minute et par adresse, c'est 86 400 mots de
   passe par jour sur un même compte, et il suffit de plusieurs adresses pour la contourner. Elle reste utile, et passe
   maintenant avant la vérification du jeton, mais la connexion a besoin de sa propre règle.

- **Ce qu'on a décidé :** `LoginAttemptService`, deux compteurs en mémoire (réglables dans `application.properties`).
  Dans les journaux, une ligne `WARN` par échec (email masqué `c***@domaine`, adresse IP, « échec 3/5 », « compte
  inconnu » s'il n'existe pas), une ligne au moment du blocage, une ligne par essai refusé pendant le blocage. Jamais
  le mot de passe tenté. Les succès sont notés en `INFO` avec l'identifiant du compte, pas l'email.
- **Pourquoi un blocage de 15 minutes, et pas définitif :** un blocage définitif permettrait à n'importe qui de bloquer
  le compte d'un autre en se trompant 5 fois (déni de service), et ferait exploser les appels au support. Au pire,
  l'attaquant a 5 essais par quart d'heure, soit 480 par jour : un mot de passe correct tient.
- **Ce qu'on a écarté, et pourquoi :**
  - un CAPTCHA : ça se passe dans l'appli, pas dans l'API ;
  - un délai qui double à chaque échec : plus complexe, pour un gain faible ici ;
  - `X-Forwarded-For` pour l'adresse : falsifiable (même choix qu'au TP 1) ;
  - écrire l'email en clair dans les journaux : ce serait une liste d'adresses à fuir.
- **Ce qu'on a corrigé en le vérifiant :** les données de démo écrivaient le mot de passe de démo dans le message de
  démarrage. Il a été retiré, puis le journal complet a été vérifié avec `grep`.
- **Limite :** les compteurs sont en mémoire. Ils sont perdus au redémarrage et ne sont pas partagés : avec plusieurs
  instances, il faudrait Redis, comme pour la limite du TP 1.

## Fusion avec la branche de Malcom

Malcom avait codé en parallèle sa propre version du bloc 2 (commit `ad2f21d` : connexion `POST /auth/login`, JWT
avec la bibliothèque jjwt, rôle `CONSUMER`, admin codé en dur, et un début des étapes 7 à 12). Les deux versions ne
pouvaient pas tourner ensemble (deux chaînes de sécurité, deux routes `/admin/orders`), et la sienne lisait l'email et
le mot de passe dans `consumers`, colonnes passées dans `users`.

- **Ce qu'on a décidé :** une seule authentification, celle des étapes 1 à 6 ci-dessus. On y a branché ce que sa
  branche apportait de nouveau : les jetons partenaires (étape 10), la recherche (étape 8), le `422` (étape 7), ses
  tests d'attaque (étape 11, réécrits pour nos comptes et nos jetons) et un fichier `.env` facultatif (étape 9).
- **Pourquoi :** une seule façon de se connecter, un seul format de jeton et un seul tableau de règles. Deux systèmes
  côte à côte, c'est deux fois plus d'endroits où oublier une vérification.
- **Ce qu'on a écarté :** la connexion `/auth/login` et son jeton, l'admin codé en dur (identifiant fixe, mot de passe
  lu dans la configuration), l'inscription publique des livreurs (un livreur est créé par un admin) et le blocage de
  60 s (15 min ici).

## Étape 7 - Des champs et des valeurs vérifiés

1. *Pour chaque route d'écriture, quels champs le client peut-il envoyer ? Quelles valeurs sont permises ?* Chaque
   route lit un DTO à elle (`record` Java), jamais l'entité. Un champ absent du DTO n'est pas lu : il est ignoré, donc
   ne peut rien changer. Les valeurs sont vérifiées par les annotations du DTO, les mêmes que décrit le contrat OpenAPI
   du TP 1.

   | Route | Champs acceptés | Valeurs permises |
   | ----- | --------------- | ---------------- |
   | `POST /consumers` (inscription) | `firstname`, `lastname`, `email`, `password`, `address`, `phone` | noms non vides ≤ 100, email valide et unique, mot de passe de 8 à 72 caractères (et ≤ 72 octets), téléphone : chiffres, espaces, `.`, `-`, `+` (6 à 20) |
   | `PATCH /consumers/{id}` | `firstname`, `lastname`, `address`, `phone` | mêmes règles ; absent = inchangé |
   | `POST /coursiers` (admin), `PATCH /coursiers/{id}` | création : `firstname`, `lastname`, `email`, `password`, `phone` ; modification : `firstname`, `lastname`, `phone` | mêmes règles |
   | `PUT /coursiers/{id}/position` | `latitude`, `longitude` | -90 à 90, -180 à 180 |
   | `POST /restaurants`, `PATCH /restaurants/{id}` | `name`, `address`, `phone`, `email` | nom ≤ 150 et adresse ≤ 255 non vides, email valide |
   | `POST /restaurants/{id}/dishes` (admin) | `name`, `price` | prix > 0, ≤ 500, 2 décimales |
   | `POST /restaurants/{id}/orders` | `items[]` (`dishId`, `quantity`), `discountId` ou `promoCode`, `consumerId` (déprécié) | 1 à 10 lignes, plat de la carte de **ce** restaurant, quantité 1 à 20 |
   | `POST /orders/{id}/payments` | `paymentMethod` + en-tête `Idempotency-Key` | `CARD`, `APPLE_PAY`, `GOOGLE_PAY` ; clé ≤ 255 |
   | `PATCH /orders/{id}` | `status` | `DELIVERED` seulement |
   | `POST /discounts` | `discount`, `discountType`, `code` | valeur > 0 à 2 décimales (pourcentage ≤ 100), `PERCENTAGE` ou `FIXED`, code de 3 à 30 lettres, chiffres, `-`, `_` |

2. *Qu'est-ce qui est calculé par le serveur et jamais reçu du client ?* L'identifiant de toute ressource, le rôle
   (toujours `CLIENT` à l'inscription, jamais modifiable par l'API), le client qui commande (le jeton), **le nom et le
   prix de la commande** (calculés à partir de la carte), le total après remise, le statut (`PENDING` à la création,
   puis les transitions autorisées), les dates, le montant d'un paiement.
- **Ce qu'on a décidé :** une carte par restaurant (table `dishes` : nom, prix). La commande n'envoie plus que
  `items: [{dishId, quantity}]`. Le serveur calcule `name` (« 2x Pizza Margherita ») et `price` à partir de la carte.
  Un `price`, `name`, `totalPrice` ou `status` envoyé quand même est ignoré. Une valeur invalide (quantité négative,
  plat d'un autre restaurant, statut inconnu) donne `422` avec le champ à corriger dans `errors`. Un corps illisible
  reste un `400`.
- **Pourquoi :** au TP 1, le client envoyait lui-même le prix de sa commande : n'importe qui pouvait commander pour
  0,01 €. `422` plutôt que `400` : la requête a été lue, mais une valeur ne va pas. C'est un retour sur la décision 2
  du TP 1, qui avait gardé `400` pour tout. Le client sait maintenant si son JSON est cassé (`400`) ou si une valeur
  est à corriger (`422`).
- **Ce qu'on a écarté :**
  - refuser tout champ inconnu (`422`) : le sujet attend qu'un prix envoyé soit *ignoré*, et les applis de la v1
    qui envoient encore `name` et `price` gardent une réponse claire (`422` sur `items` manquant) ;
  - vérifier le prix envoyé contre celui de la carte : on ne lit simplement pas ce champ ;
  - garder `name` et `price` dans la v1 : c'est un changement cassant, mais assumé, parce que l'ancien contrat est
    une faille.

## Étape 8 - Une recherche sans injection

1. *Comment notre code construit-il la requête envoyée à la base ?* Par Spring Data JPA :
   `RestaurantRepository.findByNameContainingIgnoreCase(String name, Pageable page)`. La requête est générée à partir du
   nom de la méthode, et le texte cherché est envoyé comme paramètre lié (`like upper(?) escape '\'`), jamais collé
   dans le SQL.
2. *Y a-t-il du SQL brut dans le projet ?* Non : aucun `@Query`, `createQuery`, `createNativeQuery`, `JdbcTemplate` ni
   `Statement`. Le `grep` est dans la preuve.
- **Ce qu'on a décidé :** `GET /restaurants?q=` cherche le texte dans le nom, sans tenir compte de la casse. Sans `q`,
  la liste paginée du TP 1.
- **Pourquoi :** une requête paramétrée sépare le code SQL des données. `' OR '1'='1` est cherché comme un nom de
  restaurant, et n'en trouve aucun. Les caractères `%` et `_` sont échappés aussi : ils ne servent pas de jokers.
- **Ce qu'on a écarté :** filtrer les caractères « dangereux » à la main. C'est fragile, ça casse des recherches
  légitimes (« L'Ami Louis »), et c'est inutile avec une requête paramétrée.

## Étape 9 - Aucun secret dans le code

1. *Quels sont nos secrets ?* La clé de signature des jetons (`MIAMZY_JWT_SECRET`). La base est SQLite : un fichier,
   sans mot de passe. Rien à cacher dans la configuration, mais le fichier `miamzy.db` (comptes, empreintes) ne doit
   jamais être commité. Le mot de passe des comptes de démo n'est pas un secret : il est public, dans le README.
2. *Où vivent-ils, comment un nouveau membre les récupère-t-il ?* Dans les variables d'environnement, ou dans
   `miamzy-api/.env` (ignoré par Git, lu au démarrage). En développement, chacun génère sa propre clé
   (`openssl rand -base64 32`) : rien à se transmettre. Une clé partagée (serveur de démo) se transmet par le
   gestionnaire de mots de passe du groupe, jamais par le dépôt ni par un message.
- **Ce qu'on a décidé :** `.env` et `*.db` dans `.gitignore`, et `.env.example` versionné sans valeurs. Au démarrage,
  une clé de moins de 32 octets arrête l'API. Sans clé, l'API en tire une au hasard, avec un avertissement : les
  jetons ne survivent alors pas à un redémarrage. Les tests tirent aussi une clé au hasard.
- **Ce qu'on a trouvé dans l'historique :** une clé de test écrite en clair par la branche de Malcom (jamais utilisée
  hors des tests, maintenant retirée), et surtout le mot de passe de l'ancienne base MongoDB du TP 1 (`miamzy`, commits
  `61842a3` et `c5096e3`). Cette base n'existe plus depuis le passage à SQLite. Supprimer la ligne ne suffit pas : le
  mot de passe est considéré comme public, il n'est réutilisé nulle part, et un vieux volume Docker `mongodb-data` est
  à supprimer.
- **Ce qu'on a écarté :** réécrire l'historique (`git filter-repo`) pour effacer ce mot de passe. Il faudrait que tout
  le monde reclone le dépôt, et le secret reste dans les copies existantes. La seule vraie parade, c'est qu'il ne serve
  plus à rien, et c'est le cas.

## Étape 10 - Un jeton partenaire en lecture seule

1. *Comment notre jeton dit-il ce qu'il autorise ?* Il a le rôle `PARTNER` et son sujet est l'identifiant d'une
   autorisation enregistrée en base (table `partner_accesses` : partenaire, droit `orders:read`, restaurant, révoquée
   ou non). Le jeton ne porte ni le restaurant ni le droit : on les relit en base à chaque requête.
2. *Où vérifions-nous ce droit ?* À deux endroits. Dans `SecurityConfig`, un jeton `PARTNER` n'ouvre qu'une route,
   `GET /restaurants/{id}/orders` : toutes les autres répondent `403`, même en lecture. Dans `OrderService`, il doit
   viser le restaurant de son autorisation, sinon `403`.
3. *Comment retirer l'accès à un partenaire sans toucher aux autres ?* L'admin révoque son autorisation
   (`DELETE /admin/partners/tokens/{id}`). Son jeton est refusé à la requête suivante (`401`), sans attendre
   l'expiration. Les autres partenaires ont chacun leur autorisation, et ne sont pas touchés.
- **Ce qu'on a décidé :** l'admin émet le jeton (`POST /admin/partners/tokens?partnerName=&restaurantId=`), valable
  15 min comme les autres.
- **Pourquoi :** une autorisation en base se révoque instantanément, et ne dépend pas de ce qui est écrit dans un
  jeton déjà distribué.
- **Ce qu'on a écarté :** un jeton qui porterait lui-même son restaurant et son droit (resterait valable jusqu'à son
  expiration après une révocation) ; une clé d'API fixe par partenaire (impossible à limiter à un restaurant sans la
  même table, et jamais expirée) ; `404` pour un autre restaurant (le restaurant est public, le cacher n'apporte rien).

## Étape 11 - Les tests de sécurité

1. *Quelles attaques testons-nous ?* Une par règle au moins, dans `SecurityAttackTests` : sans jeton (`401`), jeton
   falsifié (`401`), commande d'un autre (BOLA, `404`, rien n'est payé), route admin par un client (`403`), force brute
   (`429`), rôle envoyé dans le profil (ignoré), quantité négative (`422`, rien n'est créé), prix envoyé (ignoré),
   statut ou plat inconnu (`422`, rien ne change), injection SQL (0 résultat), jeton partenaire hors de son droit
   (`403`, rien n'est créé ni payé), jeton partenaire révoqué (`401`). `SecurityBloc2Test` couvre en plus chaque
   résultat attendu des étapes 1 à 6.
2. *Comment créons-nous les comptes et les jetons ?* `ApiTestSupport` crée les comptes directement en base (une
   empreinte factice quand le test ne se connecte pas, une vraie empreinte BCrypt pour les tests de connexion), et
   signe leurs jetons avec le vrai `JwtTokenService`. Chaque requête de test a sa propre adresse IP, pour que la limite
   de débit d'un test ne gêne pas les autres.
- **Ce qu'on a décidé :** une seule commande, `./mvnw test`, lance les 49 tests (15 du TP 1, 21 des étapes 1 à 6,
  12 d'attaques, 1 de démarrage) sur une base de test vide. Un test de sécurité vérifie le refus **et** que rien n'a
  changé en base.
- **Pourquoi :** un test qui ne vérifie que le code de réponse passerait même si la commande avait été payée avant le
  refus.
- **Vérification :** en retirant le filtre par propriétaire, 3 tests deviennent rouges (preuve dans
  `preuves/bloc-2/tests/`).

## Étape 12 - Bonus : l'écran d'autorisation

Pas fait. La base est prête (une autorisation `partner_accesses` peut viser un client plutôt qu'un restaurant, et le
service sait en créer, lister et révoquer pour un client), mais il manque les pages, les redirections et les routes.

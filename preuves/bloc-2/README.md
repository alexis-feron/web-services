# Preuves, bloc 2 — Groupe : Feron Alexis / Nouali Malcom

Toutes les preuves viennent de vrais appels sur l'API lancée en local (`java -jar`, port 8080, base de démo neuve),
copiés tels quels dans des fichiers `.txt` : la commande `curl`, le code HTTP, les en-têtes utiles et le corps.
Les jetons sont raccourcis à l'affichage (`eyJraWQi...ypxwrmpoLgvM`), mais envoyés en entier.

Pour tout rejouer (API lancée sur une base neuve, depuis la racine du dépôt, avec Git Bash) :

```bash
./scripts/bloc2-demo.sh http://localhost:8080 1   # étapes 1 à 8 et 10, une par une (ou sans numéro : toutes)
MIAMZY_JWT_TTL=10s java -jar miamzy-api/target/miamzy-api-0.0.1-SNAPSHOT.jar   # puis, pour l'expiration :
./scripts/bloc2-demo.sh http://localhost:8080 expiration
```

Chaque « Résultat attendu » est aussi vérifié par un test automatique : `SecurityBloc2Test` (étapes 1 à 6, 21 tests)
et `SecurityAttackTests` (étapes 7 à 11, 12 attaques). Sortie de `./mvnw test` : [`tests/tests-verts.txt`](tests/tests-verts.txt).

Comptes de démo (mot de passe `miamzy-demo`) : `admin@miamzy.fr`, `livreur@miamzy.fr`, `client1@example.com`,
`client2@example.com`.

## Avancement

| Étape | Preuve | État |
| ----- | ------ | ---- |
| 1 — Comptes et rôles | Table `users` en base, inscription avec `role=ADMIN` qui donne un CLIENT, tableau rôles / droits dans `DECISIONS.md` | ✅ |
| 2 — Connexion et jeton | Connexion, mauvais identifiants, routes du TP 1 sans jeton, jeton expiré | ✅ |
| 3 — Jeton non modifiable | Rôle modifié à la main, jeton sans signature, jeton signé avec une autre clé : trois `401` | ✅ |
| 4 — Chacun ses commandes | Alice et Bob, les mêmes requêtes côte à côte | ✅ |
| 5 — Routes réservées | Route admin appelée par l'admin, un client et sans jeton, passage à « livrée » | ✅ |
| 6 — Connexion non forçable | 6 essais puis le bon mot de passe, journal du serveur, blocage par adresse IP | ✅ |
| 7 — Champs et valeurs vérifiés | Les quatre requêtes et leurs réponses | ✅ |
| 8 — Recherche sans injection | Les deux recherches, la ligne de code et la requête SQL envoyée | ✅ |
| 9 — Aucun secret dans le code | Recherche des secrets dans tout l'historique Git | ✅ (voir la note sur `.env.example`) |
| 10 — Jeton partenaire en lecture seule | Les trois appels avec le jeton partenaire, et la révocation | ✅ |
| 11 — Tests de sécurité | La sortie de `./mvnw test` : 49 tests, dont 12 attaques | ✅ |
| 12 — Bonus : écran d'autorisation | — | ❌ pas fait |
| TP 1 | Toutes les routes du TP 1 rejouées avec jeton, 15 tests du TP 1 toujours verts | ✅ |

---

## Étape 1 — Des comptes et des rôles

| Résultat attendu | Preuve |
| ---------------- | ------ |
| L'inscription crée un compte `CLIENT`, quoi qu'on envoie | [`etape-1/inscription-role-force-client.txt`](etape-1/inscription-role-force-client.txt) : Eve s'inscrit avec `"role":"ADMIN","isAdmin":true` → `201`, son jeton dit `"role":"CLIENT"` et la route admin lui répond `403`. En base : ligne `eve.…` en `CLIENT` dans [`etape-1/table-users.txt`](etape-1/table-users.txt) |
| En base, aucun mot de passe n'est lisible | [`etape-1/table-users.txt`](etape-1/table-users.txt) : colonne `password_hash` en BCrypt coût 12, 0 valeur qui ne soit pas une empreinte, 55 empreintes différentes pour 55 comptes (même ceux qui ont le même mot de passe) |
| Le mot de passe n'apparaît dans aucune réponse | Réponse de l'inscription (`id`, `firstname`, `lastname`, `address`), de la connexion (jeton seulement), test `registrationAlwaysCreatesAClient` |
| Au moins 2 clients, 1 livreur, 1 admin | [`etape-1/table-users.txt`](etape-1/table-users.txt) : 1 `ADMIN`, 46 `CLIENT`, 8 `COURSIER` |
| Tableau rôles / droits | [`DECISIONS.md`](../../DECISIONS.md), section « Étape 1 - Comptes et rôles » du bloc 2 |

## Étape 2 — Une connexion qui rend un jeton

| Résultat attendu | Preuve |
| ---------------- | ------ |
| Bons identifiants : `200` et un jeton signé, 15 min au plus | [`etape-2/connexion-et-routes-sans-jeton.txt`](etape-2/connexion-et-routes-sans-jeton.txt) : `200`, `expiresIn: 900`, jeton décodé (`alg: HS256`, `exp - iat = 900`, aucune donnée personnelle) |
| Mauvais identifiants : `401`, même message que le compte existe ou non | Même fichier : `admin@miamzy.fr` avec un mauvais mot de passe et `personne@miamzy.fr` donnent la même réponse |
| Toutes les routes du TP 1 : `401` sans jeton | Même fichier (9 routes du TP 1 appelées sans jeton), et le test `everyRouteRequiresAToken` qui appelle **toutes** les routes déclarées. Seules exceptions : connexion et inscription |
| Un jeton expiré : `401` | [`etape-2/jeton-expire.txt`](etape-2/jeton-expire.txt) : API lancée avec `MIAMZY_JWT_TTL=10s`, le même jeton donne `200` puis `401` 12 s plus tard |

## Étape 3 — Un jeton qu'on ne peut pas modifier

[`etape-3/jetons-falsifies.txt`](etape-3/jetons-falsifies.txt) : un vrai jeton de cliente (témoin : `403` sur la route
admin), puis trois jetons falsifiés pour se faire passer pour `ADMIN`, fabriqués par
[`scripts/forge_tokens.py`](../../scripts/forge_tokens.py). Chaque jeton est affiché décodé avant d'être envoyé.

| Résultat attendu | Réponse |
| ---------------- | ------- |
| Rôle changé à la main (`CLIENT` → `ADMIN`), signature d'origine | `401` |
| Jeton sans signature (`alg: none`) | `401` |
| Jeton signé avec une autre clé | `401` |

La ligne qui **vérifie** le jeton (au lieu de le lire) : `SecurityConfig.jwtDecoder`, voir `DECISIONS.md`.

## Étape 4 — Chacun ses commandes

[`etape-4/alice-et-bob-cote-a-cote.txt`](etape-4/alice-et-bob-cote-a-cote.txt) : deux comptes clients qui viennent de
s'inscrire passent chacun une commande, puis font les mêmes requêtes l'un après l'autre.

| Résultat attendu | Alice | Bob |
| ---------------- | ----- | --- |
| La liste ne contient que ses commandes | 1 commande, la sienne | 1 commande, la sienne |
| Consulter la commande de l'autre : `404` | `404` « Commande … introuvable » | `404`, idem |
| Même réponse qu'une commande qui n'existe pas | `404`, même message | `404`, même message |
| Consulter le profil de l'autre : même réponse | `404` « Consommateur … introuvable » | `404`, idem |
| Payer la commande de l'autre : refusé | `404`, la commande de Bob reste `PENDING` | `404` |

En plus : commander au nom de Bob en mettant son identifiant dans le corps donne `403`.

## Étape 5 — Des routes réservées

[`etape-5/route-admin-et-livraison.txt`](etape-5/route-admin-et-livraison.txt)

| Résultat attendu | Réponse |
| ---------------- | ------- |
| `GET /api/v1/admin/orders` par l'admin : toutes les commandes | `200`, commandes de plusieurs clients, `totalElements` = toutes les commandes |
| La même par un client | `403` |
| La même sans jeton | `401` |
| Un client passe une commande à « livrée » | `403` |
| Son livreur (`livreur@miamzy.fr`) la passe à « livrée » | `200`, `"status":"DELIVERED"` |
| Refus par défaut : une route sans règle | `401` sans jeton, `403` même pour l'admin |

## Étape 6 — Une connexion qu'on ne peut pas forcer

| Résultat attendu | Preuve |
| ---------------- | ------ |
| Après 5 échecs sur le même compte : `429` + `Retry-After` | [`etape-6/six-essais-puis-bon-mot-de-passe.txt`](etape-6/six-essais-puis-bon-mot-de-passe.txt) : essais 1 à 5 → `401`, essai 6 → `429`, `Retry-After: 900` |
| Pendant le blocage, même le bon mot de passe est refusé | Même fichier, essai 7 avec le bon mot de passe → `429` |
| Échecs notés dans les journaux, sans le mot de passe tenté | [`etape-6/journal-serveur-echecs.txt`](etape-6/journal-serveur-echecs.txt) : une ligne par échec (email masqué, adresse IP, numéro de l'échec), la ligne du blocage, puis `grep` sur le journal complet : 0 mot de passe tenté, 0 email en clair |
| En plus : blocage par adresse IP, et limite du TP 1 | [`etape-6/pulverisation-et-limite-ip.txt`](etape-6/pulverisation-et-limite-ip.txt) : 20 comptes essayés depuis une adresse, puis `429` ; la limite du TP 1 passe avant la vérification du jeton |

## Étape 7 — Des champs et des valeurs vérifiés

[`etape-7/quatre-requetes-champs-et-valeurs.txt`](etape-7/quatre-requetes-champs-et-valeurs.txt). Les champs et les
valeurs permis pour chaque route d'écriture sont dans `DECISIONS.md`, étape 7.

| Résultat attendu | Réponse |
| ---------------- | ------- |
| Modifier son profil en envoyant `"role": "admin"` : le rôle ne change pas | `200`, pas de rôle dans la réponse ; nouvelle connexion : le jeton dit toujours `"role":"CLIENT"`, et la route admin répond `403` |
| Créer une commande avec une quantité négative : `422` | `422`, `errors[0].field = items[0].quantity` |
| Créer une commande en envoyant son propre prix : le prix envoyé est ignoré | `201` : `price` 0,01 €, `name` « Cadeau » et `status` `DELIVERED` envoyés ; la commande vaut le prix de la carte (2 × 18,50 € = 37,00 €), s'appelle « 2x Bagel pastrami » et est `PENDING` |
| Un statut de commande qui n'existe pas : `422` | `422` sur `status` (`TELEPORTED`) |

En plus : un plat d'un autre restaurant donne `422` sur `items[0].dishId`, et un JSON illisible reste un `400`.

## Étape 8 — Une recherche sans injection

| Résultat attendu | Preuve |
| ---------------- | ------ |
| `?q=piz` renvoie les pizzerias | [`etape-8/deux-recherches.txt`](etape-8/deux-recherches.txt) : `Pizzeria Napoli`, `totalElements: 1` |
| `?q=' OR '1'='1` renvoie 0 résultat, pas toute la table | Même fichier : `totalElements: 0` (la table en compte 24, dernier appel) |
| Aucune requête n'est construite en collant du texte reçu | [`etape-8/ligne-de-code-et-requete-sql.txt`](etape-8/ligne-de-code-et-requete-sql.txt) : la ligne `findByNameContainingIgnoreCase`, la requête SQL réellement envoyée (`like upper(?)`, paramètre lié), et un `grep` sur tout `src/` : aucun `@Query`, `createNativeQuery`, `JdbcTemplate` ni `Statement` |

## Étape 9 — Aucun secret dans le code

[`etape-9/recherche-secrets-historique.txt`](etape-9/recherche-secrets-historique.txt) : recherche dans les 44 commits
de toutes les branches.

| Résultat attendu | Preuve |
| ---------------- | ------ |
| La clé de signature et le mot de passe de la base ne sont nulle part dans le code | La clé vient de `MIAMZY_JWT_SECRET` (ou `.env`). La clé de l'exécution : 0 occurrence dans l'historique, dans le dossier et dans le journal. La base SQLite n'a pas de mot de passe |
| Le fichier de secrets est ignoré par Git, un fichier d'exemple sans valeurs est fourni | `git check-ignore` : `.env` et `*.db` ignorés ; `.env.example` versionné |
| L'historique Git ne contient aucun secret | Deux trouvailles, expliquées dans le fichier : la clé de test de la branche de Malcom (jamais utilisée hors des tests, retirée), et le mot de passe de l'ancienne base MongoDB du TP 1, qui n'existe plus. Le reste : des exemples fictifs du cours |
| La clé de signature fait au moins 32 caractères aléatoires | `openssl rand -base64 32` (32 octets aléatoires) ; une clé trop courte arrête l'API au démarrage |

## Étape 10 — Un jeton partenaire en lecture seule

[`etape-10/trois-appels-jeton-partenaire.txt`](etape-10/trois-appels-jeton-partenaire.txt) : l'admin émet un jeton
pour NutriStats, limité aux commandes de Pizzeria Napoli (un client qui essaie reçoit `403`).

| Résultat attendu | Réponse |
| ---------------- | ------- |
| Émettre un jeton limité à la lecture des commandes d'un restaurant | `POST /admin/partners/tokens` → `200`, `scope: orders:read` ; le jeton décodé a le rôle `PARTNER` |
| Lire les commandes de ce restaurant | `200` |
| Créer ou payer une commande | `403` et `403` |
| Lire les commandes d'un autre restaurant | `403` |

En plus : toute autre route lui répond `403`. Retirer l'accès à un partenaire sans toucher aux autres : après
révocation, son jeton répond `401` alors que celui d'un 2e partenaire répond toujours `200`.

## Étape 11 — Les tests de sécurité

[`tests/tests-verts.txt`](tests/tests-verts.txt) : `./mvnw test` lance les 49 tests en une commande, ceux du TP 1
compris (15). Dont 12 attaques dans `SecurityAttackTests`, chacune vérifiant le refus et que rien n'a changé en base.
Le README explique comment lancer l'API, les tests, et créer les comptes de démo.

## Étape 12 — Bonus : l'écran d'autorisation

Pas fait.

## Le TP 1 passe toujours

- [`tp1-toujours-ok/toutes-les-routes-avec-jeton.txt`](tp1-toujours-ok/toutes-les-routes-avec-jeton.txt) :
  `scripts/all-routes-demo.sh` appelle toutes les routes du TP 1, chacune avec le jeton du rôle qui y a droit. Mêmes
  codes qu'au TP 1 (`201`, `200`, `204`, `409`). Seul changement : la commande se passe à partir de la carte du
  restaurant (étape 7), donc le script ajoute d'abord un plat (`201`) et lit la carte (`200`).
- [`tests/tests-verts.txt`](tests/tests-verts.txt) : les 15 tests du TP 1 (adaptés pour envoyer un jeton et
  commander à partir de la carte) et les 33 du bloc 2 sont verts.
- [`tests/sabotage-filtre-proprietaire.txt`](tests/sabotage-filtre-proprietaire.txt) : si on retire le filtre par
  propriétaire, trois tests deviennent rouges (Alice lit et paie la commande de Bob). Le code a été restauré ensuite.

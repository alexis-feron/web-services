# API de Miamzy — Groupe : Feron Alexis / Nouali Malcom

API de la startup de livraison de repas du cours. Java 27, Spring Boot 4.2, SQLite.

## Lancer l'API

Avec Docker (port 8080, base SQLite conservée dans le volume `miamzy-data`) :

```bash
docker compose up -d --build
```

Sans Docker, avec un JDK 27 (depuis le dossier `miamzy-api/`) :

```bash
./mvnw spring-boot:run
```

Au premier démarrage, si la base est vide, l'API la remplit avec des données de démo : 24 restaurants (chacun avec
sa carte de 5 plats), 40 consommateurs, 8 coursiers, 1 admin, 4 remises et 5 000 commandes. C'est ainsi que les comptes
de démo sont créés : pour repartir de zéro, supprimer `miamzy-api/miamzy.db` (ou `docker compose down -v`) et relancer.

> **Base du TP 1** : le bloc 2 a déplacé l'email et le mot de passe dans une table `users`. Une base créée avant doit
> être recréée : supprimer `miamzy-api/miamzy.db` (ou `docker compose down -v`), elle est regénérée au démarrage.

- Swagger UI : <http://localhost:8080/swagger-ui.html>
- Contrat OpenAPI : <http://localhost:8080/v3/api-docs.yaml> (copie versionnée dans `docs/openapi.yaml`)
- Toutes les routes sont sous `/api/v1`.

## Se connecter (bloc 2)

Toutes les routes demandent un jeton, sauf l'inscription (`POST /api/v1/consumers`), la connexion et la documentation.

```bash
curl -X POST http://localhost:8080/api/v1/tokens -H 'Content-Type: application/json' \
     -d '{"email":"admin@miamzy.fr","password":"miamzy-demo"}'
# puis, à chaque requête : -H 'Authorization: Bearer <accessToken>'  (dans Swagger : bouton « Authorize »)
```

Comptes de démo, tous avec le mot de passe `miamzy-demo` (données de démonstration seulement) :

| Rôle     | Email                                                  |
| -------- | ------------------------------------------------------ |
| ADMIN    | `admin@miamzy.fr`                                      |
| COURSIER | `livreur@miamzy.fr` (2 commandes en cours de livraison) |
| CLIENT   | `client1@example.com`, `client2@example.com`            |

Pour commander : lire la carte (`GET /api/v1/restaurants/{id}/dishes`), puis envoyer les plats et leurs quantités
(`{"items":[{"dishId":"…","quantity":2}]}`). Le nom et le prix de la commande sont calculés par le serveur.

## Secrets et configuration

Un seul secret : la clé de signature des jetons. Elle n'est jamais dans le dépôt. La base SQLite n'a pas de mot de
passe, mais le fichier `miamzy.db` n'est jamais commité non plus.

Les valeurs se donnent par variables d'environnement, ou dans `miamzy-api/.env` (ignoré par Git) : copier
`miamzy-api/.env.example` en `.env`, puis le remplir.

- `MIAMZY_JWT_SECRET` : clé de signature des jetons, 32 octets aléatoires encodés en Base64. En développement, chacun
  génère la sienne (`openssl rand -base64 32`) ; une clé partagée (serveur de démo) se transmet par le gestionnaire de
  mots de passe du groupe, jamais par le dépôt ni par un message. Une clé trop courte arrête l'API au démarrage.
  Absente : une clé aléatoire est tirée à chaque démarrage, et les jetons ne survivent pas à un redémarrage ;
- `MIAMZY_JWT_TTL` : durée de vie des jetons, `15m` par défaut et au maximum (ex. `10s` pour tester l'expiration) ;
- `MIAMZY_DEMO_PASSWORD` : mot de passe des comptes de démo créés au premier démarrage (`miamzy-demo` par défaut).

## Lancer les tests

Depuis le dossier `miamzy-api/` :

```bash
./mvnw test
```

Cette seule commande lance les 49 tests : les 15 du TP 1, 21 pour les étapes 1 à 6 du bloc 2 (`SecurityBloc2Test`),
12 attaques pour les étapes 7 à 11 (`SecurityAttackTests`) et 1 de démarrage. Les tests utilisent une base séparée
(`target/test-miamzy.db`), recréée à chaque lancement, sans données de démo : ils créent eux-mêmes leurs comptes et
leurs jetons.
Rapport HTML (après les tests) : `./mvnw surefire-report:report-only`, puis ouvrir `target/reports/surefire.html`.

## Scripts de démonstration

L'API étant lancée (depuis la racine du dépôt, avec Bash ou Git Bash) :

```bash
./scripts/all-routes-demo.sh http://localhost:8080   # appelle chaque route avec curl
./scripts/rate-limit-demo.sh http://localhost:8080   # 200 requêtes : nombre de 200 et de 429
./scripts/livreurs-demo.sh http://localhost:8080     # bonus : deux livreurs simulés + suivi en SSE
./scripts/bloc2-demo.sh http://localhost:8080        # bloc 2 : comptes, jetons, accès, force brute, champs,
                                                     # recherche, jeton partenaire (ou une étape : ... 7)
```

Les scripts se connectent avec les comptes de démo : ils supposent une base créée par les données de démo.

## Documentation

- Le journal de décisions est dans le fichier DECISIONS.md (bloc 2 à la suite : rôles, jetons, accès)
- Le journal de prompts (utilisation de l'IA) est dans le fichier PROMPTS.md
- Le contrat OpenAPI est dans `docs/openapi.yaml`
- Les réponses aux questions de l'étude de cas sont dans le fichier REPONSES.md (bloc 2 : REPONSES-BLOC2.md)
- Les preuves de validation des étapes sont dans le dossier preuves/ (`preuves/bloc-1/README.md`, `preuves/bloc-2/README.md`)

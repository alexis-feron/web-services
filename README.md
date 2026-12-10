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

Au premier démarrage, si la base est vide, l'API la remplit avec des données de démo :
24 restaurants, 40 consommateurs, 8 coursiers, 4 remises et 5 000 commandes.

- Swagger UI : <http://localhost:8080/swagger-ui.html>
- Contrat OpenAPI : <http://localhost:8080/v3/api-docs.yaml> (copie versionnée dans `docs/openapi.yaml`)
- Toutes les routes sont sous `/api/v1`.

## Lancer les tests

Depuis le dossier `miamzy-api/` :

```bash
./mvnw test
```

Les tests utilisent une base séparée (`target/test-miamzy.db`), recréée à chaque lancement, sans données de démo.
Rapport HTML (après les tests) : `./mvnw surefire-report:report-only`, puis ouvrir `target/reports/surefire.html`.

## Scripts de démonstration

L'API étant lancée (depuis la racine du dépôt, avec Bash ou Git Bash) :

```bash
./scripts/all-routes-demo.sh http://localhost:8080   # appelle chaque route avec curl
./scripts/rate-limit-demo.sh http://localhost:8080   # 200 requêtes : nombre de 200 et de 429
./scripts/livreurs-demo.sh http://localhost:8080     # bonus : deux livreurs simulés + suivi en SSE
```

## Documentation

- Le journal de décisions est dans le fichier DECISIONS.md
- Le journal de prompts (utilisation de l'IA) est dans le fichier PROMPTS.md
- Le contrat OpenAPI est dans `docs/openapi.yaml`
- Les réponses aux questions de l'étude de cas sont dans le fichier REPONSES.md
- Les preuves de validation des étapes sont dans le dossier preuves/ (voir `preuves/README.md`)

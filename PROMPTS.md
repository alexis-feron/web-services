# Journal de prompts — Groupe : Feron Alexis / Nouali Malcom

IA utilisée : Claude (Claude Code), directement sur le dépôt du projet.

Ce qu'on a gardé pour nous : le choix du langage, du framework et de la base, le modèle de données (entités et DTO),
et toutes les décisions du journal (l'IA nous les posait sous forme de questions avant de coder).
On a utilisé l'IA pour trois choses : écrire les routes à partir de notre modèle, produire les preuves, et vérifier
le respect du sujet.

## Étapes 0 à 7 — Écrire les routes à partir de nos DTO et entités

**Ce qu'on a demandé à l'IA :**

> Voici le dépôt, nous avons déjà écrit nous-mêmes les entités JPA (`model/entity`) et les DTO
> (`model/dto`) : ne les renomme pas et ne change pas leur rôle.
> À partir de ce modèle, écris les controllers, services et repositories des ressources demandées, sous `/api/v1`,
> sans verbe dans les URL.
>
> - Ne fais que les routes utiles à l'appli mobile et au back-office, pas un CRUD automatique.
> - Une création renvoie `201` avec un header `Location`.
> - Toutes les erreurs ont la même forme, et un JSON illisible ne doit jamais donner un `500`.
> - Le contrat OpenAPI est généré depuis le code : documente chaque route, ses erreurs et les unités (prix, dates).
> - Avant de coder, vérifie que la structure du projet est saine et signale-nous ce qui ne va pas.
> - Pour chaque choix qui n'est pas dans le sujet, pose-nous la question avec 2 ou 3 options. Une fois qu'on a
>   répondu, ajoute la ligne dans `DECISIONS.md` (décidé / pourquoi / écarté).
> - À la fin, lance l'API et appelle chaque route, y compris les cas d'erreur, pour qu'on puisse tester dans Swagger.

**Ce qu'elle a bien fait :**

- Elle a repéré un bug de structure bloquant avant d'écrire une ligne : la classe `main` était dans
  `com.miamzy.miamzy_api`, donc Spring ne voyait ni nos entités ni les futurs controllers.
- Elle a respecté notre modèle et posé les questions de décision avant de coder : contrat écrit ou généré, périmètre
  des routes, champs du profil, unité des montants.
- Elle a lancé l'API et vérifié chaque route, cas d'erreur compris, avant de rendre la main.

**Ce qu'on a dû corriger, et pourquoi :**

- Elle proposait un `openapi.yaml` écrit à la main : on a choisi un contrat généré (springdoc), qui ne peut pas
  diverger du code.
- Elle proposait les montants en centimes : on a gardé les euros décimaux de nos entités, plus lisibles pour l'appli.
- Elle proposait des routes en lecture seule : on voulait un CRUD, mais seulement là où il a du sens pour l'appli
  (pas de liste de tous les utilisateurs sans authentification).
- Notre `ConsumerDTO` contenait l'email et le téléphone : on a accepté de le réduire, sinon l'étape 5 n'était pas
  respectée.

## Étapes 0 à 9 — Faire les preuves du projet

**Ce qu'on a demandé à l'IA :**

> Pour chaque étape du sujet, produis la preuve demandée dans la rubrique « Comment vous le prouvez », rangée dans
> `preuves/etape-N/`.
>
> - Les captures viennent de vrais appels sur l'API lancée (Swagger, curl). On doit voir la requête, le code HTTP et
>   la réponse.
> - Pour la base, copie la sortie exacte de `sqlite3` (colonnes, contenu de la table des paiements).
> - Pour les requêtes SQL, copie celles du log Hibernate, avec les valeurs réellement envoyées.
> - N'écris rien que tu n'as pas observé : si une preuve contredit ce qu'on attend, dis-le au lieu de l'arranger.
> - Si une fonctionnalité manque pour prouver une étape, dis-le et demande-nous si tu dois la coder.
> - Écris `preuves/README.md`, qui relie chaque attendu du sujet à sa preuve, et versionne les scripts de
>   démonstration (boucle de 200 requêtes, toutes les routes en curl) pour qu'on puisse les rejouer.

**Ce qu'elle a bien fait :**

- Elle a dit ce qui manquait (données de test, paiement idempotent, limite de débit, tests) et demandé quoi coder.
- Elle a vérifié ses affirmations dans les logs avant de les écrire. Par exemple, elle a montré que la base reçoit
  `LIMIT 100` pour une demande de 100 000 éléments, et qu'aucune requête refusée par la limite de débit ne touche la base.
- Pour l'étape 8, elle a fait le sabotage volontaire (test rouge), puis restauré le code et relancé les tests.

**Ce qu'on a dû corriger, et pourquoi :**

- Des accents passés en argument de curl sous Git Bash étaient mal encodés : l'API les refusait en `400`, à juste
  titre. Les données ont été renvoyées depuis des fichiers UTF-8.
- Swagger pré-remplissait le header `Idempotency-Key` avec la valeur d'exemple du contrat : tout le monde aurait
  réutilisé la même clé. On a retiré l'exemple.
- On avait demandé que la clé d'idempotence expire au bout de 24 h. Ça n'a pas été codé : c'est inutile, car une
  commande déjà payée renvoie de toute façon `409`.

## Toutes les étapes — Vérifier le respect du sujet

**Ce qu'on a demandé à l'IA :**

> Relis le sujet étape par étape et compare-le au dépôt : code, contrat, `DECISIONS.md`, preuves.
>
> - Pour chaque « Résultat attendu » et chaque « Comment vous le prouvez », dis si c'est respecté, en citant le
>   fichier ou la preuve.
> - Liste les écarts avant de corriger quoi que ce soit, puis corrige-les sans casser ce qui marche déjà (ni route
>   renommée sans raison, ni champ supprimé).
> - Relance les tests et refais les preuves touchées par les corrections.
> - Fais aussi le bonus (étape 9), avec la position du livreur diffusée en Server-Sent Events.
> - Termine par la liste de ce qui n'est toujours pas respecté et pourquoi.

**Ce qu'elle a bien fait :**

- Elle a fait un audit étape par étape avant de toucher au code. Écarts trouvés : verbe dans l'URL du paiement
  (`/pay`), profil coursier qui renvoyait email et téléphone, `operationId` en double dans le contrat, pas de vrai
  code promo, lignes vides dans le journal, routes sans preuve, journal de prompts absent.
- Le code promo a été ajouté sans casser la v1 : seulement des champs optionnels, aucun renommé ni supprimé.
- Le bonus est fait : position du livreur en `PUT`, diffusion en Server-Sent Events, limite par livreur plutôt que par
  adresse IP, démonstration avec deux livreurs simulés.
- Elle a signalé ce qu'elle ne pouvait pas rattraper : le contrat devait être dans Git avant le code, ce qui dépend de
  l'historique des commits.

**Ce qu'on a dû corriger, et pourquoi :**

- On avait choisi de garder `POST /orders/{id}/pay` : l'audit a rappelé que le sujet interdit les verbes dans les
  URL. La route est devenue `POST /orders/{id}/payments`.
- Le profil coursier renvoyait l'email et le téléphone du livreur, alors que sa documentation disait l'inverse : le
  code a été aligné sur le contrat.

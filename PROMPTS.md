# Journal de prompts — Groupe : Feron Alexis / Nouali Malcom

IA utilisée : Claude (Claude Code), directement sur le dépôt du projet.

Ce qu'on a gardé pour nous : le choix du langage, du framework et de la base, le modèle de données (entités et DTO),
et toutes les décisions du journal (l'IA nous les posait sous forme de questions avant de coder).
On a utilisé l'IA pour trois choses : écrire les routes à partir de notre modèle, produire les preuves, et vérifier
le respect du sujet. Au bloc 2, même démarche, en plusieurs fois : d'abord un bilan des routes existantes face au
sujet, puis la mise en place étape par étape (après validation de nos décisions), et enfin les preuves.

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

## Bloc 2, étapes 1 à 6 — Faire le bilan des routes existantes

**Ce qu'on a demandé à l'IA :**

> Le TP 1 est terminé et ses 15 tests sont verts. Avant d'écrire quoi que ce soit pour le bloc 2, on veut un bilan.
> Voici le sujet des étapes 1 à 6 (comptes et rôles, connexion par jeton, jeton non modifiable, chacun ses commandes,
> routes réservées, connexion non forçable).
>
> - Liste toutes les routes présentes dans le code (pas seulement celles du contrat). Pour chacune, dis qui devrait
>   pouvoir l'appeler (client, livreur, admin, personne), si elle filtre par propriétaire, et si elle laisse fuir une
>   donnée qu'elle ne devrait pas.
> - Repère ce qui, dans le modèle actuel, empêche de respecter le sujet (où sont les mots de passe, d'où vient
>   l'identité du client, etc.).
> - Présente le résultat sous forme de tableau route par route, puis la liste de ce qu'il faut modifier.
> - Contrainte : les tests du TP 1 doivent rester fonctionnels. Pour chaque modification, dis quels tests elle touche
>   et comment les adapter sans changer ce qu'ils vérifient.
> - Ne modifie aucun fichier pour l'instant. Pose-nous les questions « À décider » de chaque étape, avec 2 ou 3
>   options : on tranche, puis tu les écris dans `DECISIONS.md`.

**Ce qu'elle a bien fait :**

- Elle a relevé que `Consumer` et `Coursier` portaient chacun email et mot de passe, et proposé une table `users`
  unique, avec des profils qui partagent l'identifiant du compte : le filtre par propriétaire se fait alors sans
  jointure.
- Elle a montré que l'identité du client venait du corps de la requête (`consumerId`) : n'importe qui pouvait
  commander au nom d'un autre.
- Elle a trouvé deux failles du TP 1 que le sujet ne citait pas : n'importe qui pouvait suivre la position de
  n'importe quel livreur, et la limite par livreur comptait avec l'identifiant de l'URL, donc on pouvait vider le seau
  d'un autre livreur.
- Pour chaque test du TP 1, elle a indiqué ce qui changerait (un jeton à envoyer), sans toucher aux vérifications.

**Ce qu'on a décidé après le bilan :**

- Le tableau rôles / droits a été écrit avant le code, puis recopié tel quel dans la configuration.
- L'inscription (`POST /consumers`) reste publique, sinon personne ne peut créer de compte. `consumerId` est gardé
  dans le corps pour ne pas casser la v1, mais déprécié : s'il désigne un autre client, `403`.
- La commande ou le profil d'un autre répond `404`, comme une ressource qui n'existe pas, plutôt que `403`.

## Bloc 2, étapes 1 à 6 — Mettre en place, une étape à la fois

**Ce qu'on a demandé à l'IA :**

> Nos décisions sont dans `DECISIONS.md`. Mets en place l'étape N, et seulement elle ; on passe à la suivante une
> fois qu'on a relu.
>
> - Utilise les briques standard (Spring Security, BCrypt, vérification de JWT par une bibliothèque) plutôt que du code
>   de sécurité écrit à la main.
> - Refus par défaut : une route sans règle doit être fermée, et toute la politique d'accès doit se relire en un seul
>   endroit.
> - L'identité vient uniquement du jeton vérifié, jamais du corps ni de l'URL. Le filtre par propriétaire est dans la
>   requête SQL.
> - Aucun secret dans le dépôt, aucun mot de passe dans une réponse ni dans les journaux.
> - Ajoute au moins un test MockMvc par « Résultat attendu », puis relance toute la suite : les tests du TP 1
>   doivent rester verts à chaque étape. Si une route du TP 1 change de comportement, dis-le et justifie-le.

**Ce qu'elle a bien fait :**

- Toute la politique d'accès est dans une seule classe, avec refus par défaut. Un test appelle toutes les routes
  déclarées sans jeton (et pas une liste écrite à la main), ce qui garantit qu'une future route ne sera pas oubliée.
- Les deux failles trouvées pendant le bilan (position du livreur, limite par livreur) sont corrigées.
- La suite complète a été relancée après chaque étape : les 15 tests du TP 1 sont restés verts, adaptés seulement
  pour envoyer un jeton.

**Ce qu'on a dû corriger, et pourquoi :**

- Le refus par défaut a fermé aussi `/v3/api-docs.yaml` (la régénération de `docs/openapi.yaml` a renvoyé un `401`).
  La route a été rendue publique, et un test vérifie maintenant que la documentation reste accessible.
- Swagger UI effaçait `<jeton>` dans les descriptions (il le prenait pour une balise HTML) : le texte est passé entre
  backticks.

## Bloc 2, étapes 1 à 6 — Produire les preuves

**Ce qu'on a demandé à l'IA :**

> Pour chaque étape de 1 à 6, produis la preuve de la rubrique « Comment vous le prouvez », rangée dans
> `preuves/bloc-2/etape-N/`.
>
> - De vrais appels sur l'API lancée avec une base de démo neuve : on doit voir la requête, le code HTTP, les en-têtes
>   utiles et le corps. Pour la base, la sortie exacte de `sqlite3` ; pour l'étape 6, le journal du serveur.
> - Les étapes 3 et 6 doivent pouvoir se rejouer avec un script versionné (jetons falsifiés, essais de mot de passe).
> - Rejoue aussi les scripts du TP 1 avec jeton, et vérifie qu'ils donnent les mêmes codes qu'avant.
> - Montre que les tests attrapent une vraie régression.
> - N'écris rien que tu n'as pas observé. Si une preuve montre un problème, même hors du sujet, dis-le et corrige-le
>   au lieu de l'arranger.
> - Termine par `preuves/bloc-2/README.md`, qui relie chaque résultat attendu à sa preuve.

**Ce qu'elle a bien fait :**

- Pour l'étape 6, elle a cherché les mots de passe tentés dans le journal complet avec `grep`, au lieu de seulement
  relire le code de journalisation.
- Elle a fait un sabotage volontaire : en retirant le filtre par propriétaire, deux tests deviennent rouges. Le code a
  été restauré, puis la suite relancée (preuve dans `preuves/bloc-2/tests/`).
- Les scripts du TP 1, rejoués avec jeton, donnent les mêmes codes qu'avant (`201`, `200`, `204`, `409`).

**Ce qu'on a dû corriger, et pourquoi :**

- La première capture de la table `users` montrait la même empreinte pour les quatre comptes de démo : les données de
  démo hachaient le mot de passe une seule fois et réutilisaient le résultat. Sel unique, donc mot de passe commun
  visible. Chaque compte a maintenant sa propre empreinte (calculées en parallèle pour garder un démarrage rapide).
- Le message de démarrage des données de démo contenait le mot de passe de démo en clair. Il a été retiré : l'étape 6
  interdit les mots de passe dans les journaux, même celui-là.
- Dans le script de l'étape 3, les jetons falsifiés recevaient un `400` de Tomcat au lieu d'un `401` : sous Windows,
  Python termine ses lignes par `\r\n`, et le `\r` partait dans l'en-tête HTTP. C'était le script de preuve qui était
  faux, pas l'API (les tests donnaient bien `401`) : le `\r` est maintenant retiré avant l'envoi.
- Ce qui n'a pas été corrigé, et pourquoi : au tout premier démarrage, une requête envoyée pendant la création des
  données de démo peut recevoir un `500` (`SQLITE_BUSY`, un seul écrivain à la fois). Ça existait déjà au TP 1, ça
  n'arrive qu'une fois, et il suffit d'attendre la ligne « Données de démo » dans le journal.

## Bloc 2, étapes 7 à 11 — Faire le bilan, puis compléter

**Ce qu'on a demandé à l'IA :**

> Même démarche que pour les étapes 1 à 6, sur le code fusionné. Voici le sujet des étapes 7 à 12.
>
> - Pour chaque « Résultat attendu », vérifie s'il est vraiment tenu. Un test qui passe pour une autre raison que
>   celle annoncée ne compte pas.
> - Liste les écarts avant de coder, puis complète ce qui manque, sans casser les tests existants.
> - Réponds aux « À décider » de chaque étape dans `DECISIONS.md` (décidé / pourquoi / écarté).
> - Pour l'étape 9, cherche les secrets dans tout l'historique Git, pas seulement dans le code actuel, et dis-nous ce
>   que tu trouves, même si c'est gênant.

**Ce qu'elle a bien fait :**

- Elle a repéré que l'étape 7 n'était pas faite alors que son test passait : « quantité négative → 422 » échouait en
  réalité parce que des champs obligatoires manquaient, et le client envoyait toujours lui-même le prix de sa
  commande. Une carte par restaurant a été ajoutée : le serveur calcule le prix, le client n'envoie que des plats et
  des quantités.
- La recherche dans l'historique a trouvé un vrai mot de passe (l'ancienne base MongoDB du TP 1) que personne n'avait en
  tête, en plus d'une clé de test écrite en clair.

**Ce qu'on a dû corriger, et pourquoi :**

- Les annotations Swagger annonçaient encore `400` pour les valeurs invalides, alors que l'API répond `422` : le
  contrat publié aurait menti. Elles ont été réécrites, puis `docs/openapi.yaml` régénéré.
- En remplissant `.env.example`, on avait mis `MIAMZY_JWT_TTL=900`. Sans unité, Spring lit des millisecondes : des
  jetons de 0,9 s, et le contrôle au démarrage ne refusait que zéro. Il refuse maintenant tout ce qui est sous 1 s,
  avec un message qui explique l'unité, et un test le vérifie.
- `.env.example` n'a pas pu être modifié par l'IA (nos réglages lui interdisent les fichiers `.env*`) : on l'a
  rempli à la main.

## Bloc 2, étapes 7 à 11 — Produire les preuves

**Ce qu'on a demandé à l'IA :**

> Produis les preuves des étapes 7 à 11 dans `preuves/bloc-2/etape-N/`, comme pour les étapes 1 à 6 : de vrais appels
> sur une base de démo neuve, rejouables avec `scripts/bloc2-demo.sh`.
>
> - Étape 7 : les quatre requêtes et leurs réponses. Étape 8 : les deux recherches, la ligne de code qui construit la
>   requête, et la requête SQL réellement envoyée. Étape 9 : la recherche des secrets dans tout l'historique.
>   Étape 10 : les trois appels avec le jeton partenaire. Étape 11 : la sortie de la commande de test.
> - La carte des restaurants a changé la création de commande : rejoue toutes les preuves des étapes 1 à 6 et du TP 1,
>   et compare leurs codes HTTP avec ceux d'avant.
> - Refais le sabotage du filtre par propriétaire sur le code actuel.
> - Mets à jour `preuves/bloc-2/README.md`.

**Ce qu'elle a bien fait :**

- Elle a comparé les codes HTTP de toutes les anciennes preuves avant et après : seules différences, les deux nouveaux
  appels de la carte.
- Le sabotage refait sur le code actuel rend trois tests rouges, dont un test d'attaque de l'étape 11.
- Pour l'étape 9, elle a aussi vérifié qu'une clé trop courte arrête l'API, et que la clé réellement utilisée
  n'apparaît ni dans le dépôt ni dans les journaux.

**Ce qu'on a dû corriger, et pourquoi :**

- Le premier extrait SQL de la preuve de l'étape 8 prenait aussi trois requêtes sans rapport avec la recherche : la
  commande `grep` a été resserrée sur la seule requête de recherche.
- Dans la sortie des tests, un test à paramètre s'affichait avec son nom de méthode au lieu de sa description : le
  script de mise en forme a été corrigé.

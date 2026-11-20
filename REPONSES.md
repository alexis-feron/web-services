# Études de cas — Groupe : Feron Alexis / Nouali Malcom

---

## Cas 1 — Les routes de l'intranet

```http
GET /getStudents
POST /student/delete?id=4
GET /Notes_list
POST /updateNote
GET /getStudentNotes?student=4&delete=true

```

| Où est le problème ?                                                                                                                    | Quel dégât ? (prix, sécurité, scalabilité)                                                                                                                                                | Quel principe du cours ?                          |
| --------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------- |
| Les URL contiennent des verbes (`get`, `delete`, `update`), le nommage est incohérent et une action est passée en paramètre de requête. | **Sécurité & maintenabilité :** un simple `GET` peut supprimer les notes d'un élève. Aucune route ne se devine : chaque nouveau développeur doit lire tout le code pour comprendre l'API. | Des noms dans l'URL. L'action dans le verbe HTTP. |

**4. Réécrivez les cinq routes proprement, avec leur méthode HTTP.**

```http
GET /students
DELETE /students/4
GET /notes
PATCH /notes/{id}
DELETE /students/4/notes

```

**5. La dernière ligne cache un danger particulier. Lequel ?**

Un `GET` est censé ne rien modifier ni supprimer, car plusieurs mécanismes déclenchent des requêtes `GET` automatiquement sans qu'un humain clique (préchargement des navigateurs, robots d'indexation, aperçus de liens). Cela expose les données à des suppressions accidentelles ou à des failles de sécurité (CSRF).

---

## Cas 2 — La place F7

```http
POST /v1/bookings
{ "movieId": 12, "seat": "F7" }

HTTP/1.1 200 OK
Content-Type: application/json

{ "ok": false, "error": "E42" }

```

| Où est le problème ?                                                                           | Quel dégât ? (prix, sécurité, scalabilité)                                                                | Quel principe du cours ?                               |
| ---------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------- | ------------------------------------------------------ |
| L'API répond `200 OK` alors que la réservation a échoué, avec un code d'erreur opaque (`E42`). | **Fiabilité :** le front, qui ne regarde que le statut HTTP, pourrait afficher « Réservation confirmée ». | Le code HTTP dit la vérité. Le message dit quoi faire. |

**4. Réécrivez la réponse complète : le code de statut, l'en-tête, le corps.**

```http
HTTP/1.1 409 Conflict
Content-Type: application/problem+json

{
  "type": "https://api.cinema.example/errors/seat-already-booked",
  "title": "Place déjà réservée",
  "status": 409,
  "detail": "La place F7 vient d'être réservée pour cette séance. Choisissez une autre place."
}

```

> **Note :** En cas de succès, la réponse doit être `201 Created`, et non `200 OK`.

**5. Que voulait dire E42 ? Qui est censé le savoir ?**

Sûrement « place déjà réservée ». Mais c'est justement le problème : seul le développeur du back-end connaît la signification de ce code interne. L'information doit se trouver dans la réponse elle-même grâce à un code de statut explicite et un message lisible.

---

## Cas 3 — La page d'accueil met 9 secondes

```javascript
app.get("/v1/products", async (req, res) => {
  const products = await db.query("SELECT * FROM products");
  res.json(products);
});
```

| Où est le problème ?                                                                                 | Quel dégât ? (prix, sécurité, scalabilité)                                                                                                                                                                                                | Quel principe du cours ?     |
| ---------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------- |
| La route renvoie tous les produits (et toutes leurs colonnes) alors que la page n'en affiche que 12. | **Prix & scalabilité :** 80 000 produits envoyés pour en afficher 12 — plus de 99,98 % de la réponse est inutile. 9 s de chargement, bande passante payée à chaque visite et temps de réponse qui se dégrade avec la taille du catalogue. | Jamais de liste sans limite. |

**4. À quoi doit ressembler la requête du front, et la réponse de l'API ? Écrivez les deux.**

```http
GET /v1/products?limit=2

```

```json
[
  { "id": 1, "name": "Clavier", "price": 49.99 },
  { "id": 2, "name": "Souris", "price": 24.99 }
]
```

**5. Le front demande 500 000 produits d'un coup. Que fait votre API ?**

L'API applique un plafond maximal. Soit elle ramène `limit` à `100` et l'indique dans la réponse (`"limit": 100`), soit elle refuse la requête avec un code `400 Bad Request` et un message clair. Dans les deux cas, la requête de 500 000 lignes n'est jamais exécutée en base.

---

## Cas 4 — Trois dons de 20 €

```javascript
app.post("/v1/donations", async (req, res) => {
  const don = await db.donations.insert({
    cagnotteId: req.body.cagnotteId,
    montant: req.body.montant,
  });
  await banque.debiter(req.user.carte, req.body.montant);
  res.status(201).json(don);
});
```

| Où est le problème ?                                                                                                        | Quel dégât ? (prix, sécurité, scalabilité)                                                                                                               | Quel principe du cours ?                            |
| --------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------- |
| Absence de clé d'idempotence : l'API ne détecte pas que trois requêtes successives correspondent à la même demande rejouée. | **Prix & confiance :** Léa est débitée de 60 € au lieu de 20 €. Remboursements, frais de contestation bancaire, appels au support et perte de confiance. | Rejouer une requête ne doit jamais rejouer l'effet. |

**4. Décrivez la solution étape par étape : que fait l'appli, que fait le serveur au premier envoi, que fait-il au deuxième ?**

1. **Ce que fait l'application :** elle génère un identifiant unique avant le premier envoi et le transmet dans l'en-tête `Idempotency-Key`. À chaque nouvelle tentative automatique, elle renvoie exactement la même clé.
2. **Ce que fait le serveur au premier envoi :** il ne connaît pas encore la clé. Il l'enregistre (avec contrainte d'unicité en base), traite le don, stocke la réponse associée à la clé, puis renvoie `201 Created`.
3. **Ce que fait le serveur au deuxième envoi :** il reconnaît la clé. Il ne refait ni l'insertion ni le débit et renvoie la même réponse que la première fois (`201 Created` avec le même don). Si le premier traitement est encore en cours, il répond `409 Conflict`.

**5. Regardez l'ordre des deux opérations dans le code. Que se passe-t-il si le débit échoue ?**

Si `banque.debiter` échoue, l'exception interrompt la fonction : `res.status(201)` n'est jamais atteint et le client reçoit une erreur `500` (ou la requête reste bloquée). Pourtant, le don a déjà été enregistré en base alors que personne n'a payé : la cagnotte affiche 20 € fictifs.

- **Correction :** enregistrer d'abord le don avec `status: "pending"`, exécuter le débit bancaire, puis passer le statut à `"paid"` (ou à `"failed"` en cas d'échec). Il faut également valider que `montant` est strictement positif (rien n'empêche actuellement d'envoyer `-20`).

---

## Cas 5 — La fiche du conducteur

```http
GET /v1/drivers/12

HTTP/1.1 200 OK

{
  "id": 12,
  "firstName": "Samir",
  "rating": 4.8,
  "phone": "06 44 21 08 77",
  "homeAddress": "8 allée des Tilleuls, Nantes",
  "iban": "FR76 3000 4000 0312 3456 7890 143",
  "passwordHash": "$2b$10$Kq1...",
  "licenseNumber": "14AB12345"
}

```

| Où est le problème ?                                                                   | Quel dégât ? (prix, sécurité, scalabilité)                                                                                                                                         | Quel principe du cours ?                     |
| -------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------- |
| L'API renvoie 8 champs pour n'en afficher que 2, dont des données hautement sensibles. | **Sécurité :** les `id` sont séquentiels ; un script parcourant `/v1/drivers/1..N` récupère tous les numéros de téléphone, adresses postales, IBAN et empreintes de mots de passe. | L'API ne renvoie que ce que l'écran affiche. |

**4. Classez les 8 champs en trois colonnes : visible par tous, réservé au conducteur lui-même, ne sort jamais de l'API.**

| Visible par tous            | Réservé au conducteur lui-même                                             | Ne sort jamais de l'API |
| --------------------------- | -------------------------------------------------------------------------- | ----------------------- |
| `id`, `firstName`, `rating` | `phone`, `homeAddress`, `iban` (masqué : `FR76 **** 143`), `licenseNumber` | `passwordHash`          |

Le conducteur a besoin de consulter et modifier son IBAN pour être payé, et son numéro de permis fait partie de son profil. Seul le hash du mot de passe n'a aucune raison de quitter le serveur.

**5. « Ce n'est pas grave, le front ne les affiche pas. » Que répondez-vous ?**

Le front-end n'est pas une barrière de sécurité. N'importe qui peut ouvrir l'onglet _Réseau_ des outils développeur ou interroger l'API directement avec `curl` : une donnée transmise au navigateur a déjà fuité, qu'elle soit affichée ou non. C'est également contraire au principe de minimisation des données du RGPD (article 5), exposant l'entreprise à une amende pouvant atteindre 20 millions d'euros ou 4 % de son chiffre d'affaires annuel mondial.

---

## Cas 6 — La facture de mars

```javascript
app.get("/v1/forecast", async (req, res) => {
  const meteo = await fournisseur.previsions(req.query.ville); // 0,002 € par appel
  res.json(meteo);
});
```

| Où est le problème ?                                                                                                                                                                          | Quel dégât ? (prix, sécurité, scalabilité)         | Quel(s) principe(s) du cours ?               |
| --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------- | -------------------------------------------- |
| L'API est sollicitée toutes les secondes par chaque visiteur sans limite ni cache. Un appel à un instant donné renvoie pourtant le même résultat pour tous, mais reste facturé à chaque fois. | **Prix :** explosion de la facture du fournisseur. | Rate limiting, mise en cache et idempotence. |

**4. Que mettez-vous en place ? Précisez : qui est compté, quelle limite, et ce que l'API répond quand elle est dépassée.**

On met en place une limite d'appels par adresse IP (ou clé d'API) et on met en cache les résultats par ville/région. Lorsque le plafond est dépassé, l'API renvoie un code HTTP `429 Too Many Requests`.

**5. Vous limitez par adresse IP. Une école de 800 étudiants sort sur Internet avec une seule adresse. Que se passe-t-il ?**

Si l'on applique un _rate-limit_ strict par adresse IP, l'école de 800 étudiants partageant une même IP publique (NAT) épuisera immédiatement le quota : seul le premier étudiant obtient une réponse tandis que les 799 autres reçoivent une erreur `429 Too Many Requests`.

**6. La météo de Lyon change-t-elle toutes les secondes ? Qu'est-ce que ça vous suggère en plus ?**

La météo de Lyon ne change pas toutes les secondes. Cela suggère de mettre en place un **cache serveur** (et des en-têtes `Cache-Control`) afin de stocker les prévisions météorologiques pendant une durée donnée (par exemple 15 minutes) et servir tous les utilisateurs sans rappeler le fournisseur payant.

---

## Cas 7 — La mise à jour du 3 mars

**Version 1 — mise à jour du 3 mars**

- Ajout du champ `currency` dans la réponse de `GET /v1/accounts/{id}` $\rightarrow$ Non cassant
- Le champ `balance` s'appelle maintenant `availableBalance` $\rightarrow$ Cassant
- Suppression du champ `iban` (peu utilisé) $\rightarrow$ Cassant
- Nouveau paramètre obligatoire `reason` sur `POST /v1/transfers` $\rightarrow$ Cassant
- Ajout de la route `GET /v1/accounts/{id}/cards` $\rightarrow$ Non cassant

| Quel dégât ? (prix, sécurité, scalabilité)                                                 | Quel principe du cours ? |
| ------------------------------------------------------------------------------------------ | ------------------------ |
| **Sécurité & disponibilité :** rupture des applications clientes existantes en production. | Versioning               |

**4. Réécrivez le plan de mise à jour : qu'est-ce qui peut partir dans la version 1, qu'est-ce qui demande une version 2, et que devient la version 1 ?**

**Version 1 (évolutions rétrocompatibles — déployable le 3 mars)**
Ces changements n'altèrent pas les contrats existants ; les clients actuels continuent de fonctionner sans modifier une ligne de code :

- **Ajout du champ `currency` dans `GET /v1/accounts/{id}` :** ajouter une propriété dans un objet JSON est non bloquant (les clients ignorent les champs qu'ils ne lisent pas).
- **Ajout de la route `GET /v1/accounts/{id}/cards` :** créer un nouvel endpoint n'a aucun impact sur les routes existantes.
- **Ajout de `availableBalance` en parallèle de `balance` dans `GET /v1/accounts/{id}**` _(voir question 5)_.
- **Marquage de `iban` comme déprécié (`deprecated: true` dans l'OpenAPI) :** on annonce sa future suppression dans la documentation sans le retirer immédiatement.

**Version 2 (changements majeurs / _breaking changes_ — `/v2/...`)**
Ces modifications cassent le contrat d'interface et doivent être isolées sous un nouveau préfixe d'URL (`/v2/accounts/{id}`, `/v2/transfers`) :

- **Suppression définitive de `balance**`(seul`availableBalance` subsiste).
- **Suppression du champ `iban` :** même « peu utilisé », s'il reste un seul client qui l'affiche ou le stocke, sa disparition provoque un bug en production.
- **Paramètre `reason` obligatoire sur `POST /v2/transfers` :** rendre obligatoire un champ qui ne l'était pas ferait échouer toutes les requêtes des clients `v1` avec une erreur `400 Bad Request` _(en `v1`, on peut toutefois l'accepter comme paramètre optionnel avec une valeur par défaut)_.

**5. Comment obtenir le même résultat métier pour la ligne 2 sans rien casser ?**

On ajoute `availableBalance` en parallèle de `balance` dans `GET /v1/accounts/{id}` (pattern _Expand & Contract_) pour que les clients existants continuent de fonctionner. Les équipes clientes peuvent ainsi migrer vers la nouvelle propriété à leur rythme, sans être bloquées par un changement brutal de contrat, avant la suppression de `balance` en `v2`.

---

## Cas 8 — La conversation

```text
Sarah (front)  10:02   Tu renvoies quoi pour une commande ? J'ai besoin du prix et de la date
Tom (back)     10:15   {price, date} en gros
Sarah (front)  10:16   ok je pars là-dessus
        ... trois semaines plus tard ...
Sarah (front)  16:40   pourquoi j'ai "amount_cents": 2490 et "created": 1795000000 ???
Tom (back)     16:52   bah c'est le prix et la date
Sarah (front)  16:53   moi j'affiche "2490 €" et "Invalid Date" sur tous les écrans
Tom (back)     17:05   ah. et le champ s'appelle amount_cents depuis lundi, j'avais prévenu Karim

```

| Où est le problème ?                                                                                                                               | Quel dégât ? (prix, sécurité, scalabilité)                                                                                  | Quel principe du cours ?               |
| -------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------- | -------------------------------------- |
| Les équipes front et back s'appuient sur un échange informel (« en gros ») sans documentation partagée ni notification officielle des changements. | **Scalabilité & vélocité :** perte de temps considérable (trois semaines de décalage) et bugs visibles sur tous les écrans. | Contrat d'API (_API-First_ / OpenAPI). |

**4. Qu'aurait-il fallu produire le premier jour, avant d'écrire une ligne de code ? Décrivez ce document et ce qu'il contient pour cette route.**

Il aurait fallu rédiger un **contrat d'API** (au format **OpenAPI**) versionné dès le jour 1, afin que les deux équipes puissent travailler de manière indépendante (génération de _mocks_ et de types) et encadrer toute évolution.

```yaml
openapi: 3.1.0
info:
  title: API Commandes
  version: 1.0.0

paths:
  /orders/{orderId}:
    get:
      summary: Récupérer les détails d'une commande
      parameters:
        - name: orderId
          in: path
          required: true
          schema:
            type: string
            example: "ord_98765"
      responses:
        "200":
          description: Détails de la commande récupérés avec succès
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/Order"
        "404":
          description: Commande introuvable

components:
  schemas:
    Order:
      type: object
      required:
        - id
        - amount_cents
        - currency
        - created
      properties:
        id:
          type: string
          example: "ord_98765"
        amount_cents:
          type: integer
          description: Montant total TTC exprimé en centimes (ex. 2490 pour 24,90 €).
          example: 2490
        currency:
          type: string
          description: Code devise ISO 4217.
          example: "EUR"
        created:
          type: integer
          description: Timestamp Unix en secondes (UTC) de création de la commande.
          example: 1795000000
```

**5. Relevez tous les malentendus de la conversation. Il y en a au moins quatre.**

- **La valeur contractuelle de la réponse :** « en gros » pris pour une spécification ferme par le front-end.
- **Le nommage des champs :** `price` / `date` attendus côté front contre `amount_cents` / `created` renvoyés côté back.
- **L'unité monétaire :** euros (`24,90 €`) contre centimes (`2490`).
- **Le format technique de la date :** chaîne lisible (ISO 8601) attendue côté front contre timestamp Unix en secondes côté back.
- **Le sens métier de « la date » :** date de commande, de paiement ou de livraison non précisée, tranchée seul par le back (`created`).
- **La diffusion des changements (_breaking changes_) :** information orale transmise à un tiers (`Karim`) au lieu d'une mise à jour officielle du contrat.

---

## Cas 9 — Le test qui dit toujours oui

```javascript
test("le panier applique la remise de 10 %", async () => {
  const res = await api.post("/v1/carts/7/checkout", {
    promoCode: "BIENVENUE10",
  });
  expect(res.status).toBe(200);
});

// En production : le total d'un panier de 50 € est de 40,50 € au lieu de 45 €.
// La remise est appliquée deux fois. Le test est vert depuis deux mois.
```

| Où est le problème ?                                                                                           | Quel dégât ? (prix, sécurité, scalabilité)                               | Quel principe du cours ?                                      |
| -------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------ | ------------------------------------------------------------- |
| Le test vérifie uniquement le code HTTP (`200`) sans contrôler le montant calculé dans le corps de la réponse. | **Prix :** perte financière directe sur chaque commande avec code promo. | Tests d'API (assertions sur le contrat et la logique métier). |

**4. Réécrivez ce test pour qu'il attrape le bug.**

```javascript
test("le panier applique la remise de 10 %", async () => {
  const res = await api.post("/v1/carts/7/checkout", {
    promoCode: "BIENVENUE10",
  });
  expect(res.status).toBe(200);
  expect(res.body.total).toBe(45); // Vérifie que la remise de 10 % sur 50 € est appliquée une seule fois
});
```

**5. Citez deux autres cas qu'il faudrait tester sur cette route.**

- **Idempotence / non-cumul :** vérifier qu'envoyer deux fois le même code promo (ou rejouer la requête) n'applique pas la remise deux fois.
- **Code promo invalide ou expiré :** vérifier que l'API rejette un code inexistant ou périmé avec le bon statut d'erreur (`400 Bad Request` ou `422 Unprocessable Entity`) sans modifier le total.

---

## Cas 10 — Sept lignes, combien de problèmes ?

```javascript
app.get("/getUserOrders", async (req, res) => {
  const user = await db.users.findById(req.query.id);
  const orders = await db.orders.find({ userId: user.id });
  res.status(200).json({ user: user, orders: orders });
});
```

**1. Listez tous les problèmes que vous trouvez. Pour chacun : le principe du cours concerné.**

- **Absence d'authentification et d'autorisation (Faille IDOR / BOLA)**
- _Problème :_ n'importe qui peut interroger `/getUserOrders?id=1`, `id=2`, `id=3` sans être connecté (`401`) et sans contrôle vérifiant que l'utilisateur connecté a le droit de consulter ce compte (`403`).
- _Principe :_ sécurité des API — contrôle d'accès au niveau de l'objet (_Broken Object Level Authorization_).

- **Fuite de données sensibles (_Excessive Data Exposure_)**
- _Problème :_ les objets `user` et `orders` issus de la base de données sont renvoyés tels quels, exposant potentiellement le hash du mot de passe, des jetons ou des métadonnées internes.
- _Principe :_ minimisation des données et séparation des couches (pattern _DTO — Data Transfer Object_).

- **Absence de gestion du cas « ressource introuvable »**
- _Problème :_ si `findById` ne trouve aucun client, `user` vaut `null`. La ligne suivante évalue `user.id` et lève une exception au lieu de renvoyer `404 Not Found`.
- _Principe :_ sémantique HTTP et programmation défensive.

- **Absence de bloc `try / catch`**
- _Problème :_ aucune interception des erreurs asynchrones ou pannes de base de données, risquant de faire planter le processus Node.js ou de laisser le client bloqué jusqu'au timeout.
- _Principe :_ résilience et disponibilité.

- **Absence de validation des entrées**
- _Problème :_ `req.query.id` est transmis directement à la base sans vérification de type ni de format, exposant à des erreurs `500` ou des injections (ex. injection NoSQL).
- _Principe :_ validation stricte des entrées (_Zero Trust_ — renvoyer `400 Bad Request`).

- **Absence de pagination sur la liste des commandes**
- _Problème :_ `db.orders.find` charge toutes les commandes en mémoire sans limite, risquant de saturer le serveur et la bande passante.
- _Principe :_ scalabilité et performance (jamais de liste sans limite).

- **Non-respect des conventions REST et absence de versionnement**
- _Problème :_ verbe dans l'URL (`getUserOrders`), identifiant en _query parameter_ (`?id=`) au lieu du chemin (`/v1/users/:id/orders`) et absence de préfixe de version.
- _Principe :_ architecture REST et gestion du cycle de vie des API.

**2. Que se passe-t-il si l'identifiant demandé n'existe pas ? Suivez le code ligne par ligne.**

1. `const user = await db.users.findById(req.query.id);` $\rightarrow$ ne trouve aucun enregistrement et renvoie `null`.
2. `const orders = await db.orders.find({ userId: user.id });` $\rightarrow$ tente de lire la propriété `.id` sur `null` et lève immédiatement une `TypeError: Cannot read properties of null (reading 'id')`.
3. `res.status(200)...` $\rightarrow$ n'est jamais exécutée. La promesse rejetée n'étant pas attrapée, le serveur plante ou renvoie une erreur `500 Internal Server Error` au lieu d'un `404 Not Found`.

**3. Classez vos problèmes du plus grave au moins grave, et défendez votre classement.**

| Rang  | Problème                                                         | Impact en production                   |
| ----- | ---------------------------------------------------------------- | -------------------------------------- |
| **1** | Absence d'authentification et d'autorisation (IDOR)              | **Critique** (Sécurité & Légal / RGPD) |
| **2** | Fuite de données sensibles (absence de DTO)                      | **Critique** (Sécurité)                |
| **3** | Absence de validation des entrées (risque d'injection)           | **Élevé** (Sécurité & Stabilité)       |
| **4** | Absence de gestion du `null` (`404`) et de `try / catch` (`500`) | **Élevé** (Disponibilité)              |
| **5** | Absence de pagination des commandes                              | **Moyen à Élevé** (Performance / DoS)  |
| **6** | Non-respect des conventions REST et absence de versionnement     | **Faible à Moyen** (Maintenabilité)    |

> **Justification :** La protection des données personnelles et des accès (rangs 1 à 3) prime car une fuite est irréversible et engage la responsabilité juridique de l'entreprise. Vient ensuite la disponibilité du service face aux erreurs courantes (rang 4), puis la tenue en charge dans le temps (rang 5), et enfin la qualité de conception facilitant la maintenance future (rang 6).

**4. Réécrivez la route entière, dans le langage de votre choix ou en pseudo-code.**

```javascript
app.get("/v1/users/:id/orders", authenticate, async (req, res) => {
  try {
    const userId = req.params.id;

    if (!isValidUserId(userId)) {
      return res
        .status(400)
        .json({ error: "Format d’identifiant utilisateur invalide." });
    }

    if (req.user.id !== userId && !req.user.isAdmin) {
      return res
        .status(403)
        .json({ error: "Accès interdit à cette ressource." });
    }

    const user = await db.users.findById(userId);
    if (!user) {
      return res.status(404).json({ error: "Utilisateur introuvable." });
    }

    const page = Math.max(1, parseInt(req.query.page, 10) || 1);
    const limit = Math.min(
      100,
      Math.max(1, parseInt(req.query.limit, 10) || 10),
    );
    const orders = await db.orders
      .find({ userId: user.id })
      .skip((page - 1) * limit)
      .limit(limit);

    const sanitizedOrders = orders.map((order) => ({
      id: order.id,
      total: order.total,
      createdAt: order.createdAt,
      status: order.status,
    }));

    return res.status(200).json({
      user: { id: user.id, name: user.name },
      orders: sanitizedOrders,
      pagination: { page, limit },
    });
  } catch (error) {
    console.error(error);
    return res.status(500).json({ error: "Erreur interne du serveur." });
  }
});
```

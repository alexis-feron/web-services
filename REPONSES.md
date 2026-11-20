# Études de cas — Groupe : ..............

## Cas 1

```
GET /getStudents
POST /student/delete?id=4
GET /Notes_list
POST /updateNote
GET /getStudentNotes?student=4&delete=true
```

| Où est le problème ?                                                                                                                   | Quel dégât ? (prix, sécurité, scalabilité)                                                                                                                         | Quel principe du cours ?                         |
| -------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------ |
| Les URL contiennent des verbes (`get`, `delete`, `update`), le nommage est incohérent et une action est passée en paramètre de requête | Sécurité : un simple `GET` peut supprimer les notes d'un élève. Aucune route ne se devine, chaque nouveau développeur doit lire tout le code pour comprendre l'API | Des noms dans l'URL. L'action dans le verbe HTTP |

**Notre correction :**

```
GET /students
DELETE /students/4
GET /notes
PATCH /notes/{id}
DELETE /students/4/notes
```

**La dernière ligne cache un danger particulier. Lequel ?**
Un `GET` est censé ne rien modifier ou supprimer car plusieurs choses ouvrent des `GET` sans qu'un humain clique. Cela pose des problèmes de sécurité.

## Cas 2

```
POST /v1/bookings
{ "movieId": 12, "seat": "F7" }

HTTP/1.1 200 OK
Content-Type: application/json

{ "ok": false, "error": "E42" }
```

| Où est le problème ?                                                             | Quel dégât ? (prix, sécurité, scalabilité)                                           | Quel principe du cours ?                              |
| -------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------ | ----------------------------------------------------- |
| L'API répond 200 alors que la réservation a échoué, avec un code d'erreur opaque | Le front, qui ne regarde que le statut, pourrait afficher « Réservation confirmée ». | Le code HTTP dit la vérité. Le message dit quoi faire |

**Notre correction :**

```
POST /v1/bookings
```

```json
{ "movieId": 12, "seat": "F7" }
```

```
HTTP/1.1 409 Conflict
Content-Type: application/problem+json
```

```json
{
  "type": "https://api.cinema.example/errors/seat-already-booked",
  "title": "Place déjà réservée",
  "status": 409,
  "detail": "La place F7 vient d'être réservée pour cette séance. Choisissez une autre place."
}
```

En cas de succès, la réponse devrait être `201 Created`, pas `200 OK`.

**Que voulait dire E42 ? Qui est censé le savoir ?**
Sûrement « place déjà réservée ». Mais c'est justement le problème : seul le développeur du backend connaît la signification du code. L'information doit se trouver dans la réponse elle-même : un code de statut juste et un message lisible.

## Cas 3

```javascript
app.get("/v1/products", async (req, res) => {
  const products = await db.query("SELECT \* FROM products");
  res.json(products);
});
```

| Où est le problème ?                                                                          | Quel dégât ? (prix, sécurité, scalabilité)                                                                                                                                                                  | Quel principe du cours ?    |
| --------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------- |
| La route renvoie tous les produits (et toutes leurs colonnes) alors que la page en affiche 12 | 80 000 produits envoyés pour en afficher 12 : plus de 99,98 % de la réponse ne sert à rien. 9 s de chargement, de la bande passante payée à chaque visite, et le temps de réponse grandit avec le catalogue | Jamais de liste sans limite |

**À quoi doit ressembler la requête du front, et la réponse de l'API ?**

```
GET /v1/products?limit=2
```

```json
[
  { "id": 1, "name": "Clavier", "price": 49.99 },
  { "id": 2, "name": "Souris", "price": 24.99 }
]
```

**Le front demande 500 000 produits d'un coup. Que fait votre API ?**
L'API applique une limite maximale. Soit elle ramène `limit` à 100 et l'indique dans la réponse (`"limit": 100`), soit elle refuse avec le bon code HTTP et un message clair. Dans les deux cas, la requête de 500 000 lignes n'est jamais exécutée.

## Cas 4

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

| Où est le problème ?                                                                             | Quel dégât ? (prix, sécurité, scalabilité)                                                                                     | Quel principe du cours ?                           |
| ------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------ | -------------------------------------------------- |
| Pas de clé d'idempotence : l'API ne sait pas que les trois requêtes sont la même demande rejouée | Léa est débitée de 60 € au lieu de 20 €. Remboursements, frais de contestation bancaire, appels au support, perte de confiance | Rejouer une requête ne doit jamais rejouer l'effet |

**Notre correction :**

1. L'appli génère un identifiant unique avant le premier envoi et l'envoie dans l'en-tête `Idempotency-Key`. À chaque nouvel essai automatique, elle renvoie la même clé.
2. Premier envoi : le serveur ne connaît pas la clé. Il l'enregistre (contrainte d'unicité en base), traite le don, stocke la réponse associée à la clé, puis renvoie `201 Created`.
3. Deuxième envoi : le serveur reconnaît la clé. Il ne refait ni l'insertion ni le débit et renvoie la même réponse que la première fois (`201` et le même don). Si le premier traitement est encore en cours, il répond `409 Conflict`.

**Regardez l'ordre des deux opérations dans le code. Que se passe-t-il si le débit échoue ?**
Si `banque.debiter` échoue, l'exception interrompt la fonction : `res.status(201)` n'est jamais atteint et le client reçoit une erreur 500 (ou la requête reste bloquée). Mais le don a déjà été enregistré en base alors que personne n'a payé : la cagnotte affiche 20 € qui n'existent pas.
Correction : enregistrer le don avec `status: "pending"`, débiter, puis passer le statut à `"paid"`, ou à `"failed"` si le débit échoue. Il faut aussi valider `montant` (strictement positif) : rien n'empêche aujourd'hui d'envoyer `-20`.

## Cas 5

```
GET /v1/drivers/12
HTTP/1.1 200 OK
```

```json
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

| Où est le problème ?                                                       | Quel dégât ? (prix, sécurité, scalabilité)                                                                                                                                           | Quel principe du cours ?                    |
| -------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------- |
| L'API renvoie 8 champs pour en afficher 2, dont des données très sensibles | Sécurité : les `id` se suivent, un script qui parcourt `/v1/drivers/1..N` récupère tous les téléphones, adresses, mot de passe hashé et l'IBAN qui sont des données confidentielles. | L'API ne renvoie que ce que l'écran affiche |

**Classez les 8 champs en trois colonnes : visible par tous, réservé au conducteur lui-même, ne sort jamais de l'API**

| Visible par tous            | Réservé au conducteur lui-même                                             | Ne sort jamais de l'API |
| --------------------------- | -------------------------------------------------------------------------- | ----------------------- |
| `id`, `firstName`, `rating` | `phone`, `homeAddress`, `iban` (masqué : `FR76 **** 143`), `licenseNumber` | `passwordHash`          |

Le conducteur a besoin de voir et de modifier son IBAN pour être payé, et son numéro de permis fait partie de son profil. Seul le hash du mot de passe n'a aucune raison de quitter le serveur.

**« Ce n'est pas grave, le front ne les affiche pas. » Que répondez-vous ?**
Le front n'est pas une protection. N'importe qui peut ouvrir l'onglet Réseau des DevTools ou appeler l'API directement avec `curl` : une donnée envoyée au navigateur a déjà fuité, qu'elle soit affichée ou non. C'est aussi contraire au principe de minimisation du RGPD (article 5) : l'entreprise s'expose à une amende pouvant aller jusqu'à 20 millions d'euros ou 4 % de son chiffre d'affaires annuel mondial.

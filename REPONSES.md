# Études de cas — Groupe : ..............

## Cas 1

```
GET /getStudents
POST /student/delete?id=4
GET /Notes_list
POST /updateNote
GET /getStudentNotes?student=4&delete=true
```

| Où est le problème ?           | Quel dégât ? (prix, sécurité, scalabilité)                  | Quel principe du cours ?                         |
| ------------------------------ | ----------------------------------------------------------- | ------------------------------------------------ |
| Non respect des pricinpes REST | Aucune route ne se devine, perte de comprehension du projet | Des noms dans l'URL. L'action dans le verbe HTTP |

**Notre correction :**

```
GET /students
DELETE /students/4
GET /notes
POST /notes/1
DELETE /notes/4
```

**La dernière ligne cache un danger particulier. Lequel ?**
Risque de supression non souhaitée.

## Cas 2

```
POST /v1/bookings
{ "movieId": 12, "seat": "F7" }

HTTP/1.1 200 OK
Content-Type: application/json

{ "ok": false, "error": "E42" }
```

| Où est le problème ?                     | Quel dégât ? (prix, sécurité, scalabilité)                              | Quel principe du cours ?                              |
| ---------------------------------------- | ----------------------------------------------------------------------- | ----------------------------------------------------- |
| Mauvaise utilisation des codes de retour | Le frontend, recevant 200, peut croire que la réservation est confirmée | Le code HTTP dit la vérité. Le message dit quoi faire |

**Notre correction :**

```
POST /v1/bookings
```

```json
{ "movieId": 12, "seat": "F7" }
```

```
HTTP/1.1 409 OK
Content-Type: application/json
```

```json
{
  "title": "Réservation impossible",
  "detail": "Place déjà réservée",
  "status": 409
}
```

**Que voulait dire E42 ? Qui est censé le savoir ?**
Surement "place déjà réservée". Le développeur de l'API.

## Cas 3

```javascript
app.get("/v1/products", async (req, res) => {
  const products = await db.query("SELECT \* FROM products");
  res.json(products);
});
```

| Où est le problème ?           | Quel dégât ? (prix, sécurité, scalabilité)                 | Quel principe du cours ?    |
| ------------------------------ | ---------------------------------------------------------- | --------------------------- |
| Va récupérer tous les produits | 200 000 lignes lues, 12 s, base bloquée pour tout le monde | Jamais de liste sans limite |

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
L'API doit répondre avec un code 413.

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

| Où est le problème ?           | Quel dégât ? (prix, sécurité, scalabilité)                                                      | Quel principe du cours ?                           |
| ------------------------------ | ----------------------------------------------------------------------------------------------- | -------------------------------------------------- |
| Manque d'une clé d'idempotence | L'API ne sait pas que c'est la même demande et la demande de débit va être faite plusieurs fois | Rejouer une requête ne doit jamais rejouer l'effet |

**Notre correction :**
Le client envoie une clé unique. Au second envoi, le serveur la reconnaît et n'effectue pas une deuxième fois l'action.

**Regardez l'ordre des deux opérations dans le code. Que se passe-t-il si le débit échoue ?**
Le cleint va quand même recevoir 201. L'erreur de paiement n'est pas prévue.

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

| Où est le problème ?       | Quel dégât ? (prix, sécurité, scalabilité)                | Quel principe du cours ?                    |
| -------------------------- | --------------------------------------------------------- | ------------------------------------------- |
| L'API en dit beaucoup trop | Problème de sécurité, avec des risque de fuite de données | L'API ne renvoie que ce que l'écran affiche |

**Classez les 8 champs en trois colonnes : visible par tous, réservé au conducteur lui-même, ne sort jamais de l'API**
| Visible par tous | Réservé au conducteur lui-même | Ne sort jamais de l'API |
| -------------------------- | --------------------------------------------------------- | ------------------------------------------- |
| id, firstname, rating | phone, homeAdress | iban, passwordHash, licenceNumber |

**« Ce n'est pas grave, le front ne les affiche pas. » Que répondez-vous ?**
Le plafond de 20 millions d'euros ou 4 % du chiffre d'affaires annuel mondial s'applique aux manquements les plus graves au RGPD comme celui-ci.

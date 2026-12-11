# Études de cas - Groupe : Feron Alexis / Nouali Malcom

---

## Cas 1 - Les routes de l'intranet

Léa, élève de terminale, consulte son bulletin à l'adresse /v1/bulletins/2087. Elle est connectée, la route vérifie bien son jeton.

```js
app.get("/v1/bulletins/:id", verifierJeton, async (req, res) => {
  const bulletin = await db.bulletins.findById(req.params.id);
  if (!bulletin) return res.status(404).end();
  res.json(bulletin);
});
```

**1. Que reçoit Léa si elle appelle /v1/bulletins/2088 ?**

Un `200 OK` avec le bulletin d'un autre élève.

**2. Qu'est-ce que cette route vérifie ? Qu'est-ce qu'elle ne vérifie pas ?**

- Elle vérifie que l'utilisateur est connecté (jeton) et que le bulletin existe.
- Elle ne vérifie pas que le bulletin appartient à l'utilisateur (aucun contrôle d'accès à l'objet : faille IDOR / BOLA).

**3. Combien de temps faut-il pour récupérer les bulletins de toute l'école ?**

Quelques secondes : une boucle sur les identifiants (ils se suivent) suffit, sans aucune compétence particulière.

**4. Écrivez la correction. Quel code renvoyez-vous quand le bulletin n'est pas le sien, et pourquoi celui-là ?**

```js
app.get("/v1/bulletins/:id", verifierJeton, async (req, res) => {
  const bulletin = await db.bulletins.findOne({
    id: req.params.id,
    eleveId: req.user.id,
  });
  if (!bulletin) return res.status(404).end();
  res.json(bulletin);
});
```

`404` : on ne confirme pas que le bulletin existe. Un `403` dirait « il existe, mais pas pour toi » et permettrait d'énumérer les identifiants valides.

---

## Cas 2 - Deux réponses, une nuit agitée

Voici deux échanges avec la route de connexion d'une boutique, et un extrait des journaux du serveur.

```http
POST /v1/login
{ "email": "paul@mail.fr", "password": "azerty" }

HTTP/1.1 401
{ "error": "Mot de passe incorrect pour ce compte" }

POST /v1/login
{ "email": "inconnu@mail.fr", "password": "azerty" }

HTTP/1.1 404
{ "error": "Aucun compte avec cet e-mail" }

# Journaux du serveur, cette nuit :
# 40 000 appels a /v1/login depuis la meme adresse, entre 2 h et 5 h
```

**1. Que s'est-il passé cette nuit ? Donnez le nom de l'attaque.**

Une attaque par force brute : un script a testé des milliers de couples e-mail / mot de passe.

**2. Il y a deux problèmes dans cette route. Le second est dans les messages d'erreur : lequel ?**

1. Aucune limite de tentatives (pas de _rate limiting_).
2. Les réponses diffèrent (code et message) selon que le compte existe ou non.

**3. Qu'est-ce qu'un attaquant apprend en comparant les deux réponses ?**

Quels e-mails ont un compte (énumération de comptes). Il concentre ensuite ses essais sur ces comptes, et peut les cibler par hameçonnage.

**4. Proposez trois protections, et la réponse HTTP exacte que renvoie la route une fois protégée.**

- Limiter les tentatives par IP et par compte (_rate limiting_), avec un délai croissant.
- Message et code identiques dans tous les cas d'échec.
- Double authentification, ou CAPTCHA après quelques échecs ; alerte sur les pics.

Échec de connexion :

```http
HTTP/1.1 401 Unauthorized
Content-Type: application/problem+json

{ "status": 401, "title": "Identifiants invalides" }
```

Trop de tentatives :

```http
HTTP/1.1 429 Too Many Requests
Retry-After: 900
```

---

## Cas 3 - Qui es-tu ? Je te crois sur parole

Cette fonction est appelée au début de chaque route pour savoir qui fait la requête. Les jetons sont émis à la connexion et ne sont jamais renouvelés.

```js
function utilisateurCourant(req) {
  const token = req.headers.authorization.split(" ")[1];
  const contenu = JSON.parse(atob(token.split(".")[1]));
  return { id: contenu.sub, role: contenu.role };
}

// Un jeton emis par l'appli, une fois decode :
// { "sub": 318, "role": "membre" }
```

**1. Que fait exactement cette fonction avec le jeton ? Que ne fait-elle pas ?**

Elle décode la partie centrale du JWT (du simple Base64) et lit son contenu. Elle ne vérifie pas la signature, ni l'expiration, ni l'émetteur.

**2. Un membre veut devenir coach. Décrivez précisément ce qu'il fait, étape par étape.**

1. Il copie son jeton (stockage du navigateur ou outils de développement).
2. Il décode la partie centrale en Base64.
3. Il remplace `"role": "membre"` par `"role": "coach"`.
4. Il ré-encode en Base64 et remet cette partie dans le jeton (la signature peut rester fausse).
5. Il envoie ses requêtes avec ce jeton : l'API le traite en coach.

**3. Regardez le contenu du jeton : quelle information manque ? Quel est le risque si un jeton est volé ?**

Il manque une date d'expiration (`exp`). Un jeton volé reste valable pour toujours, et on ne peut pas le révoquer.

**4. Que doit faire la fonction à la place ? Décrivez les vérifications, dans l'ordre.**

1. L'en-tête `Authorization: Bearer …` est présent et bien formé, sinon `401`.
2. Vérifier la signature avec la clé secrète, en imposant l'algorithme attendu (refuser `alg: none`).
3. Vérifier `exp` (non expiré), et si possible `iss` / `aud`.
4. Charger l'utilisateur en base à partir de `sub` (il existe, il est actif) et prendre son rôle en base plutôt que dans le jeton.

Et émettre des jetons à courte durée de vie, renouvelés par un _refresh token_.

---

## Cas 4 - Le partenaire nutrition

La salle signe un partenariat avec NutriApp, une appli de suivi alimentaire. Pour aller vite, on lui donne une clé d'API. Seuls 300 adhérents sur 12 000 utilisent NutriApp.

```http
GET /v1/members/88/health-data
X-Api-Key: partner-nutriapp-7d1f

HTTP/1.1 200 OK
{ "memberId": 88, "weight": 71.5, "heartRate": 64, "injuries": ["genou"] }

GET /v1/members/89/health-data
X-Api-Key: partner-nutriapp-7d1f

HTTP/1.1 200 OK
{ "memberId": 89, ... }
```

**1. À combien d'adhérents NutriApp a-t-elle accès ? À combien devrait-elle avoir accès ?**

Aux 12 000 adhérents. Elle ne devrait accéder qu'aux 300 qui utilisent NutriApp et l'ont accepté.

**2. Qui a donné son accord pour que ces données sortent ? Est-ce un problème au regard du RGPD ?**

J'immagine pas les clients. Oui : ce sont des données de santé, qui exigent le consentement explicite de chaque adhérent. Il y a aussi un manquement à la minimisation.

**3. NutriApp se fait pirater et sa clé fuit. Que faut-il faire, et quelles sont les conséquences pour les 300 utilisateurs ?**

Révoquer la clé tout de suite, analyser les journaux d'accès, notifier la CNIL sous 72 h et prévenir les adhérents concernés (les 12 000). Pour les 300 utilisateurs : l'intégration est coupée pour tout le monde, d'un coup, jusqu'à ce qu'une nouvelle clé soit émise, car une seule clé partagée ne se révoque pas personne par personne.

**4. Décrivez le fonctionnement qu'il aurait fallu : qui clique où, et que reçoit NutriApp ?**

OAuth 2.0 (code d'autorisation) :

1. Dans NutriApp, l'adhérent clique sur « Connecter ma salle ».
2. Il est redirigé vers la page de connexion de la salle, se connecte et voit l'écran de consentement : « NutriApp veut lire votre poids et votre fréquence cardiaque ». Il clique sur « Autoriser ».
3. La salle redirige vers NutriApp avec un code, que NutriApp échange contre un jeton d'accès.
4. NutriApp reçoit un jeton limité à cet adhérent, à ces données (_scopes_), à durée limitée, révocable par l'adhérent.

---

## Cas 5 - Le bouton invisible

Le bouton d'export n'apparaît que pour les administrateurs. L'équipe considère donc que la fonction est protégée.

```jsx
// Dans le front
{
  user.isAdmin && <button onClick={exporter}>Exporter tous les clients</button>;
}

// Dans l'API
app.get("/v1/admin/export-clients", verifierJeton, async (req, res) => {
  res.json(await db.clients.findAll());
});
```

**1. Un vendeur connecté peut-il obtenir l'export ? Comment trouve-t-il l'adresse ?**

Oui. L'adresse est dans le code JavaScript envoyé au navigateur (onglet Sources des outils de développement), dans la documentation OpenAPI, ou se devine (`/admin/...`). Il l'appelle ensuite avec son propre jeton.

**2. Où se trouve la règle de sécurité aujourd'hui ? Où devrait-elle être ?**

Dans le front, que l'utilisateur contrôle entièrement. Elle doit être dans l'API, côté serveur ; le front ne fait que cacher le bouton, pour le confort.

**3. Quelle différence avec le cas 1 ? Les deux sont des problèmes d'autorisation, mais pas le même.**

- Cas 1 : contrôle d'accès à l'objet (horizontal, BOLA) : la bonne fonction, mais les données d'un autre utilisateur.
- Cas 5 : contrôle d'accès à la fonction (vertical, BFLA) : un rôle inférieur utilise une fonction réservée à un rôle supérieur.

**4. Écrivez la correction, et la réponse HTTP reçue par le vendeur.**

```js
app.get(
  "/v1/admin/export-clients",
  verifierJeton,
  exigerRole("admin"),
  async (req, res) => {
    res.json(await db.clients.findAll());
  },
);

function exigerRole(role) {
  return (req, res, next) =>
    req.user.role === role ? next() : res.status(403).end();
}
```

Le vendeur reçoit `403 Forbidden` : il est authentifié, mais n'a pas le droit. Ici le `403` ne révèle rien, la route est déjà connue.

---

## Cas 6 - Le tarif qui n'existe pas

Dans l'appli, le voyageur choisit son tarif dans une liste déroulante. Le prix s'affiche, il valide.

```js
// Le formulaire propose une liste : tarif "plein", "jeune" ou "senior".
// Le prix est calcule et affiche par l'appli.

app.post("/v1/billets", verifierJeton, async (req, res) => {
  const billet = await db.billets.insert({ ...req.body, userId: req.user.id });
  res.status(201).json(billet);
});

// Une requete recue hier :
// { "trajet": 12, "tarif": "agent", "prix": 0, "valide": true }
```

**1. Qu'est-ce que la requête reçue hier contient d'anormal ? Il y a trois choses.**

- `"tarif": "agent"` : un tarif qui n'est pas proposé dans la liste.
- `"prix": 0` : le prix est fixé par le client.
- `"valide": true` : un champ interne que le client se donne lui-même.

**2. Pourquoi la liste déroulante n'a-t-elle rien empêché ?**

Elle n'existe que dans l'interface. N'importe qui peut envoyer la requête directement (curl, Postman, outils du navigateur) avec le corps qu'il veut, et le serveur enregistre tout `req.body` tel quel (_mass assignment_).

**3. Quels champs le client a-t-il le droit d'envoyer ? Lesquels doivent être calculés par le serveur ?**

- Envoyés par le client : `trajet` et `tarif` (choisi dans une liste fermée et vérifié, par exemple un justificatif pour « jeune »).
- Calculés par le serveur : `prix`, `valide`, `userId`, l'identifiant et la date.

**4. Écrivez la correction, et la réponse HTTP pour un tarif inconnu.**

```js
const TARIFS = ["plein", "jeune", "senior"];

app.post("/v1/billets", verifierJeton, async (req, res) => {
  const { trajet, tarif } = req.body; // liste blanche des champs
  if (!TARIFS.includes(tarif)) {
    return res.status(400).json({
      status: 400,
      title: "Tarif inconnu",
      detail: `Valeurs acceptées : ${TARIFS.join(", ")}`,
    });
  }
  const prix = await calculerPrix(trajet, tarif); // calculé côté serveur
  const billet = await db.billets.insert({
    trajet,
    tarif,
    prix,
    valide: false,
    userId: req.user.id,
  });
  res.status(201).json(billet);
});
```

Tarif inconnu : `400 Bad Request` (ou `422 Unprocessable Content`), au format `application/problem+json`.

---

## Cas 7 - La recherche

La barre de recherche du site appelle cette route. Elle n'est pas protégée : tout le monde peut chercher un livre.

```js
app.get("/v1/livres", async (req, res) => {
  const sql = "SELECT * FROM livres WHERE titre LIKE '%" + req.query.q + "%'";
  res.json(await db.query(sql));
});
```

**1. Écrivez la requête SQL réellement envoyée à la base quand q vaut harry.**

```sql
SELECT * FROM livres WHERE titre LIKE '%harry%'
```

**2. Écrivez-la quand q vaut `%' OR '1'='1`. Que renvoie la base ?**

```sql
SELECT * FROM livres WHERE titre LIKE '%%' OR '1'='1%'
```

La base renvoie tous les livres : `LIKE '%%'` est vrai pour chaque ligne. L'entrée de l'utilisateur est devenue du code SQL : c'est une injection SQL.

**3. La même base contient une table adherents. Est-elle en danger ? Pourquoi ?**

Oui. Avec un `UNION SELECT`, l'attaquant lit n'importe quelle table de la base, par exemple `%' UNION SELECT id, email, mot_de_passe FROM adherents --`. Selon les droits du compte de la base, il peut même modifier ou supprimer des données. Et la route est publique : pas besoin de compte.

**4. Écrivez la correction. Si l'équipe utilisait un ORM, serait-elle protégée d'office ?**

```js
app.get("/v1/livres", async (req, res) => {
  const sql =
    "SELECT id, titre, auteur FROM livres WHERE titre LIKE ? LIMIT 50";
  res.json(await db.query(sql, ["%" + req.query.q + "%"]));
});
```

Requête paramétrée : la valeur est envoyée à part, jamais interprétée comme du SQL.

Un ORM protège seulement si on utilise ses méthodes normales. Dès qu'on écrit une requête brute en concaténant des chaînes (`raw`, `query`, `$queryRawUnsafe`…), la faille revient.

---

## Cas 8 - « C'est bon, je l'ai retirée »

Un développeur a poussé une clé par erreur, s'en est rendu compte, et l'a retirée dans le commit suivant. Le dépôt est public.

```console
$ git log --oneline
a41c9e2 retire la cle du fichier de config
7be0d13 ajoute l'envoi d'e-mails
3c2f001 premier commit

$ git show 7be0d13:config.js
module.exports = {
  MAIL_API_KEY: "SG.x8Kq2vLm...",
  DB_PASSWORD: "admin123"
};
```

**1. La clé est-elle encore accessible ? Comment ?**

Oui. Elle reste dans l'historique Git : `git show 7be0d13:config.js` suffit, ou l'historique du fichier sur GitHub. Des robots scannent en continu les dépôts publics à la recherche de clés : il faut la considérer comme volée.

**2. Il y a un second problème dans ce fichier, indépendant de Git. Lequel ?**

Le mot de passe de la base, `admin123`, est trop simple : il tombe en quelques secondes par force brute ou dictionnaire.

**3. Quelle est la première chose à faire, avant même de toucher au dépôt ?**

Révoquer la clé chez le fournisseur d'e-mails et en générer une nouvelle (et changer le mot de passe de la base). Ensuite vérifier les journaux d'utilisation de la clé. Nettoyer l'historique (`git filter-repo`) ne vient qu'après, et ne suffit pas seul.

**4. Comment l'équipe aurait-elle dû ranger ces deux valeurs ?**

Dans des variables d'environnement, lues avec `process.env.MAIL_API_KEY` : un fichier `.env` local listé dans `.gitignore`, un `.env.example` sans valeur réelle versionné, et un gestionnaire de secrets en production. Ajouter un scanner de secrets (_gitleaks_, protection _push_ de GitHub) pour bloquer l'erreur avant le push.

---

## Cas 9 - Neuf lignes, combien de failles ?

Cette route permet à un utilisateur de modifier son profil. Elle fonctionne : les tests manuels passent. Trouvez au moins cinq failles de sécurité, et deux défauts vus au bloc 1.

```js
app.post("/api/updateUser", async (req, res) => {
  const moi = jwt.decode(req.headers.authorization);

  const champs = Object.entries(req.body.fields)
    .map(([nom, valeur]) => nom + "='" + valeur + "'")
    .join(", ");
  await db.query("UPDATE users SET " + champs + " WHERE id=" + req.body.id);

  console.log("update par", moi, "cle =", process.env.JWT_SECRET);
  res.json(await db.query("SELECT * FROM users WHERE id=" + req.body.id));
});
```

**1. Listez chaque faille : la ligne concernée, la règle du cours, et ce qu'un attaquant peut faire.**

| Ligne                                               | Règle du cours                                          | Ce qu'un attaquant peut faire                                                     |
| --------------------------------------------------- | ------------------------------------------------------- | --------------------------------------------------------------------------------- |
| `jwt.decode(...)`                                   | Vérifier la signature du jeton (`verify`, pas `decode`) | Forger un jeton, ou n'en envoyer aucun : `moi` n'est même pas utilisé ensuite.    |
| `WHERE id=" + req.body.id`                          | Contrôler l'accès à l'objet (cas 1)                     | Modifier le profil de n'importe quel utilisateur en changeant `id`.               |
| `nom + "='" + valeur + "'"` et `id=" + req.body.id` | Requêtes paramétrées (cas 7)                            | Injection SQL : lire, modifier ou vider toute la base.                            |
| `Object.entries(req.body.fields)`                   | Liste blanche des champs modifiables (cas 6)            | Se donner `role='admin'`, changer `password` ou `email` d'un autre compte.        |
| `console.log(... process.env.JWT_SECRET)`           | Ne jamais journaliser un secret (cas 8)                 | Lire la clé dans les journaux, puis forger des jetons valides pour tout le monde. |
| `SELECT * FROM users`                               | Ne renvoyer que les champs utiles (minimisation)        | Récupérer le hash du mot de passe et les données internes.                        |

Défauts vus au bloc 1 :

- Route nommée avec un verbe, sans version : `POST /api/updateUser` au lieu de `PATCH /v1/users/me`.
- Aucune gestion d'erreur ni validation : pas de `400`, `401`, `404` ; une erreur SQL fait planter la requête ou fuiter un message brut, au lieu d'une erreur `application/problem+json`.

**2. Laquelle est la plus grave, selon vous ? Justifiez.**

L'injection SQL : elle ne demande aucun compte (le jeton n'est pas vérifié) et donne accès à toute la base, pas seulement à la table `users`. La fuite de `JWT_SECRET` est presque aussi grave : elle permet de se faire passer pour n'importe qui, administrateurs compris.

**3. Réécrivez la route, en pseudo-code ou dans votre langage.**

```js
const CHAMPS_MODIFIABLES = ["prenom", "nom", "telephone"];

app.patch("/v1/users/me", verifierJeton, async (req, res) => {
  // verifierJeton : jwt.verify (signature, algorithme, exp) -> req.user, sinon 401
  const modifs = {};
  for (const champ of CHAMPS_MODIFIABLES) {
    if (req.body[champ] !== undefined) modifs[champ] = req.body[champ];
  }
  const erreurs = valider(modifs); // types, longueurs, formats
  if (erreurs)
    return res
      .status(400)
      .json({ status: 400, title: "Requête invalide", errors: erreurs });

  // L'ORM génère une requête paramétrée ; l'id vient du jeton, pas du corps.
  await db.users.update({ where: { id: req.user.id }, data: modifs });

  logger.info(
    { userId: req.user.id, champs: Object.keys(modifs) },
    "profil modifié",
  );
  const user = await db.users.findOne({
    where: { id: req.user.id },
    select: ["id", "prenom", "nom", "email", "telephone"],
  });
  res.json(user);
});
```

**4. Quelles consignes auriez-vous données à une IA pour qu'elle ne produise pas ce code ?**

- « Vérifie le JWT avec `verify` (signature, algorithme imposé, expiration) dans un middleware ; ne prends jamais l'identité dans le corps de la requête. »
- « Utilise uniquement des requêtes paramétrées ou l'ORM, jamais de concaténation SQL. »
- « Liste blanche des champs modifiables ; `role`, `password`, `email` passent par des routes dédiées. »
- « Ne journalise aucun secret ni donnée personnelle ; ne renvoie que les champs publics. »
- « Respecte nos conventions REST : `PATCH /v1/users/me`, codes HTTP corrects, erreurs `application/problem+json`. »
- Puis relire le code produit avec cette même liste, et demander des tests pour l'accès à l'objet d'un autre utilisateur et pour une injection.

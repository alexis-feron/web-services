#!/usr/bin/env bash
# Bloc 2 : rejoue, avec curl, les « Résultats attendus » de chaque étape et affiche requêtes et réponses.
# Usage : ./scripts/bloc2-demo.sh [url de base] [étape]
#   étape : 1 à 8, 10, ou « expiration » (à lancer sur une API démarrée avec MIAMZY_JWT_TTL=10s).
#   Sans étape : 1 à 6 à la suite.
# Données de démo nécessaires (premier démarrage, base vide) : admin@miamzy.fr, livreur@miamzy.fr, client2@example.com
# (mot de passe : miamzy-demo).
# Corps de requête en ASCII seulement (Git Bash sous Windows envoie mal les accents en argument).
BASE=${1:-http://localhost:8080}
STEP=${2:-all}
API="$BASE/api/v1"
RUN=$(date +%s)$RANDOM
JSON='Content-Type: application/json'
DEMO_PASSWORD='miamzy-demo'
LAST=""
HERE=$(cd "$(dirname "$0")" && pwd)

short() { [ ${#1} -gt 40 ] && echo "${1:0:24}...${1: -12}" || echo "$1"; }

# call METHOD URL [BODY] [TOKEN] [EXTRA_HEADER] : affiche la commande, le code, les en-têtes utiles et le corps.
call() {
  local method=$1 url=$2 body=$3 token=$4 extra=$5
  echo
  echo "\$ curl -X $method $url${token:+ -H 'Authorization: Bearer $(short "$token")'}${extra:+ -H '$extra'}${body:+ -d '$body'}"
  local args=(-s -i -X "$method" "$url")
  [ -n "$body" ] && args+=(-H "$JSON" -d "$body")
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$extra" ] && args+=(-H "$extra")
  LAST=$(curl "${args[@]}" | tr -d '\r')
  echo "$LAST" | grep -iE '^HTTP/|^location:|^content-type:|^retry-after:|^www-authenticate:|^cache-control:'
  echo "$LAST" | sed -n '/^$/,$p' | sed '/^$/d' | cut -c1-700
}
body_field() { echo "$LAST" | sed -n '/^$/,$p' | grep -o "\"$1\":\"[^\"]*\"" | head -1 | cut -d'"' -f4; }
token_for() { # token_for EMAIL PASSWORD (silencieux)
  curl -s -X POST "$API/tokens" -H "$JSON" -d "{\"email\":\"$1\",\"password\":\"$2\"}" \
    | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4
}
decode_part() { # décode une partie Base64URL d'un JWT
  local p=${1//-/+}; p=${p//_//}
  case $(( ${#p} % 4 )) in 2) p="$p==" ;; 3) p="$p=" ;; esac
  echo "$p" | base64 -d 2>/dev/null; echo
}
show_jwt() {
  echo "  en-tête     : $(decode_part "$(echo "$1" | cut -d. -f1)")"
  echo "  contenu     : $(decode_part "$(echo "$1" | cut -d. -f2)")"
  local sig; sig=$(echo "$1" | cut -d. -f3)
  echo "  signature   : ${sig:-<vide>}"
}
register_client() { # register_client PRENOM → crée un client et laisse son email dans $EMAIL
  EMAIL="$(echo "$1" | tr 'A-Z' 'a-z').$RUN@example.com"
  curl -s -o /dev/null -X POST "$API/consumers" -H "$JSON" \
    -d "{\"firstname\":\"$1\",\"lastname\":\"Demo\",\"email\":\"$EMAIL\",\"password\":\"motdepasse-$1\"}"
}
dish_id() { # dish_id TOKEN RESTAURANT [n] → identifiant du n-ième plat de la carte (1 par défaut)
  curl -s "$API/restaurants/$2/dishes" -H "Authorization: Bearer $1" | grep -o '"id":"[^"]*"' | sed -n "${3:-1}p" | cut -d'"' -f4
}
items() { echo "{\"items\":[{\"dishId\":\"$1\",\"quantity\":$2}]$3}"; } # items DISH QTE [,"champ":valeur...]
first_restaurant() {
  curl -s "$API/restaurants?size=1" -H "Authorization: Bearer $1" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4
}

etape1() {
  echo "===== Étape 1 : l'inscription crée un CLIENT, quoi qu'on envoie ====="
  echo "(on tente de s'inscrire directement en ADMIN)"
  call POST "$API/consumers" "{\"firstname\":\"Eve\",\"lastname\":\"Pirate\",\"email\":\"eve.$RUN@example.com\",\"password\":\"motdepasse123\",\"role\":\"ADMIN\",\"roles\":[\"ADMIN\"],\"isAdmin\":true}"
  echo
  echo "Connexion d'Eve, puis lecture du rôle dans son jeton :"
  local t; t=$(token_for "eve.$RUN@example.com" motdepasse123)
  show_jwt "$t"
  call GET "$API/admin/orders?size=1" "" "$t"
}

etape2() {
  echo "===== Étape 2 : connexion, jeton, routes fermées sans jeton ====="
  echo "--- Bons identifiants : 200 + jeton signé, 15 min (expiresIn = 900 s) ---"
  call POST "$API/tokens" "{\"email\":\"admin@miamzy.fr\",\"password\":\"$DEMO_PASSWORD\"}"
  local t; t=$(body_field accessToken)
  echo; echo "Contenu du jeton (décodé, aucune clé n'est nécessaire pour le lire) :"
  show_jwt "$t"
  echo; echo "--- Mauvais mot de passe sur un compte qui existe ---"
  call POST "$API/tokens" '{"email":"admin@miamzy.fr","password":"pas-le-bon"}'
  echo; echo "--- Compte qui n'existe pas : même code, même message ---"
  call POST "$API/tokens" '{"email":"personne@miamzy.fr","password":"pas-le-bon"}'
  echo; echo "--- Les routes du TP 1 sans jeton : 401 ---"
  local oid; oid=$(curl -s "$API/orders?size=1" -H "Authorization: Bearer $t" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4)
  local any=00000000-0000-0000-0000-000000000000
  for route in "GET $API/orders" "GET $API/orders/$oid" "POST $API/restaurants/$any/orders" \
               "POST $API/orders/$oid/payments" "GET $API/consumers/$any" "GET $API/restaurants" \
               "GET $API/discounts" "GET $API/coursiers/$any" "PATCH $API/restaurants/$any"; do
    set -- $route
    printf '%-6s %-80s -> HTTP %s\n' "$1" "$2" "$(curl -s -o /dev/null -w '%{http_code}' -X "$1" "$2")"
  done
  echo "(le détail d'une de ces réponses :)"
  call GET "$API/orders"
}

etape_expiration() {
  echo "===== Étape 2 : un jeton expiré (API lancée avec MIAMZY_JWT_TTL=10s) ====="
  call POST "$API/tokens" "{\"email\":\"admin@miamzy.fr\",\"password\":\"$DEMO_PASSWORD\"}"
  local t; t=$(body_field accessToken)
  show_jwt "$t"
  echo; echo "--- Tout de suite : le jeton est accepté ---"
  call GET "$API/orders?size=1" "" "$t"
  echo; echo "--- 12 secondes plus tard ($(date -u +%H:%M:%S) -> attente) ---"
  sleep 12
  echo "heure : $(date -u +%H:%M:%SZ), exp du jeton : $(decode_part "$(echo "$t" | cut -d. -f2)" | grep -o '"exp":[0-9]*' | cut -d: -f2) (secondes Unix ; maintenant : $(date +%s))"
  call GET "$API/orders?size=1" "" "$t"
}

etape3() {
  echo "===== Étape 3 : un jeton qu'on ne peut pas modifier ====="
  register_client Carla
  local t; t=$(token_for "$EMAIL" motdepasse-Carla)
  echo "Jeton authentique d'une cliente (Carla) :"
  show_jwt "$t"
  echo; echo "--- Témoin : avec son vrai jeton, la route admin répond 403 (elle est CLIENT) ---"
  call GET "$API/admin/orders?size=1" "" "$t"
  python "$HERE/forge_tokens.py" "$t" ADMIN | tr -d '\r' | while read -r name forged; do
    echo; echo "--- Jeton falsifié : $name ---"
    show_jwt "$forged"
    call GET "$API/admin/orders?size=1" "" "$forged"
  done
}

etape4() {
  echo "===== Étape 4 : chacun ses commandes ====="
  local admin; admin=$(token_for admin@miamzy.fr "$DEMO_PASSWORD")
  local rid; rid=$(first_restaurant "$admin")
  register_client Alice; local alice; alice=$(token_for "$EMAIL" motdepasse-Alice)
  register_client Bob;   local bob;   bob=$(token_for "$EMAIL" motdepasse-Bob)
  local alice_id; alice_id=$(decode_part "$(echo "$alice" | cut -d. -f2)" | grep -o '"sub":"[^"]*"' | cut -d'"' -f4)
  local bob_id;   bob_id=$(decode_part "$(echo "$bob" | cut -d. -f2)" | grep -o '"sub":"[^"]*"' | cut -d'"' -f4)
  echo "Alice = $alice_id, Bob = $bob_id (identifiants lus dans leurs jetons)"

  echo; echo "########## Chaque client commande (aucun consumerId envoyé : il vient du jeton) ##########"
  local dish; dish=$(dish_id "$alice" "$rid")
  call POST "$API/restaurants/$rid/orders" "$(items "$dish" 1)" "$alice"
  local alice_order; alice_order=$(body_field id)
  call POST "$API/restaurants/$rid/orders" "$(items "$dish" 2)" "$bob"
  local bob_order; bob_order=$(body_field id)

  for who in Alice Bob; do
    if [ $who = Alice ]; then t=$alice; other=Bob; other_order=$bob_order; other_id=$bob_id; own_order=$alice_order; own_id=$alice_id
    else t=$bob; other=Alice; other_order=$alice_order; other_id=$alice_id; own_order=$bob_order; own_id=$bob_id; fi
    echo; echo "########## Les mêmes requêtes, en tant que $who ##########"
    echo "--- Liste de ses commandes : seulement les siennes ---"
    call GET "$API/orders" "" "$t"
    echo "--- Sa commande ---"
    call GET "$API/orders/$own_order" "" "$t"
    echo "--- La commande de $other : 404, comme si elle n'existait pas ---"
    call GET "$API/orders/$other_order" "" "$t"
    echo "--- Une commande qui n'existe vraiment pas : même réponse ---"
    call GET "$API/orders/11111111-2222-3333-4444-555555555555" "" "$t"
    echo "--- Son profil ---"
    call GET "$API/consumers/$own_id" "" "$t"
    echo "--- Le profil de $other : même réponse qu'un profil inexistant ---"
    call GET "$API/consumers/$other_id" "" "$t"
    echo "--- Payer la commande de $other : refusé ---"
    call POST "$API/orders/$other_order/payments" '{"paymentMethod":"CARD"}' "$t" "Idempotency-Key: demo-$who-$RUN"
  done
  echo; echo "--- Commander au nom de Bob en mettant son identifiant dans le corps (Alice) : 403 ---"
  call POST "$API/restaurants/$rid/orders" "$(items "$dish" 1 ",\"consumerId\":\"$bob_id\"")" "$alice"
  echo; echo "--- Contrôle : la commande de Bob n'a pas été payée ---"
  call GET "$API/orders/$bob_order" "" "$bob"
}

etape5() {
  echo "===== Étape 5 : des routes réservées ====="
  local admin; admin=$(token_for admin@miamzy.fr "$DEMO_PASSWORD")
  register_client Chloe; local client; client=$(token_for "$EMAIL" motdepasse-Chloe)
  echo "--- Route admin, appelée par l'admin : 200, les commandes de tous les clients ---"
  call GET "$API/admin/orders?size=3" "" "$admin"
  echo "=> $(echo "$LAST" | grep -o '"totalElements":[0-9]*') commandes en tout, de $(echo "$LAST" | grep -o '"consumerId":"[^"]*"' | sort -u | wc -l) clients différents sur cette page de 3"
  echo; echo "--- La même, appelée par un client : 403 ---"
  call GET "$API/admin/orders?size=3" "" "$client"
  echo; echo "--- La même, sans jeton : 401 ---"
  call GET "$API/admin/orders?size=3"

  echo; echo "===== Passer une commande à « livrée » ====="
  local coursier; coursier=$(token_for livreur@miamzy.fr "$DEMO_PASSWORD")
  local mine; mine=$(curl -s "$API/orders?size=100" -H "Authorization: Bearer $coursier" \
    | grep -o '"id":"[^"]*","name":"[^"]*","price":[0-9.]*,"totalPrice":[0-9.]*,"status":"DELIVERING"' | head -1)
  local oid; oid=$(echo "$mine" | cut -d'"' -f4)
  echo "Le livreur de démo (livreur@miamzy.fr) livre en ce moment la commande $oid"
  local other; other=$(token_for client2@example.com "$DEMO_PASSWORD")
  echo; echo "--- Un client essaie de la passer à DELIVERED : 403 ---"
  call PATCH "$API/orders/$oid" '{"status":"DELIVERED"}' "$other"
  echo; echo "--- Son livreur la passe à DELIVERED : 200 ---"
  call PATCH "$API/orders/$oid" '{"status":"DELIVERED"}' "$coursier"
  echo; echo "--- Une route ajoutée sans règle d'accès est fermée (refus par défaut) ---"
  call GET "$API/route-sans-regle"
  call GET "$API/route-sans-regle" "" "$admin"
}

etape6() {
  echo "===== Étape 6 : 6 essais de mot de passe sur le même compte, puis le bon ====="
  register_client Victime
  local victim=$EMAIL
  echo "Compte attaqué : $victim (mot de passe réel : motdepasse-Victime)"
  for i in 1 2 3 4 5 6; do
    echo; echo "--- Essai $i ---"
    call POST "$API/tokens" "{\"email\":\"$victim\",\"password\":\"essai-$i-azerty\"}"
  done
  echo; echo "--- Essai 7 : le BON mot de passe, pendant le blocage : refusé aussi ---"
  call POST "$API/tokens" "{\"email\":\"$victim\",\"password\":\"motdepasse-Victime\"}"
}

restaurant_named() { # restaurant_named TOKEN NOM → identifiant du restaurant
  curl -s -G "$API/restaurants" --data-urlencode "q=$2" -H "Authorization: Bearer $1" \
    | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4
}

etape7() {
  echo "===== Étape 7 : l'API n'accepte que les champs et les valeurs prévus ====="
  local client; client=$(token_for client2@example.com "$DEMO_PASSWORD")
  local me; me=$(decode_part "$(echo "$client" | cut -d. -f2)" | grep -o '"sub":"[^"]*"' | cut -d'"' -f4)
  echo "Cliente : client2@example.com ($me)"
  echo; echo "########## 1. Modifier son profil en envoyant \"role\": \"admin\" : le rôle ne change pas ##########"
  call PATCH "$API/consumers/$me" '{"address":"4 rue Neuve, 69001 Lyon","role":"admin","isAdmin":true}' "$client"
  echo; echo "Nouvelle connexion : le rôle du jeton vient de la base, toujours CLIENT"
  client=$(token_for client2@example.com "$DEMO_PASSWORD")
  show_jwt "$client"
  call GET "$API/admin/orders?size=1" "" "$client"

  local rid dish; rid=$(restaurant_named "$client" "Pizzeria Napoli"); dish=$(dish_id "$client" "$rid")
  echo; echo "La carte de Pizzeria Napoli (les prix sont fixés par le serveur) :"
  call GET "$API/restaurants/$rid/dishes" "" "$client"

  echo; echo "########## 2. Créer une commande avec une quantité négative : 422 ##########"
  call POST "$API/restaurants/$rid/orders" "$(items "$dish" -2)" "$client"

  echo; echo "########## 3. Créer une commande en envoyant son propre prix : le prix envoyé est ignoré ##########"
  echo "(le client envoie aussi un nom, un total et un statut : tous ignorés, calculés par le serveur)"
  call POST "$API/restaurants/$rid/orders" "$(items "$dish" 2 ',"name":"Cadeau","price":0.01,"totalPrice":0.01,"status":"DELIVERED"')" "$client"

  echo; echo "########## 4. Un statut de commande qui n'existe pas : 422 ##########"
  local coursier oid; coursier=$(token_for livreur@miamzy.fr "$DEMO_PASSWORD")
  oid=$(curl -s "$API/orders?size=1" -H "Authorization: Bearer $coursier" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4)
  echo "(le livreur de démo, sur une commande qu'il livre)"
  call PATCH "$API/orders/$oid" '{"status":"TELEPORTED"}' "$coursier"

  echo; echo "--- En plus : un plat qui n'est pas à la carte de ce restaurant : 422 ---"
  local other; other=$(dish_id "$client" "$(restaurant_named "$client" "Sushi Kaito")")
  call POST "$API/restaurants/$rid/orders" "$(items "$other" 1)" "$client"
  echo; echo "--- En plus : du JSON illisible reste un 400 (rien n'a pu être lu) ---"
  call POST "$API/restaurants/$rid/orders" '{"items": [' "$client"
}

etape8() {
  echo "===== Étape 8 : une recherche sans injection ====="
  local client; client=$(token_for client2@example.com "$DEMO_PASSWORD")
  echo "--- ?q=piz renvoie les pizzerias ---"
  call GET "$API/restaurants?q=piz" "" "$client"
  echo; echo "--- ?q=' OR '1'='1 renvoie 0 résultat, pas toute la table ---"
  echo "(paramètre envoyé : q=' OR '1'='1, encodé dans l'URL)"
  call GET "$API/restaurants?q=%27%20OR%20%271%27%3D%271" "" "$client"
  echo; echo "--- Contrôle : sans q, la table compte bien plus de restaurants ---"
  call GET "$API/restaurants?size=1" "" "$client"
}

etape10() {
  echo "===== Étape 10 : un jeton partenaire en lecture seule ====="
  local admin client; admin=$(token_for admin@miamzy.fr "$DEMO_PASSWORD"); client=$(token_for client2@example.com "$DEMO_PASSWORD")
  local ra rb; ra=$(restaurant_named "$admin" "Pizzeria Napoli"); rb=$(restaurant_named "$admin" "Sushi Kaito")
  echo "Restaurant autorisé : Pizzeria Napoli ($ra) ; autre restaurant : Sushi Kaito ($rb)"
  echo; echo "--- Un client essaie d'émettre un jeton partenaire : 403 ---"
  call POST "$API/admin/partners/tokens?partnerName=Pirate&restaurantId=$ra" "" "$client"
  echo; echo "--- L'admin émet un jeton pour l'appli de statistiques NutriStats, limité à Pizzeria Napoli ---"
  call POST "$API/admin/partners/tokens?partnerName=NutriStats&restaurantId=$ra" "" "$admin"
  local partner tid; partner=$(body_field token); tid=$(body_field tokenId)
  echo; echo "Contenu du jeton partenaire (ni restaurant ni droit dedans : ils sont relus en base à chaque requête) :"
  show_jwt "$partner"
  echo; echo "########## 1. Lire les commandes de ce restaurant : 200 ##########"
  call GET "$API/restaurants/$ra/orders?size=1" "" "$partner"
  local oid; oid=$(body_field id)
  echo; echo "########## 2. Créer ou payer une commande : 403 ##########"
  call POST "$API/restaurants/$ra/orders" "$(items "$(dish_id "$client" "$ra")" 1)" "$partner"
  call POST "$API/orders/$oid/payments" '{"paymentMethod":"CARD"}' "$partner" "Idempotency-Key: partenaire-$RUN"
  echo; echo "########## 3. Lire les commandes d'un autre restaurant : 403 ##########"
  call GET "$API/restaurants/$rb/orders?size=1" "" "$partner"
  echo; echo "--- Les autres routes de lecture ne lui sont pas ouvertes non plus : 403 ---"
  call GET "$API/orders?size=1" "" "$partner"
  echo; echo "--- Retirer l'accès à ce partenaire sans toucher aux autres ---"
  echo "Un 2e partenaire (RestoDash) reçoit son propre jeton pour le même restaurant :"
  call POST "$API/admin/partners/tokens?partnerName=RestoDash&restaurantId=$ra" "" "$admin"
  local partner2; partner2=$(body_field token)
  echo; echo "L'admin révoque le jeton de NutriStats : 204"
  call DELETE "$API/admin/partners/tokens/$tid" "" "$admin"
  echo; echo "Le jeton de NutriStats, pas encore expiré : 401"
  call GET "$API/restaurants/$ra/orders?size=1" "" "$partner"
  echo; echo "Celui de RestoDash marche toujours : 200"
  call GET "$API/restaurants/$ra/orders?size=1" "" "$partner2"
}

case "$STEP" in
  1) etape1 ;; 2) etape2 ;; 3) etape3 ;; 4) etape4 ;; 5) etape5 ;; 6) etape6 ;;
  expiration) etape_expiration ;;
  7) etape7 ;; 8) etape8 ;; 10) etape10 ;;
  all) etape1; etape2; etape3; etape4; etape5; etape6; etape7; etape8; etape10 ;;
  *) echo "Étape inconnue : $STEP" >&2; exit 1 ;;
esac

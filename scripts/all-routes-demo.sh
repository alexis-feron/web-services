#!/usr/bin/env bash
# Étape 1 : appelle chaque route de l'API avec curl et affiche la requête, le code, les en-têtes utiles et le corps.
# Bloc 2 : chaque appel se fait avec le jeton du bon rôle (admin pour le catalogue, client pour commander, livreur
# pour sa position). Comptes de démo nécessaires : admin@miamzy.fr / miamzy-demo (données de démo du premier démarrage).
# Usage : ./scripts/all-routes-demo.sh [url de base]   (défaut : http://localhost:8080)
# Corps de requête en ASCII seulement (Git Bash sous Windows envoie mal les accents en argument).
BASE=${1:-http://localhost:8080}
API="$BASE/api/v1"
RUN=$(date +%s)
JSON='Content-Type: application/json'
LAST=""

call() { # call METHOD URL [BODY] [TOKEN] [EXTRA_HEADER]
  local method=$1 url=$2 body=$3 token=$4 extra=$5
  echo
  echo "\$ curl -X $method $url${token:+ -H 'Authorization: Bearer ${token:0:16}...'}${extra:+ -H '$extra'}${body:+ -d '$body'}"
  local args=(-s -i -X "$method" "$url")
  [ -n "$body" ] && args+=(-H "$JSON" -d "$body")
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$extra" ] && args+=(-H "$extra")
  LAST=$(curl "${args[@]}" | tr -d '\r')
  echo "$LAST" | grep -iE '^HTTP/|^location:|^content-type:|^retry-after:'
  echo "$LAST" | sed -n '/^$/,$p' | sed '/^$/d' | cut -c1-600
}
id_of() { echo "$LAST" | sed -n '/^$/,$p' | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4; }
token_for() { # token_for EMAIL PASSWORD
  curl -s -X POST "$API/tokens" -H "$JSON" -d "{\"email\":\"$1\",\"password\":\"$2\"}" \
    | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4
}

echo "===== Connexion (bloc 2) ====="
call POST "$API/tokens" '{"email":"admin@miamzy.fr","password":"miamzy-demo"}'
ADMIN=$(token_for admin@miamzy.fr miamzy-demo)

echo; echo "===== Restaurants (lecture : tout utilisateur connecté ; gestion : admin) ====="
call GET "$API/restaurants?size=2" "" "$ADMIN"
call POST "$API/restaurants" '{"name":"Demo Bistrot","address":"1 place Bellecour, 69002 Lyon","phone":"+33 4 72 00 00 00","email":"demo@bistrot.fr"}' "$ADMIN"
RID=$(id_of)
call GET "$API/restaurants/$RID" "" "$ADMIN"
call PATCH "$API/restaurants/$RID" '{"name":"Demo Bistrot Bellecour"}' "$ADMIN"
echo "--- La carte : c'est elle qui fixe les prix (bloc 2, étape 7) ---"
call POST "$API/restaurants/$RID/dishes" '{"name":"Pizza Margherita","price":10.00}' "$ADMIN"
DISH=$(id_of)

echo; echo "===== Consumers (inscription publique, puis chacun son profil) ====="
call POST "$API/consumers" "{\"firstname\":\"Alex\",\"lastname\":\"Demo\",\"email\":\"alex.demo$RUN@example.com\",\"password\":\"motdepasse123\",\"address\":\"5 rue Neuve, 69001 Lyon\",\"phone\":\"+33 6 00 00 00 01\"}"
CID=$(id_of)
CLIENT=$(token_for "alex.demo$RUN@example.com" motdepasse123)
call GET "$API/consumers/$CID" "" "$CLIENT"
call PATCH "$API/consumers/$CID" '{"address":"8 rue Neuve, 69001 Lyon"}' "$CLIENT"

echo; echo "===== Discounts (admin) ====="
call POST "$API/discounts" "{\"discount\":15,\"discountType\":\"PERCENTAGE\",\"code\":\"DEMO$RUN\"}" "$ADMIN"
DID=$(id_of)
call GET "$API/discounts?size=2" "" "$ADMIN"
call GET "$API/discounts/$DID" "" "$ADMIN"

echo; echo "===== Orders (les 5 besoins du sujet, en tant que client) ====="
call GET "$API/restaurants/$RID/dishes" "" "$CLIENT"
call POST "$API/restaurants/$RID/orders" "{\"items\":[{\"dishId\":\"$DISH\",\"quantity\":2}],\"promoCode\":\"demo$RUN\"}" "$CLIENT"
OID=$(id_of)
call GET "$API/orders?size=2" "" "$CLIENT"
call GET "$API/orders/$OID" "" "$CLIENT"
call POST "$API/orders/$OID/payments" '{"paymentMethod":"CARD"}' "$CLIENT" "Idempotency-Key: demo-$RUN"
PID=$(id_of)
call GET "$API/orders/$OID/payments/$PID" "" "$CLIENT"
call GET "$API/admin/orders?size=2" "" "$ADMIN"

echo; echo "===== Coursiers (créés par l'admin ; chacun gère son profil et sa position) ====="
call POST "$API/coursiers" "{\"firstname\":\"Yanis\",\"lastname\":\"Demo\",\"email\":\"yanis.demo$RUN@miamzy.fr\",\"password\":\"motdepasse123\",\"phone\":\"+33 7 00 00 00 01\"}" "$ADMIN"
KID=$(id_of)
COURSIER=$(token_for "yanis.demo$RUN@miamzy.fr" motdepasse123)
call GET "$API/coursiers/$KID" "" "$CLIENT"
call PATCH "$API/coursiers/$KID" '{"phone":"+33 7 00 00 00 02"}' "$COURSIER"
call PUT "$API/coursiers/$KID/position" '{"latitude":45.7578,"longitude":4.8320}' "$COURSIER"
call GET "$API/coursiers/$KID/position" "" "$COURSIER"
echo
echo "\$ curl -N --max-time 2 $API/coursiers/$KID/position-events -H 'Authorization: Bearer ...'"
curl -s -N --max-time 2 -H 'Accept: text/event-stream' -H "Authorization: Bearer $ADMIN" "$API/coursiers/$KID/position-events"; echo

echo; echo "===== Livraison (livreur de démo) ====="
LIVREUR=$(token_for livreur@miamzy.fr miamzy-demo)
DELIVERING=$(curl -s "$API/orders?size=100" -H "Authorization: Bearer $LIVREUR" \
  | grep -o '"id":"[^"]*","name":"[^"]*","price":[0-9.]*,"totalPrice":[0-9.]*,"status":"DELIVERING"' | head -1 | cut -d'"' -f4)
[ -n "$DELIVERING" ] && call PATCH "$API/orders/$DELIVERING" '{"status":"DELIVERED"}' "$LIVREUR"

echo; echo "===== Suppressions ====="
call DELETE "$API/coursiers/$KID" "" "$ADMIN"
call DELETE "$API/discounts/$DID" "" "$ADMIN"     # utilisee par une commande : 409
call DELETE "$API/consumers/$CID" "" "$CLIENT"    # a passe une commande : 409
call DELETE "$API/restaurants/$RID" "" "$ADMIN"   # a des commandes : 409
call POST "$API/discounts" '{"discount":2.00,"discountType":"FIXED"}' "$ADMIN"
call DELETE "$API/discounts/$(id_of)" "" "$ADMIN"
call POST "$API/consumers" "{\"firstname\":\"Temp\",\"lastname\":\"Demo\",\"email\":\"temp$RUN@example.com\",\"password\":\"motdepasse123\"}"
TEMP=$(id_of)
call DELETE "$API/consumers/$TEMP" "" "$(token_for "temp$RUN@example.com" motdepasse123)"

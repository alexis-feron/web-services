#!/usr/bin/env bash
# Étape 1 : appelle chaque route de l'API avec curl et affiche la requête, le code, les en-têtes utiles et le corps.
# Usage : ./scripts/all-routes-demo.sh [url de base]   (défaut : http://localhost:8080)
# Corps de requête en ASCII seulement (Git Bash sous Windows envoie mal les accents en argument).
BASE=${1:-http://localhost:8080}
API="$BASE/api/v1"
RUN=$(date +%s)
JSON='Content-Type: application/json'
LAST=""

call() { # call METHOD URL [BODY] [EXTRA_HEADER]
  local method=$1 url=$2 body=$3 extra=$4
  echo
  echo "\$ curl -X $method $url${body:+ -d '$body'}${extra:+ -H '$extra'}"
  local args=(-s -i -X "$method" "$url")
  [ -n "$body" ] && args+=(-H "$JSON" -d "$body")
  [ -n "$extra" ] && args+=(-H "$extra")
  LAST=$(curl "${args[@]}" | tr -d '\r')
  echo "$LAST" | grep -iE '^HTTP/|^location:|^content-type:|^retry-after:'
  echo "$LAST" | sed -n '/^$/,$p' | sed '/^$/d' | cut -c1-600
}
id_of() { echo "$LAST" | sed -n '/^$/,$p' | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4; }

echo "===== Restaurants ====="
call GET "$API/restaurants?size=2"
call POST "$API/restaurants" '{"name":"Demo Bistrot","address":"1 place Bellecour, 69002 Lyon","phone":"+33 4 72 00 00 00","email":"demo@bistrot.fr"}'
RID=$(id_of)
call GET "$API/restaurants/$RID"
call PATCH "$API/restaurants/$RID" '{"name":"Demo Bistrot Bellecour"}'

echo; echo "===== Consumers ====="
call POST "$API/consumers" "{\"firstname\":\"Alex\",\"lastname\":\"Demo\",\"email\":\"alex.demo$RUN@example.com\",\"password\":\"motdepasse123\",\"address\":\"5 rue Neuve, 69001 Lyon\",\"phone\":\"+33 6 00 00 00 01\"}"
CID=$(id_of)
call GET "$API/consumers/$CID"
call PATCH "$API/consumers/$CID" '{"address":"8 rue Neuve, 69001 Lyon"}'

echo; echo "===== Discounts ====="
call POST "$API/discounts" "{\"discount\":15,\"discountType\":\"PERCENTAGE\",\"code\":\"DEMO$RUN\"}"
DID=$(id_of)
call GET "$API/discounts?size=2"
call GET "$API/discounts/$DID"

echo; echo "===== Orders (les 5 besoins du sujet) ====="
call POST "$API/restaurants/$RID/orders" "{\"name\":\"2x Pizza Margherita\",\"price\":20.00,\"consumerId\":\"$CID\",\"promoCode\":\"demo$RUN\"}"
OID=$(id_of)
call GET "$API/orders?size=2"
call GET "$API/orders/$OID"
call POST "$API/orders/$OID/payments" '{"paymentMethod":"CARD"}' "Idempotency-Key: demo-$RUN"
PID=$(id_of)
call GET "$API/orders/$OID/payments/$PID"

echo; echo "===== Coursiers ====="
call POST "$API/coursiers" "{\"firstname\":\"Yanis\",\"lastname\":\"Demo\",\"email\":\"yanis.demo$RUN@miamzy.fr\",\"password\":\"motdepasse123\",\"phone\":\"+33 7 00 00 00 01\"}"
KID=$(id_of)
call GET "$API/coursiers/$KID"
call PATCH "$API/coursiers/$KID" '{"phone":"+33 7 00 00 00 02"}'
call PUT "$API/coursiers/$KID/position" '{"latitude":45.7578,"longitude":4.8320}'
call GET "$API/coursiers/$KID/position"
echo
echo "\$ curl -N --max-time 2 $API/coursiers/$KID/position-events"
curl -s -N --max-time 2 -H 'Accept: text/event-stream' "$API/coursiers/$KID/position-events"; echo

echo; echo "===== Suppressions ====="
call DELETE "$API/coursiers/$KID"
call DELETE "$API/discounts/$DID"     # utilisee par une commande : 409
call DELETE "$API/consumers/$CID"     # a passe une commande : 409
call DELETE "$API/restaurants/$RID"   # a des commandes : 409
call POST "$API/discounts" '{"discount":2.00,"discountType":"FIXED"}'
call DELETE "$API/discounts/$(id_of)"
call POST "$API/consumers" "{\"firstname\":\"Temp\",\"lastname\":\"Demo\",\"email\":\"temp$RUN@example.com\",\"password\":\"motdepasse123\"}"
call DELETE "$API/consumers/$(id_of)"

#!/usr/bin/env bash
# Étape 6 : envoie 200 requêtes d'un premier client, compte les 200 et les 429,
# puis vérifie qu'un deuxième client (autre adresse IP) n'est pas bloqué.
# Usage : ./scripts/rate-limit-demo.sh [url de base]   (défaut : http://localhost:8080)
BASE=${1:-http://localhost:8080}
HOST_PORT=${BASE#http://}
PORT=${HOST_PORT##*:}
# Bloc 2 : les routes demandent un jeton. On se connecte une fois avec un compte de démo, depuis une autre adresse
# (::1) pour ne pas entamer le seau de 127.0.0.1. La limite par IP passe avant la vérification du jeton.
TOKEN=$(curl -s -X POST "http://[::1]:$PORT/api/v1/tokens" -H 'Content-Type: application/json' \
  -d '{"email":"client1@example.com","password":"miamzy-demo"}' | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4)
AUTH="Authorization: Bearer $TOKEN"

ok=0; limited=0
for i in $(seq 1 200); do
  code=$(curl -s -o /dev/null -w '%{http_code}' -H "$AUTH" "http://127.0.0.1:$PORT/api/v1/restaurants")
  case "$code" in
    200) ok=$((ok + 1)) ;;
    429) limited=$((limited + 1)) ;;
    *) echo "réponse inattendue : $code" ;;
  esac
done
echo "Client 1 (127.0.0.1) : 200 requêtes -> $ok x 200, $limited x 429"

echo
echo "Réponse 429 du client 1 :"
curl -s -i -H "$AUTH" "http://127.0.0.1:$PORT/api/v1/restaurants" | grep -iE '^HTTP|^retry-after|^content-type|^\{'

echo
echo "Client 2 (::1, autre adresse IP), pendant que le client 1 est bloqué :"
curl -s -o /dev/null -w 'HTTP %{http_code}\n' -H "$AUTH" "http://[::1]:$PORT/api/v1/restaurants"

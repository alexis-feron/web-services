#!/usr/bin/env bash
# Étape 9 (bonus) : deux livreurs simulés.
#  - l'admin suit le livreur 2 en temps réel (Server-Sent Events) ;
#  - le livreur 1 a un téléphone qui bugue : 50 positions par seconde pendant 2 secondes ;
#  - le livreur 2 envoie normalement une position toutes les 5 secondes.
# Usage : ./scripts/livreurs-demo.sh [url de base]   (défaut : http://localhost:8080)
BASE=${1:-http://localhost:8080}
API="$BASE/api/v1"
RUN=$(date +%s)
OUT=$(mktemp -d)

# Bloc 2 : l'admin crée les livreurs ; chaque livreur envoie sa position avec son propre jeton.
token_for() {
  curl -s -X POST "$API/tokens" -H 'Content-Type: application/json' -d "{\"email\":\"$1\",\"password\":\"$2\"}" \
    | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4
}
ADMIN=$(token_for admin@miamzy.fr miamzy-demo)
new_coursier() {
  curl -s -X POST "$API/coursiers" -H 'Content-Type: application/json' -H "Authorization: Bearer $ADMIN" \
    -d "{\"firstname\":\"$1\",\"lastname\":\"Simule\",\"email\":\"$1.$RUN@miamzy.fr\",\"password\":\"motdepasse123\"}" \
    | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4
}
L1=$(new_coursier livreur1); T1=$(token_for "livreur1.$RUN@miamzy.fr" motdepasse123)
L2=$(new_coursier livreur2); T2=$(token_for "livreur2.$RUN@miamzy.fr" motdepasse123)
echo "Livreur 1 (téléphone qui bugue) : $L1"
echo "Livreur 2 (normal)              : $L2"

# Le suivi en SSE pendant toute la démo. Un client ne peut suivre que le livreur qui lui livre une commande en cours ;
# ces livreurs simulés n'ont pas de commande, c'est donc l'admin qui suit le livreur 2.
curl -s -N --max-time 13 -H 'Accept: text/event-stream' -H "Authorization: Bearer $ADMIN" "$API/coursiers/$L2/position-events" > "$OUT/sse.txt" &
SSE=$!
sleep 1

# Livreur 1 : 50 positions/s pendant 2 s (100 envois)
( for s in 1 2; do
    for i in $(seq 1 50); do
      curl -s -o /dev/null -w '%{http_code} %{time_total}\n' -X PUT "$API/coursiers/$L1/position" \
        -H 'Content-Type: application/json' -H "Authorization: Bearer $T1" -d "{\"latitude\":45.76$i,\"longitude\":4.83$i}" &
      sleep 0.02
    done
  done; wait ) > "$OUT/l1.txt" &
BUGGY=$!

# Livreur 2 : une position toutes les 5 s (3 envois), en même temps que le livreur 1 s'emballe
lat=(45.7500 45.7520 45.7545)
for k in 0 1 2; do
  curl -s -o /dev/null -w '%{http_code} %{time_total}\n' -X PUT "$API/coursiers/$L2/position" \
    -H 'Content-Type: application/json' -H "Authorization: Bearer $T2" -d "{\"latitude\":${lat[$k]},\"longitude\":4.8500}" >> "$OUT/l2.txt"
  [ $k -lt 2 ] && sleep 5
done
wait $BUGGY; wait $SSE

echo
echo "Livreur 1 : $(wc -l < "$OUT/l1.txt") envois -> $(grep -c '^200' "$OUT/l1.txt") x 200, $(grep -c '^429' "$OUT/l1.txt") x 429"
echo "Livreur 2 : $(wc -l < "$OUT/l2.txt") envois -> $(grep -c '^200' "$OUT/l2.txt") x 200, $(grep -c '^429' "$OUT/l2.txt") x 429"
echo "Livreur 2, temps de réponse (s) : $(cut -d' ' -f2 "$OUT/l2.txt" | tr '\n' ' ')"
echo
echo "Événements reçus par le client qui suit le livreur 2 (SSE) :"
grep -E '^(event|data):' "$OUT/sse.txt"
rm -rf "$OUT"

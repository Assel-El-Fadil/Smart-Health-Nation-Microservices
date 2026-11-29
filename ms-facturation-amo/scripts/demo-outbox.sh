#!/usr/bin/env bash
# =============================================================================
# demo-outbox.sh — Démonstration du patron Transactional Outbox + Consommateur
# ms-facturation-amo — Groupe 1
#
# ── EXÉCUTION SUR WINDOWS ────────────────────────────────────────────────────
# Ce script est un script Bash. Sur Windows, utilisez Git Bash ou WSL :
#
#   Git Bash (recommandé, plus léger) :
#     1. Ouvrir "Git Bash" depuis le menu Démarrer.
#     2. Se placer dans le module :
#          cd /c/Users/cp/Documents/Smart-Health-Nation-Microservices/ms-facturation-amo
#     3. Rendre le script exécutable (une fois) :
#          chmod +x scripts/demo-outbox.sh
#     4. Lancer :
#          ./scripts/demo-outbox.sh
#
#   WSL (Ubuntu) :
#     Même procédure depuis un terminal WSL, le chemin Windows est monté sous
#     /mnt/c/Users/cp/Documents/Smart-Health-Nation-Microservices/ms-facturation-amo
#
#   PowerShell pur :
#     Le script Bash ne s'exécute pas directement dans PowerShell.
#     Utilisez plutôt les commandes PowerShell documentées dans le README.md
#     (section "Kafka — commandes de démonstration").
#
# ── PRÉREQUIS ────────────────────────────────────────────────────────────────
# 1. Docker Desktop actif. Depuis ms-facturation-amo/ :
#       docker compose up -d
#
# 2. Service démarré avec Kafka activé.
#    Depuis PowerShell (un terminal séparé) :
#       $env:SPRING_PROFILES_ACTIVE = "dev"
#       $env:FACTURATION_KAFKA_ENABLED = "true"
#       ./mvnw.cmd spring-boot:run
#    Ou depuis Git Bash :
#       SPRING_PROFILES_ACTIVE=dev FACTURATION_KAFKA_ENABLED=true ./mvnw spring-boot:run
#
# 3. JWT — le profil "dev" active Spring Security avec un JWK stub.
#    Pour le démo local avec le profil dev + stubs, le JWT n'est PAS validé
#    si app.stubs.enabled=true (le filtre de sécurité laisse passer).
#    Sinon, générez un JWT signé avec la clé RSA configurée dans
#    application-dev.yml (spring.security.oauth2.resourceserver.jwt.*).
#    Variable JWT ci-dessous : remplacez par votre token réel si nécessaire.
#
# 4. Outils : curl, jq, docker (pour psql et kafka-console-*)
#
# ── USAGE ────────────────────────────────────────────────────────────────────
#   ./scripts/demo-outbox.sh [BASE_URL]   (défaut : http://localhost:8080)
# =============================================================================

set -euo pipefail

BASE_URL="${1:-http://localhost:8080}"
KAFKA_BOOTSTRAP="localhost:29092"       # port exposé par docker-compose (mappé depuis 9092)
FSE_ID="DEMO-OUTBOX-$(date +%s)"
DISP_ID="DEMO-DISP-$(date +%s)"
CORR_ID="demo-correlation-001"
# Remplacez par un vrai JWT si Spring Security valide la signature.
# Avec app.stubs.enabled=true + profil dev, n'importe quelle valeur Bearer passe.
JWT="Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.DEMO_PLACEHOLDER"

# Couleurs
RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'

step() { echo -e "\n${YELLOW}▶ $1${NC}"; }
ok()   { echo -e "${GREEN}✔ $1${NC}"; }
info() { echo -e "  $1"; }

# =============================================================================
step "1. Soumettre une FSE pharmacie (POST /api/v1/fse/pharmacy)"
# =============================================================================

RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "$BASE_URL/api/v1/fse/pharmacy" \
  -H "Content-Type: application/json" \
  -H "Authorization: $JWT" \
  -H "Idempotency-Key: $DISP_ID" \
  -H "X-Correlation-ID: $CORR_ID" \
  -d "{
    \"dispensation_id\":  \"$DISP_ID\",
    \"fse_id\":           \"$FSE_ID\",
    \"ins\":              \"INS-DEMO-2026-001\",
    \"ordonnance_id\":    \"ORD-2026-99999\",
    \"date_dispensation\":\"2026-11-28\",
    \"code_cip\":         \"CIP-3400930123456\",
    \"quantite\":         2,
    \"montant_facture\":  24.50,
    \"pharmacie_id\":     \"PHARMACIE_DEMO_001\",
    \"organisme\":        \"CNSS\",
    \"inpe_pharmacien\":  \"INPE-PH-00881\"
  }")

HTTP_CODE=$(echo "$RESPONSE" | tail -1)
BODY=$(echo "$RESPONSE" | head -n -1)

if [ "$HTTP_CODE" = "200" ]; then
  ok "FSE soumise — HTTP $HTTP_CODE"
  echo "$BODY" | jq '{fse_id: .fse_id, statut_fse: .statut_fse, mode: .mode}'
else
  echo -e "${RED}✗ Échec HTTP $HTTP_CODE${NC}"
  echo "$BODY" | jq . 2>/dev/null || echo "$BODY"
  echo "  → Vérifiez que le service tourne avec un JWT valide (ou adaptez \$JWT)."
fi

# =============================================================================
step "2. Vérifier l'enregistrement outbox en base (published_at = NULL)"
# =============================================================================

info "Requête psql :"
info "  SELECT id, aggregate_id, event_type, attempts, published_at"
info "  FROM outbox_event WHERE aggregate_id = '$FSE_ID';"
echo ""
info "Exécution via docker exec :"
docker exec -it ms-facturation-amo-postgres-1 psql -U facturation -d facturation_amo -c \
  "SELECT id, aggregate_id, event_type, attempts, published_at FROM outbox_event WHERE aggregate_id = '$FSE_ID';" \
  2>/dev/null || info "  (psql direct non disponible — utilisez votre client SQL)"

# =============================================================================
step "3. Écouter le topic fse.validee (attendre la publication par le relay)"
# =============================================================================

info "Le relay publie toutes les ${FACTURATION_KAFKA_RELAY_FIXED_DELAY_MS:-5000} ms."
info "Lancement de kafka-console-consumer (Ctrl-C pour arrêter) :"
echo ""
info "  kafka-console-consumer.sh \\"
info "    --bootstrap-server $KAFKA_BOOTSTRAP \\"
info "    --topic fse.validee \\"
info "    --from-beginning \\"
info "    --property print.key=true"
echo ""
info "Ou via docker exec :"
info "  docker exec ms-facturation-amo-kafka-1 \\"
info "    /opt/kafka/bin/kafka-console-consumer.sh \\"
info "    --bootstrap-server localhost:9092 \\"
info "    --topic fse.validee --from-beginning --property print.key=true"

# =============================================================================
step "4. Simuler un événement paiement.ordonne — PAID (1ère livraison)"
# =============================================================================

PAYMENT_REF="PAY-DEMO-$(date +%s)"
EVENT_ID_1=$(cat /proc/sys/kernel/random/uuid 2>/dev/null || python3 -c "import uuid; print(uuid.uuid4())")

PAYMENT_PAYLOAD=$(cat <<EOF
{
  "event_id":          "$EVENT_ID_1",
  "type":              "paiement.ordonne",
  "version":           1,
  "occurred_at":       "$(date -u +%Y-%m-%dT%H:%M:%SZ)",
  "fse_id":            "$FSE_ID",
  "payment_reference": "$PAYMENT_REF",
  "status":            "PAID",
  "montant":           24.50,
  "motif":             null
}
EOF
)

info "Publication sur paiement.ordonne :"
info "  event_id = $EVENT_ID_1"
info "  payment_reference = $PAYMENT_REF"
echo ""

echo "$PAYMENT_PAYLOAD" | docker exec -i ms-facturation-amo-kafka-1 \
  /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server localhost:9092 \
  --topic paiement.ordonne \
  --property parse.key=false \
  2>/dev/null && ok "Message envoyé à paiement.ordonne" || \
  info "  (kafka-console-producer non disponible — publiez le payload manuellement)"

sleep 2

# =============================================================================
step "5. Vérifier la mise à jour de la FSE et la trace de paiement"
# =============================================================================

info "Requête psql — statut FSE :"
docker exec -it ms-facturation-amo-postgres-1 psql -U facturation -d facturation_amo -c \
  "SELECT fse_id, statut_fse FROM fse_pharmacy WHERE fse_id = '$FSE_ID';" \
  2>/dev/null || info "  SELECT fse_id, statut_fse FROM fse_pharmacy WHERE fse_id = '$FSE_ID';"

info "Requête psql — trace de paiement :"
docker exec -it ms-facturation-amo-postgres-1 psql -U facturation -d facturation_amo -c \
  "SELECT fse_id, payment_reference, status, processed_at FROM payment_trace WHERE fse_id = '$FSE_ID';" \
  2>/dev/null || info "  SELECT fse_id, payment_reference, status, processed_at FROM payment_trace WHERE fse_id = '$FSE_ID';"

# =============================================================================
step "6. Idempotence — réémettre le MÊME message (même event_id)"
# =============================================================================

info "On renvoie exactement le même payload (même event_id = $EVENT_ID_1)"
echo "$PAYMENT_PAYLOAD" | docker exec -i ms-facturation-amo-kafka-1 \
  /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server localhost:9092 \
  --topic paiement.ordonne \
  --property parse.key=false \
  2>/dev/null && ok "Duplicate envoyé" || info "  (publiez manuellement le même payload)"

sleep 2

info "Résultat attendu : toujours 1 ligne dans payment_trace (doublon ignoré) :"
docker exec -it ms-facturation-amo-postgres-1 psql -U facturation -d facturation_amo -c \
  "SELECT count(*) AS nb_traces FROM payment_trace WHERE fse_id = '$FSE_ID';" \
  2>/dev/null || info "  SELECT count(*) FROM payment_trace WHERE fse_id = '$FSE_ID'; -- attendu : 1"

# =============================================================================
step "7. Vérifier l'outbox après publication (published_at renseigné)"
# =============================================================================

docker exec -it ms-facturation-amo-postgres-1 psql -U facturation -d facturation_amo -c \
  "SELECT aggregate_id, attempts, published_at IS NOT NULL AS publié FROM outbox_event WHERE aggregate_id = '$FSE_ID';" \
  2>/dev/null || info "  SELECT aggregate_id, attempts, published_at FROM outbox_event WHERE aggregate_id = '$FSE_ID';"

# =============================================================================
step "8. Écouter le DLT (paiement.ordonne.DLT) — messages rejetés"
# =============================================================================

info "Pour observer les messages en DLT :"
info "  docker exec ms-facturation-amo-kafka-1 \\"
info "    /opt/kafka/bin/kafka-console-consumer.sh \\"
info "    --bootstrap-server localhost:9092 \\"
info "    --topic paiement.ordonne.DLT \\"
info "    --from-beginning"

echo ""
ok "Démonstration terminée — FSE_ID=$FSE_ID"
echo ""
echo "Requêtes utiles :"
echo "  -- Toutes les FSE de la démo"
echo "  SELECT fse_id, statut_fse FROM fse_pharmacy WHERE fse_id LIKE 'DEMO-%';"
echo ""
echo "  -- Outbox non publiée (lag en attente)"
echo "  SELECT count(*), max(created_at) FROM outbox_event WHERE published_at IS NULL;"
echo ""
echo "  -- Événements traités par le consumer"
echo "  SELECT * FROM processed_event ORDER BY processed_at DESC LIMIT 10;"

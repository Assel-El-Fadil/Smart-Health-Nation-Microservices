#!/usr/bin/env bash
# Adds a batch of 11 demonstration cases to ms-ia-fraude (10 "En revue", 1 auto-approved).
# Each FSE goes through the service's own analysis and is stored the normal way,
# tagged DEMO-<batch>-... with the demonstration flag. Safe to run again: each run
# adds a new batch, nothing is deleted or modified.
#
# Usage, on the G1 machine (container must be running):
#   scripts/seed-fraude-demo.sh [container]      # default container: ms-ia-fraude
set -euo pipefail
CONTAINER="${1:-ms-ia-fraude}"

docker exec -i -w /app/ms-ia-fraude "$CONTAINER" python - <<'PY'
from decimal import Decimal
from uuid import uuid4
from main import FSE, FSE_DEMO, executer_controle_fse
from decisions import destination_decisions, orienter_fse

lot = uuid4().hex[:6].upper()
session = f"demo-seed-{lot}"
destination = destination_decisions()
cas = [(f, "consultation_trouvee") for f in FSE_DEMO]
cas += [({**FSE_DEMO[0], "fse_id": f"{FSE_DEMO[0]['fse_id']}-PH{i}"}, "consultation_absente") for i in (1, 2)]
for brut, scenario in cas:
    fse = FSE.model_validate({**brut, "fse_id": f"DEMO-{lot}-{brut['fse_id']}"})
    fse.base_tnr = 150.0
    resultat = executer_controle_fse(fse, historique=destination, session=session, scenario_dpi=scenario)
    dossier = orienter_fse(destination, fse.fse_id, resultat.model_dump(mode="json"), Decimal("105.0"),
                           fse.model_dump(mode="json"), demonstration=True)
    print(f"{fse.fse_id:40} {resultat.statut:7} -> {dossier.get('statut')}  {resultat.motif[:70]}")
print(f"Batch {lot}: {len(cas)} cases added.")
PY

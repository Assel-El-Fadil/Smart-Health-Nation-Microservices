/** Pages communes : indicateurs, compréhension du service, contrat API, design system. */
import { useState } from "react";
import { ENDPOINTS, PREFIXE } from "../api";
import {
  GRAVITES,
  GRAVITE_LIBELLE,
  MINUTE,
  STATUTS_INCIDENT,
  STATUT_LIBELLE,
  STATUT_TON,
  TYPES_INCIDENT,
  TYPE_LIBELLE,
  dureeLisible,
  nomEtablissement,
} from "../domain";
import { DevNote, Logo, PageHead, StatCard } from "../layout";
import { useStore } from "../store";
import { Badge, Button, Card, Deadline, Icon, Select, SeverityBadge, Status, Text } from "../ui";

/* ================================================================== */
/* Indicateurs (loi 05-20)                                              */
/* ================================================================== */

export function Indicateurs() {
  const s = useStore();
  const [jours, setJours] = useState("30");
  const depuis = Date.now() - Number(jours) * 1440 * MINUTE;
  // Un RSSI ne reçoit que les chiffres de son établissement actif (filtrage fait par le serveur).
  const rssi = s.espace === "RSSI";
  const etab = s.compte?.etablissement_actif ?? null;
  const inc = s.incidents.filter((i) => new Date(i.date_declaration).getTime() >= depuis && (!rssi || i.etablissement_id === etab));
  const qualifies = inc.filter((i) => i.date_qualification);
  const dansDelai = qualifies.filter((i) => i.date_qualification! <= i.echeance_qualification);
  const delaiMoyen = qualifies.length
    ? qualifies.reduce((t, i) => t + new Date(i.date_qualification!).getTime() - new Date(i.date_declaration).getTime(), 0) / qualifies.length
    : 0;
  const recos = s.recommandations.filter((r) => inc.some((i) => i.numero === r.incident_numero));
  const confirmees = recos.filter((r) => r.statut === "CONFIRMEE");
  const pct = (a: number, b: number) => (b ? `${Math.round((a / b) * 1000) / 10} %` : "—");
  const parType = TYPES_INCIDENT.map((t) => ({ t, n: inc.filter((i) => i.type === t).length })).filter((x) => x.n);
  const parEtab = Object.entries(inc.reduce<Record<string, number>>((a, i) => ({ ...a, [nomEtablissement(i.etablissement_id)]: (a[nomEtablissement(i.etablissement_id)] ?? 0) + 1 }), {})).sort((a, b) => b[1] - a[1]);
  const parGravite = GRAVITES.map((g) => ({ g, n: inc.filter((i) => i.gravite === g).length }));
  const max = Math.max(1, ...parType.map((x) => x.n), ...parEtab.map((x) => x[1]), ...parGravite.map((x) => x.n));
  return (
    <>
      <PageHead
        eyebrow={rssi ? `LOI 05-20 · ${nomEtablissement(etab).toUpperCase()}` : "LOI 05-20 · PILOTAGE"}
        title={rssi ? "Indicateurs de mon établissement" : "Indicateurs et rapports"}
        subtitle={
          rssi
            ? "Incidents de votre établissement actif uniquement ; les chiffres nationaux sont réservés au CERT."
            : "Calculés par S3 à partir des incidents ; aucune donnée médicale."
        }
        action={
          rssi ? undefined : (
            <Button icon="download" onClick={() => s.toast(`Rapport PDF généré (GET ${PREFIXE}/indicateurs/rapport.pdf?du=…&au=…).`)}>
              Exporter le rapport (PDF)
            </Button>
          )
        }
      />
      <div className="period-bar">
        <Select
          label="Période"
          value={jours}
          options={[
            { value: "7", label: "7 derniers jours" },
            { value: "30", label: "30 derniers jours" },
            { value: "90", label: "90 derniers jours" },
          ]}
          onChange={setJours}
        />
        <Badge tone="neutral" icon="lock">
          {rssi
            ? `Périmètre : ${nomEtablissement(etab)} (claim etablissement_actif)`
            : "Lecture : ANALYSTE_CERT, SUPER_ADMIN ; un RSSI ne voit que son établissement"}
        </Badge>
      </div>
      <div className="stats-grid four">
        <StatCard label="Respect du délai de qualification" value={pct(dansDelai.length, qualifies.length)} note="Objectif ≥ 95 % (4 h / 30 min)" tone={qualifies.length && dansDelai.length / qualifies.length >= 0.95 ? "safe" : "warn"} />
        <StatCard label="Incidents déclarés ou détectés" value={String(inc.length)} note={`${inc.filter((i) => i.gravite === "CRITIQUE").length} critiques · ${inc.filter((i) => i.statut === "FAUSSE_ALERTE").length} fausses alertes`} />
        <StatCard label="Délai moyen de qualification" value={dureeLisible(delaiMoyen)} note={`${qualifies.length} incidents qualifiés`} />
        <StatCard label="Recommandations confirmées" value={pct(confirmees.length, recos.filter((r) => r.statut !== "ANNULEE").length)} note={`${recos.filter((r) => r.statut === "BLOQUEE").length} bloquée(s)`} />
      </div>
      <div className="report-grid">
        <Card>
          <h2 className="section-title">Incidents par type</h2>
          {parType.map(({ t, n }) => (
            <div className="hbar" key={t}>
              <span>{TYPE_LIBELLE[t]}</span>
              <i><b style={{ width: `${(n / max) * 100}%` }} /></i>
              <strong>{n}</strong>
            </div>
          ))}
        </Card>
        <Card>
          <h2 className="section-title">Incidents par gravité</h2>
          {parGravite.map(({ g, n }) => (
            <div className="hbar" key={g}>
              <span>{GRAVITE_LIBELLE[g]}</span>
              <i><b style={{ width: `${(n / max) * 100}%` }} /></i>
              <strong>{n}</strong>
            </div>
          ))}
        </Card>
        {!rssi && (
          <Card>
            <h2 className="section-title">Incidents par établissement</h2>
            {parEtab.map(([nom, n]) => (
              <div className="hbar" key={nom}>
                <span>{nom}</span>
                <i><b style={{ width: `${(n / max) * 100}%` }} /></i>
                <strong>{n}</strong>
              </div>
            ))}
          </Card>
        )}
        {inc.length === 0 && (
          <div className="empty-state">
            <Icon name="chart" size={30} />
            <Text className="strong">Aucun incident sur la période</Text>
          </div>
        )}
        <Card>
          <h2 className="section-title">Obligations légales</h2>
          <div className="meta-grid">
            <div><Text>Avis CNDP (loi 09-08)</Text><strong>{inc.filter((i) => i.cloture?.notification_cndp).length}</strong></div>
            <div><Text>Signalements maCERT national</Text><strong>{inc.filter((i) => i.cloture?.signalement_macert_national).length}</strong></div>
            <div><Text>Notifications M2 vers S2</Text><strong>{inc.filter((i) => i.notification_m2.statut !== "NON_APPLICABLE").length}</strong></div>
            <div><Text>Enquêtes M4</Text><strong>{inc.reduce((t, i) => t + i.audits.length, 0)}</strong></div>
          </div>
        </Card>
      </div>
      <DevNote title="Indicateurs" api={rssi ? ["indicateurs"] : ["indicateurs", "rapport-pdf"]}>
        GET /indicateurs?du=&au= renvoie les agrégats ; le PDF est produit par le serveur (même période). Pour un
        RSSI, le serveur limite les chiffres à son établissement.
      </DevNote>
    </>
  );
}

/* ================================================================== */
/* Comprendre le service                                                */
/* ================================================================== */

export function Comprendre() {
  const s = useStore();
  const parcours = [
    {
      id: "A",
      titre: "Fausse alerte publique",
      numero: "INC-2026-0571",
      etapes: ["G2 envoie FAUSSE_ALERTE_PUBLIQUE", "G1 : échecs sur le même compte → regroupée", "Qualification critique (30 min)", "Recommandations G2 (démenti) + G1 (suspension)", "Confirmations des référents → clôture"],
    },
    {
      id: "B",
      titre: "IA défaillante",
      numero: "INC-2026-0590",
      etapes: ["Déclaration du RSSI (INCIDENT_IA)", "Qualification grave + lecture S1", "M2 envoyé à S2 → accusé", "Recommandation au CHU · décision S2", "Confirmation du RSSI → clôture"],
    },
    {
      id: "C",
      titre: "Compte compromis",
      numero: "INC-2026-0594",
      etapes: ["ms-ia-fraude : COMPTE_COMPROMIS", "S4 : ACCES_ANORMAL même compte → regroupée", "Enquête M4 : pic à 3 h", "Recommandation G1 (bloquée puis confirmée)", "Avis CNDP si fuite → clôture"],
    },
  ];
  return (
    <>
      <PageHead
        eyebrow="COMPRENDRE LE SERVICE"
        title="Un centre de coordination, pas un opérateur"
        subtitle="maCERT-Santé reçoit, regroupe, qualifie, enquête et recommande. Les services et les hôpitaux appliquent, puis confirment."
      />
      <Card className="relations">
        <div className="relation-center">
          <div className="center-logo">
            <Logo compact />
          </div>
          <strong>maCERT-Santé</strong>
          <span>S3 · ms-macert-soc · :8011</span>
        </div>
        <div className="relation-node n1">
          <Icon name="lock" />
          <strong>G1 · Identité</strong>
          <span>JWT (JWKS), jeton système, référents</span>
        </div>
        <div className="relation-node n2">
          <Icon name="shield" />
          <strong>S2 · Certification</strong>
          <span>M2 (REST + outbox) ⇄ décision</span>
        </div>
        <div className="relation-node n3">
          <Icon name="file" />
          <strong>S4 · Dossier patient</strong>
          <span>M4 AuditEvent + alertes</span>
        </div>
        <div className="relation-node n4">
          <Icon name="brain" />
          <strong>S1 · Registre IA</strong>
          <span>Lecture non bloquante (2 s)</span>
        </div>
        <div className="relation-node n5">
          <Icon name="server" />
          <strong>Porte commune</strong>
          <span>7 sources (G1, G2, G3, G5, S4) → POST /evenements</span>
        </div>
        <svg className="relation-lines" viewBox="0 0 900 380" aria-hidden>
          <path d="M450 190 170 75M450 190 735 70M450 190 755 310M450 190 170 310M450 190 450 345" />
        </svg>
      </Card>
      <Card className="lifecycle">
        <h2 className="section-title">Cycle de vie d’un incident</h2>
        <div className="life-flow">
          {(["DECLARE", "QUALIFIE", "EN_TRAITEMENT", "EN_ATTENTE_CONFIRMATION", "CLOS"] as const).map((st, i) => (
            <div key={st}>
              <span>{i + 1}</span>
              <strong>{STATUT_LIBELLE[st]}</strong>
              <small>
                {
                  [
                    "≤ 4 h (30 min si critique)",
                    "Justification obligatoire",
                    "Enquête ou recommandation",
                    "Recommandations envoyées",
                    "Tout confirmé",
                  ][i]
                }
              </small>
              {i < 4 && <Icon name="chevron" />}
            </div>
          ))}
        </div>
        <div className="false-branch">
          <Icon name="chevron" />
          <Status tone="gray">Fausse alerte</Status>
        </div>
        <ul className="rules-list muted">
          <li>« Fausse alerte » n’est possible que depuis « Déclaré » (justification obligatoire).</li>
          <li>Une recommandation bloquée ou ajoutée ramène « En attente de confirmation » à « En traitement ».</li>
          <li>La clôture exige que toutes les recommandations soient confirmées ou annulées.</li>
        </ul>
      </Card>
      <h2 className="section-title journey-title">Trois parcours de référence (rejouables)</h2>
      {parcours.map((p, idx) => (
        <Card className={`journey journey-${idx}`} key={p.id}>
          <div className="journey-title-block">
            <span>{p.id}</span>
            <strong>{p.titre}</strong>
          </div>
          {p.etapes.map((e, i) => (
            <div className="journey-step" key={e}>
              <i>
                <Icon name={(["alert", "link", "search", "list", "check"] as const)[i]} size={16} />
              </i>
              <span>{e}</span>
              {i < 4 && <Icon name="chevron" size={14} />}
            </div>
          ))}
          {s.espace === "ANALYSTE" && (
            <Button variant="ghost" onClick={() => s.ouvrirIncident(p.numero)}>
              Ouvrir {p.numero}
            </Button>
          )}
        </Card>
      ))}
      <Card>
        <h2 className="section-title">Ce que S3 ne fait jamais</h2>
        <ul className="rules-list">
          <li>Corriger lui-même : il recommande, le propriétaire applique et confirme.</li>
          <li>Stocker ou afficher une donnée médicale ou l’identité d’un patient (références techniques seulement).</li>
          <li>Suspendre un certificat d’IA : c’est la décision de S2.</li>
          <li>Recevoir la fraude financière pure (reste chez G1) ou les alertes sanitaires (G2).</li>
          <li>Utiliser Kafka : toutes ses communications sont en REST (décision D1).</li>
        </ul>
      </Card>
      <DevNote title="Architecture et parcours">
        Acteurs hors application : maCERT national (DGSSI), CNDP, opérateurs. Les flux M2 et M4 utilisent le jeton
        client_credentials de S3 (sub = ms-macert-soc).
      </DevNote>
    </>
  );
}

/* ================================================================== */
/* Contrat API (pour les développeurs)                                  */
/* ================================================================== */

export function ContratApi() {
  const [q, setQ] = useState("");
  const liste = ENDPOINTS.filter((e) => !q || `${e.methode} ${e.route} ${e.roles} ${e.ecrans}`.toLowerCase().includes(q.toLowerCase()));
  return (
    <>
      <PageHead
        eyebrow="POUR LES DÉVELOPPEURS"
        title="Contrat API de S3"
        subtitle={`Préfixe ${PREFIXE} · Bearer JWT G1 · Idempotency-Key obligatoire sur tout POST · erreurs au format G1.`}
      />
      <div className="filters">
        <div className="search-box">
          <Icon name="search" />
          <input aria-label="Rechercher un endpoint" placeholder="Route, rôle, écran…" value={q} onChange={(e) => setQ(e.target.value)} />
        </div>
        <Badge tone="neutral">{ENDPOINTS.length} endpoints métier</Badge>
      </div>
      <Card className="flush">
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Méthode</th>
                <th>Route</th>
                <th>Rôles</th>
                <th>Écrans de la maquette</th>
              </tr>
            </thead>
            <tbody>
              {liste.map((e) => (
                <tr key={e.id}>
                  <td><span className={`method method-${e.methode.toLowerCase()}`}>{e.methode}</span></td>
                  <td><code>{e.route}</code></td>
                  <td>{e.roles}</td>
                  <td className="muted">{e.ecrans}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
      <DevNote title="Source de vérité">
        doc/g4-ms-macert-soc-integration.md (§9.1) et doc/payloads/g4-ms-macert-soc.json. Ce tableau vient de
        src/api.ts ; les types d’échange (Incident, Evenement, Recommandation…) y sont aussi définis.
      </DevNote>
    </>
  );
}

/* ================================================================== */
/* Design system                                                        */
/* ================================================================== */

export function DesignSystem() {
  return (
    <>
      <PageHead eyebrow="FONDATIONS" title="Design system" subtitle="Composants partagés de maCERT-Santé & SOC (src/ui.tsx, src/index.css)." />
      <div className="ds-grid">
        <Card>
          <h2 className="ds-title">Couleurs institutionnelles</h2>
          <div className="swatches">
            <div className="swatch navy"><i /><span>Bleu nuit</span><small>#1F3A5F</small></div>
            <div className="swatch bg"><i /><span>Fond clair</span><small>#F5F7FA</small></div>
            <div className="swatch white"><i /><span>Surface</span><small>#FFFFFF</small></div>
            <div className="swatch teal"><i /><span>Action</span><small>#087E8B</small></div>
          </div>
        </Card>
        <Card>
          <h2 className="ds-title">Typographie · Inter</h2>
          <Text className="type-24">Titre de page · 24</Text>
          <Text className="type-20">Titre de section · 20</Text>
          <Text className="type-16">Titre de carte · 16</Text>
          <Text>Texte courant très lisible · 14</Text>
          <Text className="label">LIBELLÉ · 12</Text>
        </Card>
        <Card className="span-2">
          <h2 className="ds-title">Gravités et statuts</h2>
          <div className="component-row">
            {GRAVITES.map((g) => (
              <SeverityBadge level={g} key={g} />
            ))}
          </div>
          <div className="component-row">
            {STATUTS_INCIDENT.map((st) => (
              <Status tone={STATUT_TON[st]} key={st}>
                {STATUT_LIBELLE[st]}
              </Status>
            ))}
          </div>
        </Card>
        <Card className="span-2">
          <h2 className="ds-title">Délais, sources et actions</h2>
          <div className="component-row">
            <Deadline echeance={new Date(Date.now() + 134 * MINUTE).toISOString()} prefixe="Qualification : " />
            <Deadline echeance={new Date(Date.now() + 42 * MINUTE).toISOString()} prefixe="Qualification : " />
            <Deadline echeance={new Date(Date.now() - 35 * MINUTE).toISOString()} />
            <Deadline fige="Qualifié en 46 min" />
          </div>
          <div className="component-row">
            <Badge tone="rssi" icon="user">Déclaration RSSI</Badge>
            <Badge tone="g1" icon="server">G1 · ms-identite-ins</Badge>
            <Badge tone="g2" icon="server">G2 · ms-citizen-multilingual</Badge>
            <Badge tone="g3" icon="server">G3 · ms-entrepot-omop</Badge>
            <Badge tone="g4" icon="server">G4 · ms-mdp-clinique</Badge>
            <Badge tone="g5" icon="server">G5 · ms-health-data-exchange</Badge>
          </div>
          <div className="component-row">
            <Button>Action primaire</Button>
            <Button variant="secondary">Secondaire</Button>
            <Button variant="danger">Action dangereuse</Button>
            <Button variant="ghost">Action discrète</Button>
            <Button disabled title="Raison affichée au survol">Désactivé</Button>
          </div>
        </Card>
        <Card>
          <h2 className="ds-title">Messages système</h2>
          <div className="notice notice-blue"><Icon name="shield" /><Text>Information utile et contextuelle.</Text></div>
          <div className="notice notice-amber"><Icon name="clock" /><Text>Attention : échéance proche.</Text></div>
          <div className="notice notice-red"><Icon name="alert" /><Text>Erreur nécessitant une action.</Text></div>
        </Card>
        <Card>
          <h2 className="ds-title">Chargement & état vide</h2>
          <div className="skeleton-block"><i /><i /><i /></div>
          <div className="empty-small"><Icon name="list" /><span>Aucun résultat</span></div>
        </Card>
      </div>
      <DevNote title="Règles visuelles">
        Grille de 8 px, contraste WCAG AA, gravité = icône + texte + couleur, focus visible sur tout élément
        interactif, lignes de tableau activables au clavier (Entrée), fenêtres modales fermées par Échap.
      </DevNote>
    </>
  );
}

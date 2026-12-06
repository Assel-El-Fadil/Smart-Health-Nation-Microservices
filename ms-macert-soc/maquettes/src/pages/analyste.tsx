/** Espace de l'analyste CERT (rôle ANALYSTE_CERT). */
import { useRef, useState } from "react";
import type { Audit, Incident } from "../api";
import {
  DECISIONS_S2,
  DECISION_S2_LIBELLE,
  EVENEMENT_LIBELLE,
  FENETRE_REGROUPEMENT_MIN,
  M2_PLANNING_S,
  M4_LIMITES,
  MINUTE,
  SOURCES,
  SOURCES_AUTORISEES,
  STATUTS_INCIDENT,
  STATUT_LIBELLE,
  STATUT_M2_LIBELLE,
  STATUT_TON,
  STATUT_RECO_LIBELLE,
  STATUT_RECO_TON,
  TYPES_INCIDENT,
  TYPE_LIBELLE,
  actionPermise,
  dateCourte,
  dureeLisible,
  heure,
  m2Applicable,
  nomEtablissement,
  type ActionAnalyste,
  type StatutIncident,
} from "../domain";
import { DelaiIncident, DevNote, Filters, IncidentTable, JsonBloc, PageHead, StatCard, Timeline, filtrer, type FiltresIncidents } from "../layout";
import { useIncident, useStore } from "../store";
import { Badge, Button, Card, Deadline, Field, Icon, Pagination, SeverityBadge, Status, Text, rowProps, useMaintenant, usePagination } from "../ui";
import { TAILLE_PAGE } from "../api";
import { destinataire, enRetard } from "./recommandations";

/** Preuve M4 jointe à l'incident : les accès renvoyés par S4, en CSV (aucune donnée médicale). */
export function preuveCsv(audit: Audit) {
  const lignes = [
    "date;action;dossier_ref;etablissement_id;ip",
    ...audit.acces.map((a) => [a.date, a.action, a.dossier_ref, a.etablissement_id, a.ip].map((v) => String(v ?? "").replace(/[;\n\r]/g, " ")).join(";")),
  ];
  const nom = `preuve-${audit.audit_id.toLowerCase()}-acces.csv`;
  const fichier = new globalThis.File([lignes.join("\n")], nom, { type: "text/csv" });
  return { nom, taille_ko: Math.max(1, Math.round(fichier.size / 1024)), fichier };
}

const groupeDe = (source: string) => (SOURCES as Record<string, { groupe: string }>)[source]?.groupe ?? "G4";

/* ================================================================== */
/* Tableau de bord SOC                                                  */
/* ================================================================== */

export function Soc() {
  const s = useStore();
  const maintenant = useMaintenant(10000);
  const ouverts = s.incidents.filter((i) => i.statut !== "CLOS" && i.statut !== "FAUSSE_ALERTE");
  const aQualifier = s.incidents.filter((i) => i.statut === "DECLARE");
  const critiquesNonQualifies = aQualifier.filter((i) => i.gravite === "CRITIQUE");
  const horsDelai = aQualifier.filter((i) => new Date(i.echeance_qualification).getTime() < maintenant);
  const qualifies = s.incidents.filter((i) => i.date_qualification);
  const delaiMoyen = qualifies.length
    ? qualifies.reduce((t, i) => t + new Date(i.date_qualification!).getTime() - new Date(i.date_declaration).getTime(), 0) / qualifies.length
    : 0;
  const alertes24h = s.evenements.filter((e) => maintenant - new Date(e.recu_le).getTime() < 24 * 60 * MINUTE);
  const recosRetard = s.recommandations.filter(enRetard);
  const parType = TYPES_INCIDENT.map((t) => ({ t, n: ouverts.filter((i) => i.type === t).length })).filter((x) => x.n);
  const parEtab = Object.entries(
    ouverts.reduce<Record<string, number>>((acc, i) => ({ ...acc, [nomEtablissement(i.etablissement_id)]: (acc[nomEtablissement(i.etablissement_id)] ?? 0) + 1 }), {}),
  ).sort((a, b) => b[1] - a[1]);
  const parSource = SOURCES_AUTORISEES.map((src) => ({ src, n: alertes24h.filter((e) => e.source === src).length }));
  const maxSource = Math.max(1, ...parSource.map((x) => x.n));
  return (
    <div className="soc-view">
      {critiquesNonQualifies.map((i) => (
        <div className="soc-alert" key={i.numero} role="alert">
          <div>
            <Icon name="alert" />
            <strong>INCIDENT CRITIQUE NON QUALIFIÉ</strong>
            <span>
              {i.numero} · {TYPE_LIBELLE[i.type]} · {nomEtablissement(i.etablissement_id)}
            </span>
          </div>
          <Deadline echeance={i.echeance_qualification} alerteMin={15} />
          <Button variant="danger" onClick={() => s.ouvrirIncident(i.numero)}>
            Ouvrir l’incident
          </Button>
        </div>
      ))}
      <PageHead
        eyebrow="CENTRE DE SUPERVISION · TEMPS RÉEL"
        title="Tableau de bord SOC"
        subtitle={`Actualisé à ${heure(new Date(maintenant).toISOString())} · rafraîchissement automatique toutes les 10 s`}
        action={
          s.modeReel ? (
            // Mode réel : les listes sont relues toutes les 10 s par le store ; ce bouton force une lecture
            <div className="head-actions">
              <Button variant="secondary" icon="refresh" onClick={() => void s.actualiser()}>
                Actualiser maintenant
              </Button>
            </div>
          ) : (
            <div className="head-actions">
              <Button variant="secondary" icon="server" onClick={() => s.setModale({ type: "simuler-alerte" })}>
                Simuler une alerte entrante
              </Button>
              <Button icon="plus" onClick={() => s.setModale({ type: "demo" })}>
                Démo guidée
              </Button>
            </div>
          )
        }
      />
      <div className="stats-grid five">
        <StatCard label="Incidents ouverts" value={String(ouverts.length)} note={`${aQualifier.length} à qualifier`} icon="alert" onClick={() => s.aller("file")} />
        <StatCard label="Critiques non qualifiés" value={String(critiquesNonQualifies.length)} tone={critiquesNonQualifies.length ? "danger" : undefined} note="Objectif : 30 min" icon="shield" onClick={() => s.aller("file")} />
        <StatCard label="Hors délai de qualification" value={String(horsDelai.length)} tone={horsDelai.length ? "warn" : undefined} note="4 h, ou 30 min si critique" icon="clock" onClick={() => s.aller("file")} />
        <StatCard label="Délai moyen de qualification" value={dureeLisible(delaiMoyen)} note={`${qualifies.length} incidents qualifiés`} icon="chart" onClick={() => s.aller("indicateurs")} />
        <StatCard label="Recommandations en retard" value={String(recosRetard.length)} tone={recosRetard.length ? "warn" : undefined} note={`${s.recommandations.filter((r) => r.statut === "BLOQUEE").length} bloquée(s)`} icon="check" onClick={() => s.aller("suivi-recos")} />
      </div>
      <div className="soc-grid">
        <Card className="chart-large">
          <div className="section-head">
            <div>
              <h2 className="section-title">Alertes reçues sur 24 h par source</h2>
              <Text className="muted">{alertes24h.length} alertes · 7 sources autorisées</Text>
            </div>
          </div>
          <div className="source-bars">
            {parSource.map(({ src, n }) => (
              <div className="hbar" key={src}>
                <span>
                  <Badge tone={groupeDe(src).toLowerCase()}>{groupeDe(src)}</Badge> {src}
                </span>
                <i>
                  <b style={{ width: `${(n / maxSource) * 100}%` }} />
                </i>
                <strong>{n}</strong>
              </div>
            ))}
          </div>
        </Card>
        <Card className="donut-card">
          <h2 className="section-title">Incidents ouverts par type</h2>
          {parType.map(({ t, n }) => (
            <div className="hbar" key={t}>
              <span>{TYPE_LIBELLE[t]}</span>
              <i>
                <b style={{ width: `${(n / ouverts.length) * 100}%` }} />
              </i>
              <strong>{n}</strong>
            </div>
          ))}
        </Card>
        <Card className="morocco-card">
          <div>
            <h2 className="section-title">Établissements touchés</h2>
            <Text className="muted">Incidents ouverts par établissement</Text>
          </div>
          {parEtab.map(([nom, n]) => (
            <div className="hbar" key={nom}>
              <span>{nom}</span>
              <i>
                <b style={{ width: `${(n / ouverts.length) * 100}%` }} />
              </i>
              <strong>{n}</strong>
            </div>
          ))}
        </Card>
        <Card className="live-feed">
          <div className="section-head">
            <h2 className="section-title">Flux des alertes</h2>
            <Badge tone="safe">
              <span className="live-dot" />
              EN DIRECT
            </Badge>
          </div>
          {[...s.evenements]
            .sort((a, b) => b.recu_le.localeCompare(a.recu_le))
            .slice(0, 6)
            .map((e) => (
              <button type="button" className="feed-row" key={e.evenement_id} onClick={() => s.setModale({ type: "evenement", evenementId: e.evenement_id })}>
                <span>{heure(e.recu_le)}</span>
                <Badge tone={groupeDe(e.source).toLowerCase()}>{groupeDe(e.source)}</Badge>
                <div>
                  <strong>{e.source}</strong>
                  <small>
                    {EVENEMENT_LIBELLE[e.type]} → {e.incident_id}
                    {e.regroupe ? " (regroupée)" : ""}
                  </small>
                </div>
              </button>
            ))}
        </Card>
      </div>
      <DevNote title="Écran mural SOC" api={["indicateurs", "lister", "evenements-get"]}>
        REST uniquement (décision D1) : le front relit GET /incidents?statut=DECLARE et GET /evenements?du=… toutes
        les 10 s. Pas de WebSocket ni de Kafka pour S3. Agrégats sans aucune donnée médicale.
      </DevNote>
    </div>
  );
}

/* ================================================================== */
/* File des incidents                                                   */
/* ================================================================== */

export function File() {
  const s = useStore();
  const [onglet, setOnglet] = useState<StatutIncident | "">("DECLARE");
  const [f, setF] = useState<FiltresIncidents>({ q: "", gravite: "", statut: "" });
  const [miens, setMiens] = useState(false);
  const base = s.incidents.filter((i) => (!onglet || i.statut === onglet) && (!miens || i.analyste === s.compte?.nom));
  const nonAssignes = s.incidents.filter((i) => i.statut === "DECLARE" && !i.analyste);
  return (
    <>
      <PageHead
        title="File des incidents"
        subtitle="Triée par priorité : à qualifier d’abord (échéance la plus proche), puis gravité."
        action={
          <Button
            variant="secondary"
            icon="user"
            disabled={!nonAssignes.length}
            onClick={() => s.setModale({ type: "assigner", numeros: nonAssignes.map((i) => i.numero) })}
          >
            Assigner les {nonAssignes.length} non assignés
          </Button>
        }
      />
      <div className="tabs" role="tablist">
        {STATUTS_INCIDENT.map((st) => (
          <button type="button" role="tab" aria-selected={onglet === st} className={onglet === st ? "active" : ""} key={st} onClick={() => setOnglet(st)}>
            {st === "DECLARE" ? "À qualifier" : STATUT_LIBELLE[st]} <b>{s.incidents.filter((i) => i.statut === st).length}</b>
          </button>
        ))}
        <button type="button" role="tab" aria-selected={onglet === ""} className={onglet === "" ? "active" : ""} onClick={() => setOnglet("")}>
          Tous
        </button>
        <label className="demo-toggle push-right">
          <input type="checkbox" checked={miens} onChange={(e) => setMiens(e.target.checked)} /> Mes incidents seulement
        </label>
      </div>
      <Filters valeur={f} onChange={setF} avecStatut={false} />
      <Card className="flush">
        <IncidentTable incidents={filtrer(base, f)} vue="analyste" onOpen={(n) => s.ouvrirIncident(n)} />
      </Card>
      <DevNote title="File opérationnelle" api={["lister", "assigner"]}>
        GET /incidents?statut=DECLARE&sort=priorite&page=&size= (réponse paginée). POST …/assignation avec
        {"{"} "analyste_uid": "2215" {"}"} (absent = soi-même) ; tracée, un incident peut être réassigné. Critiques : 30 min, autres : 4 h, à compter de date_declaration.
      </DevNote>
    </>
  );
}

/* ================================================================== */
/* Poste de travail de l'incident                                       */
/* ================================================================== */

const NOTES_ONGLETS: Record<string, { texte: string; api: string[] }> = {
  Chronologie: {
    texte: "Historique immuable renvoyé par GET /incidents/{numero}. Les boutons d’action suivent la machine d’états (§9.7) ; toute autre transition renvoie 422 TRANSITION_INTERDITE. 409 CONFLIT_VERSION si un autre analyste a modifié l’incident entre-temps : recharger puis réessayer.",
    api: ["detail", "assigner", "qualifier", "fausse-alerte", "cloturer"],
  },
  "Alertes regroupées": {
    texte: "Alertes de la porte commune rattachées à l’incident. Rattacher ou détacher corrige un regroupement automatique ; une alerte détachée ouvre un nouvel incident DECLARE. Tout est tracé dans les deux incidents.",
    api: ["evenement-get", "rattacher", "detacher"],
  },
  "Enquête M4": {
    texte: "S3 appelle S4 (GET /fhir/v1/mdp/AuditEvent?agent=&date=ge…&date=le…&_count=100) avec son jeton client_credentials. Motif obligatoire, période ≤ 31 jours, 1 000 accès maximum, 3 s par page et 2 nouvelles tentatives, sinon 504 AUDIT_INDISPONIBLE.",
    api: ["audit-post", "audit-get", "pj-post"],
  },
  "Notification M2": {
    texte: "Outbox transactionnelle : la ligne M2 est écrite dans la même transaction que la qualification. S1 est lu avant l’envoi (2 s, non bloquant : classe_risque = null si S1 ne répond pas). S2 renvoie sa décision par POST …/decisions-s2.",
    api: ["m2-get", "m2-renvoi", "decision-s2"],
  },
  Recommandations: {
    texte: "Destinataire GROUPE (groupe + service, reçue par ses référents) ou ETABLISSEMENT (son RSSI). Échéance par défaut : 2 h, 24 h, 3 j ou 7 j selon la gravité. Clôture refusée tant qu’une recommandation est A_FAIRE ou BLOQUEE (422 RECOMMANDATIONS_NON_CONFIRMEES).",
    api: ["reco-post", "reco-patch"],
  },
  Messages: {
    texte: "Échanges entre l’analyste et le RSSI de l’établissement concerné ; les référents n’y ont pas accès. Aucune donnée médicale.",
    api: ["messages-get", "messages-post"],
  },
  "Pièces jointes": {
    texte: "multipart/form-data, 20 Mo et 10 fichiers maximum (pdf, png, jpg, txt, log, csv). Stockage hors base avec empreinte SHA-256 ; aucune donnée médicale.",
    api: ["pj-get", "pj-post", "pj-telecharger"],
  },
};

const ONGLETS = ["Chronologie", "Alertes regroupées", "Enquête M4", "Notification M2", "Recommandations", "Messages", "Pièces jointes"];

export function IncidentAnalyste() {
  const s = useStore();
  const incident = useIncident();
  const recos = s.recommandations.filter((r) => r.incident_numero === incident.numero);
  const evts = s.evenements.filter((e) => e.incident_id === incident.numero);
  const sources = [...new Set(evts.map((e) => e.source))];
  const perm = (a: ActionAnalyste) => actionPermise(a, incident.statut, recos);
  const onglets = ONGLETS.filter((o) => o !== "Messages" || incident.etablissement_id);
  const bouton = (a: ActionAnalyste, label: string, onClick: () => void, variant: "primary" | "secondary" | "danger" = "secondary", icon?: "search" | "plus") => {
    const p = perm(a);
    return (
      <>
        <Button full variant={variant} icon={icon} disabled={p !== true} title={p === true ? undefined : p} onClick={onClick}>
          {label}
        </Button>
        {p !== true && a !== "fausse-alerte" && a !== "qualifier" && <Text className="disabled-hint">{p}</Text>}
      </>
    );
  };
  return (
    <>
      <PageHead
        retour={{ label: "File des incidents", page: "file" }}
        eyebrow={`${incident.numero} · ${TYPE_LIBELLE[incident.type].toUpperCase()}`}
        title={incident.titre}
        subtitle={`${incident.origine === "DECLARATION" ? `Déclaration de ${incident.declarant}` : `Détecté par ${sources.join(" + ")}`} · ${nomEtablissement(incident.etablissement_id)}`}
        action={
          <div className="head-badges">
            <SeverityBadge level={incident.gravite} />
            <Status tone={STATUT_TON[incident.statut]}>{STATUT_LIBELLE[incident.statut]}</Status>
          </div>
        }
      />
      <div className="incident-workbench">
        <Card className="identity-panel">
          <Text className="label">IDENTITÉ DE L’INCIDENT</Text>
          <Text className="incident-id">{incident.numero}</Text>
          <DelaiIncident incident={incident} />
          <div className="identity-list">
            <div><span>Établissement</span><strong>{nomEtablissement(incident.etablissement_id)}</strong></div>
            <div><span>Compte concerné</span><strong>{incident.compte_uid ? `uid ${incident.compte_uid}` : "—"}</strong></div>
            <div><span>Cible</span><strong>{incident.cible ?? "—"}</strong></div>
            <div><span>Détection</span><strong>{dateCourte(incident.date_detection)}</strong></div>
            <div><span>Gravité estimée</span><strong>{incident.gravite_estimee}</strong></div>
            {incident.ia_id && <div><span>IA</span><strong>{incident.ia_id}{incident.certificat_id ? ` · ${incident.certificat_id}` : " · non certifiée"}</strong></div>}
            {incident.perimetre && <div><span>Périmètre</span><strong>{incident.perimetre}</strong></div>}
            <div><span>Analyste</span><strong>{incident.analyste ?? "Non assigné"}</strong></div>
          </div>
          <Text className="label">ORIGINE</Text>
          <div className="chip-row">
            {incident.origine === "DECLARATION" && <Badge tone="rssi" icon="user">Déclaration RSSI</Badge>}
            {sources.map((src) => (
              <Badge key={src} tone={groupeDe(src).toLowerCase()} icon="server">
                {groupeDe(src)} · {src}
              </Badge>
            ))}
          </div>
        </Card>
        <Card className="workspace-panel">
          <div className="workspace-tabs" role="tablist">
            {onglets.map((t) => (
              <button type="button" role="tab" aria-selected={s.onglet === t} className={s.onglet === t ? "active" : ""} onClick={() => s.setOnglet(t)} key={t}>
                {t}
                {t === "Alertes regroupées" && <b>{evts.length}</b>}
                {t === "Recommandations" && <b>{recos.length}</b>}
                {t === "Messages" && incident.messages.length > 0 && <b>{incident.messages.length}</b>}
              </button>
            ))}
          </div>
          <div className="tab-content" role="tabpanel">
            {s.onglet === "Chronologie" && <Timeline entrees={incident.historique} />}
            {s.onglet === "Alertes regroupées" && <AlertesRegroupees incident={incident} />}
            {s.onglet === "Enquête M4" && <OngletM4 incident={incident} />}
            {s.onglet === "Notification M2" && <OngletM2 incident={incident} />}
            {s.onglet === "Recommandations" && <OngletRecommandations incident={incident} />}
            {s.onglet === "Messages" && <OngletMessages incident={incident} />}
            {s.onglet === "Pièces jointes" && <OngletPiecesJointes incident={incident} />}
          </div>
        </Card>
        <Card className="action-panel">
          <Text className="label">ACTIONS</Text>
          {incident.analyste !== s.compte?.nom && incident.statut !== "CLOS" && incident.statut !== "FAUSSE_ALERTE" && (
            <Button full variant="secondary" icon="user" onClick={() => s.assigner([incident.numero])}>
              {incident.analyste ? "Me réassigner l’incident" : "M’assigner l’incident"}
            </Button>
          )}
          {bouton("qualifier", "Qualifier l’incident", () => s.setModale({ type: "qualifier" }), "primary")}
          {bouton("fausse-alerte", "Classer fausse alerte", () => s.setModale({ type: "fausse-alerte" }))}
          {bouton("enqueter", "Lancer une enquête M4", () => s.setOnglet("Enquête M4"), "secondary", "search")}
          {bouton("recommander", "Ajouter une recommandation", () => s.setModale({ type: "recommander" }), "secondary", "plus")}
          {incident.statut !== "CLOS" && incident.statut !== "FAUSSE_ALERTE" && (
            <Button full variant="ghost" icon="users" onClick={() => s.setModale({ type: "assigner", numeros: [incident.numero] })}>
              Assigner à un autre analyste
            </Button>
          )}
          <div className="action-separator" />
          {bouton("cloturer", "Clôturer l’incident", () => s.setModale({ type: "cloturer" }), "danger")}
          {incident.statut === "DECLARE" && <Text className="disabled-hint">Qualification ou fausse alerte : seules actions possibles d’un incident déclaré.</Text>}
          {incident.statut === "EN_ATTENTE_CONFIRMATION" && recos.every((r) => r.statut === "CONFIRMEE" || r.statut === "ANNULEE") && (
            <div className="notice notice-blue compact">
              <Icon name="check" />
              <Text>Toutes les recommandations sont confirmées : l’incident peut être clôturé.</Text>
            </div>
          )}
          <div className="audit-hint">
            <Icon name="lock" />
            <span>Toute action est horodatée et associée à votre identité (uid {s.compte?.uid}).</span>
          </div>
        </Card>
      </div>
      <DevNote title={`Poste de l’analyste · ${s.onglet}`} api={NOTES_ONGLETS[s.onglet]?.api ?? ["detail"]}>
        {NOTES_ONGLETS[s.onglet]?.texte}
      </DevNote>
    </>
  );
}

function AlertesRegroupees({ incident }: { incident: Incident }) {
  const s = useStore();
  const evts = s.evenements.filter((e) => e.incident_id === incident.numero).sort((a, b) => a.recu_le.localeCompare(b.recu_le));
  const termine = incident.statut === "CLOS" || incident.statut === "FAUSSE_ALERTE";
  return (
    <div>
      <div className="notice notice-blue">
        <Icon name="link" />
        <div>
          <Text className="notice-title">Règle de regroupement automatique</Text>
          <Text>
            Une alerte rejoint cet incident si elle concerne le même compte_uid ou la même cible identifiée
            (ex. IP:…, ALERTE_PUBLIQUE:…), reçue moins de {FENETRE_REGROUPEMENT_MIN / 60} h après une alerte de
            l’incident, tant qu’il n’est ni clos ni classé fausse alerte.
          </Text>
        </div>
      </div>
      {evts.length === 0 && (
        <div className="empty-state compact">
          <Icon name="user" />
          <Text>Incident déclaré par un RSSI : aucune alerte de service rattachée.</Text>
        </div>
      )}
      {evts.map((e) => (
        <div className="alert-record" key={e.evenement_id}>
          <div className="alert-source">
            <div className={`source-icon ${groupeDe(e.source).toLowerCase()}`}>
              <Icon name="server" />
            </div>
            <div>
              <Badge tone={groupeDe(e.source).toLowerCase()}>{groupeDe(e.source)}</Badge>
              <Text className="strong">{e.source}</Text>
            </div>
          </div>
          <div>
            <Text className="strong">
              {EVENEMENT_LIBELLE[e.type]} <small className="muted">({e.type})</small>
            </Text>
            <Text className="muted">
              {e.description} · reçue {dateCourte(e.recu_le)} {e.regroupe ? "· regroupée" : "· a créé l’incident"}
            </Text>
          </div>
          <button type="button" className="json-toggle" onClick={() => s.setModale({ type: "evenement", evenementId: e.evenement_id })}>
            Données JSON <Icon name="chevron" size={14} />
          </button>
          {!termine && evts.length > 1 && (
            <Button variant="ghost" onClick={() => s.detacher(incident.numero, e.evenement_id)}>
              Détacher
            </Button>
          )}
        </div>
      ))}
      {!termine && (
        <Button variant="secondary" icon="plus" onClick={() => s.setModale({ type: "rattacher" })}>
          Rattacher une autre alerte
        </Button>
      )}
    </div>
  );
}

const versLocal = (t: number) => {
  const d = new Date(t - new Date().getTimezoneOffset() * MINUTE);
  return d.toISOString().slice(0, 16);
};

function OngletM4({ incident }: { incident: Incident }) {
  const s = useStore();
  const recos = s.recommandations.filter((r) => r.incident_numero === incident.numero);
  const permis = actionPermise("enqueter", incident.statut, recos);
  const [compte, setCompte] = useState(incident.compte_uid ?? "");
  const [debut, setDebut] = useState(versLocal(new Date(incident.date_detection).getTime() - 12 * 60 * MINUTE));
  const [fin, setFin] = useState(versLocal(Date.now()));
  const [motif, setMotif] = useState(incident.compte_uid ? `Soupçon de compte compromis (${incident.numero})` : "");
  const [scenario, setScenario] = useState<"ok" | "vide" | "panne">("ok");
  const [enCours, setEnCours] = useState(false);
  const [erreur504, setErreur504] = useState(false);
  const [tente, setTente] = useState(false);
  const [selection, setSelection] = useState<string | null>(incident.audits[0]?.audit_id ?? null);
  const [pageRes, setPageRes] = useState(0);

  const jours = (new Date(fin).getTime() - new Date(debut).getTime()) / (1440 * MINUTE);
  const erreurs = {
    compte: !compte.trim() ? "Le compte (uid G1) est obligatoire." : undefined,
    periode: !debut || !fin ? "Période obligatoire." : jours <= 0 ? "La fin doit être après le début." : jours > M4_LIMITES.periodeMaxJours ? `Période limitée à ${M4_LIMITES.periodeMaxJours} jours (422 PERIODE_TROP_LONGUE).` : undefined,
    motif: !motif.trim() ? "Le motif est obligatoire : il est tracé par S3 et par S4." : undefined,
  };
  const valide = !erreurs.compte && !erreurs.periode && !erreurs.motif;
  const audit = incident.audits.find((a) => a.audit_id === selection);

  const lancer = async () => {
    setTente(true);
    if (!valide || permis !== true) return;
    setEnCours(true);
    setErreur504(false);
    const r = await s.lancerAudit(incident.numero, { compte_uid: compte.trim(), debut: new Date(debut).toISOString(), fin: new Date(fin).toISOString(), motif: motif.trim() }, scenario);
    setEnCours(false);
    if (!r) return; // erreur déjà affichée par-dessus le formulaire
    if (r === "504") {
      setErreur504(true);
      s.toast("S4 n’a pas répondu : 504 AUDIT_INDISPONIBLE.", "error");
    } else {
      setSelection(r.audit_id);
      setPageRes(0);
      s.toast(`Enquête ${r.audit_id} terminée : ${r.nb_resultats} accès.`);
    }
  };

  return (
    <div>
      {permis !== true && (
        <div className="notice notice-amber">
          <Icon name="alert" />
          <Text>{permis}</Text>
        </div>
      )}
      <div className="form-grid">
        <Field label="Compte (uid G1) *" value={compte} onChange={setCompte} placeholder="Ex. 1042" error={tente ? erreurs.compte : undefined} />
        <Field label="Motif de l’enquête *" value={motif} onChange={setMotif} placeholder="Pourquoi consultez-vous ce journal ?" error={tente ? erreurs.motif : undefined} />
        <Field label="Début *" type="datetime-local" value={debut} onChange={setDebut} error={tente ? erreurs.periode : undefined} />
        <Field label="Fin *" type="datetime-local" value={fin} onChange={setFin} hint={`≤ ${M4_LIMITES.periodeMaxJours} jours · ${Math.max(0, Math.round(jours * 10) / 10)} j sélectionnés`} />
      </div>
      {!s.modeReel && <div className="demo-switches">
        <span className="muted">Réponse simulée de S4 :</span>
        {([["ok", "Accès trouvés"], ["vide", "Aucun accès"], ["panne", "S4 indisponible (504)"]] as const).map(([v, l]) => (
          <label className="demo-toggle" key={v}>
            <input type="radio" name="scenario-m4" checked={scenario === v} onChange={() => setScenario(v)} /> {l}
          </label>
        ))}
      </div>}
      <div className="audit-strip">
        <Icon name="lock" />
        <span>
          Cette consultation est tracée par S3 et par S4. Seules les métadonnées d’accès sont renvoyées, jamais le
          contenu des dossiers. Maximum {M4_LIMITES.maxAcces} accès ({M4_LIMITES.maxAcces / M4_LIMITES.tailleDePage} pages de {M4_LIMITES.tailleDePage}).
        </span>
        <Button icon="search" onClick={lancer} disabled={enCours || permis !== true}>
          Lancer l’enquête
        </Button>
      </div>
      {enCours && (
        <div className="loading-state">
          <div className="loader" />
          Interrogation du journal d’accès de S4 (GET /fhir/v1/mdp/AuditEvent, {M4_LIMITES.delaiParPageS} s par page, {M4_LIMITES.nouvellesTentatives} nouvelles tentatives)…
        </div>
      )}
      {erreur504 && (
        <div className="notice notice-red">
          <Icon name="alert" />
          <div>
            <Text className="notice-title">504 AUDIT_INDISPONIBLE</Text>
            <Text>Le Dossier Patient (S4) n’a pas répondu après 2 nouvelles tentatives. Réessayez plus tard ; l’échec est inscrit dans la chronologie.</Text>
          </div>
        </div>
      )}
      {incident.audits.length > 0 && (
        <div className="chip-row">
          <span className="muted">Enquêtes de cet incident :</span>
          {incident.audits.map((a) => (
            <button type="button" key={a.audit_id} className={`chip ${selection === a.audit_id ? "on" : ""}`} onClick={() => { setSelection(a.audit_id); setPageRes(0); }}>
              {a.audit_id} · {a.nb_resultats} accès
            </button>
          ))}
        </div>
      )}
      {audit && <ResultatAudit audit={audit} page={pageRes} setPage={setPageRes} numero={incident.numero} />}
    </div>
  );
}

function ResultatAudit({ audit, page, setPage, numero }: { audit: Audit; page: number; setPage: (p: number) => void; numero: string }) {
  const s = useStore();
  if (audit.nb_resultats === 0)
    return (
      <div className="empty-state compact">
        <Icon name="search" />
        <Text>
          {audit.audit_id} : aucun accès du compte {audit.compte_uid} sur cette période.
        </Text>
      </div>
    );
  const parHeure = Array.from({ length: 24 }, (_, h) => audit.acces.filter((a) => new Date(a.date).getHours() === h).length);
  const max = Math.max(...parHeure);
  const pic = parHeure.indexOf(max);
  const horsEtab = audit.acces.filter((a) => a.etablissement_id !== audit.acces[0].etablissement_id).length;
  const parPage = 20;
  const lignes = audit.acces.slice(page * parPage, (page + 1) * parPage);
  return (
    <>
      <div className="m4-kpi">
        <div>
          <Text className="kpi-big">{audit.nb_resultats}</Text>
          <Text>accès · pic à {pic} h ({max} accès)</Text>
          {horsEtab > 0 && <Text className="error-text">{horsEtab} accès hors de l’établissement habituel</Text>}
        </div>
        <div className="hour-chart" aria-label="Accès par heure">
          {parHeure.map((v, h) => (
            <i key={h} className={h === pic ? "peak" : ""} style={{ height: `${Math.max(3, (v / max) * 100)}%` }} title={`${h} h : ${v} accès`} />
          ))}
        </div>
      </div>
      <div className="result-head">
        <h3 className="section-title">
          {audit.audit_id} · compte {audit.compte_uid} · {dateCourte(audit.debut)} → {dateCourte(audit.fin)}
        </h3>
        <Button
          variant="secondary"
          icon="file"
          onClick={() => s.ajouterPJ(numero, [preuveCsv(audit)])}
        >
          Joindre comme preuve (CSV)
        </Button>
      </div>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Date et heure</th>
              <th>Action</th>
              <th>Référence dossier (S4)</th>
              <th>Établissement</th>
              <th>Adresse IP</th>
            </tr>
          </thead>
          <tbody>
            {lignes.map((a, k) => (
              <tr key={`${a.date}-${k}`}>
                <td>{dateCourte(a.date)} · {heure(a.date).slice(-2)} s</td>
                <td><Badge tone={a.action === "R" ? "blue" : "warn"}>{a.action === "R" ? "Lecture" : a.action === "U" ? "Modification" : a.action}</Badge></td>
                <td><code>{a.dossier_ref}</code></td>
                <td>{a.etablissement_id}</td>
                <td>{a.ip}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="pager">
        <Button variant="ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>Précédent</Button>
        <span>
          {page * parPage + 1}–{Math.min((page + 1) * parPage, audit.nb_resultats)} sur {audit.nb_resultats}
        </span>
        <Button variant="ghost" disabled={(page + 1) * parPage >= audit.nb_resultats} onClick={() => setPage(page + 1)}>Suivant</Button>
      </div>
      <JsonBloc titre="Réponse 201 : POST …/audits" valeur={{ audit_id: audit.audit_id, nb_resultats: audit.nb_resultats, acces: audit.acces.slice(0, 2) }} />
    </>
  );
}

function OngletM2({ incident }: { incident: Incident }) {
  const s = useStore();
  const m2 = incident.notification_m2;
  if (m2.statut === "NON_APPLICABLE")
    return (
      <div>
        <div className="empty-state">
          <Icon name="shield" size={30} />
          <Text className="strong">Notification M2 non applicable</Text>
          <Text className="muted">
            M2 part automatiquement à la qualification si : type INCIDENT_IA, gravité GRAVE ou CRITIQUE, et IA
            certifiée par S2 (ia_id renseigné). {incident.type === "INCIDENT_IA" ? (m2Applicable(incident.type, incident.gravite, incident.ia_id) ? "IA sans certificat S2 : recommandez au groupe propriétaire." : "Conditions non remplies pour cet incident.") : ""}
          </Text>
        </div>
      </div>
    );
  const etapes = [
    { label: "En file (outbox)", fait: true },
    { label: "Envoyée à S2", fait: ["ENVOYE", "ACQUITTE"].includes(m2.statut) },
    { label: "Accusé de réception", fait: m2.statut === "ACQUITTE" },
  ];
  const decision = incident.decisions_s2[incident.decisions_s2.length - 1];
  return (
    <div>
      {!s.modeReel && (
        <label className="demo-toggle">
          <input type="checkbox" checked={s.s2Indisponible} onChange={(e) => s.setS2Indisponible(e.target.checked)} />
          <span>Démo : simuler S2 indisponible (les tentatives suivantes échoueront)</span>
        </label>
      )}
      <div className="delivery-steps">
        {etapes.map((e, i) => (
          <div className={e.fait ? "done" : ""} key={e.label}>
            <span>{e.fait ? <Icon name="check" size={13} /> : i + 1}</span>
            <strong>{e.label}</strong>
            <small>{i === 2 && m2.reference_s2 ? m2.reference_s2 : i === 1 && m2.derniere_tentative ? heure(m2.derniere_tentative) : e.fait ? "OK" : "En attente"}</small>
          </div>
        ))}
      </div>
      <div className={`notice ${m2.statut === "ECHEC" ? "notice-red" : m2.statut === "ACQUITTE" ? "notice-blue" : "notice-amber"}`}>
        <Icon name={m2.statut === "ECHEC" ? "alert" : "server"} />
        <div>
          <Text className="notice-title">
            {STATUT_M2_LIBELLE[m2.statut]} · tentative {m2.tentatives}/{M2_PLANNING_S.length}
          </Text>
          <Text>
            Planning de l’outbox : 0 s, 30 s, 1 min, 2 min, 5 min, 10 min, puis toutes les 30 min (≈ 3 h au total).
            Même Idempotency-Key ({incident.numero}) à chaque tentative.
          </Text>
        </div>
        {m2.statut === "ECHEC" && (
          <Button variant="danger" onClick={() => s.renvoyerM2(incident.numero)}>
            Relancer l’envoi
          </Button>
        )}
      </div>
      <JsonBloc
        titre="Requête envoyée à S2 : POST /api/v1/certification/incidents"
        valeur={{
          incident_id: incident.numero,
          ia_id: incident.ia_id,
          certificat_id: incident.certificat_id,
          classe_risque: m2.classe_risque ?? null,
          gravite: incident.gravite,
          etablissement_id: incident.etablissement_id,
          date_qualification: incident.date_qualification,
          resume: incident.titre,
        }}
      />
      <div className="section-head">
        <h3 className="section-title">Décision de S2 sur le certificat</h3>
        {decision && <Badge tone={decision.decision === "SUSPENDU" || decision.decision === "RETIRE" ? "danger" : "neutral"}>{DECISION_S2_LIBELLE[decision.decision]}</Badge>}
      </div>
      {incident.decisions_s2.length === 0 ? (
        <Text className="muted">Aucune décision reçue. S2 appellera POST /api/v1/macert/incidents/{incident.numero}/decisions-s2.</Text>
      ) : (
        <ol className="decision-list">
          {incident.decisions_s2.map((d, k) => (
            <li key={k}>
              <strong>{DECISION_S2_LIBELLE[d.decision]}</strong> · {dateCourte(d.date_decision)} · {d.reference_s2}
              <div className="muted">{d.commentaire}</div>
            </li>
          ))}
        </ol>
      )}
      {m2.statut === "ACQUITTE" && !s.modeReel && (
        <div className="chip-row">
          <span className="muted">Démo : simuler l’appel de S2 →</span>
          {DECISIONS_S2.map((d) => (
            <button type="button" className="chip" key={d} onClick={() => s.recevoirDecisionS2(incident.numero, d)}>
              {d}
            </button>
          ))}
        </div>
      )}
      <div className="notice notice-blue">
        <Icon name="shield" />
        <Text>La suspension du certificat est décidée par S2 (comité de certification), jamais par le CERT. La décision ne change pas le statut de l’incident.</Text>
      </div>
    </div>
  );
}

function OngletRecommandations({ incident }: { incident: Incident }) {
  const s = useStore();
  const recos = s.recommandations.filter((r) => r.incident_numero === incident.numero);
  const permis = actionPermise("recommander", incident.statut, recos);
  return (
    <div>
      {recos.length === 0 && <Text className="muted">Aucune recommandation pour cet incident.</Text>}
      {recos.map((r) => (
        <div className="recommend-row" key={r.id}>
          <div className={`rec-check ${r.statut === "CONFIRMEE" ? "done" : ""}`}>{r.statut === "CONFIRMEE" && <Icon name="check" size={14} />}</div>
          <div>
            <Text className="strong">{r.action}</Text>
            <Text className="muted">
              {r.id} · {destinataire(r)} · échéance {dateCourte(r.echeance)}
              {r.commentaire ? ` · « ${r.commentaire} »` : ""}
            </Text>
          </div>
          {r.statut === "A_FAIRE" ? <Deadline echeance={r.echeance} /> : <span />}
          <Status tone={enRetard(r) ? "red" : STATUT_RECO_TON[r.statut]}>{enRetard(r) ? "En retard" : STATUT_RECO_LIBELLE[r.statut]}</Status>
          {(r.statut === "A_FAIRE" || r.statut === "BLOQUEE") && incident.statut !== "CLOS" ? (
            <div className="row-actions">
              <button type="button" className="icon-link" aria-label={`Modifier ${r.id}`} title="Modifier l’action ou l’échéance" onClick={() => s.setModale({ type: "modifier-reco", recoId: r.id })}>
                <Icon name="edit" size={16} />
              </button>
              <button type="button" className="icon-link" aria-label={`Annuler ${r.id}`} title="Annuler" onClick={() => s.setModale({ type: "annuler-reco", recoId: r.id })}>
                <Icon name="x" size={16} />
              </button>
            </div>
          ) : (
            <span />
          )}
        </div>
      ))}
      <Button icon="plus" disabled={permis !== true} title={permis === true ? undefined : permis} onClick={() => s.setModale({ type: "recommander" })}>
        Nouvelle recommandation
      </Button>
    </div>
  );
}

function OngletMessages({ incident }: { incident: Incident }) {
  const s = useStore();
  const [texte, setTexte] = useState("");
  const termine = incident.statut === "CLOS" || incident.statut === "FAUSSE_ALERTE";
  return (
    <div>
      <div className="messages">
        {incident.messages.length === 0 && <Text className="muted">Aucun échange avec le RSSI de {nomEtablissement(incident.etablissement_id)}.</Text>}
        {incident.messages.map((m, k) => (
          <div className={`message ${m.role === "ANALYSTE_CERT" ? "mine" : ""}`} key={k}>
            <div className="avatar small">{m.auteur.split(" ").map((x) => x[0]).join("").slice(0, 2)}</div>
            <div>
              <Text className="strong">{m.auteur}</Text>
              <Text>{m.contenu}</Text>
              <Text className="message-time">{dateCourte(m.date)}</Text>
            </div>
          </div>
        ))}
      </div>
      {!termine && (
        <>
          <Field label="Message au RSSI" placeholder="Question, demande de précision…" multiline value={texte} onChange={setTexte} maxLength={2000} />
          <Button icon="send" disabled={!texte.trim()} onClick={async () => { if (await s.envoyerMessage(incident.numero, texte.trim())) setTexte(""); }}>
            Envoyer
          </Button>
        </>
      )}
    </div>
  );
}

function OngletPiecesJointes({ incident }: { incident: Incident }) {
  const s = useStore();
  const input = useRef<HTMLInputElement>(null);
  return (
    <div>
      {incident.pieces_jointes.length === 0 ? (
        <div className="empty-state">
          <Icon name="file" size={30} />
          <Text className="strong">Aucune pièce jointe</Text>
          <Text className="muted">Journaux, captures et preuves M4 ajoutés apparaîtront ici.</Text>
        </div>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Fichier</th>
                <th>Taille</th>
                <th>Ajouté par</th>
                <th>Empreinte SHA-256</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {incident.pieces_jointes.map((p) => (
                <tr key={p.id}>
                  <td><strong>{p.nom}</strong><small>{p.id}</small></td>
                  <td>{p.taille_ko} Ko</td>
                  <td>{p.ajoutee_par} · {dateCourte(p.ajoutee_le)}</td>
                  <td><code>{p.sha256}</code></td>
                  <td>
                    <button type="button" className="icon-link" aria-label={`Télécharger ${p.nom}`} onClick={() => s.telechargerPJ(p)}>
                      <Icon name="download" size={16} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <input ref={input} type="file" hidden multiple onChange={(e) => e.target.files && s.ajouterPJ(incident.numero, Array.from(e.target.files).map((f) => ({ nom: f.name, taille_ko: Math.round(f.size / 1024), fichier: f })))} />
      <Button variant="secondary" icon="plus" onClick={() => input.current?.click()}>
        Ajouter un fichier
      </Button>
    </div>
  );
}

/* ================================================================== */
/* Alertes entrantes (porte commune)                                    */
/* ================================================================== */

export function Alertes() {
  const s = useStore();
  const [source, setSource] = useState("");
  const [regroupe, setRegroupe] = useState("");
  const [q, setQ] = useState("");
  const liste = [...s.evenements]
    .filter(
      (e) =>
        (!source || e.source === source) &&
        (!regroupe || String(e.regroupe) === regroupe) &&
        (!q || `${e.evenement_id} ${e.type} ${e.cible} ${e.compte_uid ?? ""} ${e.incident_id}`.toLowerCase().includes(q.toLowerCase())),
    )
    .sort((a, b) => b.recu_le.localeCompare(a.recu_le));
  const pager = usePagination(liste, TAILLE_PAGE);
  return (
    <>
      <PageHead
        title="Alertes entrantes"
        subtitle="Journal de la porte commune POST /evenements : chaque alerte est rattachée à un incident (créé ou existant)."
        action={
          s.modeReel ? undefined : (
            <Button variant="secondary" icon="server" onClick={() => s.setModale({ type: "simuler-alerte" })}>
              Simuler une alerte entrante
            </Button>
          )
        }
      />
      <div className="filters">
        <div className="search-box">
          <Icon name="search" />
          <input aria-label="Rechercher une alerte" placeholder="EVT, type, cible, compte, incident…" value={q} onChange={(e) => setQ(e.target.value)} />
        </div>
        <select className="filter-chip" aria-label="Filtrer par source" value={source} onChange={(e) => setSource(e.target.value)}>
          <option value="">Toutes les sources</option>
          {SOURCES_AUTORISEES.map((src) => (
            <option key={src} value={src}>
              {groupeDe(src)} · {src}
            </option>
          ))}
        </select>
        <select className="filter-chip" aria-label="Filtrer par rattachement" value={regroupe} onChange={(e) => setRegroupe(e.target.value)}>
          <option value="">Créées et regroupées</option>
          <option value="false">Ont créé un incident</option>
          <option value="true">Regroupées</option>
        </select>
      </div>
      <Card className="flush">
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Reçue</th>
                <th>Source</th>
                <th>Type</th>
                <th>Gravité estimée</th>
                <th>Compte / cible</th>
                <th>Incident</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {pager.items.map((e) => (
                <tr key={e.evenement_id} {...rowProps(() => s.setModale({ type: "evenement", evenementId: e.evenement_id }))}>
                  <td><strong>{dateCourte(e.recu_le)}</strong><small>{e.evenement_id}</small></td>
                  <td><Badge tone={groupeDe(e.source).toLowerCase()}>{groupeDe(e.source)}</Badge> {e.source}</td>
                  <td>{EVENEMENT_LIBELLE[e.type]}</td>
                  <td><SeverityBadge level={e.gravite_estimee} /></td>
                  <td><code>{e.compte_uid ? `uid ${e.compte_uid}` : "—"}</code> <code>{e.cible}</code></td>
                  <td>
                    <strong>{e.incident_id}</strong>
                    <small>{e.regroupe ? "regroupée" : "créé par cette alerte"}</small>
                  </td>
                  <td><Icon name="chevron" size={16} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pagination pager={pager} libelle="alertes" />
        </div>
      </Card>
      <DevNote title="Porte commune" api={["evenements-get", "evenement-get", "evenement-post"]}>
        7 sources autorisées, jeton client_credentials dont le sub doit être égal à « source ». Type non autorisé
        pour la source : 403. Idempotency-Key = identifiant d’alerte de l’émetteur (conservé 7 jours). Aucune alerte
        « orpheline » : S3 regroupe ou crée un incident DECLARE (type selon §18.4).
      </DevNote>
    </>
  );
}


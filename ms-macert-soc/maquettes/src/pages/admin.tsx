/** Espace d'administration (rôle SUPER_ADMIN) : référents, sources, référentiels. */
import { useState } from "react";
import {
  DECISIONS_S2,
  DECISION_S2_LIBELLE,
  ECHEANCE_RECO_MIN,
  M2_PLANNING_S,
  STATUT_M2_LIBELLE,
  EVENEMENT_LIBELLE,
  EVENEMENT_VERS_INCIDENT,
  GRAVITES,
  GROUPES,
  GROUPE_LIBELLE,
  SERVICES_DESTINATAIRES,
  SOURCES,
  STATUTS_INCIDENT,
  STATUTS_M2,
  STATUTS_RECOMMANDATION,
  STATUT_LIBELLE,
  TYPES_INCIDENT,
  TYPE_LIBELLE,
  dateCourte,
  delaiQualificationMin,
  dureeLisible,
  nomEtablissement,
  MINUTE,
  type Groupe,
  type TypeEvenement,
} from "../domain";
import { DevNote, JsonBloc, PageHead, StatCard } from "../layout";
import { useStore } from "../store";
import { Badge, Button, Card, Field, Icon, Select, SeverityBadge, Status, Text } from "../ui";

export function Referents() {
  const s = useStore();
  const [uid, setUid] = useState("");
  const [nom, setNom] = useState("");
  const [groupe, setGroupe] = useState<Groupe>("G1");
  const services = SERVICES_DESTINATAIRES.filter((x) => x.groupe === groupe);
  const [service, setService] = useState(services[0].service);
  const [suppleant, setSuppleant] = useState(false);
  const [tente, setTente] = useState(false);
  const sansReferent = SERVICES_DESTINATAIRES.filter((x) => !s.referents.some((r) => r.service === x.service && !r.suppleant));
  const ajouter = async () => {
    setTente(true);
    if (!/^\d+$/.test(uid) || !nom.trim()) return;
    if (!(await s.ajouterReferent({ uid, nom: nom.trim(), groupe, service, suppleant }))) return;
    setUid("");
    setNom("");
    setTente(false);
  };
  return (
    <>
      <PageHead title="Référents des services" subtitle="Comptes G1 qui reçoivent et confirment les recommandations de leur service. Toute modification est tracée." />
      {sansReferent.length > 0 && (
        <div className="notice notice-amber">
          <Icon name="alert" />
          <div>
            <Text className="notice-title">{sansReferent.length} service(s) sans référent titulaire</Text>
            <Text>{sansReferent.map((x) => `${x.groupe} · ${x.service}`).join(", ")}. Demandez au groupe de désigner un référent et un suppléant (§12.2).</Text>
          </div>
        </div>
      )}
      <div className="admin-grid">
        <Card className="flush">
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Groupe</th>
                  <th>Service</th>
                  <th>Référent</th>
                  <th>uid G1</th>
                  <th>Rôle</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {[...s.referents]
                  .sort((a, b) => a.service.localeCompare(b.service) || Number(a.suppleant) - Number(b.suppleant))
                  .map((r) => (
                    <tr key={r.uid}>
                      <td><Badge tone={r.groupe.toLowerCase()}>{r.groupe}</Badge></td>
                      <td><strong>{r.service}</strong></td>
                      <td>{r.nom}</td>
                      <td><code>{r.uid}</code></td>
                      <td>{r.suppleant ? <Status tone="gray">Suppléant</Status> : <Status tone="green">Titulaire</Status>}</td>
                      <td>
                        <button type="button" className="icon-link" aria-label={`Retirer ${r.nom}`} onClick={() => s.supprimerReferent(r.uid)}>
                          <Icon name="trash" size={16} />
                        </button>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
        </Card>
        <Card>
          <h2 className="section-title">Enregistrer un référent</h2>
          <Text className="muted">Le référent se connecte avec son compte G1 habituel, quel que soit son rôle.</Text>
          <Field label="uid G1 *" value={uid} onChange={setUid} placeholder="Ex. 2047" error={tente && !/^\d+$/.test(uid) ? "uid numérique obligatoire." : undefined} />
          <Field label="Nom *" value={nom} onChange={setNom} placeholder="Prénom Nom" error={tente && !nom.trim() ? "Nom obligatoire." : undefined} />
          <Select
            label="Groupe"
            value={groupe}
            options={GROUPES.map((g) => ({ value: g, label: GROUPE_LIBELLE[g] }))}
            onChange={(g) => {
              setGroupe(g as Groupe);
              setService(SERVICES_DESTINATAIRES.find((x) => x.groupe === g)!.service);
            }}
          />
          <Select label="Service" value={service} options={services.map((x) => ({ value: x.service, label: x.service }))} onChange={setService} />
          <label className="demo-toggle">
            <input type="checkbox" checked={suppleant} onChange={(e) => setSuppleant(e.target.checked)} /> Suppléant
          </label>
          <Button icon="plus" onClick={ajouter}>
            Enregistrer
          </Button>
          <JsonBloc titre="POST /api/v1/macert/admin/referents" valeur={{ uid, groupe, service }} />
        </Card>
      </div>
      <DevNote title="Référents" api={["referents"]}>
        GET /admin/referents, POST {"{ uid, groupe, service }"}, DELETE /admin/referents/{"{uid}"}. Un même uid ne
        peut être référent que d’un service. Le nom est affiché pour la démo ; en production il vient de G1.
      </DevNote>
    </>
  );
}

export function Sources() {
  const s = useStore();
  return (
    <>
      <PageHead title="Sources autorisées" subtitle="Services autorisés à envoyer des alertes à la porte commune. Désactiver une source = ses alertes sont refusées (403)." />
      <Card className="flush">
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Groupe</th>
                <th>Service (client_id = sub du jeton)</th>
                <th>Types autorisés</th>
                <th>Dernière alerte</th>
                <th>État</th>
                <th>Activation</th>
              </tr>
            </thead>
            <tbody>
              {s.sources.map((x) => (
                <tr key={x.service}>
                  <td><Badge tone={x.groupe.toLowerCase()}>{x.groupe}</Badge></td>
                  <td><strong>{x.service}</strong></td>
                  <td>
                    <div className="chip-row">
                      {SOURCES[x.service].types.map((t) => (
                        <code key={t}>{t}</code>
                      ))}
                    </div>
                  </td>
                  <td>{x.derniere_alerte ? dateCourte(x.derniere_alerte) : "Jamais"}</td>
                  <td><Status tone={x.active ? "green" : "gray"}>{x.active ? "Active" : "Inactive"}</Status></td>
                  <td>
                    <button
                      type="button"
                      role="switch"
                      aria-checked={x.active}
                      aria-label={`Activer ${x.service}`}
                      className={`toggle ${x.active ? "on" : ""}`}
                      onClick={() => {
                        s.basculerSource(x.service);
                        s.toast(`${x.service} ${x.active ? "désactivée" : "activée"}.`);
                      }}
                    >
                      <i />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
      <DevNote title="Sources" api={["sources"]}>
        GET /admin/sources, PUT /admin/sources/{"{service}"} {"{ \"active\": false }"}. La liste initiale vient de
        MACERT_SOURCES_AUTORISEES. Les types autorisés par source sont fixés par le contrat (§11.4) et ne sont pas
        modifiables ici : un nouveau type passe par une nouvelle version du contrat.
      </DevNote>
    </>
  );
}

export function Referentiels() {
  return (
    <>
      <PageHead title="Référentiels" subtitle="Listes de valeurs et délais du contrat (GET /referentiels). Lecture seule : ils changent avec le contrat, pas par l’interface." />
      <div className="ds-grid">
        <Card>
          <h2 className="ds-title">Gravités et délais</h2>
          <table>
            <thead>
              <tr>
                <th>Gravité</th>
                <th>Qualification</th>
                <th>Échéance d’une recommandation</th>
              </tr>
            </thead>
            <tbody>
              {GRAVITES.map((g) => (
                <tr key={g}>
                  <td><SeverityBadge level={g} /></td>
                  <td>{delaiQualificationMin(g) === 30 ? "30 min" : "4 h"}</td>
                  <td>{dureeLisible(ECHEANCE_RECO_MIN[g] * MINUTE)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
        <Card>
          <h2 className="ds-title">Statuts</h2>
          <Text className="label">INCIDENT</Text>
          <div className="chip-row">{STATUTS_INCIDENT.map((x) => <code key={x}>{x}</code>)}</div>
          <Text className="label">RECOMMANDATION</Text>
          <div className="chip-row">{STATUTS_RECOMMANDATION.map((x) => <code key={x}>{x}</code>)}</div>
          <Text className="label">NOTIFICATION M2</Text>
          <div className="chip-row">{STATUTS_M2.map((x) => <code key={x}>{x}</code>)}</div>
          <Text className="label">DÉCISION S2</Text>
          <div className="chip-row">{DECISIONS_S2.map((x) => <code key={x}>{x}</code>)}</div>
        </Card>
        <Card className="span-2">
          <h2 className="ds-title">Types d’incident</h2>
          <div className="chip-row">
            {TYPES_INCIDENT.map((t) => (
              <Badge key={t} tone="neutral">
                {t} · {TYPE_LIBELLE[t]}
              </Badge>
            ))}
          </div>
        </Card>
        <Card className="span-2">
          <h2 className="ds-title">Types d’alerte par source et incident créé</h2>
          <table>
            <thead>
              <tr>
                <th>Source</th>
                <th>Type d’alerte</th>
                <th>Libellé</th>
                <th>Incident créé si non regroupée</th>
              </tr>
            </thead>
            <tbody>
              {Object.entries(SOURCES).flatMap(([src, def]) =>
                def.types.map((t) => (
                  <tr key={`${src}-${t}`}>
                    <td><Badge tone={def.groupe.toLowerCase()}>{def.groupe}</Badge> {src}</td>
                    <td><code>{t}</code></td>
                    <td>{EVENEMENT_LIBELLE[t as TypeEvenement]}</td>
                    <td>{STATUT_LIBELLE.DECLARE} · {TYPE_LIBELLE[EVENEMENT_VERS_INCIDENT[t as TypeEvenement]]}</td>
                  </tr>
                )),
              )}
            </tbody>
          </table>
        </Card>
        <Card className="span-2">
          <h2 className="ds-title">Services destinataires de recommandations</h2>
          <div className="chip-row">
            {SERVICES_DESTINATAIRES.map((x) => (
              <Badge key={x.service} tone={x.groupe.toLowerCase()}>
                {x.groupe} · {x.service}
                {x.source ? " · source" : ""}
              </Badge>
            ))}
          </div>
          <Text className="muted">Ainsi que tout établissement (destinataire : son RSSI).</Text>
        </Card>
      </div>
      <DevNote title="Référentiels" api={["referentiels"]}>
        Le front charge GET /referentiels une fois au démarrage pour remplir les listes ; les libellés français sont
        dans src/domain.ts. Une valeur ajoutée n’est pas un changement cassant.
      </DevNote>
    </>
  );
}

/* ================================================================== */
/* Supervision M2 (lecture seule : SUPER_ADMIN peut lire, pas relancer) */
/* ================================================================== */

const TON_M2 = { EN_ATTENTE: "amber", ENVOYE: "blue", ACQUITTE: "green", ECHEC: "red", NON_APPLICABLE: "gray" } as const;

export function SupervisionM2() {
  const s = useStore();
  const liste = s.incidents
    .filter((i) => i.notification_m2.statut !== "NON_APPLICABLE")
    .sort((a, b) => b.date_declaration.localeCompare(a.date_declaration));
  const nb = (st: string) => liste.filter((i) => i.notification_m2.statut === st).length;
  return (
    <>
      <PageHead
        eyebrow="S3 → S2 · ms-certification-dm-ia"
        title="Supervision des notifications M2"
        subtitle="Signalements d’IA défaillantes envoyés au comité de certification (S2). Lecture seule : seul un analyste peut relancer un envoi en échec."
      />
      <div className="stats-grid four">
        <StatCard label="Notifications M2" value={String(liste.length)} note="INCIDENT_IA, gravité GRAVE ou CRITIQUE, IA certifiée" icon="send" />
        <StatCard label="Accusé de réception" value={String(nb("ACQUITTE"))} note="Référence S2 reçue" tone="safe" />
        <StatCard label="En cours" value={String(nb("EN_ATTENTE") + nb("ENVOYE"))} note={`${M2_PLANNING_S.length} tentatives au maximum`} tone="warn" />
        <StatCard label="En échec" value={String(nb("ECHEC"))} note="À relancer par un analyste" tone={nb("ECHEC") ? "danger" : undefined} />
      </div>
      <Card className="flush">
        {liste.length === 0 ? (
          <div className="empty-state">
            <Icon name="send" size={30} />
            <Text className="strong">Aucune notification M2</Text>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Incident</th>
                  <th>IA · certificat</th>
                  <th>Gravité</th>
                  <th>Statut M2</th>
                  <th>Tentatives</th>
                  <th>Référence S2</th>
                  <th>Dernière décision de S2</th>
                </tr>
              </thead>
              <tbody>
                {liste.map((i) => {
                  const d = i.decisions_s2[i.decisions_s2.length - 1];
                  return (
                    <tr key={i.numero}>
                      <td><strong>{i.numero}</strong><small>{nomEtablissement(i.etablissement_id)}</small></td>
                      <td>{i.ia_id}<small>{i.certificat_id}</small></td>
                      <td><SeverityBadge level={i.gravite} /></td>
                      <td><Status tone={TON_M2[i.notification_m2.statut]}>{STATUT_M2_LIBELLE[i.notification_m2.statut]}</Status></td>
                      <td>{i.notification_m2.tentatives} / {M2_PLANNING_S.length}{i.notification_m2.derniere_tentative && <small>{dateCourte(i.notification_m2.derniere_tentative)}</small>}</td>
                      <td>{i.notification_m2.reference_s2 ? <code>{i.notification_m2.reference_s2}</code> : <span className="muted">—</span>}</td>
                      <td>{d ? <>{DECISION_S2_LIBELLE[d.decision]}<small>{dateCourte(d.date_decision)}</small></> : <span className="muted">En attente</span>}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </Card>
      <DevNote title="Supervision M2" api={["lister", "m2-get"]}>
        SUPER_ADMIN lit GET /incidents/{"{numero}"}/notifications-m2 (contrat §9.1) mais ne peut ni relancer
        (POST …/renvoi réservé à ANALYSTE_CERT) ni ouvrir le poste de l’incident. Une notification en ÉCHEC
        apparaît aussi dans les notifications de l’analyste.
      </DevNote>
    </>
  );
}

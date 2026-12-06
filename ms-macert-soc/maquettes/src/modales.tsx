/** Fenêtres d'action (toutes tracées) et démo guidée. */
import { useState } from "react";
import { COMPTES, REGISTRE_IA } from "./data";
import {
  ECHEANCE_RECO_MIN,
  ETABLISSEMENTS,
  EVENEMENT_LIBELLE,
  EVENEMENT_VERS_INCIDENT,
  FENETRE_REGROUPEMENT_MIN,
  GRAVITES,
  GRAVITE_LIBELLE,
  GROUPES,
  GROUPE_LIBELLE,
  LONGUEURS,
  MINUTE,
  SERVICES_DESTINATAIRES,
  SOURCES,
  SOURCES_AUTORISEES,
  TYPES_INCIDENT,
  TYPE_LIBELLE,
  dateCourte,
  dureeLisible,
  espacesDuCompte,
  m2Applicable,
  nomEtablissement,
  type DestinataireType,
  type Gravite,
  type Groupe,
  type SourceService,
  type TypeEvenement,
  type TypeIncident,
} from "./domain";
import { JsonBloc } from "./layout";
import { incidentPourRegroupement, useIncident, useStore, type EtatGuide, type Store } from "./store";
import { Badge, Button, Field, Icon, Modal, Select, SeverityBadge, Text } from "./ui";

const versLocal = (iso: string) => new Date(new Date(iso).getTime() - new Date().getTimezoneOffset() * MINUTE).toISOString().slice(0, 16);

/** Suggestions de recommandations selon le type (exemples du §12.6). */
const SUGGESTIONS: Partial<Record<TypeIncident, { groupe?: Groupe; service?: string; etablissement?: boolean; action: string }[]>> = {
  FAUSSE_ALERTE_PUBLIQUE: [
    { groupe: "G2", service: "ms-citizen-multilingual", action: "Retirer l’alerte publique et publier un démenti dans toutes les langues" },
    { groupe: "G1", service: "ms-identite-ins", action: "Suspendre le compte émetteur et révoquer ses jetons" },
  ],
  HAMECONNAGE: [
    { groupe: "G2", service: "ms-citizen-multilingual", action: "Prévenir les citoyens de la campagne d’hameçonnage" },
    { groupe: "G1", service: "ms-identite-ins", action: "Bloquer l’adresse IP source des connexions massives" },
  ],
  COMPTE_COMPROMIS: [
    { groupe: "G1", service: "ms-identite-ins", action: "Suspendre le compte et révoquer ses jetons" },
    { groupe: "G1", service: "ms-identite-ins", action: "Imposer un nouveau code OTP au titulaire" },
    { groupe: "G1", service: "ms-facturation-amo", action: "Annuler les FSE frauduleuses émises par le compte" },
  ],
  FUITE_DONNEES: [
    { groupe: "G3", service: "ms-entrepot-omop", action: "Bloquer l’accès du compte et supprimer l’export" },
    { groupe: "G4", service: "ms-mdp-clinique", action: "Renforcer le contrôle d’accès aux dossiers hors établissement" },
  ],
  INCIDENT_IA: [
    { etablissement: true, action: "Cesser d’utiliser l’IA jusqu’à la décision du comité de certification" },
    { groupe: "G4", service: "ms-ai-grc", action: "Vérifier la fiche de l’IA dans le registre national" },
  ],
  RANCONGICIEL: [
    { etablissement: true, action: "Isoler les postes touchés et restaurer depuis les sauvegardes hors ligne" },
    { etablissement: true, action: "Réinitialiser les mots de passe des comptes du domaine" },
  ],
  CYBERATTAQUE: [{ groupe: "G5", service: "ms-health-data-exchange", action: "Révoquer le partenaire ou le certificat inconnu" }],
};

export function Modales() {
  const s = useStore();
  if (!s.modale) return null;
  const fermer = () => s.setModale(null);
  switch (s.modale.type) {
    case "qualifier":
      return <Qualifier fermer={fermer} />;
    case "fausse-alerte":
      return <FausseAlerte fermer={fermer} />;
    case "recommander":
      return <Recommander fermer={fermer} />;
    case "cloturer":
      return <Cloturer fermer={fermer} />;
    case "modifier-reco":
    case "annuler-reco":
      return <ModifierReco fermer={fermer} recoId={s.modale.recoId} annuler={s.modale.type === "annuler-reco"} />;
    case "evenement":
      return <DetailEvenement fermer={fermer} id={s.modale.evenementId} />;
    case "rattacher":
      return <Rattacher fermer={fermer} />;
    case "simuler-alerte":
      return <SimulerAlerte fermer={fermer} />;
    case "jeton":
      return <Jeton fermer={fermer} />;
    case "demo":
      return <ChoixDemo fermer={fermer} />;
    case "assigner":
      return <Assigner fermer={fermer} numeros={s.modale.numeros} />;
  }
}

function Actions({ fermer, children }: { fermer: () => void; children: React.ReactNode }) {
  return (
    <div className="modal-actions">
      <Button variant="secondary" onClick={fermer}>
        Annuler
      </Button>
      {children}
    </div>
  );
}

/** POST /incidents/{numero}/assignation : à soi-même ou à un autre analyste (tracé). */
function Assigner({ fermer, numeros }: { fermer: () => void; numeros: string[] }) {
  const s = useStore();
  // GET /analystes : comptes ANALYSTE_CERT actifs chez G1 (D23)
  const analystes = s.analystes;
  const [uid, setUid] = useState(s.compte?.uid ?? analystes[0]?.uid ?? "");
  const charge = (nom: string) => s.incidents.filter((i) => i.analyste === nom && i.statut !== "CLOS" && i.statut !== "FAUSSE_ALERTE").length;
  return (
    <Modal titre={numeros.length > 1 ? `Assigner ${numeros.length} incidents` : `Assigner ${numeros[0]}`} onClose={fermer}>
      <Text className="muted">L’analyste choisi devient responsable de la qualification et du suivi. L’assignation est tracée dans l’historique.</Text>
      <div className="place-list" role="radiogroup" aria-label="Analyste">
        {analystes.map((a) => (
          <button type="button" role="radio" aria-checked={uid === a.uid} key={a.uid} className={`place-card ${uid === a.uid ? "selected" : ""}`} onClick={() => setUid(a.uid)}>
            <div className="place-icon">
              <Icon name="user" />
            </div>
            <div>
              <Text className="strong">
                {a.nom}
                {a.uid === s.compte?.uid ? " (moi)" : ""}
              </Text>
              <Text className="muted">
                uid {a.uid} · Analyste CERT · {charge(a.nom)} incident(s) en cours
              </Text>
            </div>
          </button>
        ))}
      </div>
      <JsonBloc titre={`POST /incidents/${numeros[0]}/assignation`} valeur={{ analyste_uid: uid }} />
      <Actions fermer={fermer}>
        <Button icon="user" onClick={async () => (await s.assigner(numeros, uid)) && fermer()}>
          Assigner
        </Button>
      </Actions>
    </Modal>
  );
}

function Qualifier({ fermer }: { fermer: () => void }) {
  const s = useStore();
  const i = useIncident();
  const [type, setType] = useState<TypeIncident>(i.type);
  const [gravite, setGravite] = useState<Gravite>(i.gravite);
  const [iaId, setIaId] = useState(i.ia_id ?? "");
  const [perimetre, setPerimetre] = useState(i.perimetre ?? "");
  const [justification, setJustification] = useState("");
  const [tente, setTente] = useState(false);
  const ia = REGISTRE_IA.find((x) => x.ia_id === iaId);
  const m2 = m2Applicable(type, gravite, iaId) && Boolean(ia?.certificat_id);
  const valider = async () => {
    setTente(true);
    if (!justification.trim() || (type === "INCIDENT_IA" && !iaId)) return;
    if (await s.qualifier(i.numero, { type, gravite, ia_id: type === "INCIDENT_IA" ? iaId : undefined, perimetre, justification: justification.trim() })) fermer();
  };
  return (
    <Modal titre={`Qualifier ${i.numero}`} onClose={fermer}>
      <div className="form-grid">
        <Select label="Type" value={type} options={TYPES_INCIDENT.map((t) => ({ value: t, label: TYPE_LIBELLE[t] }))} onChange={(v) => setType(v as TypeIncident)} />
        <Select label={`Gravité (estimée : ${GRAVITE_LIBELLE[i.gravite_estimee]})`} value={gravite} options={GRAVITES.map((g) => ({ value: g, label: GRAVITE_LIBELLE[g] }))} onChange={(v) => setGravite(v as Gravite)} />
        {type === "INCIDENT_IA" && (
          <Select
            label="IA concernée (registre S1) *"
            value={iaId}
            options={[{ value: "", label: "Choisir…" }, ...REGISTRE_IA.map((x) => ({ value: x.ia_id, label: `${x.nom} · ${x.certificat_id ?? "non certifiée"}` }))]}
            onChange={setIaId}
          />
        )}
        <Field label="Périmètre" value={perimetre} onChange={setPerimetre} placeholder="Établissement, service, systèmes" />
        <div className="span-2">
          <Field label="Justification *" placeholder="Pourquoi ce type et cette gravité ?" value={justification} onChange={setJustification} multiline maxLength={1000} error={tente && !justification.trim() ? "La justification est obligatoire." : undefined} />
        </div>
      </div>
      {type === "INCIDENT_IA" && (
        <div className={`notice ${m2 ? "notice-blue" : "notice-amber"}`}>
          <Icon name="brain" />
          <Text>
            {m2
              ? `La qualification déclenchera la notification M2 vers S2 pour ${ia!.nom} (${ia!.certificat_id}, classe ${ia!.classe_risque}).`
              : !iaId
                ? "Choisissez l’IA concernée."
                : !ia?.certificat_id
                  ? "IA non certifiée par S2 : pas de M2. Adressez une recommandation au groupe propriétaire."
                  : "Gravité inférieure à « Grave » : pas de M2."}
          </Text>
        </div>
      )}
      <JsonBloc titre={`POST …/incidents/${i.numero}/qualification`} valeur={{ type, gravite, ...(type === "INCIDENT_IA" ? { ia_id: iaId || null, certificat_id: ia?.certificat_id ?? null } : {}), perimetre, justification }} />
      <Actions fermer={fermer}>
        <Button onClick={valider}>{m2 ? "Qualifier et notifier S2" : "Qualifier"}</Button>
      </Actions>
    </Modal>
  );
}

function FausseAlerte({ fermer }: { fermer: () => void }) {
  const s = useStore();
  const i = useIncident();
  const [j, setJ] = useState("");
  const [tente, setTente] = useState(false);
  return (
    <Modal titre={`Classer ${i.numero} en fausse alerte`} onClose={fermer}>
      <Text className="muted">L’incident sera terminé. Les alertes rattachées restent consultables ; une nouvelle alerte sur la même cible ouvrira un nouvel incident.</Text>
      <Field label="Justification *" placeholder="Pourquoi est-ce une fausse alerte ?" value={j} onChange={setJ} multiline maxLength={1000} error={tente && !j.trim() ? "La justification est obligatoire." : undefined} />
      <Actions fermer={fermer}>
        <Button
          variant="danger"
          onClick={async () => {
            setTente(true);
            if (!j.trim()) return;
            if (await s.fausseAlerte(i.numero, j.trim())) fermer();
          }}
        >
          Confirmer
        </Button>
      </Actions>
    </Modal>
  );
}

function Recommander({ fermer }: { fermer: () => void }) {
  const s = useStore();
  const i = useIncident();
  const [dt, setDt] = useState<DestinataireType>("GROUPE");
  const [groupe, setGroupe] = useState<Groupe>("G1");
  const [service, setService] = useState("ms-identite-ins");
  const [etab, setEtab] = useState(i.etablissement_id && ETABLISSEMENTS[i.etablissement_id] ? i.etablissement_id : "CHU_TETOUAN");
  const [action, setAction] = useState("");
  const [echeance, setEcheance] = useState(versLocal(s.echeanceParDefaut(i.gravite)));
  const [tente, setTente] = useState(false);
  const services = SERVICES_DESTINATAIRES.filter((x) => x.groupe === groupe);
  const referents = s.referents.filter((r) => r.service === service);
  const suggestions = SUGGESTIONS[i.type] ?? [];
  const erreurEcheance = !echeance ? "Échéance obligatoire." : new Date(echeance).getTime() <= Date.now() ? "L’échéance doit être dans le futur." : undefined;
  const valider = async () => {
    setTente(true);
    if (!action.trim() || erreurEcheance) return;
    const ok = await s.ajouterReco(i.numero, {
      destinataire_type: dt,
      ...(dt === "GROUPE" ? { groupe, service } : { etablissement_id: etab }),
      action: action.trim(),
      echeance: new Date(echeance).toISOString(),
    });
    if (ok) fermer();
  };
  return (
    <Modal titre={`Nouvelle recommandation · ${i.numero}`} onClose={fermer}>
      {suggestions.length > 0 && (
        <>
          <Text className="label">SUGGESTIONS POUR « {TYPE_LIBELLE[i.type].toUpperCase()} »</Text>
          <div className="suggestion-list">
            {suggestions.map((x) => (
              <button
                type="button"
                key={x.action}
                className={action === x.action ? "selected" : ""}
                onClick={() => {
                  setAction(x.action);
                  if (x.etablissement) setDt("ETABLISSEMENT");
                  else {
                    setDt("GROUPE");
                    setGroupe(x.groupe!);
                    setService(x.service!);
                  }
                }}
              >
                {x.etablissement ? "Établissement" : `${x.groupe} · ${x.service}`} — {x.action}
              </button>
            ))}
          </div>
        </>
      )}
      <div className="segmented" role="radiogroup" aria-label="Type de destinataire">
        <button type="button" role="radio" aria-checked={dt === "GROUPE"} className={dt === "GROUPE" ? "on" : ""} onClick={() => setDt("GROUPE")}>
          Service d’un groupe
        </button>
        <button type="button" role="radio" aria-checked={dt === "ETABLISSEMENT"} className={dt === "ETABLISSEMENT" ? "on" : ""} onClick={() => setDt("ETABLISSEMENT")}>
          Établissement (RSSI)
        </button>
      </div>
      <div className="form-grid">
        {dt === "GROUPE" ? (
          <>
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
            <div className="span-2">
              {referents.length ? (
                <Text className="muted">Reçue par : {referents.map((r) => `${r.nom}${r.suppleant ? " (suppléant)" : ""}`).join(", ")}.</Text>
              ) : (
                <div className="notice notice-amber compact">
                  <Icon name="alert" />
                  <Text>Aucun référent enregistré pour {service} : la recommandation sera visible dès qu’un référent sera désigné. Prévenez l’administrateur.</Text>
                </div>
              )}
            </div>
          </>
        ) : (
          <Select label="Établissement" value={etab} options={Object.entries(ETABLISSEMENTS).map(([id, e]) => ({ value: id, label: `${e.nom} (${id})` }))} onChange={setEtab} />
        )}
        <div className="span-2">
          <Field label="Action demandée *" value={action} onChange={setAction} placeholder="Action précise et vérifiable…" multiline maxLength={500} error={tente && !action.trim() ? "L’action est obligatoire." : undefined} />
        </div>
        <Field
          label="Échéance *"
          type="datetime-local"
          value={echeance}
          onChange={setEcheance}
          hint={`Par défaut pour une gravité ${GRAVITE_LIBELLE[i.gravite].toLowerCase()} : ${dureeLisible(ECHEANCE_RECO_MIN[i.gravite] * MINUTE)}`}
          error={tente ? erreurEcheance : undefined}
        />
      </div>
      <JsonBloc
        titre={`POST …/incidents/${i.numero}/recommandations`}
        valeur={{ destinataire_type: dt, ...(dt === "GROUPE" ? { groupe, service } : { etablissement_id: etab }), action, echeance: echeance ? new Date(echeance).toISOString() : null }}
      />
      <Actions fermer={fermer}>
        <Button icon="send" onClick={valider}>
          Envoyer la recommandation
        </Button>
      </Actions>
    </Modal>
  );
}

function ModifierReco({ fermer, recoId, annuler }: { fermer: () => void; recoId: string; annuler: boolean }) {
  const s = useStore();
  const r = s.recommandations.find((x) => x.id === recoId)!;
  const [action, setAction] = useState(r.action);
  const [echeance, setEcheance] = useState(versLocal(r.echeance));
  const [motif, setMotif] = useState("");
  const [tente, setTente] = useState(false);
  return (
    <Modal titre={annuler ? `Annuler ${r.id}` : `Modifier ${r.id}`} onClose={fermer}>
      {annuler ? (
        <>
          <Text className="muted">Une recommandation annulée ne bloque plus la clôture et ne peut plus être confirmée. Le destinataire est informé.</Text>
          <Field label="Motif de l’annulation *" value={motif} onChange={setMotif} multiline error={tente && !motif.trim() ? "Le motif est obligatoire." : undefined} />
        </>
      ) : (
        <>
          <Field label="Action" value={action} onChange={setAction} multiline maxLength={500} />
          <Field label="Échéance" type="datetime-local" value={echeance} onChange={setEcheance} />
        </>
      )}
      <JsonBloc titre={`PATCH /api/v1/macert/recommandations/${r.id}`} valeur={annuler ? { statut: "ANNULEE", commentaire: motif } : { action, echeance: echeance ? new Date(echeance).toISOString() : null }} />
      <Actions fermer={fermer}>
        <Button
          variant={annuler ? "danger" : "primary"}
          onClick={async () => {
            setTente(true);
            if (annuler && !motif.trim()) return;
            const ok = annuler
              ? await s.modifierReco(r.id, { annuler: motif.trim() })
              : await s.modifierReco(r.id, { action: action.trim(), echeance: new Date(echeance).toISOString() });
            if (ok) fermer();
          }}
        >
          {annuler ? "Annuler la recommandation" : "Enregistrer"}
        </Button>
      </Actions>
    </Modal>
  );
}

function Cloturer({ fermer }: { fermer: () => void }) {
  const s = useStore();
  const i = useIncident();
  const [cause, setCause] = useState("");
  const [mesures, setMesures] = useState("");
  const [lecons, setLecons] = useState("");
  const [cndp, setCndp] = useState(false);
  const [macert, setMacert] = useState(false);
  const [tente, setTente] = useState(false);
  const fuite = i.type === "FUITE_DONNEES" || i.audits.some((a) => a.nb_resultats > 0);
  return (
    <Modal titre={`Clôturer ${i.numero}`} onClose={fermer}>
      <div className="form-grid">
        <div className="span-2">
          <Field label="Cause racine *" value={cause} onChange={setCause} placeholder="Ex. mot de passe réutilisé, sans second facteur" error={tente && !cause.trim() ? "La cause racine est obligatoire." : undefined} />
        </div>
        <div className="span-2">
          <Field label="Mesures appliquées *" value={mesures} onChange={setMesures} placeholder="Ce que les destinataires ont fait" multiline error={tente && !mesures.trim() ? "Les mesures sont obligatoires." : undefined} />
        </div>
        <div className="span-2">
          <Field label="Leçons apprises" value={lecons} onChange={setLecons} placeholder="Mesures durables, retour d’expérience" multiline />
        </div>
      </div>
      <label className="demo-toggle">
        <input type="checkbox" checked={cndp} onChange={(e) => setCndp(e.target.checked)} /> Avis à la CNDP transmis (fuite de données personnelles confirmée, loi 09-08)
      </label>
      {fuite && !cndp && (
        <div className="notice notice-amber compact">
          <Icon name="alert" />
          <Text>Cet incident peut impliquer des données personnelles : vérifiez l’obligation d’avis à la CNDP.</Text>
        </div>
      )}
      <label className="demo-toggle">
        <input type="checkbox" checked={macert} onChange={(e) => setMacert(e.target.checked)} /> Signalement au maCERT national (DGSSI) effectué
      </label>
      <JsonBloc titre={`POST …/incidents/${i.numero}/cloture`} valeur={{ cause_racine: cause, mesures, lecons, notification_cndp: cndp, signalement_macert_national: macert }} />
      <Actions fermer={fermer}>
        <Button
          onClick={async () => {
            setTente(true);
            if (!cause.trim() || !mesures.trim()) return;
            if (await s.cloturer(i.numero, { cause_racine: cause.trim(), mesures: mesures.trim(), lecons: lecons.trim(), notification_cndp: cndp, signalement_macert_national: macert })) fermer();
          }}
        >
          Clôturer
        </Button>
      </Actions>
    </Modal>
  );
}

function DetailEvenement({ fermer, id }: { fermer: () => void; id: string }) {
  const s = useStore();
  const e = s.evenements.find((x) => x.evenement_id === id)!;
  return (
    <Modal titre={`${e.evenement_id} · ${EVENEMENT_LIBELLE[e.type]}`} surtitre="ALERTE REÇUE PAR LA PORTE COMMUNE" onClose={fermer}>
      <dl className="dl-grid">
        <div><dt>Source</dt><dd>{SOURCES[e.source].groupe} · {e.source}</dd></div>
        <div><dt>Gravité estimée</dt><dd><SeverityBadge level={e.gravite_estimee} /></dd></div>
        <div><dt>Détectée</dt><dd>{dateCourte(e.date_detection)}</dd></div>
        <div><dt>Reçue</dt><dd>{dateCourte(e.recu_le)}</dd></div>
        <div><dt>Incident</dt><dd>{e.incident_id} ({e.regroupe ? "regroupée" : "créé par cette alerte"})</dd></div>
        <div><dt>Établissement</dt><dd>{nomEtablissement(e.etablissement_id)}</dd></div>
      </dl>
      <JsonBloc titre="Corps reçu : POST /api/v1/macert/evenements" valeur={{ source: e.source, type: e.type, gravite_estimee: e.gravite_estimee, date_detection: e.date_detection, compte_uid: e.compte_uid, etablissement_id: e.etablissement_id, cible: e.cible, description: e.description, references: e.references }} />
      <JsonBloc titre="Réponse 202 Accepted" valeur={{ evenement_id: e.evenement_id, incident_id: e.incident_id, regroupe: e.regroupe }} />
      <div className="modal-actions">
        <Button
          onClick={() => {
            fermer();
            s.ouvrirIncident(e.incident_id, "Alertes regroupées");
          }}
        >
          Ouvrir {e.incident_id}
        </Button>
      </div>
    </Modal>
  );
}

function Rattacher({ fermer }: { fermer: () => void }) {
  const s = useStore();
  const i = useIncident();
  const candidates = s.evenements.filter((e) => {
    if (e.incident_id === i.numero) return false;
    const autre = s.incidents.find((x) => x.numero === e.incident_id);
    return autre && autre.statut !== "CLOS";
  });
  return (
    <Modal titre={`Rattacher une alerte à ${i.numero}`} onClose={fermer}>
      <Text className="muted">Pour corriger un regroupement automatique. L’alerte quitte son incident actuel ; l’opération est tracée dans les deux incidents.</Text>
      {candidates.length === 0 && <Text className="muted">Aucune alerte disponible.</Text>}
      <div className="suggestion-list">
        {candidates.map((e) => (
          <button
            type="button"
            key={e.evenement_id}
            onClick={() => {
              s.rattacher(i.numero, e.evenement_id);
              fermer();
            }}
          >
            <strong>{e.evenement_id}</strong> · {e.source} · {EVENEMENT_LIBELLE[e.type]} · {e.compte_uid ? `uid ${e.compte_uid}` : e.cible} · actuellement dans {e.incident_id}
          </button>
        ))}
      </div>
    </Modal>
  );
}

function SimulerAlerte({ fermer }: { fermer: () => void }) {
  const s = useStore();
  const [source, setSource] = useState<SourceService>("ms-identite-ins");
  const types = SOURCES[source].types as readonly TypeEvenement[];
  const [type, setType] = useState<TypeEvenement>(types[0]);
  const [gravite, setGravite] = useState<Gravite>("GRAVE");
  const [compte, setCompte] = useState("5120");
  const [cible, setCible] = useState("COMPTE");
  const [etab, setEtab] = useState("");
  const [description, setDescription] = useState("12 échecs de connexion en 5 min sur le compte");
  const [resultat, setResultat] = useState<{ evenement_id: string; incident_id: string; regroupe: boolean } | null>(null);
  const active = s.sources.find((x) => x.service === source)?.active;
  const corps = { source, type, gravite_estimee: gravite, compte_uid: compte || null, etablissement_id: etab || null, cible, description };
  const prevu = incidentPourRegroupement({ compte_uid: compte || null, cible }, s.incidents, s.evenements);
  return (
    <Modal titre="Simuler une alerte entrante" surtitre="OUTIL DE DÉMONSTRATION · PORTE COMMUNE" onClose={fermer}>
      <Text className="muted">
        Joue le rôle d’un service source qui appelle POST /evenements. Astuce : le compte 5120 a une alerte de moins de 2 h
        (INC-2026-0596) → regroupement ; un autre compte → nouvel incident.
      </Text>
      <div className="form-grid">
        <Select
          label="Source (sub du jeton)"
          value={source}
          options={SOURCES_AUTORISEES.map((x) => ({ value: x, label: `${SOURCES[x].groupe} · ${x}` }))}
          onChange={(v) => {
            setSource(v as SourceService);
            setType(SOURCES[v as SourceService].types[0] as TypeEvenement);
          }}
        />
        <Select label="Type (autorisé pour cette source)" value={type} options={types.map((t) => ({ value: t, label: `${t} · ${EVENEMENT_LIBELLE[t]}` }))} onChange={(v) => setType(v as TypeEvenement)} />
        <Select label="Gravité estimée" value={gravite} options={GRAVITES.map((g) => ({ value: g, label: GRAVITE_LIBELLE[g] }))} onChange={(v) => setGravite(v as Gravite)} />
        <Field label="compte_uid" value={compte} onChange={setCompte} placeholder="Vide si aucun compte" />
        <Field label="cible *" value={cible} onChange={setCible} placeholder="COMPTE, IP:…, ALERTE_PUBLIQUE:…, SCHEMA:…" />
        <Select label="etablissement_id" value={etab} options={[{ value: "", label: "Inconnu" }, ...Object.keys(ETABLISSEMENTS).map((id) => ({ value: id, label: id }))]} onChange={setEtab} />
        <div className="span-2">
          <Field label="description *" value={description} onChange={setDescription} multiline maxLength={LONGUEURS.descriptionEvenement} />
        </div>
      </div>
      <div className={`notice ${active ? "notice-blue" : "notice-red"} compact`}>
        <Icon name={active ? "link" : "alert"} />
        <Text>
          {!active
            ? "Source désactivée par l’administrateur : la porte commune répondrait 403 FORBIDDEN."
            : prevu
              ? `Prévision : regroupée dans ${prevu.numero} (même compte ou même cible, moins de ${FENETRE_REGROUPEMENT_MIN / 60} h).`
              : `Prévision : nouvel incident « ${TYPE_LIBELLE[EVENEMENT_VERS_INCIDENT[type]]} », statut Déclaré.`}
        </Text>
      </div>
      <JsonBloc titre="Corps envoyé (en-têtes : Authorization client_credentials, Idempotency-Key)" valeur={corps} />
      {resultat && <JsonBloc titre="Réponse 202 Accepted" valeur={resultat} />}
      <div className="modal-actions">
        <Button variant="secondary" onClick={fermer}>
          Fermer
        </Button>
        {resultat && (
          <Button
            variant="secondary"
            onClick={() => {
              fermer();
              s.ouvrirIncident(resultat.incident_id, "Alertes regroupées");
            }}
          >
            Ouvrir {resultat.incident_id}
          </Button>
        )}
        <Button
          icon="send"
          disabled={!active || !cible.trim() || !description.trim()}
          onClick={() => {
            const r = s.recevoirAlerte({ source, type, gravite_estimee: gravite, compte_uid: compte.trim() || null, etablissement_id: etab || null, cible: cible.trim(), description: description.trim() });
            setResultat(r);
            s.toast(r.regroupe ? `Alerte regroupée dans ${r.incident_id}.` : `Nouvel incident ${r.incident_id} créé.`);
          }}
        >
          Envoyer l’alerte
        </Button>
      </div>
    </Modal>
  );
}

function Jeton({ fermer }: { fermer: () => void }) {
  const s = useStore();
  const c = s.compte!;
  return (
    <Modal titre="Mon jeton Smart Health ID" surtitre="CLAIMS LUES PAR S3" onClose={fermer}>
      <Text className="muted">S3 ne gère aucun compte : il lit ces claims dans le jeton RS256 émis par G1 et vérifié avec la JWKS.</Text>
      <JsonBloc
        titre="Payload du JWT"
        valeur={{ iss: "http://localhost:8001", aud: "platform-api", sub: c.email, uid: c.uid, email: c.email, roles: c.roles, etablissements: c.etablissements, etablissement_actif: c.etablissement_actif }}
      />
      <dl className="dl-grid">
        <div><dt>Espaces ouverts</dt><dd>{espacesDuCompte(c.roles, Boolean(s.referent)).join(", ") || "aucun"}</dd></div>
        <div><dt>Référent</dt><dd>{s.referent ? `${s.referent.groupe} · ${s.referent.service}` : "non"}</dd></div>
      </dl>
      <div className="modal-actions">
        <Button onClick={fermer}>Fermer</Button>
      </div>
    </Modal>
  );
}

/* ================================================================== */
/* Démo guidée                                                          */
/* ================================================================== */

const compte = (uid: string) => COMPTES.find((c) => c.uid === uid)!;
const ANALYSTE = "2210";
const RSSI = "1187";
const KARIM = "2047";

export const GUIDES: Record<EtatGuide["scenario"], { titre: string; etapes: { texte: string; aller: (s: Store) => void }[] }> = {
  A: {
    titre: "Fausse alerte publique (G2 + G1)",
    etapes: [
      { texte: "Analyste : INC-2026-0571 regroupe 2 alertes (G2 puis G1, même compte 3305). Ouvrez « Données JSON » pour voir le format commun.", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0571", onglet: "Alertes regroupées" }) },
      { texte: "Onglet Recommandations : G2 a confirmé le démenti ; G1 est en retard. L’incident est « En attente de confirmation ».", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0571", onglet: "Recommandations" }) },
      { texte: "Vous êtes Karim, référent G1 · ms-identite-ins. Il ne voit que le contexte minimal. Saisissez un commentaire puis « Confirmer la correction ».", aller: (s) => s.connecter(compte(KARIM), undefined, { page: "reco-detail", recoId: "REC-2026-0142" }) },
      { texte: "Retour chez l’analyste : toutes les recommandations sont confirmées. Cliquez « Clôturer l’incident » (cause racine et mesures obligatoires).", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0571", onglet: "Chronologie" }) },
    ],
  },
  B: {
    titre: "IA défaillante (M2 vers S2)",
    etapes: [
      { texte: "Analyste : M2 a été acquitté par S2 (DOS-CERT-2026-077). Simulez l’appel de S2 avec le bouton « SUSPENDU ».", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0590", onglet: "Notification M2" }) },
      { texte: "Vous êtes le RSSI du CHU de Tétouan : la recommandation est adressée à l’établissement. Confirmez avoir cessé d’utiliser RadioScan.", aller: (s) => s.connecter(compte(RSSI), "CHU_TETOUAN", { page: "reco-detail", recoId: "REC-2026-0150" }) },
      { texte: "Analyste : la décision S2 et la confirmation sont dans la chronologie. Clôturez l’incident.", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0590", onglet: "Chronologie" }) },
    ],
  },
  C: {
    titre: "Compte compromis (enquête M4)",
    etapes: [
      { texte: "Analyste : lancez l’enquête M4 sur le compte 1042 (motif prérempli). Observez le pic nocturne puis « Joindre comme preuve ».", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0594", onglet: "Enquête M4" }) },
      { texte: "La recommandation G1 est BLOQUÉE (titulaire en congé) : l’incident reste « En traitement ». Modifiez son échéance (icône crayon).", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0594", onglet: "Recommandations" }) },
      { texte: "Karim (référent G1) confirme maintenant la correction.", aller: (s) => s.connecter(compte(KARIM), undefined, { page: "reco-detail", recoId: "REC-2026-0133" }) },
      { texte: "Analyste : clôturez en cochant « Avis à la CNDP » si l’enquête montre une fuite.", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: "INC-2026-0594", onglet: "Chronologie" }) },
    ],
  },
  D: {
    titre: "Du RSSI à S2 : déclaration et qualification",
    etapes: [
      { texte: "Vous êtes le RSSI du CHU de Tétouan. Déclarez un « Incident d’IA » sur RadioScan, gravité « Grave ».", aller: (s) => s.connecter(compte(RSSI), "CHU_TETOUAN", { page: "declarer" }) },
      { texte: "Analyste : qualifiez le nouvel incident « Grave » → la notification M2 part. Cochez « Simuler S2 indisponible » dans l’onglet M2 pour voir l’échec et la relance.", aller: (s) => s.connecter(compte(ANALYSTE), undefined, { page: "incident", numero: s.incidents[0].numero, onglet: "Notification M2" }) },
      { texte: "Porte commune : simulez une alerte sur le compte 5120 (regroupée dans INC-2026-0596), puis sur un autre compte (nouvel incident).", aller: (s) => { s.connecter(compte(ANALYSTE), undefined, { page: "alertes" }); s.setModale({ type: "simuler-alerte" }); } },
    ],
  },
};

function ChoixDemo({ fermer }: { fermer: () => void }) {
  const s = useStore();
  return (
    <Modal titre="Démo guidée" surtitre="PARCOURS DE RÉFÉRENCE" onClose={fermer}>
      <Text className="muted">Chaque parcours change de compte automatiquement. Une bulle indique l’action à faire ; « Étape suivante » passe au compte suivant.</Text>
      <div className="demo-choices">
        {(Object.keys(GUIDES) as EtatGuide["scenario"][]).map((k) => (
          <button
            type="button"
            key={k}
            onClick={() => {
              fermer();
              s.setGuide({ scenario: k, etape: 0 });
              GUIDES[k].etapes[0].aller(s);
            }}
          >
            <strong>
              {k}. {GUIDES[k].titre}
            </strong>
            <span>{GUIDES[k].etapes[0].texte}</span>
          </button>
        ))}
      </div>
      <div className="modal-actions">
        <Button variant="ghost" onClick={() => { s.reinitialiser(); fermer(); }}>
          Réinitialiser les données de démo
        </Button>
      </div>
    </Modal>
  );
}

export function BulleGuide() {
  const s = useStore();
  if (!s.guide) return null;
  const g = GUIDES[s.guide.scenario];
  const etape = g.etapes[s.guide.etape];
  const derniere = s.guide.etape === g.etapes.length - 1;
  return (
    <div className="guide-bubble" role="status">
      <Badge tone="safe">
        DÉMO {s.guide.scenario} · ÉTAPE {s.guide.etape + 1}/{g.etapes.length}
      </Badge>
      <Text>{etape.texte}</Text>
      <div className="head-actions">
        {!derniere && (
          <Button
            variant="ghost"
            onClick={() => {
              const n = s.guide!.etape + 1;
              s.setGuide({ scenario: s.guide!.scenario, etape: n });
              g.etapes[n].aller(s);
            }}
          >
            Étape suivante
          </Button>
        )}
        <Button variant="ghost" onClick={() => s.setGuide(null)}>
          Terminer
        </Button>
      </div>
    </div>
  );
}

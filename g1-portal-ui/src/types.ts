export type DgsnStatus = 'VALID' | 'STOLEN' | 'NOT_FOUND';

export interface DgsnVerifyResponse {
  cnie: string;
  status: DgsnStatus;
  nom?: string;
  prenom?: string;
  date_naissance?: string;
  sexe?: string;
  message: string;
}

export type IdentityStatus = 'PROVISOIRE' | 'VALIDEE' | 'QUALIFIEE' | 'FUSIONNEE';

export interface IppRef {
  establishment_code: string;
  ipp: string;
}

export interface PatientCard {
  ins: string;
  cnie?: string;
  nom: string;
  prenom: string;
  nom_complet?: string;
  date_naissance?: string;
  sexe?: string;
  statut: IdentityStatus;
  merged_into_ins?: string;
  organisme_amo?: string;
  droits_ouverts: boolean;
  statut_ald: boolean;
  ipps: IppRef[];
  match_status?: string;
}

export interface ConsentRecord {
  ins: string;
  care_allowed: boolean;
  ai_training_allowed: boolean;
  source: 'G1_FALLBACK' | 'G5_EXCHANGE';
  updated_by: string;
  updated_at: string;
}

export interface MergeResponse {
  action: 'MERGE' | 'SPLIT';
  source_ins: string;
  target_ins: string;
  source_status: IdentityStatus;
  redirect_to_ins?: string;
  transferred_ipps: IppRef[];
  idempotent: boolean;
  motif: string;
  acteur: string;
  timestamp: string;
}

export interface MergeLog {
  id: number;
  action: 'MERGE' | 'SPLIT';
  sourceIns: string;
  targetIns: string;
  motif: string;
  acteur: string;
  transferredIpps?: string;
  createdAt: string;
}

export interface FseItem {
  fse_id: string;
  date_soin: string;
  inpe_praticien: string;
  montant_total_facture: number;
  base_tnr: number;
  taux_amo_applique: number;
  part_amo_remboursee: number;
  reste_a_charge: number;
  statut_liquidation: 'RECUE' | 'EN_COURS_ANALYSE_IA' | 'LIQUIDEE' | 'EN_REVUE_HUMAINE' | 'REJETEE';
}

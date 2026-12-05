import {
  ConsentRecord,
  DgsnVerifyResponse,
  FseItem,
  MergeLog,
  MergeResponse,
  PatientCard,
} from './types';

const API_BASE = import.meta.env.VITE_API_BASE || '';

export interface RequestActor {
  role: string;
  id: string;
  ins?: string;
}

function getHeaders(actor: RequestActor): HeadersInit {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    'X-Actor-Role': actor.role,
    'X-Actor-Id': actor.id,
  };
  if (actor.ins) {
    headers['X-Actor-Ins'] = actor.ins;
  }
  return headers;
}

export async function verifyDgsn(cnie: string, actor: RequestActor): Promise<DgsnVerifyResponse> {
  const url = `${API_BASE}/api/v1/ins/mock-dgsn/verify?cnie=${encodeURIComponent(cnie)}`;
  const res = await fetch(url, {
    method: 'GET',
    headers: getHeaders(actor),
  });
  if (!res.ok) {
    const errorBody = await res.json().catch(() => ({}));
    throw new Error(errorBody.message || `Erreur DGSN HTTP ${res.status}`);
  }
  return res.json();
}

export async function mergeOrSplitIdentities(
  sourceIns: string,
  targetIns: string,
  motif: string,
  action: 'MERGE' | 'SPLIT',
  actor: RequestActor
): Promise<MergeResponse> {
  const url = `${API_BASE}/api/v1/ins/merge`;
  const res = await fetch(url, {
    method: 'POST',
    headers: getHeaders(actor),
    body: JSON.stringify({
      source_ins: sourceIns,
      target_ins: targetIns,
      motif,
      action,
    }),
  });
  if (!res.ok) {
    const errorBody = await res.json().catch(() => ({}));
    throw new Error(errorBody.message || `Erreur fusion/séparation HTTP ${res.status}`);
  }
  return res.json();
}

export async function fetchMergeHistory(ins?: string, actor?: RequestActor): Promise<MergeLog[]> {
  const url = ins
    ? `${API_BASE}/api/v1/ins/merge/history?ins=${encodeURIComponent(ins)}`
    : `${API_BASE}/api/v1/ins/merge/history`;
  const defaultActor: RequestActor = actor || { role: 'RECEPTIONNISTE', id: 'rec-ui' };
  const res = await fetch(url, {
    method: 'GET',
    headers: getHeaders(defaultActor),
  });
  if (!res.ok) {
    return [];
  }
  return res.json();
}

export async function fetchConsent(ins: string, actor: RequestActor): Promise<ConsentRecord> {
  const url = `${API_BASE}/api/v1/ins/${encodeURIComponent(ins)}/consent`;
  const res = await fetch(url, {
    method: 'GET',
    headers: getHeaders(actor),
  });
  if (!res.ok) {
    const errorBody = await res.json().catch(() => ({}));
    throw new Error(errorBody.message || `Erreur lecture consentement HTTP ${res.status}`);
  }
  return res.json();
}

export async function saveConsent(
  ins: string,
  careAllowed: boolean,
  aiTrainingAllowed: boolean,
  actor: RequestActor
): Promise<ConsentRecord> {
  const url = `${API_BASE}/api/v1/ins/${encodeURIComponent(ins)}/consent`;
  const res = await fetch(url, {
    method: 'PUT',
    headers: getHeaders(actor),
    body: JSON.stringify({
      care_allowed: careAllowed,
      ai_training_allowed: aiTrainingAllowed,
    }),
  });
  if (!res.ok) {
    const errorBody = await res.json().catch(() => ({}));
    throw new Error(errorBody.message || `Erreur enregistrement consentement HTTP ${res.status}`);
  }
  return res.json();
}

export async function fetchPatientByIns(ins: string, actor: RequestActor): Promise<PatientCard | null> {
  try {
    const res = await fetch(`${API_BASE}/api/v1/ins/${encodeURIComponent(ins)}`, {
      method: 'GET',
      headers: getHeaders(actor),
    });
    if (res.ok) {
      return await res.json();
    }
  } catch {
    // Backend unavailable
  }
  return null;
}

export async function matchPatientMPI(
  params: { cnie?: string; nom?: string; prenom?: string },
  actor: RequestActor
): Promise<{ patient?: PatientCard }> {
  // 1. Try match endpoint
  try {
    const res = await fetch(`${API_BASE}/api/v1/ins/match`, {
      method: 'POST',
      headers: getHeaders(actor),
      body: JSON.stringify(params),
    });
    if (res.ok) {
      const data = await res.json();
      return { patient: data };
    }
  } catch {
    // Fallback to CNIE lookup if match route is not answering
  }

  // 2. Try direct lookup by CNIE in ms-identite-ins
  if (params.cnie) {
    try {
      const res = await fetch(`${API_BASE}/api/v1/ins/by-cnie/${encodeURIComponent(params.cnie)}`, {
        method: 'GET',
        headers: getHeaders(actor),
      });
      if (res.ok) {
        const data = await res.json();
        return { patient: data };
      }
    } catch {
      // Backend not running
    }
  }

  return {};
}

export async function fetchPatientReimbursements(
  ins: string,
  actor: RequestActor
): Promise<{ items: FseItem[] }> {
  try {
    const res = await fetch(`${API_BASE}/api/v1/fse/patient/${encodeURIComponent(ins)}`, {
      method: 'GET',
      headers: getHeaders(actor),
    });
    if (res.ok) {
      const data = await res.json();
      return { items: data };
    }
  } catch {
    // ms-facturation-amo not yet running
  }
  return { items: [] };
}

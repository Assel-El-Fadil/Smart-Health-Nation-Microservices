const API_BASE = '/api/reception';

// Local-only simulation selector: the backend ignores this cookie outside the explicit local profile.
const localHospital = new URLSearchParams(location.search).get('localHospital');
if (['localhost', '127.0.0.1'].includes(location.hostname) && ['HOSP-001', 'CHU-TET-01'].includes(localHospital)) {
    document.cookie = `g5_local_hospital=${localHospital}; Path=/; SameSite=Strict`;
}
const selectedLocalHospital = document.cookie.match(/(?:^|;\s*)g5_local_hospital=(HOSP-001|CHU-TET-01)(?:;|$)/)?.[1];
if (selectedLocalHospital) {
    const pill = document.querySelector('.topbar-actions .pill');
    if (pill) pill.textContent = `Établissement de démonstration : ${selectedLocalHospital}`;
}

const PAGE_META = {
    dashboard: {
        title: 'Tableau de bord',
        subtitle: 'Vue d’ensemble des sorties hospitalières et de la facturation'
    },
    patients: {
        title: 'Recherche patient',
        subtitle: 'Identification administrative par INS et historique des séjours'
    },
    'new-encounter': {
        title: 'Nouvelle prise en charge',
        subtitle: 'Enregistrer une consultation ou une hospitalisation pour un patient'
    },
    discharges: {
        title: 'Sorties à finaliser',
        subtitle: 'Dossiers validés médicalement, facturation et confirmation du départ'
    },
    invoices: {
        title: 'Facturation & PDF',
        subtitle: 'Génération des factures de sortie et téléchargement PDF'
    }
};

const LABELS = {
    PREPARING: 'En préparation médicale',
    WAITING_MEDICAL_VALIDATION: 'Attente validation médecin',
    WAITING_DEPARTURE: 'Prêt pour départ',
    WAITING_G4_SYNC: 'Attente synchro DPI',
    COMPLETED: 'Sortie finalisée',
    CANCELLED: 'Annulé',
    NOT_CREATED: 'Non générée',
    CREATED: 'Facture générée',
    GENERATED: 'Facture générée',
    FAILED: 'Erreur',
    PENDING: 'En attente',
    NOT_APPLICABLE: 'Non applicable',
    REPORT: 'Compte rendu médical',
    PRESCRIPTION: 'Ordonnance de sortie',
    MEDICAL_DECISION: 'Décision médicale',
    INSTRUCTIONS: 'Consignes au patient',
    AMB: 'Consultation',
    IMP: 'Hospitalisation',
    EMER: 'Urgence',
    'in-progress': 'En cours',
    finished: 'Terminée',
    planned: 'Planifiée',
    arrived: 'Arrivée',
    cancelled: 'Annulée',
    LOCAL_ADAPTER: 'Données locales',
    G4_FHIR_API: 'DPI connecté'
};

function labelOf(key) {
    return LABELS[key] || key || '-';
}

function navigateTo(pageName) {
    document.querySelectorAll('.page').forEach(p => p.classList.remove('active'));
    document.querySelectorAll('.nav-item[data-page]').forEach(b => b.classList.remove('active'));

    document.getElementById(`page-${pageName}`).classList.add('active');
    const activeBtn = document.querySelector(`.nav-item[data-page="${pageName}"]`);
    if (activeBtn) activeBtn.classList.add('active');

    document.getElementById('topbar-title').textContent = PAGE_META[pageName].title;
    document.getElementById('topbar-subtitle').textContent = PAGE_META[pageName].subtitle;

    if (pageName === 'dashboard') loadDashboard();
    if (pageName === 'discharges') {
        backToDischargeList();
        loadDischarges();
    }
    if (pageName === 'invoices') loadInvoicesPage();
}

document.querySelectorAll('.nav-item[data-page]').forEach(btn => {
    btn.addEventListener('click', () => navigateTo(btn.dataset.page));
});

function showToast(message, type = 'success') {
    const toast = document.getElementById('toast');
    toast.textContent = message;
    toast.className = `toast ${type}`;
    setTimeout(() => toast.classList.add('hidden'), 5000);
}

async function apiFetch(path, options = {}) {
    const res = await fetch(`${API_BASE}${path}`, {
        headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
        ...options
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        throw new Error(data.message || `Erreur HTTP ${res.status}`);
    }
    return data;
}

function statusBadge(status) {
    const text = labelOf(status);
    if (status === 'COMPLETED' || status === 'CREATED' || status === 'GENERATED' || status === 'NOT_APPLICABLE' || status === 'finished') {
        return `<span class="badge badge-mint">${text}</span>`;
    }
    if (status === 'WAITING_DEPARTURE' || status === 'WAITING_G4_SYNC' || status === 'in-progress') {
        return `<span class="badge badge-warn">${text}</span>`;
    }
    return `<span class="badge badge-slate">${text}</span>`;
}

function stepStatusBadge(status) {
    if (status === 'COMPLETED') {
        return '<span class="badge badge-mint">Validé</span>';
    }
    if (status === 'NOT_APPLICABLE') {
        return '<span class="badge badge-mint">Non applicable</span>';
    }
    return '<span class="badge badge-slate">En attente</span>';
}

async function loadDashboard() {
    try {
        const all = await apiFetch('/discharges');
        const waitingCount = all.filter(d => d.status === 'WAITING_DEPARTURE').length;
        document.getElementById('kpi-waiting').textContent = waitingCount;
        document.getElementById('kpi-invoiced').textContent = all.filter(d => (d.workflowInvoiceStatus || d.invoiceStatus) === 'CREATED' || d.invoiceStatus === 'GENERATED').length;
        document.getElementById('kpi-completed').textContent = all.filter(d => d.status === 'COMPLETED').length;
        document.getElementById('kpi-preparing').textContent = all.filter(d => d.status === 'PREPARING').length;
        document.getElementById('nav-pending-count').textContent = waitingCount;

        document.getElementById('dashboard-table-wrap').innerHTML = renderDischargesTable(all);
    } catch (err) {
        showToast(err.message, 'error');
    }
}

function renderDischargesTable(items) {
    if (!items.length) {
        return '<p class="panel-sub">Aucun dossier trouvé.</p>';
    }
    return `
        <table>
            <thead>
                <tr>
                    <th>Dossier</th>
                    <th>Patient (INS)</th>
                    <th>Séjour</th>
                    <th>Statut</th>
                    <th>Facture</th>
                    <th>Action</th>
                </tr>
            </thead>
            <tbody>
                ${items.map(d => `
                    <tr>
                        <td><strong>#${d.id}</strong></td>
                        <td><code>${d.patientIns}</code></td>
                        <td><code>${d.encounterId}</code></td>
                        <td>${statusBadge(d.status)}</td>
                        <td>${statusBadge(d.workflowInvoiceStatus || d.invoiceStatus)} ${d.invoiceId ? `· <strong>${d.invoiceId}</strong>` : ''}</td>
                        <td><button class="btn-ghost" onclick="openDischargeDetail(${d.id})">Ouvrir</button></td>
                    </tr>
                `).join('')}
            </tbody>
        </table>
    `;
}

function openDischargeDetail(id) {
    navigateTo('discharges');
    loadDischargeDetails(id);
}

function backToDischargeList() {
    document.getElementById('discharges-list-panel').classList.remove('hidden');
    document.getElementById('discharge-detail-panel').classList.add('hidden');
}

// RECHERCHE PATIENT
function quickSearchIns(ins) {
    document.getElementById('ins-input').value = ins;
    document.getElementById('patient-search-form').dispatchEvent(new Event('submit'));
}

document.getElementById('patient-search-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const ins = document.getElementById('ins-input').value.trim();
    const target = document.getElementById('patient-result');
    target.innerHTML = '<div class="panel">Recherche en cours...</div>';
    try {
        const [patient, encounters] = await Promise.all([
            apiFetch(`/patients/${encodeURIComponent(ins)}`),
            apiFetch(`/patients/${encodeURIComponent(ins)}/encounters`)
        ]);
        target.innerHTML = `
            <div class="panel">
                <div class="panel-header">
                    <div>
                        <h2>${patient.prenom} ${patient.nom}</h2>
                        <p class="panel-sub">INS : <code>${patient.ins}</code> · Né(e) le ${patient.birthDate} · Sexe : ${patient.gender}</p>
                    </div>
                    <span class="badge badge-slate">${labelOf(patient.dataSource)}</span>
                </div>

                <table>
                    <thead>
                        <tr><th>Référence séjour</th><th>Type</th><th>Statut</th><th>Motif</th><th>Médecin</th></tr>
                    </thead>
                    <tbody>
                        ${encounters.length === 0 ? '<tr><td colspan="5">Aucune prise en charge trouvée.</td></tr>' : encounters.map(enc => `
                            <tr>
                                <td><code>${enc.encounterId}</code></td>
                                <td>${labelOf(enc.encounterClass)}</td>
                                <td>${statusBadge(enc.status)}</td>
                                <td>${enc.motif || '-'}</td>
                                <td>${enc.doctorName || enc.doctorInpe || '-'}</td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        `;
    } catch (err) {
        target.innerHTML = `<div class="toast error">${err.message}</div>`;
    }
});

// NOUVELLE PRISE EN CHARGE
document.getElementById('new-encounter-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const target = document.getElementById('new-encounter-result');
    try {
        const created = await apiFetch('/encounters', {
            method: 'POST',
            body: JSON.stringify({
                patientIns: document.getElementById('enc-ins').value.trim(),
                encounterClass: document.getElementById('enc-class').value,
                doctorInpe: document.getElementById('enc-doctor').value.trim(),
                motif: document.getElementById('enc-motif').value.trim()
            })
        });
        showToast(`Prise en charge ${created.encounterId} enregistrée.`);
        target.innerHTML = `
            <div class="sub-box">
                <h3>Prise en charge enregistrée</h3>
                <p>Référence : <code>${created.encounterId}</code> · Type : <strong>${labelOf(created.encounterClass)}</strong> · Statut : ${statusBadge(created.status)}</p>
                <p>Patient : <code>${created.patientIns}</code> · Médecin : <code>${created.doctorInpe}</code> · Établissement : ${created.hospitalId}</p>
            </div>
        `;
    } catch (err) {
        showToast(err.message, 'error');
        target.innerHTML = `<div class="toast error">${err.message}</div>`;
    }
});

// SORTIES À FINALISER
document.getElementById('status-filter').addEventListener('change', loadDischarges);

async function loadDischarges() {
    const status = document.getElementById('status-filter').value;
    const query = status ? `?status=${encodeURIComponent(status)}` : '';
    try {
        const items = await apiFetch(`/discharges${query}`);
        document.getElementById('discharges-table-wrap').innerHTML = renderDischargesTable(items);
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadDischargeDetails(id) {
    document.getElementById('discharges-list-panel').classList.add('hidden');
    const detailEl = document.getElementById('discharge-detail-panel');
    detailEl.classList.remove('hidden');
    detailEl.innerHTML = '<div class="panel">Chargement du dossier...</div>';

    try {
        const d = await apiFetch(`/discharges/${id}`);
        const w = d.workflow;
        const canBill = w.status === 'WAITING_DEPARTURE' || w.status === 'WAITING_G4_SYNC';
        const canConfirm = w.status === 'WAITING_DEPARTURE' || w.status === 'WAITING_G4_SYNC';

        detailEl.innerHTML = `
            <div class="panel">
                <div class="panel-header">
                    <div>
                        <button class="btn-ghost" onclick="backToDischargeList()">← Retour à la liste</button>
                        <h2 style="margin-top:14px;">Dossier #${w.id} — ${d.patient ? `${d.patient.prenom} ${d.patient.nom}` : w.patientIns}</h2>
                        <div class="meta-pills">
                            <span class="meta-pill">INS : <strong>${w.patientIns}</strong></span>
                            <span class="meta-pill">Séjour : <strong>${w.encounterId}</strong></span>
                            <span class="meta-pill">Établissement : <strong>${w.hospitalId}</strong></span>
                        </div>
                    </div>
                    <div>${statusBadge(w.status)}</div>
                </div>

                ${!d.dpiContextAvailable ? '<p class="panel-sub" role="status">Contexte DPI indisponible ou incomplet ; les données administratives restent consultables.</p>' : ''}
                <div class="detail-grid">
                    <div class="sub-box">
                        <h3>Validation médicale (lecture seule)</h3>
                        ${d.medicalSteps.map(s => `
                            <div class="step-row">
                                <span class="step-name"><span class="step-dot"></span>${labelOf(s.stepType)}</span>
                                ${stepStatusBadge(s.status)}
                            </div>
                        `).join('')}
                    </div>

                    <div class="sub-box">
                        <h3>Facture de sortie</h3>
                        ${d.invoice ? `
                            <div style="display:flex;justify-content:space-between;align-items:center;">
                                <strong>${d.invoice.invoiceNumber}</strong>
                                ${statusBadge(d.invoice.status)}
                            </div>
                            <div class="invoice-summary-box">
                                <span class="invoice-total-label">Total à régler</span>
                                <span class="invoice-total-amount">${d.invoice.totalAmount} ${d.invoice.currency}</span>
                            </div>
                            <div style="margin-bottom:12px;">
                                ${d.invoice.lines.map(l => `
                                    <div class="step-row">
                                        <span>${l.label} (x${l.quantity})</span>
                                        <strong>${l.lineTotal} ${d.invoice.currency}</strong>
                                    </div>
                                `).join('')}
                            </div>
                            <a class="btn-blue" href="${API_BASE}/discharges/${w.id}/invoice/pdf" target="_blank" rel="noopener">
                                Télécharger la facture PDF
                            </a>
                        ` : `
                            <p class="panel-sub" style="margin-bottom:14px;">Aucune facture générée pour ce dossier.</p>
                            <button class="btn-navy" ${canBill ? '' : 'disabled'} onclick="generateInvoice(${w.id})">
                                Générer la facture de sortie
                            </button>
                        `}
                    </div>
                </div>

                <div class="sand-callout">
                    <div>
                        <div class="callout-title">${w.status === 'WAITING_G4_SYNC' ? 'Synchronisation DPI en attente' : 'Confirmation du départ effectif'}</div>
                        <div class="callout-desc">
                            ${w.departureConfirmedAt ? `Départ confirmé le ${new Date(w.departureConfirmedAt).toLocaleString('fr-FR')} par ${w.confirmedBy}` : 'Vérifiez la facture et confirmez la sortie physique du patient.'}
                        </div>
                    </div>
                    <button class="btn-navy" ${canConfirm ? '' : 'disabled'} onclick="confirmDeparture(${w.id})">
                        ${w.status === 'WAITING_G4_SYNC' ? 'Réessayer la synchronisation DPI' : 'Confirmer le départ effectif'}
                    </button>
                </div>

                <div class="sub-box mt-20">
                    <h3>Historique des actions</h3>
                    ${d.events.length === 0 ? '<p class="panel-sub">Aucune action enregistrée.</p>' : `
                        <table>
                            <thead>
                                <tr><th>Action</th><th>Intervenant</th><th>Détails</th><th>Date</th></tr>
                            </thead>
                            <tbody>
                                ${d.events.map(ev => `
                                    <tr>
                                        <td><strong>${ev.eventType}</strong></td>
                                        <td><code>${ev.actorId || '-'}</code></td>
                                        <td>${ev.details || '-'}</td>
                                        <td>${new Date(ev.createdAt).toLocaleString('fr-FR')}</td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    `}
                </div>
            </div>
        `;
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function generateInvoice(dischargeId, stayOnInvoices = false) {
    try {
        const inv = await apiFetch(`/discharges/${dischargeId}/invoice`, { method: 'POST', body: '{}' });
        showToast(`Facture ${inv.invoiceNumber} générée (${inv.totalAmount} ${inv.currency}).`);
        if (stayOnInvoices) {
            await loadInvoicesPage();
        } else {
            await loadDischargeDetails(dischargeId);
        }
        loadDashboard();
        loadDischarges();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function confirmDeparture(dischargeId) {
    if (!confirm('Confirmer le départ ou réessayer sa synchronisation DPI ?')) return;
    try {
        const res = await apiFetch(`/discharges/${dischargeId}/confirm-departure`, { method: 'POST' });
        showToast(res.message, res.g4SyncConfirmed ? 'success' : 'error');
        await loadDischargeDetails(dischargeId);
        loadDashboard();
        loadDischarges();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

// FACTURATION & PDF
async function loadInvoicesPage() {
    try {
        const [waiting, invoices] = await Promise.all([
            apiFetch('/discharges'),
            apiFetch('/invoices')
        ]);

        const unbilled = waiting.filter(d => ['WAITING_DEPARTURE','WAITING_G4_SYNC'].includes(d.status) && (d.workflowInvoiceStatus || d.invoiceStatus) !== 'CREATED' && d.invoiceStatus !== 'GENERATED');
        document.getElementById('unbilled-discharges-wrap').innerHTML = unbilled.length === 0
            ? '<p class="panel-sub">Tous les dossiers validés ont déjà une facture.</p>'
            : `<table>
                <thead><tr><th>Dossier</th><th>Patient (INS)</th><th>Séjour</th><th>Action</th></tr></thead>
                <tbody>
                    ${unbilled.map(d => `
                        <tr>
                            <td><strong>#${d.id}</strong></td>
                            <td><code>${d.patientIns}</code></td>
                            <td><code>${d.encounterId}</code></td>
                            <td><button class="btn-navy" onclick="generateInvoice(${d.id}, true)">Générer la facture</button></td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>`;

        document.getElementById('invoices-table-wrap').innerHTML = invoices.length === 0
            ? '<p class="panel-sub">Aucune facture générée pour le moment.</p>'
            : `<table>
                <thead>
                    <tr><th>N° Facture</th><th>Patient (INS)</th><th>Séjour</th><th>Montant total</th><th>Document PDF</th></tr>
                </thead>
                <tbody>
                    ${invoices.map(inv => `
                        <tr>
                            <td><strong>${inv.invoiceNumber}</strong></td>
                            <td><code>${inv.patientIns}</code></td>
                            <td><code>${inv.encounterId}</code></td>
                            <td><strong>${inv.totalAmount} ${inv.currency}</strong></td>
                            <td>
                                <a class="btn-blue" href="${API_BASE}/invoices/${inv.id}/pdf" target="_blank" rel="noopener">
                                    Télécharger PDF
                                </a>
                            </td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>`;
    } catch (err) {
        showToast(err.message, 'error');
    }
}

loadDashboard();

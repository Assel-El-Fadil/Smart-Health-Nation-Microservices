// Rehearses one take of RUNBOOK.md in headless Chrome: the same commands and the same clicks, with
// screenshots. Run it on the day of filming, then bring the take up again for fresh data.
//
//   python demo.py up 1 && node rehearse.mjs 1        (2 and 3 the same way)
//
// Node 22 or later, no dependencies. SHOTS=folder chooses where the screenshots go.
import { spawnSync } from 'node:child_process';
import { mkdirSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { check, clickIntoNewTab, failures, openTab, send, sleep, startChrome, waitFor } from '../verify/browser.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const [SELECTOR, PORTAL, S3_UI, STORE, GATEWAY, REGISTRY] = ['5173', '5174', '5176', '8081', '8080', '8761']
  .map((port) => `http://localhost:${port}`);
const PHARMACY = SELECTOR; // take 3 has no selector: G2's web app uses its port, the one G1 allows it to return to
const OUT = mkdtempSync(path.join(tmpdir(), 'mdp-demo-'));
const SHOTS = process.env.SHOTS ? path.resolve(process.env.SHOTS) : OUT;
mkdirSync(SHOTS, { recursive: true });

const tabs = [];
const shot = (tab, name) => tab.screenshot(path.join(SHOTS, `${name}.png`));

function run(command, args, label) {
  const result = spawnSync(command, args, { cwd: HERE, encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 });
  if (label) console.log(`\n----- ${label}\n${result.stdout}${result.stderr}`);
  return result;
}

function demo(...args) {
  const result = run('python', ['-X', 'utf8', 'demo.py', ...args], `demo.py ${args.join(' ')}`);
  check(`demo.py ${args.join(' ')}`, result.status === 0, result.status === 0 ? '' : `exit ${result.status}`);
  return result.stdout;
}

const docker = (...args) => run('docker', ['compose', '-p', 'mdp-demo', ...args]);
const oneTimeCodes = () =>
  [...docker('logs', '--no-color', 'ms-identite-ins').stdout.matchAll(/One-time password for \S+ \(account \d+\): (\d+)/g)]
    .map((match) => match[1]);
const mongo = (script) =>
  run('docker', ['exec', 'mdp-demo-mongo-1', 'mongosh', 'mdp', '--quiet', '--eval', script]).stdout.trim();

/** A tab with its own cookies, like a separate person's browser. */
async function newPerson() {
  const { browserContextId } = await send('Target.createBrowserContext');
  const tab = await openTab(browserContextId);
  await send('Emulation.setDeviceMetricsOverride',
    { width: 1366, height: 850, deviceScaleFactor: 1, mobile: false }, tab.sessionId);
  tabs.push(tab);
  return tab;
}

/** G1's two login pages: CIN, then the one-time code from the identity log. */
async function enterCinAndCode(tab, cin) {
  await waitFor("G1's login page", async () => (await tab.url()).startsWith(`${GATEWAY}/login`) && tab.exists('#cin'), 30);
  const before = oneTimeCodes().length;
  await tab.fill('#cin', cin);
  await tab.clickButton('Recevoir un code par e-mail');
  await waitFor('the code page', () => tab.exists('#code'));
  const code = await waitFor('a one-time code', () => {
    const codes = oneTimeCodes();
    return codes.length > before && codes.at(-1);
  });
  await tab.fill('#code', code);
  await tab.clickButton('Se connecter');
}

const has = (tab, ...words) => async () => {
  const text = await tab.text();
  return words.every((word) => text.toLowerCase().includes(word.toLowerCase()));
};

/** Clicks the first button or link whose text contains the label. */
const press = (tab, label) => waitFor(`« ${label} »`, () => tab.evaluate(`(() => {
  const found = [...document.querySelectorAll('button, a, [role=tab], tr')]
    .find((e) => !e.disabled && e.textContent.includes(${JSON.stringify(label)}));
  if (found) found.click();
  return !!found;
})()`), 30);

/** Types into a React field found by its label. */
const type = (tab, label, value) => tab.evaluate(`(() => {
  const field = [...document.querySelectorAll('label')].find((l) => l.textContent.includes(${JSON.stringify(label)}));
  const input = field.querySelector('input, textarea') ?? document.getElementById(field.htmlFor);
  const proto = input.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
  Object.getOwnPropertyDescriptor(proto, 'value').set.call(input, ${JSON.stringify(value)});
  input.dispatchEvent(new Event('input', { bubbles: true }));
})()`);

async function storedData(tab, collection, id, name) {
  await tab.navigate(`${STORE}/db/mdp/${collection}/%22${id}%22`);
  await waitFor('the stored document', () => tab.exists('.CodeMirror-code'), 30);
  await sleep(1000);
  await shot(tab, name);
}

/** G1's registry page: our service must be listed there, since that is how the gateway finds it. */
async function registry(name) {
  const tab = await newPerson();
  await tab.navigate(`${REGISTRY}/`);
  await waitFor('ms-mdp-clinique in the registry', has(tab, 'MS-MDP-CLINIQUE', 'API-GATEWAY'), 60);
  await shot(tab, name);
  check("our service is registered in G1's registry", true);
}

// ------------------------------------------------------------------ take 1: citizen and access

async function take1() {
  await registry('1-00-registry');
  const selector = await newPerson();
  await selector.navigate(`${SELECTOR}/`);
  await waitFor('the sign-in button', () => selector.exists('.login-action'), 60);
  await shot(selector, '1-01-selector-signed-out');
  await selector.click('.login-action');
  await enterCinAndCode(selector, 'CD789012');
  await waitFor('the tiles', () => selector.exists('a.partner-card'), 60);
  await shot(selector, '1-02-selector-signed-in');

  const codes = oneTimeCodes().length;
  const portal = await clickIntoNewTab(selector, `a.partner-card[href="${PORTAL}/"]`);
  tabs.push(portal);
  await send('Emulation.setDeviceMetricsOverride',
    { width: 1366, height: 850, deviceScaleFactor: 1, mobile: false }, portal.sessionId);
  await waitFor('the dossier', has(portal, 'Salma', 'Benali'), 60);
  check('the tile opens the dossier with no second code', oneTimeCodes().length === codes);
  await shot(portal, '1-03-portal-dossier');

  await portal.evaluate("document.querySelector('.encounter-card button').scrollIntoView({block:'center'})");
  await shot(portal, '1-04-portal-visit');
  await portal.click('.encounter-card button');
  await waitFor('the download', () => portal.log.find((e) => e.url.includes('/files/') && e.status === 200), 30);
  check('a document downloads from our storage', true);

  await press(portal, 'Consentement');
  await waitFor('the toggle', () => portal.evaluate(
    "!!document.querySelector('input[type=checkbox]') && !document.querySelector('input[type=checkbox]').disabled"));
  await shot(portal, '1-05-consent-off');
  await portal.click('input[type=checkbox]');
  await waitFor('the stored consent', () =>
    mongo("print(db.patients.findOne({_id:'pat-900'}).research_consent.granted)") === 'true');
  await sleep(500);
  await shot(portal, '1-06-consent-on');
  check('the consent is stored', true);
  const store = await newPerson();
  await storedData(store, 'patients', 'pat-900', '1-07-stored-patient');
  demo('audit', '8');

  await press(portal, 'Déconnexion');
  await waitFor('the portal to be signed out', () => portal.url().then((url) => url.startsWith(`${GATEWAY}/login`) || url === `${PORTAL}/`), 30);
  await sleep(15000); // the selector renews its 70 s token about every 10 s
  await selector.reload();
  await waitFor('the selector to ask to sign in', () => selector.exists('.login-action'), 60);
  await shot(selector, '1-08-selector-after-portal-logout');
  check('logging out in the portal ends the selector session too (G1 single logout)', true);
}

// ------------------------------------------------------------------ take 2: security

async function take2() {
  demo('reception');
  demo('alerts');
  const analyst = await newPerson();
  await analyst.navigate(`${S3_UI}/`);
  await sleep(2000);
  await shot(analyst, '2-01-s3-signed-out');
  if (!(await analyst.url()).startsWith(GATEWAY)) await press(analyst, 'Se connecter');
  await enterCinAndCode(analyst, 'AN700002');
  await waitFor("the analyst's dashboard", has(analyst, 'File des incidents'), 60);
  await sleep(1500);
  await shot(analyst, '2-02-s3-dashboard');
  await press(analyst, 'File des incidents');
  await waitFor('the incident in the queue', has(analyst, 'INC-'), 30);
  await shot(analyst, '2-03-s3-queue');
  await press(analyst, 'INC-');
  await waitFor('the incident', has(analyst, 'Chronologie'), 30);
  await sleep(1000);
  await shot(analyst, '2-04-s3-incident');
  await press(analyst, 'Alertes regroupées');
  await sleep(1000);
  await shot(analyst, '2-05-s3-our-alerts');
  await press(analyst, 'Qualifier l’incident');
  await waitFor('the qualification window', has(analyst, 'Justification'), 20);
  await type(analyst, 'Justification', 'Un compte d’accueil a ouvert plus de 50 dossiers en quelques minutes.');
  await shot(analyst, '2-06-s3-qualify');
  await analyst.evaluate(`[...document.querySelectorAll('button')]
    .find((b) => ['Qualifier', 'Qualifier et notifier S2'].includes(b.textContent.trim())).click()`);
  await sleep(2500);
  await press(analyst, 'Enquête M4');
  await waitFor('the investigation form', has(analyst, 'Motif de l’enquête'), 20);
  await shot(analyst, '2-07-s3-investigation-form');
  await press(analyst, 'Lancer l’enquête');
  await waitFor('the result', has(analyst, 'AUD-'), 60);
  await sleep(1500);
  await analyst.evaluate("window.scrollTo(0, document.body.scrollHeight)");
  await shot(analyst, '2-08-s3-investigation-result');
  const total = Number((await analyst.text()).match(/sur (\d+)/)?.[1] ?? 0);
  check('S3 shows all the accesses it read from our log, more than one of our pages', total === 104, total);
  demo('audit', '6');
  const store = await newPerson();
  await store.navigate(`${STORE}/db/mdp/macert_alerts`);
  await waitFor('our alerts', has(store, 'ACCES_ANORMAL'), 30);
  await shot(store, '2-09-stored-alerts');
}

// ------------------------------------------------------------------ take 3: discharge and research

/** G3's real consumer must have accepted that many of our messages into its Rabat region. */
function researchIngested(messages) {
  const out = demo('research');
  const accepted = out.match(/kafka +P-[0-9A-F]{8} +accepte +region_rabat/g)?.length ?? 0;
  check(`G3 stored ${messages} of our message(s), pseudonymised`,
    accepted === messages && out.includes('none of them is there'), accepted);
}

/** G2's pharmacy, clicked as the pharmacist would: find her by CIN, pick the discharge's Paracétamol, hand it over. */
async function dispenseAtPharmacy() {
  // Its own browser: in Salma's, G1's single sign-on would sign the pharmacy in as her.
  const pharmacist = await newPerson();
  await pharmacist.navigate(`${PHARMACY}/pharmacien/dispensation`);
  await press(pharmacist, 'Se connecter');
  await enterCinAndCode(pharmacist, 'PH700001');
  await waitFor('the patient search', () => pharmacist.exists('#dispensation-cnie'), 60);
  await shot(pharmacist, '3-03-pharmacy-signed-in');
  await pharmacist.fill('#dispensation-cnie', 'CD789012');
  await press(pharmacist, 'Chercher les prescriptions');
  await waitFor('her prescriptions, read from us', has(pharmacist, 'Droits AMO ouverts', 'pres-g5-'), 60);
  await pharmacist.evaluate(`[...document.querySelectorAll('.dispensation-option')]
    .find((e) => e.textContent.includes('Paracétamol') && e.textContent.includes('pres-g5-'))
    .querySelector('input').click()`);
  await waitFor('the stock list', () => pharmacist.evaluate(
    "[...document.querySelectorAll('select[name=medicationId] option')].some((o) => o.textContent.includes('PARA-500'))"), 30);
  await pharmacist.evaluate(`(() => {
    const select = document.querySelector('select[name=medicationId]');
    const wanted = [...select.options].find((o) => o.textContent.includes('PARA-500')).value;
    Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, 'value').set.call(select, wanted);
    select.dispatchEvent(new Event('change', { bubbles: true }));
  })()`);
  await type(pharmacist, 'Quantité remise', '15');
  await type(pharmacist, 'Jours de traitement', '5');
  await shot(pharmacist, '3-04-pharmacy-prescription');
  await press(pharmacist, 'Confirmer la remise');
  await waitFor('the pharmacy to send it', has(pharmacist, 'Remise enregistrée', 'Délivrance transmise'), 90);
  await shot(pharmacist, '3-05-pharmacy-done');
  check("G2's pharmacy read our prescription and sent its dispensation", true);
}

async function take3() {
  const patient = await newPerson();
  await patient.navigate(`${PORTAL}/`);
  await enterCinAndCode(patient, 'CD789012');
  await waitFor('the dossier', has(patient, 'Salma', 'Benali'), 60);
  await shot(patient, '3-01-portal-before');
  await press(patient, 'Consentement');
  await waitFor('the toggle', () => patient.evaluate(
    "!!document.querySelector('input[type=checkbox]') && !document.querySelector('input[type=checkbox]').disabled"));
  await patient.click('input[type=checkbox]');
  await waitFor('the stored consent', () =>
    mongo("print(db.patients.findOne({_id:'pat-900'}).research_consent.granted)") === 'true');

  demo('discharge');
  demo('departure');
  demo('topic', 'B');
  demo('topic', 'A');
  researchIngested(1);

  await patient.navigate(`${PORTAL}/dossier`);
  await waitFor('the discharge in the portal', has(patient, 'Ordonnance de sortie'), 60);
  await patient.evaluate(`[...document.querySelectorAll('.sub-block')]
    .find((e) => e.textContent.includes('Ordonnance de sortie')).scrollIntoView({block:'start'})`);
  await shot(patient, '3-02-portal-discharge-report');
  await dispenseAtPharmacy();
  const sent = demo('topic', 'C');
  check("the message on Topic C is G2's own", sent.includes('urn:healthnation:pharmacy:dispensation'));
  await patient.reload();
  await waitFor('the dispensation in the portal', has(patient, 'Dispensé le'), 60);
  await patient.evaluate(`[...document.querySelectorAll('li, p, span, div')]
    .find((e) => !e.children.length && e.textContent.includes('Dispensé le')).scrollIntoView({block:'center'})`);
  await shot(patient, '3-06-portal-dispensation');
  demo('topic', 'A');
  researchIngested(2);
  const log = demo('audit', '14');
  check('our access log shows the pharmacy read and the recorded dispensation',
    log.includes('pharmacy_read') && log.includes('dispensation_recorded'));
}

// ------------------------------------------------------------------ main

const take = { 1: take1, 2: take2, 3: take3 }[process.argv[2]];
if (!take) {
  console.log('node rehearse.mjs 1|2|3');
  process.exit(1);
}
const chrome = await startChrome({ out: OUT, hosts: [] });
try {
  await take();
} catch (error) {
  check(`take ${process.argv[2]} ran to the end`, false, error.message);
  const tab = tabs.at(-1);
  if (tab) {
    await shot(tab, 'failure').catch(() => undefined);
    console.log(`last tab at ${await tab.url().catch(() => '?')}`);
    console.log((await tab.text().catch(() => '')).slice(0, 600));
  }
} finally {
  await send('Browser.close').catch(() => undefined);
  chrome.kill();
}
console.log(`\nScreenshots: ${SHOTS}`);
console.log(failures.length ? `FAILED: ${failures.join(' | ')}` : 'ALL PASSED');
process.exit(failures.length ? 1 : 0);

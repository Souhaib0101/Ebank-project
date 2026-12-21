import assert from 'node:assert/strict';
import { execFile, spawn } from 'node:child_process';
import { mkdir } from 'node:fs/promises';
import { resolve } from 'node:path';
import { promisify } from 'node:util';
import { fileURLToPath } from 'node:url';
import { setTimeout as delay } from 'node:timers/promises';
import { chromium } from 'playwright';
import { fakeTelegram } from './fake-telegram.mjs';

const root = fileURLToPath(new URL('../', import.meta.url));
const base = process.env.EBANK_PUBLIC_URL || 'http://localhost:4200';
const site = new URL(base);
const screenshots = process.env.EBANK_SCREENSHOTS;
const run = promisify(execFile);
const compose = (...args) => run('docker', [
  'compose', '-f', 'compose.yaml', '-f', 'tests/compose.test.yaml', ...args,
], { cwd: root, timeout: 70_000 });
const group = (...args) => compose('exec', '-T', 'kafka', '/opt/kafka/bin/kafka-consumer-groups.sh',
  '--bootstrap-server', 'kafka:9092', '--group', 'ebank-notifications-v1', ...args);

async function eventually(task, description, ms = 45_000) {
  const deadline = Date.now() + ms;
  let cause;
  do {
    try {
      const result = await task();
      if (result) return result;
    } catch (error) {
      cause = error;
    }
    await delay(500);
  } while (Date.now() < deadline);
  throw new Error(`Vérification échouée : ${description}`, { cause });
}

async function capture(page, file) {
  if (!screenshots) return;
  await mkdir(screenshots, { recursive: true });
  await page.screenshot({ path: resolve(screenshots, file), fullPage: true });
}

async function session(browser, name, password) {
  const context = await browser.newContext({ viewport: { width: 1280, height: 900 } });
  const page = await context.newPage();
  await page.goto(base);
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click();
  await page.locator('#username').fill(name);
  await page.locator('#password').fill(password);
  const tokenResponse = page.waitForResponse(response =>
    response.url().includes('/protocol/openid-connect/token') && response.ok());
  await page.locator('#kc-login').click();
  const { access_token: token } = await (await tokenResponse).json();
  await page.getByRole('button', { name: 'Se déconnecter' }).waitFor();
  return { page, token };
}

async function api(session, path, options = {}) {
  return fetch(`${base}${path}`, {
    ...options,
    headers: { Authorization: `Bearer ${session.token}`, 'Content-Type': 'application/json' },
  });
}

async function json(session, path) {
  const response = await api(session, path);
  assert.equal(response.status, 200, `${path}: ${await response.clone().text()}`);
  return response.json();
}

const fake = await fakeTelegram();
let bot;
let browser;
let notificationsStopped = false;
const keycloak = '/auth/realms/ebank';
try {
  await eventually(async () => (await fetch(`${site.origin}${keycloak}/.well-known/openid-configuration`)).ok,
    'découverte OIDC', 120_000);
  await eventually(async () => (await fetch('http://localhost:18080/actuator/health')).ok,
    'démarrage du service crédit', 120_000);
  await eventually(async () => (await fetch(`${site.origin}/v3/api-docs`)).ok,
    'découverte Eureka et contrat OpenAPI via la Gateway', 120_000);
  bot = spawn('java', ['-jar', 'ebank-bot/target/ebank-bot-0.0.1-SNAPSHOT.jar'], {
    cwd: root,
    env: {
      ...process.env,
      TELEGRAM_BOT_TOKEN: '100:local-test',
      TELEGRAM_BOT_USERNAME: 'ebank_test_bot',
      EBANK_TELEGRAM_ENABLED: 'true',
      TELEGRAM_API_ROOT: fake.origin,
      OIDC_TOKEN_ISSUER: `http://localhost:18081${keycloak}`,
      MCP_URL: 'http://localhost:18080/mcp',
      TELEGRAM_CLIENT_SECRET: process.env.TELEGRAM_CLIENT_SECRET || 'demo-only-change-before-use-8ef90293',
      EUREKA_CLIENT_ENABLED: 'false',
      SERVER_PORT: '18083',
    },
    stdio: ['ignore', 'inherit', 'inherit'],
  });
  const send = async (id, text, expected) => {
    const index = fake.count();
    fake.text(id, text);
    return eventually(() => fake.replyAfter(index, id, expected), `réponse Telegram ${expected}`);
  };
  const click = async (id, message, expected, button) => {
    const index = fake.count();
    fake.click(id, message, button);
    return eventually(() => fake.replyAfter(index, id, expected), `confirmation Telegram ${expected}`);
  };
  const draft = async (id, amount) => {
    const menu = await send(id, '/start', /E.Bank/);
    await click(id, menu, /Choisissez le type de crédit/);
    await send(id, '2', /montant souhaitez-vous/);
    await send(id, amount, /durée en mois/);
    return send(id, '24', /Récapitulatif : Crédit auto/);
  };
  browser = await chromium.launch(process.env.PLAYWRIGHT_CHANNEL ? { channel: process.env.PLAYWRIGHT_CHANNEL } : {});
  const client = await session(browser, 'client.demo', 'Client-demo-2026!');
  const advisor = await session(browser, 'conseiller.demo', 'Conseiller-demo-2026!');
  const other = await session(browser, 'client.autre', 'Autre-demo-2026!');
  await eventually(async () => Array.isArray(await json(advisor, '/api/CUSTOMER-SERVICE/customers')),
    'service clients historique via Eureka');
  await eventually(async () => Array.isArray(await json(advisor, '/api/EBANK-SERVICE/accounts')),
    'service comptes historique via Eureka');
  assert.equal((await api(client, '/api/CUSTOMER-SERVICE/customers')).status, 403);
  const publicMcp = await api(client, '/mcp');
  assert.equal(publicMcp.status, 404);
  const directMcp = await fetch('http://localhost:18080/mcp', {
    headers: { Authorization: `Bearer ${client.token}` },
  });
  assert.equal(directMcp.status, 403);
  const contract = await (await fetch(`${site.origin}/v3/api-docs`)).json();
  assert.ok(contract.paths['/api/credits'].post);
  assert.ok(contract.components.securitySchemes.keycloak);
  const initial = await json(client, '/api/credits');
  const initialMetrics = await json(advisor, '/api/advisor/dashboard');

  const invalid = await api(client, '/api/credits', {
    method: 'POST', body: JSON.stringify({ submissionId: crypto.randomUUID(), amount: 500, months: 12.5 }),
  });
  assert.equal(invalid.status, 400);

  await client.page.getByLabel('Type de crédit').selectOption('MORTGAGE');
  await client.page.getByLabel('Montant (MAD)').fill('2100.50');
  await client.page.getByLabel('Durée (mois)').fill('18');
  await client.page.getByRole('button', { name: 'Vérifier la demande' }).click();
  assert.equal((await json(client, '/api/credits')).length, initial.length);
  const depositResponse = client.page.waitForResponse(response =>
    response.url() === `${base}/api/credits` && response.request().method() === 'POST');
  await client.page.getByRole('button', { name: 'Confirmer le dépôt' }).click();
  const receipt = client.page.getByRole('status').filter({ hasText: 'Demande enregistrée' });
  await receipt.waitFor();
  const angularRef = await receipt.locator('code').textContent();
  const depositBody = (await depositResponse).request().postDataJSON();
  const retries = await Promise.all([1, 2].map(() => api(client, '/api/credits', {
    method: 'POST', body: JSON.stringify(depositBody),
  })));
  assert.deepEqual(await Promise.all(retries.map(async response => (await response.json()).reference)),
    [angularRef, angularRef]);
  assert.equal((await api(client, '/api/credits', {
    method: 'POST', body: JSON.stringify({ ...depositBody, creditType: 'BUSINESS' }),
  })).status, 409);

  assert.equal((await api(client, '/api/telegram-link', { method: 'DELETE' })).status, 204);
  await client.page.getByRole('link', { name: 'Telegram', exact: true }).click();
  await client.page.getByRole('button', { name: 'Générer un code' }).click();
  const link = await client.page.locator('.command code').textContent();
  const telegramId = 425001;
  await send(telegramId, link, /Compte Telegram associé/);
  await send(425002, link, /Code invalide ou expiré/);
  await client.page.getByRole('button', { name: 'Vérifier l’association' }).click();
  await client.page.getByText('Votre compte Telegram est associé.').waitFor();

  const abandoned = await draft(telegramId, '1200');
  await click(telegramId, abandoned, /brouillon a été fermé/, 1);
  await click(telegramId, abandoned, /récapitulatif est expiré ou fermé/);
  assert.equal((await json(client, '/api/credits')).length, initial.length + 1);
  const reviewed = await draft(telegramId, '7500,25');
  assert.equal((await json(client, '/api/credits')).length, initial.length + 1);
  const reply = await click(telegramId, reviewed, /Demande enregistrée/);
  const telegramRef = reply.text.split(' ').at(-1);
  await click(telegramId, reviewed, /récapitulatif est expiré ou fermé/);
  const credits = await json(client, '/api/credits');
  assert.equal(credits.length, initial.length + 2);
  assert.equal(credits.find(credit => credit.reference === angularRef).channel, 'ANGULAR');
  assert.equal(credits.find(credit => credit.reference === angularRef).creditType, 'MORTGAGE');
  assert.equal(credits.find(credit => credit.reference === telegramRef).channel, 'TELEGRAM');
  assert.equal(credits.find(credit => credit.reference === telegramRef).creditType, 'AUTO');
  assert.equal((await api(other, `/api/credits/${telegramRef}`)).status, 404);
  assert.equal((await api(client, '/api/advisor/dashboard')).status, 403);
  const decisionPath = `/api/advisor/credits/${telegramRef}/decision`;
  const decision = { method: 'POST', body: JSON.stringify({ decision: 'ACCEPTED', reason: 'Dossier fictif complet.' }) };
  assert.equal((await api(client, decisionPath, decision)).status, 403);
  await send(425002, `/statut ${telegramRef}`, /Associez votre compte Telegram/);
  console.log('Deux canaux, confirmation, propriété et rôles : OK');

  await compose('stop', 'notifications');
  notificationsStopped = true;
  await advisor.page.getByRole('button', { name: 'Actualiser', exact: true }).click();
  const requestRow = advisor.page.getByRole('row').filter({ hasText: telegramRef });
  await requestRow.getByRole('button', { name: 'Traiter' }).click();
  await advisor.page.getByLabel('Motif').fill('Dossier fictif complet.');
  await advisor.page.getByRole('button', { name: 'Enregistrer la décision' }).click();
  await advisor.page.getByText(`Décision enregistrée pour ${telegramRef}.`).waitFor();
  assert.equal((await api(advisor, decisionPath, decision)).status, 409);
  const after = await json(advisor, '/api/advisor/dashboard');
  assert.equal(after.pending, initialMetrics.pending + 1);
  assert.equal(after.accepted, initialMetrics.accepted + 1);
  assert.equal(after.rejected, initialMetrics.rejected);
  assert.ok(Number.isFinite(after.averageDecisionSeconds) && after.averageDecisionSeconds >= 0);
  const empty = await json(advisor, '/api/advisor/dashboard?from=2099-01-01&to=2099-01-02');
  assert.deepEqual(empty, { pending: 0, accepted: 0, rejected: 0, averageDecisionSeconds: null });
  await requestRow.getByText('Acceptée').waitFor();
  await capture(advisor.page, '02-conseiller-dashboard.png');
  await send(telegramId, `/statut ${telegramRef}`, new RegExp(`${telegramRef} — Acceptée`));
  await send(telegramId, '/unlink', /Compte Telegram dissocié/);
  await send(telegramId, `/statut ${telegramRef}`, /Associez votre compte Telegram/);
  assert.equal((await json(client, '/api/telegram-link')).linked, false);
  await client.page.getByRole('link', { name: 'Mes crédits' }).click();
  await client.page.getByRole('row').filter({ hasText: telegramRef }).getByText('Acceptée').waitFor();
  await capture(client.page, '03-client-credits.png');

  await compose('start', 'notifications');
  notificationsStopped = false;
  const notices = async () => (await json(client, '/api/notifications')).filter(item => item.reference === telegramRef);
  const first = await eventually(async () => (await notices())[0], 'notification après reprise Kafka');
  assert.equal(first.status, 'ACCEPTED');
  assert.equal(first.reason, 'Dossier fictif complet.');
  assert.equal((await json(other, '/api/notifications')).some(item => item.reference === telegramRef), false);

  await compose('stop', 'notifications');
  notificationsStopped = true;
  await eventually(async () => {
    const { stdout } = await group('--describe', '--state');
    return /\bEmpty\b/.test(stdout);
  }, 'arrêt du groupe de notifications', 75_000);
  const reset = await group('--topic', 'credit.events.v1', '--reset-offsets', '--to-earliest', '--execute');
  assert.match(reset.stdout, /credit\.events\.v1/);
  await compose('start', 'notifications');
  notificationsStopped = false;
  await eventually(async () => {
    const { stdout } = await group('--describe');
    const partitions = stdout.split('\n').filter(line => line.includes('credit.events.v1'));
    return partitions.length === 3 && partitions.every(line => line.trim().split(/\s+/)[5] === '0');
  }, 'rejeu intégral du topic', 90_000);
  assert.deepEqual(await notices(), [first]);
  await client.page.getByRole('link', { name: 'Notifications', exact: true }).click();
  await client.page.locator('.notices li').filter({ hasText: telegramRef }).waitFor();
  await capture(client.page, '04-client-notification.png');
  console.log('Décision immuable, indicateurs, extension Telegram, reprise et rejeu Kafka : OK');
} finally {
  bot?.kill();
  fake.close();
  await browser?.close();
  if (notificationsStopped) await compose('start', 'notifications');
}

import { randomBytes } from 'node:crypto';
import { initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, FieldValue } from 'firebase-admin/firestore';
import { defineBoolean, defineString } from 'firebase-functions/params';
import { HttpsError, onCall, onRequest, type CallableRequest } from 'firebase-functions/v2/https';
import { GoogleAuth } from 'google-auth-library';
import {
  checkedBalance, coinSkus, digest, nonConsumable, purchaseAccount, subscription, utcDay,
  adLifetime, adReward, splitSignedQuery, signatureValid, verifiedFields,
} from './economy.js';

initializeApp();
const db = getFirestore();
const rewardUnit = defineString('WORDVERSE_REWARDED_UNIT', { default: '' });
const playPackage = defineString('WORDVERSE_PLAY_PACKAGE', { default: '' });
const playEnabled = defineBoolean('WORDVERSE_PLAY_ENABLED', { default: false });
const options = { enforceAppCheck: true, maxInstances: 4, timeoutSeconds: 30 };
const modes = new Set(['CONNECT', 'GUESS', 'SEARCH', 'CROSSWORD', 'CONNECTIONS']);
const playAuth = new GoogleAuth({ scopes: ['https://www.googleapis.com/auth/androidpublisher'] });

function user(request: CallableRequest<unknown>) {
  if (!request.auth) throw new HttpsError('unauthenticated', 'Sign in is required.');
  return db.collection('users').doc(request.auth.uid);
}
function record(value: unknown): Record<string, unknown> {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) {
    throw new HttpsError('invalid-argument', 'Expected an object.');
  }
  return value as Record<string, unknown>;
}
function shortId(value: unknown): string {
  if (typeof value !== 'string' || !/^[A-Za-z0-9_-]{1,96}$/.test(value)) {
    throw new HttpsError('invalid-argument', 'Invalid identifier.');
  }
  return value;
}
function boundedInteger(value: unknown, min: number, max: number): number {
  if (typeof value !== 'number' || !Number.isSafeInteger(value) || value < min || value > max) {
    throw new HttpsError('invalid-argument', 'Invalid integer.');
  }
  return value;
}
function verifyAdmin(request: CallableRequest<unknown>, role: string) {
  if (request.auth?.token[role] !== true) throw new HttpsError('permission-denied', 'This operation requires an administrator.');
}

async function quota(uid: string, operation: string, limit: number): Promise<void> {
  const minute = Math.floor(Date.now() / 60_000);
  const ref = db.collection('quotas').doc(digest(uid + ':' + operation + ':' + minute));
  await db.runTransaction(async transaction => {
    const count = (await transaction.get(ref)).get('count') ?? 0;
    if (count >= limit) throw new HttpsError('resource-exhausted', 'Try again later.');
    transaction.set(ref, { count: count + 1, expiresAt: new Date(Date.now() + 3_600_000) });
  });
}

export const syncProgress = onCall(options, async request => {
  const account = user(request);
  const { events } = record(request.data);
  if (!Array.isArray(events) || events.length > 30) throw new HttpsError('invalid-argument', 'Invalid event batch.');
  const validated = events.map(value => {
    const event = record(value);
    const mode = shortId(event.mode);
    if (!modes.has(mode)) throw new HttpsError('invalid-argument', 'Unrecognized puzzle mode.');
    return { id: shortId(event.id), mode, catalogVersion: boundedInteger(event.catalogVersion, 1, 10_000) };
  });
  if (new Set(validated.map(event => event.id)).size !== validated.length) {
    throw new HttpsError('invalid-argument', 'Duplicate event IDs.');
  }
  await quota(account.id, 'sync', 8);
  await db.runTransaction(async transaction => {
    const refs = validated.map(event => account.collection('progress').doc(event.id));
    const stored = refs.length ? await transaction.getAll(...refs) : [];
    stored.forEach((existing, index) => {
      const event = validated[index];
      if (existing.exists) {
        if (existing.get('mode') !== event.mode || existing.get('catalogVersion') !== event.catalogVersion) {
          throw new HttpsError('already-exists', 'An event with this ID has different content.');
        }
      } else {
        transaction.create(refs[index], { ...event, verified: false, receivedAt: FieldValue.serverTimestamp() });
      }
    });
  });
  return { accepted: validated.map(item => item.id) };
});

export const getDailyManifest = onCall(options, async () => {
  const day = utcDay(Date.now());
  const item = await db.collection('dailyChallenges').doc(day).get();
  if (item.get('approved') !== true) return { day, available: false };
  return { day, available: true, packId: item.get('packId'), version: item.get('version') };
});

export const submitVerifiedResult = onCall(options, request => {
  user(request);
  throw new HttpsError('failed-precondition', 'Ranked submissions are disabled until server puzzle replay is available.');
});

export const createRewardIntent = onCall(options, async request => {
  const account = user(request);
  if (!rewardUnit.value()) throw new HttpsError('failed-precondition', 'Verified video rewards are unavailable.');
  if (record(request.data).placement !== 'bonus-coins') throw new HttpsError('invalid-argument', 'Unknown reward placement.');
  await quota(account.id, 'reward-intent', 2);
  const id = randomBytes(24).toString('base64url');
  const created = Date.now();
  const expires = created + adLifetime;
  await db.collection('rewardIntents').doc(id).create({
    uid: account.id, placement: 'bonus-coins', amount: adReward, unit: rewardUnit.value(), created, expires,
    expiresAt: new Date(expires + 7 * 86_400_000),
  });
  return { customData: id, amount: adReward, expires };
});

let keys: { validUntil: number; items: Map<string, string> } | undefined;
let refresh: Promise<void> | undefined;
let lastRefresh = 0;
async function verificationKey(keyId: string): Promise<string | undefined> {
  const now = Date.now();
  if (!keys || keys.validUntil <= now || (!keys.items.has(keyId) && now - lastRefresh > 60_000)) {
    if (!refresh) {
      lastRefresh = now;
      refresh = (async () => {
        const response = await fetch('https://www.gstatic.com/admob/reward/verifier-keys.json',
          { signal: AbortSignal.timeout(4000), redirect: 'error' });
        if (!response.ok) throw new Error('Could not fetch verification keys');
        const body = await response.json() as { keys: Array<{ keyId: number; pem: string }> };
        const items = new Map(body.keys.map(item => [String(item.keyId), item.pem]));
        if (items.size === 0 || items.size > 50) throw new Error('Invalid key response');
        keys = { validUntil: now + 3_600_000, items };
      })().finally(() => { refresh = undefined; });
    }
    await refresh;
  }
  return keys?.items.get(keyId);
}

export const admobSsv = onRequest({ maxInstances: 4, timeoutSeconds: 20 }, async (request, response) => {
  if (request.method !== 'GET') { response.sendStatus(405); return; }
  if (!rewardUnit.value()) { response.sendStatus(503); return; }
  let envelope;
  try {
    envelope = splitSignedQuery(request.originalUrl.split('?').slice(1).join('?'));
  } catch {
    response.sendStatus(400); return;
  }
  let key: string | undefined;
  try { key = await verificationKey(envelope.key); }
  catch { response.sendStatus(503); return; }
  if (!key || !signatureValid(envelope.signed, envelope.signature, key)) { response.sendStatus(403); return; }
  let fields;
  if (envelope.params.get('custom_data') === null) { response.sendStatus(204); return; }
  try { fields = verifiedFields(envelope.params, rewardUnit.value(), Date.now()); }
  catch { response.sendStatus(400); return; }

  try {
    const applied = await db.runTransaction(async transaction => {
      const intent = db.collection('rewardIntents').doc(fields.intent);
      const marker = db.collection('rewardTransactions').doc(digest(fields.transaction));
      const [authorization, previous] = await transaction.getAll(intent, marker);
      if (previous.exists) return previous.get('intent') === fields.intent;
      if (!authorization.exists || authorization.get('used') === true || authorization.get('amount') !== adReward ||
          authorization.get('unit') !== rewardUnit.value() || authorization.get('placement') !== 'bonus-coins' ||
          fields.timestamp < authorization.get('created') - 60_000 || fields.timestamp > authorization.get('expires')) return false;
      const account = db.collection('users').doc(authorization.get('uid'));
      const wallet = account.collection('summary').doc('wallet');
      const balance = checkedBalance((await transaction.get(wallet)).get('coins') ?? 0, adReward);
      transaction.create(marker, { intent: fields.intent, time: FieldValue.serverTimestamp() });
      transaction.update(intent, { used: true });
      transaction.set(wallet, { coins: balance });
      transaction.create(account.collection('ledger').doc('ad-' + marker.id),
        { delta: adReward, type: 'rewarded-ad', issuedAt: FieldValue.serverTimestamp() });
      return true;
    });
    response.sendStatus(applied ? 200 : 409);
  } catch {
    response.sendStatus(503);
  }
});

interface ProductLookup {
  purchaseStateContext?: { purchaseState?: string };
  productLineItem?: Array<{ productId?: string; productOfferDetails?: { quantity?: number; consumptionState?: string } }>;
  obfuscatedExternalAccountId?: string;
  acknowledgementState?: string;
}
interface SubscriptionLookup {
  subscriptionState?: string;
  externalAccountIdentifiers?: { obfuscatedExternalAccountId?: string };
  lineItems?: Array<{ productId?: string; expiryTime?: string }>;
  acknowledgementState?: string;
}

export const playAccountBinding = onCall(options, request => {
  const account = user(request);
  if (!playEnabled.value() || !playPackage.value()) {
    throw new HttpsError('failed-precondition', 'Play verification is unavailable.');
  }
  return { accountId: purchaseAccount(account.id) };
});

export const verifyPlayPurchase = onCall(options, async request => {
  const account = user(request);
  if (!playEnabled.value() || !playPackage.value()) throw new HttpsError('failed-precondition', 'Play verification is unavailable.');
  const data = record(request.data);
  const sku = shortId(data.productId);
  const rawToken = data.token;
  if ((!coinSkus.has(sku) && sku !== nonConsumable && sku !== subscription) ||
      typeof rawToken !== 'string' || !/^[!-~]{12,2048}$/.test(rawToken)) {
    throw new HttpsError('invalid-argument', 'Invalid purchase details.');
  }
  await quota(account.id, 'purchase', 10);
  const token = encodeURIComponent(rawToken);
  const id = digest(playPackage.value() + ':' + rawToken);
  const marker = db.collection('purchaseClaims').doc(id);
  const base = 'https://androidpublisher.googleapis.com/androidpublisher/v3/applications/' +
    encodeURIComponent(playPackage.value()) + '/purchases/';
  const accountId = purchaseAccount(account.id);
  let active = true;
  let expiry = 0;
  let needsAcknowledgement = true;
  let consumed = false;
  const client = await playAuth.getClient();
  try {
    if (sku === subscription) {
      const { data: entitlement } = await client.request<SubscriptionLookup>({ url: base + 'subscriptionsv2/tokens/' + token, timeout: 7000 });
      if (entitlement.externalAccountIdentifiers?.obfuscatedExternalAccountId !== accountId ||
          !entitlement.lineItems?.some(line => line.productId === sku)) {
        throw new HttpsError('permission-denied', 'This purchase cannot be linked to this account.');
      }
      expiry = Math.max(0, ...entitlement.lineItems.filter(line => line.productId === sku)
        .map(line => Date.parse(line.expiryTime ?? '')).filter(Number.isFinite));
      active = expiry > Date.now() && ['SUBSCRIPTION_STATE_ACTIVE', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD',
        'SUBSCRIPTION_STATE_CANCELED'].includes(entitlement.subscriptionState ?? '');
      needsAcknowledgement = entitlement.acknowledgementState !== 'ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED';
    } else {
      const { data: product } = await client.request<ProductLookup>({ url: base + 'productsv2/tokens/' + token, timeout: 7000 });
      const line = product.productLineItem?.[0];
      if (product.obfuscatedExternalAccountId !== accountId || product.productLineItem?.length !== 1 ||
          line?.productId !== sku || (line.productOfferDetails?.quantity ?? 1) !== 1) {
        throw new HttpsError('permission-denied', 'This purchase cannot be linked to this account.');
      }
      active = product.purchaseStateContext?.purchaseState === 'PURCHASED';
      consumed = line.productOfferDetails?.consumptionState === 'CONSUMPTION_STATE_CONSUMED';
      needsAcknowledgement = product.acknowledgementState !== 'ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED';
    }
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    throw new HttpsError('unavailable', 'Google Play verification did not complete.');
  }

  const coins = coinSkus.get(sku) ?? 0;
  const stored = await db.runTransaction(async transaction => {
    const claim = await transaction.get(marker);
    if (claim.exists && (claim.get('uid') !== account.id || claim.get('sku') !== sku)) {
      throw new HttpsError('permission-denied', 'This purchase is already bound.');
    }
    const entitlement = account.collection('entitlements').doc(sku);
    const previousEntitlement = coins === 0 ? await transaction.get(entitlement) : undefined;
    if (active && !claim.exists) {
      if (consumed) throw new HttpsError('failed-precondition', 'This purchase has already been consumed.');
      if (coins > 0) {
        const wallet = account.collection('summary').doc('wallet');
        const next = checkedBalance((await transaction.get(wallet)).get('coins') ?? 0, coins);
        transaction.set(wallet, { coins: next });
        transaction.create(account.collection('ledger').doc('play-' + id),
          { delta: coins, type: 'play-purchase', issuedAt: FieldValue.serverTimestamp() });
      }
      transaction.create(marker, { uid: account.id, sku, issuedAt: FieldValue.serverTimestamp() });
    }
    if (coins === 0 && (active || previousEntitlement?.get('source') === id) &&
        (previousEntitlement?.get('source') === id || expiry >= (previousEntitlement?.get('expiry') ?? 0))) {
      transaction.set(entitlement, { active, expiry, source: id, lastVerified: FieldValue.serverTimestamp() });
    }
    return active && (claim.exists || !consumed);
  });
  if (stored && (coins > 0 ? !consumed : needsAcknowledgement)) {
    const action = coins > 0 ? 'consume' : 'acknowledge';
    const kind = sku === subscription ? 'subscriptions' : 'products';
    try {
      await client.request({ method: 'POST', url: base + kind + '/' + sku + '/tokens/' + token + ':' + action, timeout: 7000 });
    } catch {
      return { status: 'pending-reconciliation' };
    }
  }
  return { status: stored ? 'verified' : 'inactive' };
});

export const deleteAccount = onCall(options, async request => {
  const account = user(request);
  const age = Math.floor(Date.now() / 1000) - (request.auth?.token.auth_time ?? 0);
  if (age < 0 || age > 300 || record(request.data).confirm !== true) {
    throw new HttpsError('failed-precondition', 'Reauthenticate and confirm account deletion.');
  }
  const intentQuery = db.collection('rewardIntents').where('uid', '==', account.id);
  await db.runTransaction(async transaction => {
    const intents = await transaction.get(intentQuery.limit(300));
    intents.forEach(intent => transaction.delete(intent.ref));
    if (intents.size === 300) throw new HttpsError('resource-exhausted', 'Account requires assisted cleanup.');
  });
  await getAuth().revokeRefreshTokens(account.id);
  await db.recursiveDelete(account);
  await getAuth().deleteUser(account.id);
  return { deleted: true };
});

export const adminPublishPack = onCall(options, async request => {
  verifyAdmin(request, 'contentPublisher');
  const id = shortId(record(request.data).id);
  const pack = db.collection('puzzlePacks').doc(id);
  await db.runTransaction(async transaction => {
    const candidate = await transaction.get(db.collection('reviewedPacks').doc(id));
    const data = candidate.data();
    if (!data || data.approvedByEditor !== true || data.validation !== 'passed' ||
        typeof data.sha256 !== 'string' || !/^[a-f0-9]{64}$/.test(data.sha256) ||
        !Number.isSafeInteger(data.version) || typeof data.url !== 'string' || !data.url.startsWith('https://')) {
      throw new HttpsError('failed-precondition', 'The pack has not completed editorial and structural review.');
    }
    transaction.set(pack, { approved: true, version: data.version, url: data.url, sha256: data.sha256 });
    transaction.create(db.collection('adminAudit').doc(),
      { action: 'publish-pack', actor: request.auth!.uid, id, at: FieldValue.serverTimestamp() });
  });
  return { published: true };
});


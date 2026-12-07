import { createHash, verify } from 'node:crypto';

const adPath = /^[A-Za-z0-9_-]{1,140}$/;
const opaqueId = /^[A-Za-z0-9_-]{16,96}$/;
const signatureShape = /^[A-Za-z0-9_=-]{20,512}$/;

export const coinSkus = new Map<string, number>([
  ['coins_500', 500], ['coins_1500', 1500], ['coins_5000', 5000],
  ['coins_12000', 12000], ['coins_30000', 30000],
]);
export const nonConsumable = 'remove_forced_ads';
export const subscription = 'wordverse_plus';
export const maxBalance = 10_000_000;
export const adReward = 50;
export const adLifetime = 15 * 60_000;

export function checkedBalance(balance: number, delta: number): number {
  const total = balance + delta;
  if (!Number.isSafeInteger(balance) || !Number.isSafeInteger(delta) ||
      !Number.isSafeInteger(total) || total < 0 || total > maxBalance) {
    throw new RangeError('Invalid wallet transition');
  }
  return total;
}

export function digest(input: string): string {
  return createHash('sha256').update(input).digest('hex');
}

export function utcDay(now: number): string {
  return new Date(now).toISOString().slice(0, 10);
}

export function splitSignedQuery(query: string) {
  if (query.length > 4096) throw new Error('Oversized SSV query');
  const match = /^(?<signed>.+)&signature=(?<signature>[A-Za-z0-9_%=-]+)&key_id=(?<key>\d{1,10})$/.exec(query);
  if (!match?.groups) throw new Error('Malformed SSV envelope');
  const { signed, signature, key } = match.groups;
  if (/%(?![a-fA-F0-9]{2})/.test(signed)) throw new Error('Invalid query encoding');
  const decodedSignature = decodeURIComponent(signature);
  if (!signatureShape.test(decodedSignature)) throw new Error('Malformed SSV signature');
  const params = new URLSearchParams(signed);
  const seen = new Set<string>();
  for (const [name] of params) {
    if (seen.has(name) || name === 'signature' || name === 'key_id') throw new Error('Duplicate SSV parameter');
    seen.add(name);
  }
  return { signed, signature: decodedSignature, key, params };
}

export function signatureValid(signed: string, signature: string, publicKey: string): boolean {
  return verify('sha256', Buffer.from(signed, 'utf8'), publicKey, Buffer.from(signature, 'base64url'));
}

export function verifiedFields(params: URLSearchParams, unit: string, now: number) {
  const transaction = params.get('transaction_id') ?? '';
  const intent = params.get('custom_data') ?? '';
  const rawTime = params.get('timestamp') ?? '';
  const timestamp = rawTime.length === 16 ? Math.floor(Number(rawTime) / 1000) : Number(rawTime);
  if (!adPath.test(transaction) || !opaqueId.test(intent) ||
      !/^\d{13}(?:\d{3})?$/.test(rawTime) || !Number.isSafeInteger(timestamp) ||
      timestamp > now + 60_000 || timestamp < now - 7 * 86_400_000 ||
      params.get('reward_amount') !== String(adReward) || params.get('reward_item') !== 'coins' ||
      !unit || params.get('ad_unit') !== unit) throw new Error('Unexpected SSV payload');
  return { transaction, intent, timestamp };
}

export function purchaseAccount(uid: string): string {
  return digest('wordverse-play-v1:' + uid);
}


import test from 'node:test';
import assert from 'node:assert/strict';
import { generateKeyPairSync, sign } from 'node:crypto';
import { checkedBalance, purchaseAccount, splitSignedQuery, signatureValid, verifiedFields, utcDay } from '../src/economy.ts';

test('wallet transitions are integer, nonnegative and bounded', () => {
  assert.equal(checkedBalance(50, -25), 25);
  for (const balance of [-1, 10_000_001, Number.NaN, 0.5]) assert.throws(() => checkedBalance(balance, 0));
  assert.throws(() => checkedBalance(0, -25));
  assert.throws(() => checkedBalance(10_000_000, 1));
});

test('an SSV signature is verified over original encoded data', () => {
  const { privateKey, publicKey } = generateKeyPairSync('ec', { namedCurve: 'P-256' });
  const signed = 'ad_unit=123&custom_data=session_01234567&reward_amount=50&reward_item=coins&timestamp=1796668800000&transaction_id=txn-123&ad_network=some%2Bvalue';
  const signature = sign('sha256', Buffer.from(signed), privateKey).toString('base64url');
  const query = splitSignedQuery(signed + '&signature=' + signature + '&key_id=7');
  assert.equal(query.signed, signed);
  const pem = publicKey.export({ type: 'spki', format: 'pem' });
  assert.equal(signatureValid(query.signed, query.signature, pem), true);
  assert.equal(signatureValid(query.signed.replace('%2B', '+'), query.signature, pem), false);
  assert.deepEqual(verifiedFields(query.params, '123', 1796668800000),
    { intent: 'session_01234567', timestamp: 1796668800000, transaction: 'txn-123' });
});

test('SSV rejects redundant fields, stale claims and modified amounts', () => {
  const signature = 'a'.repeat(32);
  assert.throws(() => splitSignedQuery('reward_amount=50&reward_amount=1&signature=' + signature + '&key_id=7'));
  assert.throws(() => splitSignedQuery('ad_unit=%zz&signature=' + signature + '&key_id=7'));
  const query = new URLSearchParams('ad_unit=123&custom_data=session_01234567&reward_amount=51&reward_item=coins&timestamp=1796668800000&transaction_id=txn-123');
  assert.throws(() => verifiedFields(query, '123', 1796668800000));
  query.set('reward_amount', '50');
  assert.throws(() => verifiedFields(query, '123', 1796668800000 + 8 * 86_400_000));
  assert.throws(() => verifiedFields(query, '456', 1796668800000));
});

test('account binding is stable, namespaced and opaque; daily ID changes at UTC midnight', () => {
  assert.match(purchaseAccount('test-user'), /^[0-9a-f]{64}$/);
  assert.equal(purchaseAccount('test-user'), purchaseAccount('test-user'));
  assert.notEqual(purchaseAccount('test-user'), purchaseAccount('another-user'));
  assert.equal(utcDay(Date.UTC(2026, 11, 7) - 1), '2026-12-06');
  assert.equal(utcDay(Date.UTC(2026, 11, 7)), '2026-12-07');
});

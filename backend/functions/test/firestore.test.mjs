import { readFile } from 'node:fs/promises';
import { after, before, test } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc } from 'firebase/firestore';

const projectId = 'demo-wordverse';
let harness;
before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error('Start the Firestore emulator first.');
  harness = await initializeTestEnvironment({ projectId, firestore: {
    rules: await readFile(new URL('../../firestore.rules', import.meta.url), 'utf8')
  } });
  await harness.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    await setDoc(doc(db, 'users/alice/ledger/l1'), { delta: 10 });
    await setDoc(doc(db, 'puzzlePacks/private'), { approved: false });
    await setDoc(doc(db, 'puzzlePacks/public'), { approved: true });
  });
});
after(async () => { await harness?.cleanup(); });

test('private progress and ledger are only readable by their owner', async () => {
  const owner = harness.authenticatedContext('alice').firestore();
  const other = harness.authenticatedContext('bob').firestore();
  const guest = harness.unauthenticatedContext().firestore();
  await assertSucceeds(getDoc(doc(owner, 'users/alice/ledger/l1')));
  await assertFails(getDoc(doc(other, 'users/alice/ledger/l1')));
  await assertFails(getDoc(doc(guest, 'users/alice/ledger/l1')));
  await assertFails(setDoc(doc(owner, 'users/alice/ledger/l2'), { delta: 500 }));
});
test('profiles accept only public-facing settings with bounded types', async () => {
  const owner = harness.authenticatedContext('alice').firestore();
  const profile = doc(owner, 'users/alice/profile/current');
  await assertSucceeds(setDoc(profile, { displayName: 'Explorer', rankingOptIn: false }));
  await assertFails(setDoc(profile, { displayName: 'X'.repeat(25), rankingOptIn: false }));
  await assertFails(setDoc(profile, { displayName: 'Explorer', rankingOptIn: false, coins: 10 }));
});
test('approved packs are readable, unpublished packs and purchase markers are private', async () => {
  const guest = harness.unauthenticatedContext().firestore();
  await assertSucceeds(getDoc(doc(guest, 'puzzlePacks/public')));
  await assertFails(getDoc(doc(guest, 'puzzlePacks/private')));
  await assertFails(getDoc(doc(guest, 'purchaseClaims/test')));
});

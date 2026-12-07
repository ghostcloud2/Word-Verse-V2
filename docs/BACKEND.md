# Backend operation

The TypeScript backend uses authenticated Firebase callables with App Check and per-caller quotas for progress, reward intents and purchases. Firestore client rules deny wallet, entitlement, authoritative score and administrative writes. Local sync events are marked unverified, and the ranking endpoint rejects submissions until deterministic server-side replay exists.

| Endpoint | Current behavior |
|---|---|
| `syncProgress` | Bounded idempotent upload of unverified local completion metadata. |
| `getDailyManifest` | Returns approved metadata for the server's current UTC day. |
| `submitVerifiedResult` | Disabled pending a replayable, reviewed server puzzle manifest. |
| `createRewardIntent` and `admobSsv` | Bind a short-lived opaque intent to a player and configured ad. Verify Google ECDSA over the original encoded query and write the idempotency marker and wallet credit in one transaction. |
| `playAccountBinding` and `verifyPlayPurchase` | Check subscription or product against the Play Developer API and its obfuscated account binding. Grant transactionally, then acknowledge or consume. Verification defaults to disabled. |
| `deleteAccount` | Requires recent authentication and explicit confirmation and removes the Firebase profile and Auth record. Subscription cancellation remains a Play action. |
| `adminPublishPack` | Publisher claim plus a server-side reviewed candidate record required. Published metadata and audit record are committed together. |

Before exposing real purchases, finish RTDN, expired/refunded purchases, purchase reconciliation and retention/anonymization of claim markers and audit data. The deletion flow is a staging implementation and needs durable account revocation and cross-collection cleanup before launch. Configure Firestore TTL on `expiresAt` in the `quotas` collection and on `rewardIntents.expiresAt`. Confirm separate policy for transaction and claim records. Require App Check and IAM monitoring. Android still needs its durable sync worker, cloud wallet UI, verified reward intent client and production account/consent wiring.

The maximum sync batch is 30 events and a successful new event costs one document read and one write, plus the quota transaction. A fresh verified reward typically reads a marker, intent and balance and writes those records plus a ledger entry. These are code-path estimates. Run staging load tests, review retries and set budget alerts before production.

# Google Play release checklist

- [ ] Approve app identity and package. Verify the current target API, supported Play Billing version, developer verification and account-specific testing requirements. [Target API requirements](https://developer.android.com/google/play/requirements/target-sdk) · [Billing deprecation](https://developer.android.com/google/play/billing/deprecation-faq)
- [ ] Complete P0 offline acceptance. Run all five UI solve paths across API 26, a mid-range API level and a current device, including fresh install, upgrade, process death, landscape, split screen, no Play services, font scale and TalkBack.
- [ ] Review all distributed word and clue content and licenses. Obtain a production English dictionary, ≥100 editorially approved puzzles per mode or a recorded scope decision, and final runtime artwork/audio approvals.
- [ ] Verify staging Firestore rules and callable integration, data deletion and recovery, App Check, consent, test ad and callback, Play test purchases and restore, refunds, RTDN and subscription transitions.
- [ ] Measure Android cold start, frame times, app size, audio/haptic latency and accessibility. Store actual device/build evidence. Record unresolved defects.
- [ ] Author and publish real privacy policy and support URLs, privacy options and account deletion URL. Review Data Safety, age/target audience, Families applicability, ad declarations, app access instructions, regional terms and rated content.
- [ ] Prepare Play icon, feature graphic, current gameplay screenshots, short/full description, category and territories. Select merchant and payouts only after owner approval.
- [ ] Configure owner upload key and Play App Signing. Build signed `productionRelease`, review its manifest and permissions, verify the bundle and record SHA-256, commit/build ID, version and resolved dependencies.
- [ ] Upload only with owner authorization. Run the internal and applicable closed test, review pre-launch report and resolve findings.
- [ ] Establish dashboard alerts for crash and ANR rate, purchase/SSV reconciliation and ranking abuse. Define names for on-call escalation, rollback and staged rollout decision. Keep subscriptions, ads and ranked features disabled until verified. [Play policies](https://play.google.com/about/developer-content-policy/)

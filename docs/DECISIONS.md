# Implementation decisions

| Area | Decision and rationale |
|---|---|
| Modules | A pure Kotlin engine and a native Android app, plus independent TypeScript Firebase Functions. Packages and variant source sets separate persistence, UI and integrations. |
| Android versions | AGP 8.13.2, Gradle 8.13, Kotlin 2.2.21, JDK 17, API 26 minimum, API 36 compile and target. Pins favor a compatible stable set. Verify supported Play targets and dependency status immediately before upload. |
| Puzzle content | Locally authored English starter material. Two-pass letter scoring, all eight straight search directions, generated intersecting boards, reviewed-by-author clue drafts and curated word groups. Replaying a seed reproduces a definition as long as its catalog version stays available. Full dictionaries and editorial review are launch dependencies. |
| Persistence | A versioned seed and accepted-action log reconstruct each puzzle. Each action, hint debit and first completion credit share a Room transaction. Replays and rejected actions preserve the ledger. The starter balance is 100 coins, first completion 10 coins, new bonus word 2 coins per eligible run/slot up to five, clue reveal 25 coins. |
| Daily and marathon | Offline daily dates follow UTC and award no coins. Each marathon uses five deterministic stages for the UTC day and a local XP record. Timed competitive play and verified ranking require server replay. |
| Motion, art and audio | Compose Canvas scenery uses six original palettes. Runtime WAVs are original synthesized audio. The PNG designs stay outside the APK, and the current screens adapt their hierarchy in Compose. |
| Monetization | Local and staging debug builds use the official Google rewarded demo ID. The staging storefront uses Play prices after configured Google sign-in and sends claims to the server. Production feature entry points report unavailable until publishing configuration and launch gates are satisfied. |
| Package IDs | Local uses `com.wordverse.game.local`, staging uses `com.wordverse.game.staging`, and the provisional release ID is `com.wordverse.game`. |
| Scope distinction | Uploaded specification, drawings and pictured values are inputs to the requested implementation. The direct request governs permitted actions, including no live credential or payment fabrication. |



## Official implementation references

Consulted 7 December 2026.

- Android build compatibility and Compose dependencies. [AGP 8.13](https://developer.android.com/build/releases/agp-8-13-0-release-notes) · [Compose BoM](https://developer.android.com/develop/ui/compose/bom/bom-mapping)
- Development ads, consent and callback authentication. [Google test ads](https://developers.google.com/admob/android/test-ads) · [UMP](https://developers.google.com/admob/android/privacy) · [SSV](https://developers.google.com/admob/android/ssv)
- Staging account and checkout APIs. [Firebase callables](https://firebase.google.com/docs/functions/callable) · [Play Billing integration](https://developer.android.com/google/play/billing/integrate) · [Play Billing release notes](https://developer.android.com/google/play/billing/release-notes)

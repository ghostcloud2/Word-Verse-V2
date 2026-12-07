# WordVerse development tracker

Development build `0.1.0` · 7 December 2026. The workspace started without a repository. Source, build presets and this tracker live in the WordVerse project directory.

| Gate | Status | Evidence / next action |
|---|---|---|
| 90-section brief and 20 references | PASS | Read every numbered section and reviewed each image. PNG dimensions and SHA-256 in [reference inventory](REFERENCE_INVENTORY.md). |
| Five engine reducers and starter generation | PASS | Gradle `:engine:test` and standalone Kotlin checks passed. Twelve cases include independent fixtures and 1,000 seeds per mode with solve + replay. |
| Android APK | PASS | :app:assembleLocalDebug succeeded. Android API 26 minimum / 36 target. APK Signature Scheme v2 verification succeeded. 21,243,245 bytes. |
| Android lint | PASS | :app:lintLocalDebug exited 0 after removing an API 27-only theme attribute from the API 26 base theme. 0 errors and 24 warnings, including dependency updates and data extraction policy. |
| Android offline navigation | PASS | Installed the signed APK on the API 37 read-only emulator in airplane mode. Used the rendered controls to skip onboarding, open Word Connect, return to Home, resume the saved puzzle and solve it. The wallet went from 100 to 112 coins (completion plus one bonus word) and retained 112 after a force-stop and restart. |
| Android instrumentation | PASS | All three tests passed on the API 37 emulator in airplane mode. Covered actual onboarding/navigation, all five Room solves, racing completion commits and transactional hint debit. The revised test uses Android public accessibility APIs. |
| Backend type-check, compile and unit tests | PASS | TypeScript strict check and emit succeeded. Four Node unit tests passed. Node 24 was available on this host. Firebase deployment runtime is configured for Node 22. |
| Firestore emulator security rules | PASS | Three tests passed on Firestore Emulator 1.19.8. Covered owner/outsider access, ledger writes, profile validation and unpublished content. |
| Staging SDKs | PASS (compile) | :app:compileStagingDebugKotlin exited 0. No live Firebase or Play calls were run. |
| Live Firebase / AdMob / Play | NOT RUN | No owner project, license testers or ad account configuration supplied. Local uses official Google demonstration IDs. |
| Content launch readiness | BLOCKED | Starter word banks and authored clue/group banks. Need a licensed dictionary, independently approved content, and sensitivity and ambiguity review. |
| Production AAB | BLOCKED | Owner-controlled signing and verified release configuration pending. No bundle signed or release published. |

## APK identity

SHA-256: 98D96428980192A3049F7486DBC166C4303271939A7FD9FB42147666242C0747. Package com.wordverse.game.local, version 0.1.0 (1), debug signed.

The manual API 37 restart took 5.3 seconds in the debug emulator. Representative startup and frame performance acceptance remains open.

## Starter content evidence

The property suite sampled seeds 0–999 for each of the five modes. Its first measured run observed 1,000 Connect, 19 Guess, 1,000 Search, 633 Crossword and 1,000 Connections definition fingerprints. Wheel/tile permutations and layout variants contribute to these counts. The underlying editorial material is six Connect letter banks, 19 five-letter answers plus shorter/longer practice answers, four Search themes, four Crossword clue banks and four authored Connections categories-of-four packs. These figures should not be interpreted as an independent review of 100 unique puzzles per mode.

## Resume in dependency order

1. Re-run `gradlew.bat --offline --max-workers=2 :engine:test :app:assembleLocalDebug :app:assembleLocalDebugAndroidTest :app:lintLocalDebug` after dependencies have resolved. With a booted emulator use `gradlew.bat :app:connectedLocalDebugAndroidTest`, then perform fresh launch, rotation and size checks. Use online Gradle if starting with an empty cache.
2. Run the Firebase rules suite with the README's emulator command. Continue callable integration tests using a local fake Play API and independent provider fixtures.
3. Expand licensed content and full UI fidelity. Complete Android sync, account linking and deletion, trusted ranked replay, cloud reward receipts, subscriptions, refund/reconciliation, timers, and notifications. The [requirement map](REQUIREMENTS.md) tracks the remaining sections.
4. Follow the [owner setup](OWNER_SETUP.md) and [Google Play checklist](GOOGLE_PLAY_RELEASE.md) for staging and release.

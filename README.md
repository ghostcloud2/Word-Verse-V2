# WordVerse

WordVerse is a native Kotlin and Jetpack Compose puzzle game. The local build contains playable Word Connect, Word Guess, Word Search, Crossword and Word Connections, an offline adventure, daily practice and five-stage marathon. Game actions, completion records and the coin ledger live in Room. Preferences live in DataStore.

Start with the [development tracker](docs/BUILD_STATUS.md) for the current verification results and next steps. The [design mapping](docs/DESIGN_MAPPING.md) covers all 20 references. The full specification and PNGs are under `design/`.

## Build and run

Use JDK 17, Android SDK Platform 36, Android Build Tools 35.0.0 and Java/Gradle access to Google's and Maven Central's repositories. Set `JAVA_HOME` and `ANDROID_HOME`, or put `sdk.dir` in the ignored `local.properties`. The included wrapper pins Gradle 8.13 and checks the distribution hash.

```powershell
.\gradlew.bat :engine:test :app:lintLocalDebug :app:assembleLocalDebug
adb install -r app/build/outputs/apk/local/debug/app-local-debug.apk
adb shell am start -n com.wordverse.game.local/com.wordverse.game.MainActivity
.\gradlew.bat :app:connectedLocalDebugAndroidTest
```

Use `bash gradlew` on macOS/Linux. On Windows, `tools/test-engine.ps1` runs engine checks with Android Studio's bundled Kotlin compiler even when Gradle dependencies are inaccessible.

The local app can start and play without credentials. Test ads require a supported device, online connectivity and Google UMP permission. The store's staging build requires valid Firebase and Play license-test configuration. See [owner setup](docs/OWNER_SETUP.md) and the [Play release checklist](docs/GOOGLE_PLAY_RELEASE.md).

## Backend

From `backend/functions` with Node.js 22, run `npm ci`, `npm run lint`, `npm run build` and `npm test`. With the Firebase CLI and a compatible JDK, run the rules tests from that same directory.

```sh
firebase emulators:exec --project demo-wordverse --config ../firebase.json --only firestore "npm run test:rules"
```

The backend includes Firestore rules, callable functions, an AdMob callback and Google Play Developer API verification. See [backend operation and launch gaps](docs/BACKEND.md).

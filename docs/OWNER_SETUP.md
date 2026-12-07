# Owner setup

## Android and signing

1. Install JDK 17, Android Platform 36, Build Tools 35.0.0 and current platform tools. Set environment variables locally as described in the README.
2. In Play Console confirm the package names and complete developer identity verification. Create separate internal test apps as needed. Core local testing can run independently.
3. Keep the upload keystore outside the checkout. For a production signing session set `WORDVERSE_KEYSTORE`, `WORDVERSE_STORE_PASSWORD`, `WORDVERSE_KEY_ALIAS` and `WORDVERSE_KEY_PASSWORD` in a local secure environment, then run `gradlew.bat :app:bundleProductionRelease`. The signing gate fails when any value is absent. Verify release gates before building for distribution.

## Firebase staging

1. In a dedicated Firebase staging project register `com.wordverse.game.staging` and the SHA fingerprints of the intended signing certificates. Enable Google sign-in, Firestore, Cloud Functions and App Check.
2. Copy [the resource example](wordverse_services.example.xml) to `app/src/staging/res/values/wordverse_services.xml`. Use the Firebase Android app ID, API key, project ID and project number from that Android registration. Use the Google sign-in **web** OAuth client ID as `wordverse_google_web_client_id`. This build reads the same resource names that the Google Services plugin typically generates. Restrict the API key and keep environment-specific config outside version control.
3. Register only authorized staging App Check debug providers. Keep their tokens in the Firebase console and your secure environment. Use Play Integrity for a production implementation. Confirm data location, least-privilege IAM, quota alerts and TTL policies.
4. Run the Emulator Suite before authorization to deploy. After approval, configure a deployment region, IAM and the documented values from `backend/functions/.env.example`, then deploy rules and functions to staging. The code currently uses the SDK's default Functions region. Set the Android client and Functions region together if it changes.

## AdMob and Play

- Debug values are Google's demonstration app and rewarded unit. Verify consent-required and unavailable states on a supported device. For production create your own AdMob app and UMP messages after audience approval. Set the rewarded item to `coins`, amount 50, and configure the SSV callback URL. `WORDVERSE_REWARDED_UNIT` is the numeric `ad_unit` callback value. The production Android variant needs consent and verified-reward wiring before enabling ads.
- The proposed in-app products are `coins_500`, `coins_1500`, `coins_5000`, `coins_12000`, `coins_30000`, and `remove_forced_ads`. `wordverse_plus` is the proposed subscription ID. Configure localized prices and license testers in Play Console. Use a Play-installed test build and Play test instruments. Confirm the actual app can use or display verified entitlements before permitting real purchases.
- Set `WORDVERSE_PLAY_PACKAGE` to the matching Play registration. Grant the backend service account the minimum Play Developer API permissions. Use managed credentials. `WORDVERSE_PLAY_ENABLED` defaults to false. Enable it first in the authorized staging project after checking the unfinished reconciliation and deletion behavior. Avoid storing purchase tokens outside authorized server processing.
- Continue with the [Google Play release checklist](GOOGLE_PLAY_RELEASE.md).

[Android SDK and signing](https://developer.android.com/studio/publish/app-signing) · [Firebase Android setup](https://firebase.google.com/docs/android/setup) · [Firebase callable functions](https://firebase.google.com/docs/functions/callable) · [Google test ad units](https://developers.google.com/admob/android/test-ads) · [AdMob SSV](https://developers.google.com/admob/android/ssv) · [Play Billing](https://developer.android.com/google/play/billing/integrate)

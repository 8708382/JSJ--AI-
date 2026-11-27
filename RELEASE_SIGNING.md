# JSJ AI V121 — Secure Android Release Signing Guide

- **Application ID:** `com.jsjai.app`
- **Version Name:** `121.1.0`
- **Version Code:** `121`

## 1. Debug vs Production Release Policy
- **Debug APK (`:app:assembleDebug`)** uses Android's standard debug keystore and is intended **only** for development, local testing, and CI verification.
- **Production Release APK/AAB (`:app:assembleRelease` / `:app:bundleRelease`)** **MUST NEVER** use debug signing (`signingConfigs.debug` has been removed from `buildTypes.release` in `android/app/build.gradle.kts`).
- **Zero Embedded Secrets:** Keystore files (`.jks` / `.keystore`), keystore passwords, key aliases, and key passwords **MUST NEVER** be committed into git, `build.gradle.kts`, or source archives.

## 2. Generate a Dedicated Upload Keystore (Run Locally Once)
```bash
keytool -genkeypair -v \
  -keystore jsj-v121-upload.jks \
  -alias jsj_v121_upload \
  -keyalg RSA -keysize 4096 -validity 10000
```
Store `jsj-v121-upload.jks` securely offline (e.g., encrypted vault) and back it up safely. Enable **Google Play App Signing** when uploading `.aab` bundles to Play Console.

## 3. Local Signed Release Build via Environment Variables
Export credentials in your shell only at build time (never inside source files):

```bash
export JSJ_KEYSTORE_PATH="/secure/path/jsj-v121-upload.jks"
export JSJ_KEYSTORE_PASSWORD="<your-store-password>"
export JSJ_KEY_ALIAS="jsj_v121_upload"
export JSJ_KEY_PASSWORD="<your-key-password>"

./build_apk.sh release
```

If any of the four `JSJ_KEYSTORE_*` environment variables are missing, `android/app/build.gradle.kts` leaves the `release` build unsigned (rather than falling back to debug signing), and `./build_apk.sh release` refuses to run.

## 4. GitHub Actions CI Encrypted Secrets
1. Base64-encode your keystore (`base64 -w0 jsj-v121-upload.jks`) and store it as an Encrypted Repository Secret (`ANDROID_KEYSTORE_BASE64`) alongside `JSJ_KEYSTORE_PASSWORD`, `JSJ_KEY_ALIAS`, and `JSJ_KEY_PASSWORD`.
2. Decode the keystore into `$RUNNER_TEMP` inside a protected release workflow and remove it immediately after signing.

## 5. Signature Verification
Before distributing a signed release APK, verify its v2/v3 APK signature:
```bash
$ANDROID_HOME/build-tools/34.0.0/apksigner verify --verbose --print-certs android/release/JSJ_AI_V121_release.apk
```

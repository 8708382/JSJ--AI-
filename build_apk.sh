#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# JSJ AI V121 — Android APK Build Pipeline (Android Gradle Wrapper)
# Package: com.jsjai.app | Version Name: 121.1.0 | Version Code: 121
# Usage:
#   ./build_apk.sh          -> Builds verified Debug APK (JSJ_AI_V121_debug.apk)
#   ./build_apk.sh debug    -> Builds verified Debug APK (JSJ_AI_V121_debug.apk)
#   ./build_apk.sh release  -> Builds signed Release APK (requires JSJ_KEYSTORE_*)
# ==============================================================================

BUILD_VARIANT="${1:-debug}"
if [[ "$BUILD_VARIANT" != "debug" && "$BUILD_VARIANT" != "release" ]]; then
  echo "ERROR: Unsupported build variant '$BUILD_VARIANT'. Use 'debug' or 'release'."
  exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

echo "=== JSJ AI V121 Android APK Build Pipeline ($BUILD_VARIANT) ==="
echo "Workspace: $SCRIPT_DIR"

# 1. Verify JSJ AI V121 version & package lock
GRADLE_APP_FILE="android/app/build.gradle.kts"
if [ ! -f "$GRADLE_APP_FILE" ]; then
  echo "ERROR: Missing $GRADLE_APP_FILE"
  exit 1
fi

grep -q 'applicationId = "com.jsjai.app"' "$GRADLE_APP_FILE" || {
  echo "ERROR: applicationId lock check failed (expected com.jsjai.app)"
  exit 1
}
grep -q 'versionCode = 121' "$GRADLE_APP_FILE" || {
  echo "ERROR: versionCode lock check failed (expected 121)"
  exit 1
}
grep -q 'versionName = "121.1.0"' "$GRADLE_APP_FILE" || {
  echo "ERROR: versionName lock check failed (expected 121.1.0)"
  exit 1
}

# 2. Enforce real release signing credentials for production release builds
if [[ "$BUILD_VARIANT" == "release" ]]; then
  if [ -z "${JSJ_KEYSTORE_PATH:-}" ] || [ -z "${JSJ_KEYSTORE_PASSWORD:-}" ] || [ -z "${JSJ_KEY_ALIAS:-}" ] || [ -z "${JSJ_KEY_PASSWORD:-}" ]; then
    echo "ERROR: Production release signing credentials are missing."
    echo "Never use debug signing for production release APKs."
    echo "Set JSJ_KEYSTORE_PATH, JSJ_KEYSTORE_PASSWORD, JSJ_KEY_ALIAS, JSJ_KEY_PASSWORD (see RELEASE_SIGNING.md),"
    echo "or run './build_apk.sh debug' for debug verification."
    exit 1
  fi
  if [ ! -f "$JSJ_KEYSTORE_PATH" ]; then
    echo "ERROR: Keystore file not found at JSJ_KEYSTORE_PATH=$JSJ_KEYSTORE_PATH"
    exit 1
  fi
fi

# 3. Verify Java 17 & Android Gradle Wrapper (never rely on separate global gradle)
if ! command -v java >/dev/null 2>&1; then
  echo "ERROR: Java runtime (JDK 17) not found in PATH."
  exit 1
fi
echo "Java Version: $(java -version 2>&1 | head -n 1)"

if [ ! -f "android/gradlew" ] || [ ! -f "android/gradle/wrapper/gradle-wrapper.jar" ]; then
  echo "ERROR: Android Gradle Wrapper (android/gradlew + gradle-wrapper.jar) is missing."
  exit 1
fi
chmod +x android/gradlew

# 4. Run Unit Tests and Assemble Requested V121 APK via Android Gradle Wrapper
echo "[1/3] Running Android Unit Tests & Building :app:$BUILD_VARIANT via ./gradlew..."
if [[ "$BUILD_VARIANT" == "debug" ]]; then
  (cd android && ./gradlew clean :app:testDebugUnitTest :app:assembleDebug --no-daemon --stacktrace)
  APK_OUT_DIR="android/app/build/outputs/apk/debug"
  EXPECTED_APK="$APK_OUT_DIR/app-debug.apk"
  CANONICAL_NAME="JSJ_AI_V121_debug.apk"
  ARCHIVE_NAME="JSJ_AI_V121_debug.zip"
else
  (cd android && ./gradlew clean :app:testReleaseUnitTest :app:assembleRelease --no-daemon --stacktrace)
  APK_OUT_DIR="android/app/build/outputs/apk/release"
  EXPECTED_APK="$APK_OUT_DIR/app-release.apk"
  CANONICAL_NAME="JSJ_AI_V121_release.apk"
  ARCHIVE_NAME="JSJ_AI_V121_release.zip"
fi

# 5. Strictly Fail if Actual V121 APK Was Not Generated
if [ ! -f "$EXPECTED_APK" ]; then
  echo "ERROR: Expected V121 APK was NOT generated at $EXPECTED_APK"
  exit 1
fi

echo "[2/3] Verifying APK internal structure (classes.dex, AndroidManifest.xml, resources.arsc)..."
python3 - "$EXPECTED_APK" <<'PY'
import sys, zipfile, os, hashlib

apk_path = sys.argv[1]
size = os.path.getsize(apk_path)
if size <= 0:
    print(f"ERROR: Generated APK is empty ({size} bytes)")
    sys.exit(1)

with zipfile.ZipFile(apk_path, "r") as z:
    names = set(z.namelist())
    required = ["classes.dex", "AndroidManifest.xml", "resources.arsc"]
    missing = [r for r in required if r not in names]
    if missing:
        print(f"ERROR: APK missing required entries: {missing}")
        sys.exit(1)
    bad = z.testzip()
    if bad is not None:
        print(f"ERROR: Corrupt ZIP entry in APK: {bad}")
        sys.exit(1)

sha = hashlib.sha256()
with open(apk_path, "rb") as f:
    for chunk in iter(lambda: f.read(65536), b""):
        sha.update(chunk)

print(f"VERIFIED APK: {apk_path}")
print(f"APK SIZE: {size} bytes")
print(f"APK SHA-256: {sha.hexdigest()}")
PY

# 6. Archive Canonical V121 Outputs
echo "[3/3] Packaging V121 artifacts ($CANONICAL_NAME, $ARCHIVE_NAME)..."
CANONICAL_DIR="android/release"
mkdir -p "$CANONICAL_DIR" "public/downloads"

cp -f "$EXPECTED_APK" "$CANONICAL_DIR/$CANONICAL_NAME"
cp -f "$EXPECTED_APK" "public/downloads/$CANONICAL_NAME"

python3 - "$CANONICAL_DIR/$CANONICAL_NAME" "$CANONICAL_NAME" "$ARCHIVE_NAME" "$BUILD_VARIANT" <<'PY'
import sys, zipfile, os, hashlib

apk_src, apk_name, zip_name, variant = sys.argv[1:5]
zip_paths = [zip_name, os.path.join("android/release", zip_name)]

readme_txt = f"""JSJ AI V121 Android Package ({variant.upper()})
Version Name: 121.1.0
Version Code: 121
Application ID: com.jsjai.app
Artifact: {apk_name}
"""

for zp in zip_paths:
    with zipfile.ZipFile(zp, "w", compression=zipfile.ZIP_DEFLATED) as z:
        z.write(apk_src, arcname=apk_name)
        z.writestr("README.txt", readme_txt)
    sha = hashlib.sha256(open(zp, "rb").read()).hexdigest()
    print(f"CREATED {zp} ({os.path.getsize(zp)} bytes) | SHA-256: {sha}")
PY

echo "=== JSJ AI V121 ANDROID BUILD COMPLETE ($BUILD_VARIANT) ==="

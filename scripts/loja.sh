#!/bin/sh
# Viktus Telas, Google Play build: signed AAB of the "store" flavor (br.com.viktus.telas).
#
#   sh scripts/loja.sh            -> app/build/outputs/bundle/storeRelease/ViktusTelas_loja_v<versionName>.aab
#   sh scripts/loja.sh apk        -> also a signed universal APK of the same flavor, for an emulator or TV test
#
# The upload key lives in the vault (Claude/secrets/viktus-telas-loja/upload.env + upload.jks), never in
# the repo. Play App Signing keeps the app signing key; losing the upload key means asking Play for a reset.
# The stick APK (kiosk flavor) is still built by scripts/publicar.sh and is not touched here.
#
# Needs: JDK 17+, Android SDK with platform 37 (ANDROID_HOME or local.properties sdk.dir).
set -eu

ENV_FILE="${UPLOAD_ENV:-$HOME/claude/docs/Claude/secrets/viktus-telas-loja/upload.env}"
[ -f "$ENV_FILE" ] || ENV_FILE="$HOME/OneDrive/Documentos/Claude/secrets/viktus-telas-loja/upload.env"
[ -f "$ENV_FILE" ] || { echo "upload.env not found (set UPLOAD_ENV)"; exit 1; }

# Parse KEY=VALUE lines instead of sourcing the file.
while IFS='=' read -r k v; do
  v=$(printf '%s' "$v" | tr -d '\r')  # upload.env saved on Windows
  case "$k" in UPLOAD_STORE_FILE|UPLOAD_STORE_PASSWORD|UPLOAD_KEY_ALIAS|UPLOAD_KEY_PASSWORD) export "$k=$v" ;; esac
done < "$ENV_FILE"
case "$UPLOAD_STORE_FILE" in /*|?:/*|?:\\*) ;; *) echo "UPLOAD_STORE_FILE must be absolute (Gradle resolves relative paths from app/)"; exit 1 ;; esac
[ -f "$UPLOAD_STORE_FILE" ] || { echo "upload keystore missing: $UPLOAD_STORE_FILE"; exit 1; }

cd "$(dirname "$0")/.."
TASKS=":app:bundleStoreRelease"
[ "${1:-}" = "apk" ] && TASKS="$TASKS :app:assembleStoreRelease"
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) ./gradlew.bat $TASKS --stacktrace ;;
  *) sh gradlew $TASKS --stacktrace ;;
esac

OUT=app/build/outputs/bundle/storeRelease
VERSION_NAME=$(grep -o 'versionName = "[^"]*"' app/build.gradle.kts | head -1 | sed -E 's/.*"([^"]*)"/\1/')-loja
AAB="$OUT/ViktusTelas_loja_v$VERSION_NAME.aab"
mv "$OUT"/app-store-release.aab "$AAB"
[ -s "$AAB" ] || { echo "empty AAB"; exit 1; }

# The AAB must carry the upload certificate, never the stick one.
fp() { keytool "$@" 2>/dev/null | grep -m1 "SHA256:" | sed 's/.*SHA256: *//'; }
WANT=$(fp -list -v -keystore "$UPLOAD_STORE_FILE" -storepass "$UPLOAD_STORE_PASSWORD" -alias "$UPLOAD_KEY_ALIAS")
GOT=$(fp -printcert -jarfile "$AAB")
[ -n "$WANT" ] && [ "$WANT" = "$GOT" ] || { echo "AAB not signed with the upload key (got: ${GOT:-none})"; exit 1; }
echo "AAB: $AAB"
echo "upload cert SHA-256: $GOT"
if [ "${1:-}" = "apk" ]; then
  APK_OUT=app/build/outputs/apk/store/release
  mv "$APK_OUT"/app-store-release.apk "$APK_OUT/ViktusTelas_loja_v$VERSION_NAME.apk"
  echo "APK: $APK_OUT/ViktusTelas_loja_v$VERSION_NAME.apk"
fi

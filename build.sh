#!/bin/bash
# Baut die APK ohne Android Studio. Braucht: JDK 17+, aapt2, zipalign, apksigner,
# ANDROID_JAR (Framework-Klassen), ANDROID_RES (Framework-Ressourcen) und R8_JAR.
set -euo pipefail
cd "$(dirname "$0")"
OUT=${OUT:-build}; KEY=${KEY:?Pfad zum Signaturschluessel}; PASS=${PASS:?Kennwort}
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex"
aapt2 compile --dir res -o "$OUT/res.zip"
aapt2 link -I "$ANDROID_RES" --manifest AndroidManifest.xml -A assets -o "$OUT/base.apk" "$OUT/res.zip"
javac --release 11 -nowarn -Xlint:-options -cp "$ANDROID_JAR" -d "$OUT/classes" $(find src -name '*.java')
(cd "$OUT/classes" && zip -qr ../classes.jar .)
# Nur D8, kein Schrumpfen mit R8: Das spart kaum etwas und hat in 0.1.0 benoetigten Code entfernt.
java -cp "$R8_JAR" com.android.tools.r8.D8 --release --min-api 26 --lib "$ANDROID_JAR" --lib "$JAVA_HOME" \
  --output "$OUT/dex" "$OUT/classes.jar"
(cd "$OUT/dex" && zip -q ../base.apk classes.dex)
zipalign -f -p 4 "$OUT/base.apk" "$OUT/aligned.apk"
apksigner sign --ks "$KEY" --ks-pass "pass:$PASS" --min-sdk-version 26 --out "$OUT/tiefenlicht.apk" "$OUT/aligned.apk"
apksigner verify --min-sdk-version 26 "$OUT/tiefenlicht.apk"
ls -l "$OUT/tiefenlicht.apk"

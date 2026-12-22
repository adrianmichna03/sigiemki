#!/usr/bin/env bash
# Buduje sigiemki.apk samymi narzędziami z Android SDK, bez Gradle i bez pobierania bibliotek.
# Potrzebne: ANDROID_HOME oraz SIGNING_KEY (klucz podpisu, PKCS12 zapisany w base64). Wynik: ../sigiemki.apk
set -euo pipefail
cd "$(dirname "$0")"

WERSJA=$(python3 -c 'import json; print(int(json.load(open("../web/wersja.json"))["apk"]))')
NARZEDZIA=$ANDROID_HOME/build-tools/$(ls "$ANDROID_HOME/build-tools" | grep -E '^[0-9.]+$' | sort -V | tail -1)
PLATFORMA=$ANDROID_HOME/platforms/$(ls "$ANDROID_HOME/platforms" | grep -E '^android-[0-9]+$' | sort -V | tail -1)/android.jar
echo "Wersja $WERSJA, $NARZEDZIA, $PLATFORMA"

rm -rf out && mkdir -p out/gen out/klasy
"$NARZEDZIA/aapt2" compile --dir res -o out/zasoby.zip
"$NARZEDZIA/aapt2" link -o out/app.apk -I "$PLATFORMA" --manifest AndroidManifest.xml --java out/gen \
  --min-sdk-version 29 --target-sdk-version 34 --version-code "$WERSJA" --version-name "1.$WERSJA" out/zasoby.zip
find java out/gen -name '*.java' > out/zrodla.txt
javac -Xlint:-options -encoding UTF-8 -source 11 -target 11 -classpath "$PLATFORMA" -d out/klasy @out/zrodla.txt
jar --create --file out/klasy.jar -C out/klasy .
"$NARZEDZIA/d8" --release --min-api 29 --lib "$PLATFORMA" --output out out/klasy.jar
(cd out && zip -q app.apk classes.dex)
"$NARZEDZIA/zipalign" -f 4 out/app.apk out/wyrownany.apk

trap 'rm -f out/klucz.p12' EXIT
printf '%s' "$SIGNING_KEY" | tr -d '[:space:]' | base64 -d > out/klucz.p12
"$NARZEDZIA/apksigner" sign --ks out/klucz.p12 --ks-type PKCS12 --ks-key-alias sigiemki --ks-pass pass:sigiemki \
  --out ../sigiemki.apk out/wyrownany.apk
"$NARZEDZIA/apksigner" verify ../sigiemki.apk
ls -l ../sigiemki.apk

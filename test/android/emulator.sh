#!/usr/bin/env bash
# Sprawdza aplikację na emulatorze: ekran logowania, widget w kilku rozmiarach i przypomnienie. Dane są zmyślone.
# Użycie: emulator.sh <poziom API> <katalog na zrzuty>. Potrzebne: ANDROID_HOME, sudo i KVM (tak jak na GitHubie).
set -euo pipefail
API=$1
OUT=$(realpath -m "$2")
TU=$(cd "$(dirname "$0")" && pwd)
KOD=$(cd "$TU/../.." && pwd)
TMP=$(mktemp -d)
A=$ANDROID_HOME/platform-tools/adb
export ANDROID_AVD_HOME=$HOME/.android/avd
mkdir -p "$OUT" "$ANDROID_AVD_HOME"

echo "== Budowanie (klucz tylko na czas testu)"
keytool -genkeypair -keystore "$TMP/k.p12" -storetype PKCS12 -storepass sigiemki -alias sigiemki \
  -keyalg RSA -keysize 2048 -validity 30 -dname CN=test 2> /dev/null
SIGNING_KEY=$(base64 -w0 "$TMP/k.p12") bash "$KOD/android/build.sh"
BT=$ANDROID_HOME/build-tools/$(ls "$ANDROID_HOME/build-tools" | grep -E '^[0-9.]+$' | sort -V | tail -1)
JAR=$ANDROID_HOME/platforms/$(ls "$ANDROID_HOME/platforms" | grep -E '^android-[0-9]+$' | sort -V | tail -1)/android.jar
"$BT/aapt2" link -o "$TMP/host.apk" -I "$JAR" --manifest "$TU/AndroidManifest.xml" --min-sdk-version 29 --target-sdk-version 34
javac -Xlint:-options -encoding UTF-8 -source 11 -target 11 -classpath "$JAR" -d "$TMP/klasy" "$TU/Host.java"
jar --create --file "$TMP/klasy.jar" -C "$TMP/klasy" .
"$BT/d8" --release --min-api 29 --lib "$JAR" --output "$TMP" "$TMP/klasy.jar"
(cd "$TMP" && zip -q host.apk classes.dex)
"$BT/zipalign" -f 4 "$TMP/host.apk" "$TMP/host2.apk"
"$BT/apksigner" sign --ks "$TMP/k.p12" --ks-type PKCS12 --ks-pass pass:sigiemki "$TMP/host2.apk" 2> /dev/null

echo "== Emulator, API $API"
OBRAZ="system-images;android-$API;google_apis;x86_64"
sudo chown -R "$USER" "$ANDROID_HOME"
sudo chmod 666 /dev/kvm
printf 'y\n%.0s' {1..20} | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install emulator platform-tools "$OBRAZ" > /dev/null
echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd --force -n test -k "$OBRAZ" -d pixel_6 > /dev/null
printf 'hw.ramSize=3072\nhw.keyboard=yes\n' >> "$ANDROID_AVD_HOME/test.avd/config.ini"
"$ANDROID_HOME/emulator/emulator" -avd test -no-window -gpu swiftshader_indirect -no-snapshot -no-audio -no-boot-anim \
  -timezone Europe/Warsaw > "$OUT/emulator.txt" 2>&1 &
trap '"$A" logcat -d > "$OUT/logcat.txt" 2> /dev/null || true; "$A" emu kill > /dev/null 2>&1 || true; rm -rf "$TMP"' EXIT
for i in $(seq 100); do
  [ "$(timeout 5 "$A" shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && break
  [ "$i" = 100 ] && { echo "Emulator nie wstał"; tail -20 "$OUT/emulator.txt"; exit 1; }
  sleep 3
done
"$A" root > /dev/null; sleep 3; "$A" wait-for-device
"$A" shell settings put global hide_error_dialogs 1
for x in window_animation_scale transition_animation_scale animator_duration_scale; do "$A" shell settings put global $x 0; done
"$A" shell input keyevent 82
"$A" shell date

zrzut() { sleep "${2:-3}"; "$A" exec-out screencap -p > "$OUT/$1.png"; echo "zrzut $1"; }
punkt() { # środek pierwszego elementu z takim opisem dla czytników ekranu
  "$A" shell uiautomator dump /sdcard/u.xml > /dev/null
  "$A" shell cat /sdcard/u.xml | python3 -c '
import re, sys
m = re.search(r"content-desc=\"[^\"]*" + sys.argv[1] + r"[^\"]*\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read())
print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)' "$1"
}

srodek() { # to samo, ale po widocznym tekście
  "$A" shell uiautomator dump /sdcard/u.xml > /dev/null
  "$A" shell cat /sdcard/u.xml | python3 -c '
import re, sys
m = re.search(r"text=\"" + sys.argv[1] + r"\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read())
print((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2)' "$1"
}

echo "== Pierwsze uruchomienie"
"$A" install -r "$KOD/sigiemki.apk"
"$A" install -r "$TMP/host2.apk"
if [ "$API" -ge 33 ]; then "$A" shell pm grant pl.sigiemki android.permission.POST_NOTIFICATIONS; fi
"$A" shell am start -W -n pl.sigiemki/.MainActivity
zrzut 1-logowanie 15

P=/data/data/pl.sigiemki
dane() { # podmienia wydarzenia w telefonie i odświeża widget
  "$A" shell "kill -9 \$(pidof pl.sigiemki)" || true
  python3 "$TU/dane.py" "$1" > "$TMP/p.xml"
  "$A" push "$TMP/p.xml" /data/local/tmp/p.xml > /dev/null
  "$A" shell "mkdir -p $P/shared_prefs && cp /data/local/tmp/p.xml $P/shared_prefs/sigiemki.xml && U=\$(stat -c %u $P) \
    && chown -R \$U:\$U $P/shared_prefs && chmod 771 $P/shared_prefs && chmod 660 $P/shared_prefs/sigiemki.xml && restorecon -RD $P/shared_prefs"
  "$A" shell am broadcast -n pl.sigiemki/.Reminders > /dev/null
}

echo "== Widget"
"$A" shell input keyevent HOME; sleep 2
"$A" shell appwidget grantbind --package pl.sigiemki.host --user 0
"$A" shell cmd uimode night no
dane malo
"$A" shell am start -W -n pl.sigiemki.host/.Host
zrzut 2-malo-dzien 6
"$A" shell cmd uimode night yes
zrzut 3-malo-noc 6
dane duzo
zrzut 4-duzo-noc 6
"$A" shell dumpsys alarm | grep -A3 'PRZYPOMNIJ' | head -8 | tee "$OUT/alarm.txt"
[ -s "$OUT/alarm.txt" ] || { echo "Alarm nie został ustawiony"; exit 1; }
"$A" shell input swipe 700 480 700 330 400
zrzut 5-po-przewinieciu
"$A" shell cmd uimode night no
zrzut 6-duzo-dzien 6

echo "== Przypomnienie"
for i in $(seq 40); do
  "$A" shell dumpsys notification --noredact > "$TMP/n.txt"
  grep -q 'channel=wazne' "$TMP/n.txt" && break
  [ "$i" = 40 ] && { echo "Powiadomienie nie przyszło"; exit 1; }
  sleep 5
done
sleep 5; "$A" shell dumpsys notification --noredact > "$TMP/n.txt"
grep -E 'NotificationRecord.*pkg=pl.sigiemki .*id=2 ' "$TMP/n.txt" | cut -c1-330 | tee "$OUT/budzik.txt"
if grep -q SILENT "$OUT/budzik.txt"; then echo "System wyciszył budzik"; exit 1; fi
grep -A60 'pkg=pl.sigiemki ' "$TMP/n.txt" | grep -E 'android\.(title|text)=' | head -2
"$A" shell cmd statusbar expand-notifications
zrzut 7-powiadomienie
"$A" shell cmd statusbar collapse
"$A" shell cmd uimode night no
"$A" shell locksettings set-pin 1234 # prawdziwa blokada ekranu
"$A" shell input keyevent POWER; sleep 8
"$A" shell dumpsys power | grep -E 'mWakefulness=' | head -1
dane teraz
zrzut 8-budzik 10
"$A" shell dumpsys power | grep -E 'mWakefulness=' | head -1
"$A" shell dumpsys activity activities | grep -E 'ResumedActivity' | head -2
"$A" shell cmd notification list | grep -q '|pl.sigiemki|2|x0|' || { echo "Budzik nie dzwoni"; exit 1; }
if ! "$A" shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q AlarmActivity; then
  echo "Budzik nie zapalił ekranu"
  "$A" shell appops get pl.sigiemki | head -20 || true
  "$A" shell dumpsys activity service com.android.systemui 2> /dev/null | grep -iE 'pl.sigiemki' | grep -iE 'fsi|full|interrupt|hun|wak' | tail -15 || true
  "$A" shell dumpsys notification --noredact | grep -A45 'pkg=pl.sigiemki .*id=2' | head -60 || true
  "$A" logcat -d | grep -iE 'pl.sigiemki|FullScreen|WAKE_REASON' | tail -40 || true
  exit 1
fi
"$A" shell input tap $(srodek 'Wyłącz')
"$A" shell input keyevent WAKEUP; "$A" shell locksettings clear --old 1234; "$A" shell wm dismiss-keyguard; sleep 2
if "$A" shell cmd notification list | grep '|pl.sigiemki|.*|x0|'; then echo "Budzik nie dał się wyłączyć"; exit 1; fi
echo "Budzik wyłączony"
"$A" shell input swipe 540 1900 540 500 200; "$A" shell input keyevent HOME; sleep 3
"$A" shell am start -W -n pl.sigiemki.host/.Host > /dev/null; sleep 8
"$A" shell cmd statusbar collapse

echo "== Dotknięcie dnia w widgecie"
"$A" shell input tap $(punkt 'jutro, ')
sleep 8
"$A" shell dumpsys activity activities | grep -E 'ResumedActivity' | head -2
"$A" shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q 'pl.sigiemki/.MainActivity'
zrzut 9-po-dotknieciu 4

echo "== Awarie"
"$A" logcat -b crash -d > "$OUT/awarie.txt"
if grep -q 'pl.sigiemki' "$OUT/awarie.txt"; then grep -B2 -A25 'pl.sigiemki' "$OUT/awarie.txt" | head -60; exit 1; fi
echo "Brak awarii"

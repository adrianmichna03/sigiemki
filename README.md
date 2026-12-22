# Sigiemki

Wspólny kalendarz Adiego i Sandry: strona (iPhone, komputer) i aplikacja na Androida z widgetem oraz przypomnieniami.
Wydarzenia są w bazie Firebase i widzą je tylko dwa konta. W tym repozytorium jest sam kod.

## Co gdzie jest

| Miejsce | Do czego |
|---|---|
| `web/logic.js` | obliczenia: nocki, godziny pracy, wspólny wolny czas |
| `web/app.js`, `web/style.css` | ekrany i wygląd |
| `web/store.js`, `web/config.js` | logowanie i wspólny zapis (Firebase) |
| `web/wersja.json` | numer aplikacji na Androida |
| `android/` | okno ze stroną, widget, przypomnienia, `build.sh`, odręczne ikonki (`rysunki.js`) |
| `firestore.rules` | kopia reguł dostępu do bazy (bez identyfikatorów kont) |
| `test/` | testy obliczeń i test na emulatorze |

## Jak działa aktualizacja

- Zmiana w `web/` po wrzuceniu na `main` trafia na stronę w około minutę i pojawia się w telefonach po ponownym otwarciu.
- Zmiana w `android/` wymaga nowego APK: zwiększ numer w `web/wersja.json`. GitHub zbuduje plik i doda go w Releases, a aplikacja sama pokaże przycisk do pobrania.
- Zasady liczenia wolnego czasu są w dwóch miejscach: `web/logic.js` i `android/java/pl/sigiemki/Plan.java`. Zmieniaj oba.

## Testy

    node test/logic.test.js
    javac -encoding UTF-8 -d /tmp/testy android/java/pl/sigiemki/Plan.java test/PlanTest.java && java -cp /tmp/testy pl.sigiemki.PlanTest

Po każdej zmianie w `android/` GitHub uruchamia też aplikację na emulatorze (`test/android/`): zakładka Actions, „Test na emulatorze”, zrzuty ekranu trafiają do gałęzi `zrzuty`.

## Uruchomienie od zera

1. Firebase (plan Spark): Authentication z metodą e-mail/hasło i wyłączonym zakładaniem kont, dwa konta, baza Firestore, reguły z `firestore.rules` z prawdziwymi UID. Dane projektu do `web/config.js`.
2. GitHub: Settings > Pages > Source: GitHub Actions. Sekret `SIGNING_KEY` (Settings > Secrets and variables > Actions) z kluczem podpisu. Klucz trzeba zachować, bo bez niego nie da się zaktualizować zainstalowanej aplikacji.
3. Adres strony wpisz w `android/res/values/strings.xml` i w `web/app.js` (link do pobrania APK).

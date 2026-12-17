# BLE Beacon Detector – 1.1 PL

Prywatna modyfikacja projektu BLE_Beacon_detector autorstwa Massimo De Sabbata.
Oryginalny opis i informacje o autorze pozostają w README.md.

## Zmiany
- Status wybranego beacona u góry ekranu, niezależnie od przewijania.
- Zielony „W ZASIĘGU”, czerwony „POZA ZASIĘGIEM”, ostatni RSSI i czas wykrycia.
- Inne wykryte urządzenia są widoczne wyłącznie po wybraniu „Wybierz beacon” lub „Zmień beacon”.
- Polski interfejs i powiadomienia.
- Nowe domyślne ustawienia: 1 s wejście, 30 s wyjście, szybkie skanowanie.
- Oryginalna logika wykrywania i komunikaty MacroDroida BEACON_VISIBLE oraz BEACON_LOST zachowane.
- Wyłączenie powiadomień o zmianie zasięgu nie wyłącza komunikatów MacroDroida. Usługa pierwszoplanowa zachowuje wymagane przez Androida powiadomienie monitorowania.

## Budowanie lokalne w Android Studio
1. Rozpakuj archiwum i otwórz folder BLEBeaconDetector w Android Studio obsługującym AGP 9.1.1.
2. W SDK Manager zainstaluj Android SDK API 36.1. Ustaw JDK 21 dla Gradle i pozwól na synchronizację projektu.
3. W terminalu projektu uruchom na Windows `gradlew.bat :app:assembleDebug` (Linux/macOS: `./gradlew :app:assembleDebug`).
4. Instalacyjny plik znajdziesz w `app/build/outputs/apk/debug/app-debug.apk`.

## Alternatywa: GitHub Actions
1. Utwórz prywatne repozytorium i umieść w nim zawartość folderu BLEBeaconDetector (wraz z ukrytym folderem .github).
2. W zakładce Actions uruchom ręcznie przepływ Build APK (Run workflow).
3. Po udanej kompilacji pobierz artefakt BLEBeaconDetector_v1.1_PL z podsumowania uruchomienia. Rozpakuj go, aby uzyskać APK.
4. APK ma podpis debugowania. Android zwykle nie pozwoli nim zaktualizować oryginalnej aplikacji podpisanej przez innego autora. Przed deinstalacją zanotuj ustawienia – zostaną utracone. Kolejne APK najlepiej budować lokalnie tym samym kluczem; klucz debugowania na runnerze GitHub może zmieniać się pomiędzy kompilacjami.

## Konfiguracja na telefonie
Wybierz beacon o UUID e2c56db5-dffb-48d2-b060-d0f5a71096e0, Major 5, Minor 6.
Potwierdź pozwolenia i w razie potrzeby ponownie ustaw autostart, blokadę aplikacji w tle i brak ograniczeń baterii. Zacznij od 1 s / 30 s i szybkiego skanowania. Przetestuj zmianę statusu z ekranem włączonym i wyłączonym przed podłączeniem sterowania ogrzewaniem/prądem.

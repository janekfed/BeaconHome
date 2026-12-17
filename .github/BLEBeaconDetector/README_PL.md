# BLE Beacon Detector – 1.3 PL
Prywatna modyfikacja projektu BLE_Beacon_detector autorstwa Massimo De Sabbata. Oryginalny opis i informacje o autorze pozostają w README.md.

## Zmiany od 1.2 PL
- BluetoothLeScanner dostarcza pakiety przez jawny, prywatny odbiornik aplikacji i PendingIntent, a nie przez ScanCallback.
- Skanowanie aktywnego beacona używa filtra dokładnego UUID/Major/Minor. Odkrywanie używa filtra iBeacon.
- Rozpoznawanie wyników z opóźnieniem na podstawie rzeczywistego czasu rejestracji, nie czasu dostarczenia do aplikacji; dziennik pokazuje liczbę dostaw, surowych i odrzuconych pakietów oraz największe opóźnienie.
- Próba odzyskania cichego skanera po 40 s bez pakietów, nie częściej niż co 120 s. Jawny błąd skanowania nadal wstrzymuje ocenę nieobecności.
- Zachowane: pl.janekfed.beacondetector, intencje BEACON_VISIBLE i BEACON_LOST, dziennik, interfejs polski, domyślne 1/60 s.
- Stały klucz do podpisywania prywatnych wersji debug. Jest osobnym plikiem BEACON_KEYSTORE_B64.txt, nie znajduje się w projekcie. Nie publikuj go ani nie przesyłaj do repozytorium.

## Jednorazowa konfiguracja podpisu
W prywatnym repozytorium MacroDroid-Beacon: Settings → Secrets and variables → Actions → New repository secret. Nazwa: BEACON_KEYSTORE_B64. Wartość: cała zawartość osobnego pliku BEACON_KEYSTORE_B64.txt. Zapisz. Zachowaj bezpieczną kopię pliku poza repozytorium; nie ujawniaj go w logach ani w wiadomościach. Standardowy debug keystore nie jest kluczem produkcyjnym do Google Play.

## Wgranie i kompilacja
Przejdź do .github/BLEBeaconDetector, wgraj folder app z archiwum, dokonaj commit. Zastąp główny .github/workflows/build-apk.yml dołączonym plikiem o tej nazwie. Uruchom Actions → Build APK → Run workflow. Workflow odtworzy stały klucz debugowania z sekretu, uruchomi testy i skompiluje APK. Pobierz artefakt po sukcesie.

## Instalacja
Jednorazowo odinstaluj 1.2, jeżeli Android odrzuca inny podpis, i zainstaluj 1.3. Zachowaj ustawienia przed deinstalacją. Przywróć autostart, uprawnienia, brak ograniczeń baterii. Zostaw Play Protect włączony. Wybierz UUID e2c56db5-dffb-48d2-b060-d0f5a71096e0, Major 5, Minor 6. Nie uruchamiaj równolegle oryginalnego detektora. Kolejne wersje z rosnącym versionCode i tym samym sekretem powinny instalować się jako aktualizacje.

## Testy i ograniczenia
Przeprowadź test z wygaszonym ekranem i wyłączonymi działaniami odcinającymi prąd, potem sprawdź rzeczywiste wyjście i powrót. Dziennik dostępny w aplikacji. Alternatywny mechanizm nie gwarantuje prawidłowej pracy na konkretnej wersji HyperOS. Jeżeli system całkowicie wstrzymuje radio bez zgłaszania błędu, nie da się odróżnić braku pakietów od rzeczywistego wyjścia wyłącznie na podstawie BLE. Kompilację i testy jednostkowe wykona GitHub; nie wykonano lokalnego testu Androida.

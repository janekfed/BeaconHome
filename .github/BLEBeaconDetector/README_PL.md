# BLE Beacon Detector – 1.2 PL
Prywatna modyfikacja projektu BLE_Beacon_detector autorstwa Massimo De Sabbata. Oryginalny opis i informacje o autorze pozostają w README.md.

## Zmiany od 1.1 PL
- Usługa skanowania nie wczytuje dawnych odczytów i nie restartuje skanowania przy każdym otwarciu aplikacji lub zmianie tolerancji.
- Skanowanie, ocena stanu i ustawienia są obsługiwane przez jeden wątek. Czas braku sygnału jest liczony zegarem monotonicznym i według czasu odebrania pakietu.
- Wykorzystanie sprzętowego filtra iBeacon, również w trakcie wyboru nadajnika; dokładna identyfikacja UUID / Major / Minor jest sprawdzana w aplikacji.
- Błąd skanowania lub wyłączenie Bluetooth zawiesza ocenę nieobecności i nie wysyła BEACON_LOST. Po odzyskaniu skanera rozpoczyna się pełne okno tolerancji.
- Próby ponowienia przy błędach mają narastające opóźnienie. Gdy nie przychodzi żaden pakiet iBeacon, skaner jest ponawiany nie częściej niż co 120 s.
- Nowe statusy: oczekiwanie, chwilowy brak sygnału, błąd skanowania, potwierdzona obecność lub nieobecność.
- Dziennik (ograniczony do niewielkich rozmiarów) dostępny z aplikacji: start/stop, ekran, ustawienia, liczba pakietów, RSSI, wiek sygnału, błędy, restart i wysłanie intencji. Udostępnianie jako tekst.
- BEACON_VISIBLE i BEACON_LOST zachowane, applicationId pl.janekfed.beacondetector taki jak w zainstalowanej 1.1 PL.
- Domyślne: 1 s wejście, 60 s wyjście, szybkie skanowanie, powiadomienia zdarzeń wyłączone. Zachowane ustawienia z poprzedniej wersji, jeśli Android zaakceptuje aktualizację.

## Wgranie do istniejącego repozytorium
W repozytorium MacroDroid-Beacon przejdź do .github/BLEBeaconDetector. Rozpakuj ZIP i wgraj (Add file → Upload files) folder app z wnętrza BLEBeaconDetector, aby nadpisać stare pliki i dodać nowe. Przepływ w głównym .github/workflows/build-apk.yml należy zastąpić zawartością dołączonego pliku .github/workflows/build-apk.yml. Uruchom Actions → Build APK → Run workflow. Najpierw uruchomią się testy jednostkowe, potem kompilacja; pobierz nowy artefakt.

## Instalacja i testy
Pobierz APK z artefaktu własnego repozytorium. Pozostaw Play Protect włączony. Jeśli klucz debugowania z nowej sesji GitHub różni się od starego i Android nie pozwala na aktualizację, odinstaluj 1.1 PL, a następnie zainstaluj 1.2 PL. Nie restartuj telefonu. Zapisz dotychczasowe ustawienia przed deinstalacją. Upewnij się, że nie działa oryginalny włoski detektor, gdyż wysyła te same intencje. Wybierz UUID e2c56db5-dffb-48d2-b060-d0f5a71096e0, Major 5, Minor 6. Przywróć autostart, uprawnienia, brak ograniczeń baterii. Zostaw 1/60 s i szybki skan. Testuj co najmniej 20 minut przy wygaszonym ekranie, następnie rzeczywiste wyjście i powrót. Do czasu potwierdzenia stabilności nie steruj zasilaniem wyłącznie detektorem.

## Ograniczenia
Testy jednostkowe obejmują algorytm czasowy; nie zastępują prób rzeczywistego Bluetooth. Utrata wszystkich pakietów przy skanowaniu bez jawnego błędu może nadal być rzeczywistym wyjściem albo cichym wstrzymaniem skanera przez system. Dziennik pomaga je rozróżnić. Kompilacja Android nie została wykonana lokalnie; wykona ją GitHub.

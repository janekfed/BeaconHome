# BeaconHome 1.4 – wersja testowa

Niezależna aplikacja Android do monitorowania wybranego iBeacona i wysyłania intencji do MacroDroida. Zaprojektowana z myślą o urządzeniach Xiaomi / HyperOS. Wydanie testowe, jeszcze niezweryfikowane na urządzeniach fizycznych.

## Instalacja na istniejącym telefonie
- Zachowano identyfikator `pl.janekfed.beacondetector`, podwyższono versionCode z 4 do 5, zachowano klucze preferencji i nazwy intencji `BEACON_VISIBLE` / `BEACON_LOST`.
- Repozytorium prywatne może nadal korzystać z dotychczasowego sekretu BEACON_KEYSTORE_B64. Nie zmieniaj go i nie umieszczaj klucza w repozytorium.
- Po pomyślnym zbudowaniu APK wybierz aktualizację istniejącej aplikacji. Nie odinstalowuj 1.3, jeśli certyfikat jest ten sam. Pozostaw Play Protect włączony.
- Zatwierdź dostęp do Bluetooth i dokładnej lokalizacji, przyznaj lokalizację w tle, ustaw brak ograniczeń baterii, autostart. Powiadomienia o zmianach stanu są opcjonalne.
- Ustaw domowe Wi-Fi: będąc w domu, wybierz „Użyj aktualnej sieci Wi-Fi” (albo wpisz SSID ręcznie), a następnie „Zapisz ustawienia”. Komunikat „Zapisano” oznacza zapis do trwałej pamięci. Sprawdź, czy status pokazuje domową sieć połączoną.
- Monitorowanie daemonem foreground service wykorzystuje częściową blokadę uśpienia CPU, a rzeczywisty wpływ na baterię trzeba zmierzyć na urządzeniu.

## Kompilacja w dotychczasowym GitHub
1. W repozytorium MacroDroid-Beacon przejdź do **Code** i do katalogu głównego (nie do .github).
2. Add file → Upload files. Wypakuj ZIP na komputerze i przeciągnij folder BeaconHome do katalogu głównego repozytorium. Commit changes. Stary projekt pozostaje osobno.
3. Otwórz istniejący plik .github/workflows/build-apk.yml. Kliknij ołówek. Zastąp całą jego zawartość treścią nowego pliku BeaconHome/.github/workflows/build-apk.yml, dołączonego też osobno. Commit changes.
4. Actions → Build APK → Run workflow → main → Run workflow.
5. Po zielonym statusie otwórz uruchomienie, pobierz artefakt BeaconHome_v1.4_PL (ZIP z APK), wypakuj i uruchom plik APK na telefonie.
6. Jeśli krok podpisu zgłasza błąd, nie wyłączaj weryfikacji ani nie twórz nowego klucza; sprawdź zachowany sekret.

## Jak działa 1.4
- Przy otwartej aplikacji opcjonalnie ScanCallback / LOW_LATENCY; w tle i podczas Doze – filtrowany PendingIntent / LOW_POWER.
- Skanowanie filtruje wszystkie iBeacony, aby odróżnić brak konkretnego nadajnika od kompletnej ciszy radia. Wyniki innych nadajników są widoczne wyłącznie w trybie wyszukiwania. Dane nie opuszczają telefonu; udostępnienie logu jest ręczne.
- Skanowanie jest ponawiane na początku podejrzenia utraty, przed upływem nominalnej tolerancji, i wymaga minimum 30 s nowej obserwacji. Jawny błąd nie generuje BEACON_LOST. Weryfikacja może potrwać dłużej niż ustawiona tolerancja.
- Jeżeli domowe Wi-Fi skonfigurowano, utrata wymaga również co najmniej 30 s braku połączenia z tą siecią przy włączonym Wi-Fi i możliwości odczytu stanu. Połączenie lub nieznany stan blokują utratę. Wi-Fi może być wyłączone przez MacroDroid dopiero po potwierdzonym wyjściu.
- Bez skonfigurowanego domowego Wi-Fi wymagany jest świeży pakiet innego iBeacona w oknie weryfikacji. Jeśli nie ma żadnych innych nadajników, BLE nie pozwala rozstrzygnąć, czy nastąpiło wyjście; aplikacja może pozostać w stanie WERYFIKACJA. To celowe zachowanie ochronne.
- Powrót jest sygnalizowany po wykryciu wybranego beacona, także przy wyłączonym Wi-Fi.
- Android / HyperOS może ograniczać pracę skanera lub zatrzymać proces. Nie ma gwarancji wykrywania każdego wyjścia. Nie stosować samego BLE do funkcji krytycznych; dodatkowe warunki w MacroDroid nadal są zalecane.
- Publiczne intencje są zgodne z 1.3; nie są uwierzytelnione. Nie należy traktować ich jako jedynego zaufanego sygnału dla funkcji krytycznych.

## Test odbiorczy (przed włączeniem prądu i ogrzewania)
1. Wyłącz na czas testu makra sterujące prądem i ogrzewaniem (nie wyłączaj makra aktualizującego zmienną beacon_w_zasięgu).
2. Monitoruj z wygaszonym ekranem przez co najmniej 30 minut będąc w domu; w dzienniku nie powinno być BEACON_LOST. Upewnij się, że Wi-Fi jest prawidłowo rozpoznawane.
3. Przejdź do strefy poza zasięgiem beacona oraz domowej sieci Wi-Fi, nie wyłączając Wi-Fi ręcznie. Sprawdź, czy pojawia się BEACON_LOST. Następnie wróć i oczekuj BEACON_VISIBLE. Powtórz kilka razy.
4. Sprawdź pracę w nocy oraz po wyłączeniu i ponownym włączeniu radia Bluetooth; stan błędu nie powinien sam wyzwalać utraty.
5. Dopiero po zaliczeniu testów przywróć automatykę. Sprawdź zużycie baterii po pełnej dobie.

## Status i pochodzenie
Nowa implementacja Java i nowy interfejs napisane dla BeaconHome. Nie użyto źródeł, zasobów graficznych ani README pierwotnego detektora. Narzędzia Gradle Wrapper pochodzą ze standardowego zestawu Gradle. Idea integracji z MacroDroid oraz wcześniejsze eksperymenty wywodzą się z BLE_Beacon_detector Massimo De Sabbata; pierwotne archiwum nie zawierało pliku licencji. Nie publikować wcześniejszej historii prywatnego repozytorium bez potwierdzenia praw do źródeł. Przed publicznym wydaniem założyć czyste repozytorium, wybrać licencję i przygotować osobny klucz wydania. Nazwa BeaconHome jest robocza, nie sprawdzono znaków towarowych.

Testy logiki: `bash tests/run.sh` (117 asercji zaliczonych). Kompilację aplikacji Android i podpis wykonuje GitHub Actions; lokalne środowisko nie posiada Android SDK. Testy na fizycznym telefonie pozostają otwarte.

Dokumentacja: https://developer.android.com/develop/connectivity/bluetooth/ble/background
https://developer.android.com/reference/android/bluetooth/le/ScanSettings

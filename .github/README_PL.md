# BeaconHome 1.6 – wersja testowa

Niezależna aplikacja Android do monitorowania wybranego iBeacona i wysyłania intencji do MacroDroida. Zaprojektowana z myślą o urządzeniach Xiaomi / HyperOS. Wydanie testowe, jeszcze niezweryfikowane na urządzeniach fizycznych.

## Instalacja na istniejącym telefonie
- Zachowano identyfikator `pl.janekfed.beacondetector`, podwyższono versionCode z 6 do 7, zachowano klucze preferencji i nazwy intencji `BEACON_VISIBLE` / `BEACON_LOST`.
- Repozytorium prywatne może nadal korzystać z dotychczasowego sekretu BEACON_KEYSTORE_B64. Nie zmieniaj go i nie umieszczaj klucza w repozytorium.
- Po pomyślnym zbudowaniu APK wybierz aktualizację istniejącej aplikacji. Nie odinstalowuj 1.5, jeśli certyfikat jest ten sam. Pozostaw Play Protect włączony.
- Zatwierdź dostęp do Bluetooth i dokładnej lokalizacji, przyznaj lokalizację w tle, ustaw brak ograniczeń baterii, autostart. Powiadomienia o zmianach stanu są opcjonalne.
- Ustaw domowe Wi-Fi: będąc w domu, wybierz „Dodaj aktualną sieć Wi-Fi” (albo wpisz wszystkie domowe SSID ręcznie, oddzielając przecinkiem lub średnikiem), a następnie „Zapisz ustawienia”. Komunikat „Zapisano” oznacza zapis do trwałej pamięci. Sprawdź, czy status pokazuje domową sieć połączoną.
- Monitorowanie daemonem foreground service wykorzystuje częściową blokadę uśpienia CPU, a rzeczywisty wpływ na baterię trzeba zmierzyć na urządzeniu.

## Kompilacja w dotychczasowym GitHub
1. W repozytorium MacroDroid-Beacon przejdź do **Code** i do katalogu głównego (nie do .github).
2. Add file → Upload files. Wypakuj ZIP na komputerze i przeciągnij folder BeaconHome do katalogu głównego repozytorium. Commit changes. Stary projekt pozostaje osobno.
3. Otwórz istniejący plik .github/workflows/build-apk.yml. Kliknij ołówek. Zastąp całą jego zawartość treścią nowego pliku BeaconHome/.github/workflows/build-apk.yml, dołączonego też osobno. Commit changes.
4. Actions → Build APK → Run workflow → main → Run workflow.
5. Po zielonym statusie otwórz uruchomienie, pobierz artefakt BeaconHome_v1.6_PL (ZIP z APK), wypakuj i uruchom plik APK na telefonie.
6. Jeśli krok podpisu zgłasza błąd, nie wyłączaj weryfikacji ani nie twórz nowego klucza; sprawdź zachowany sekret.

## Nowości w 1.6
- Bezpośredni zapis pełnego zachowanego dziennika do Pobrane/BeaconHome jako TXT, bez okna udostępniania.
- Kopiowanie ostatnich wpisów do schowka, alternatywny zapis z wyborem lokalizacji, odświeżanie i czyszczenie po potwierdzeniu. Eksport TXT zachowuje całą dostępną historię.
- Zachowane ustawienia i pozostałe wpisy z wcześniejszego dziennika. Historia z ostatnich 7 dni kalendarzowych, maks. 10 MB, dodatkowo osobny eksport zdarzeń do 1 MB. Pliki dzienne są rotowane automatycznie.
- Weryfikacja utraty nie opiera się wyłącznie na braku Wi-Fi i ciszy BLE. Wymaga dowodu odbioru z radia, a utrata w Doze jest blokowana.

## Jak działa 1.6
- Przy otwartej aplikacji opcjonalnie ScanCallback / LOW_LATENCY. Poza domem lub po wybudzeniu z włączonym ekranem szybki ScanCallback również bez otwartej aplikacji. Przy zgaszonym ekranie poza domem i po wyjściu z Doze tryb PendingIntent BALANCED; podczas Doze LOW_POWER. Wznowienie skanu podlega ograniczeniu częstości startów. W domu podczas Doze restart ciszy radia nie częściej niż co 10 minut.
- Skanowanie filtruje wszystkie iBeacony, aby odróżnić brak konkretnego nadajnika od kompletnej ciszy radia. Wyniki innych nadajników są widoczne wyłącznie w trybie wyszukiwania. Dane nie opuszczają telefonu; zapis lub kopiowanie logu jest ręczne.
- Skanowanie jest ponawiane na początku podejrzenia utraty, przed upływem nominalnej tolerancji, i wymaga minimum 30 s nowej obserwacji. Jawny błąd nie generuje BEACON_LOST. Weryfikacja może potrwać dłużej niż ustawiona tolerancja.
- Jeżeli domowe Wi-Fi skonfigurowano, utrata wymaga również co najmniej 30 s braku połączenia z którąkolwiek z zadeklarowanych sieci przy włączonym Wi-Fi i możliwości odczytu stanu. Połączenie lub nieznany stan blokują utratę. Wi-Fi może być wyłączone przez MacroDroid dopiero po potwierdzonym wyjściu.
- Niezależnie od konfiguracji Wi-Fi wymagany jest świeży pakiet innego iBeacona w oknie weryfikacji. Jeśli nie ma żadnych innych nadajników, BLE nie pozwala rozstrzygnąć, czy nastąpiło wyjście; aplikacja może pozostać w stanie WERYFIKACJA. To celowe zachowanie ochronne.
- Powrót jest sygnalizowany po wykryciu wybranego beacona, także przy wyłączonym Wi-Fi.
- Android / HyperOS może ograniczać pracę skanera lub zatrzymać proces. Nie ma gwarancji wykrywania każdego wyjścia. Nie stosować samego BLE do funkcji krytycznych; dodatkowe warunki w MacroDroid nadal są zalecane.
- Publiczne intencje są zgodne z 1.3; nie są uwierzytelnione. Nie należy traktować ich jako jedynego zaufanego sygnału dla funkcji krytycznych.

## Test odbiorczy (przed włączeniem prądu i ogrzewania)
1. Wyłącz na czas testu makra sterujące prądem i ogrzewaniem (nie wyłączaj makra aktualizującego zmienną beacon_w_zasięgu).
2. Monitoruj z wygaszonym ekranem przez co najmniej 30 minut będąc w domu; w dzienniku nie powinno być BEACON_LOST. Upewnij się, że Wi-Fi jest prawidłowo rozpoznawane.
3. Przejdź do strefy poza zasięgiem beacona oraz domowej sieci Wi-Fi, nie wyłączając Wi-Fi ręcznie. Sprawdź, czy pojawia się BEACON_LOST. Brak innych świeżych iBeaconów może wstrzymać wyjście; zweryfikuj log w takiej sytuacji. Następnie wróć i oczekuj BEACON_VISIBLE. Powtórz kilka razy.
4. Sprawdź pracę w nocy, wyłącz internet na routerze (bez zmiany Wi-Fi) i zasymuluj krótkie rozłączenie Wi-Fi w domu. Sama cisza BLE nie może wyzwolić utraty. Sprawdź też powrót z wygaszonym ekranem oraz po wyłączeniu i ponownym włączeniu radia Bluetooth; stan błędu nie powinien sam wyzwalać utraty.
5. Dopiero po zaliczeniu testów przywróć automatykę. Sprawdź zużycie baterii po pełnej dobie.

## Status i pochodzenie
Nowa implementacja Java i nowy interfejs napisane dla BeaconHome. Nie użyto źródeł, zasobów graficznych ani README pierwotnego detektora. Narzędzia Gradle Wrapper pochodzą ze standardowego zestawu Gradle. Idea integracji z MacroDroid oraz wcześniejsze eksperymenty wywodzą się z BLE_Beacon_detector Massimo De Sabbata; pierwotne archiwum nie zawierało pliku licencji. Nie publikować wcześniejszej historii prywatnego repozytorium bez potwierdzenia praw do źródeł. Przed publicznym wydaniem założyć czyste repozytorium, wybrać licencję i przygotować osobny klucz wydania. Nazwa BeaconHome jest robocza, nie sprawdzono znaków towarowych.

Testy logiki: `bash tests/run.sh` (141 asercji zaliczonych: 131 detekcji i polityki skanu, 10 dziennika). Kompilację aplikacji Android i podpis wykonuje GitHub Actions; lokalne środowisko nie posiada Android SDK. Testy na fizycznym telefonie pozostają otwarte.

Dokumentacja: https://developer.android.com/develop/connectivity/bluetooth/ble/background
https://developer.android.com/reference/android/bluetooth/le/ScanSettings

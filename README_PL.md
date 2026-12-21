# BeaconHome

[English version](README.md)

BeaconHome to aplikacja na Androida do inteligentnego wykrywania obecności przy użyciu nadajników Bluetooth Low Energy oraz weryfikacji połączenia z siecią Wi-Fi.

Zaprojektowana z myślą o urządzeniach Xiaomi i systemie HyperOS, umożliwia automatyzację powrotu do domu i jego opuszczenia bez polegania wyłącznie na geolokalizacji GPS.

## Funkcje

- Wykrywanie obecności nadajników BLE iBeacon.
- Adaptacyjne skanowanie w tle.
- Wykrywanie przy wygaszonym ekranie.
- Konfigurowalny czas potwierdzenia obecności i utraty sygnału.
- Obsługa wielu domowych sieci Wi-Fi.
- Zabezpieczenie przed fałszywym wykryciem wyjścia.
- Weryfikacja utraty uwzględniająca tryb Doze systemu Android.
- Integracja z MacroDroidem.
- Historia diagnostyczna i eksport TXT.
- Opcjonalne powiadomienia o zmianie obecności.
- Polska i angielska edycja językowa.

## Interfejs aplikacji

![BeaconHome – polski interfejs](docs/screenshots/BeaconHome_PL.png)

## Jak to działa

BeaconHome monitoruje wybrany nadajnik iBeacon i potwierdza obecność na podstawie odbieranych pakietów Bluetooth LE.

W przypadku zaniku sygnału aplikacja przeprowadza dodatkową weryfikację przed zgłoszeniem opuszczenia strefy. Skonfigurowane domowe sieci Wi-Fi stanowią dodatkowe zabezpieczenie przed fałszywym wykryciem wyjścia.

Potwierdzenie wyjścia wymaga dodatkowego odbioru sygnału innego nadajnika iBeacon. Jeżeli niezależne potwierdzenie jest niedostępne, zgłoszenie wyjścia może zostać opóźnione lub wstrzymane.

Wykrywanie powrotu działa niezależnie od połączenia z domową siecią Wi-Fi.

## Integracja z MacroDroidem

BeaconHome wysyła następujące intencje systemu Android:

- `BEACON_VISIBLE` – potwierdzona obecność nadajnika.
- `BEACON_LOST` – potwierdzona utrata nadajnika.

Intencje mogą uruchamiać automatykę domową, oświetlenie, ogrzewanie, ustawienia Wi-Fi oraz inne akcje MacroDroida.

Intencje nie są uwierzytelniane. W przypadku automatyki sterującej urządzeniami elektrycznymi lub ogrzewaniem zalecane są dodatkowe warunki zabezpieczające.

## Pobieranie

Pobierz najnowszą wersję z sekcji [Releases](https://github.com/janekfed/BeaconHome/releases/latest).

- `BeaconHome_v1.6_PL.apk` – wersja polska.
- `BeaconHome_v1.6_EN.apk` – wersja angielska.

Obie edycje korzystają z tego samego identyfikatora aplikacji i konfiguracji podpisu. Są alternatywnymi wersjami językowymi, a nie dwiema niezależnie instalowanymi aplikacjami.

## Jak zacząć

1. Pobierz i zainstaluj odpowiedni plik APK.
2. Przyznaj dostęp do urządzeń w pobliżu i dokładnej lokalizacji.
3. Zezwól na dostęp do lokalizacji w tle.
4. Wybierz nadajnik iBeacon.
5. Skonfiguruj czas potwierdzenia obecności i utraty sygnału.
6. W razie potrzeby dodaj domowe sieci Wi-Fi.
7. Zapisz ustawienia i uruchom monitorowanie.

## Xiaomi i HyperOS

W celu zapewnienia możliwie niezawodnej pracy w tle:

- Włącz autostart aplikacji.
- Ustaw zużycie baterii bez ograniczeń.
- Przyznaj stały dostęp do lokalizacji.
- Pozostaw Bluetooth włączony.

Ograniczenia systemu Android oraz oprogramowania producenta mogą wpływać na działanie monitorowania w tle. Nie można zagwarantować ciągłego wykrywania na każdym urządzeniu.

## Wymagania

- Android 13 lub nowszy.
- Bluetooth Low Energy.
- Kompatybilny nadajnik iBeacon.
- MacroDroid, jeżeli wymagana jest integracja z automatyką.

## Struktura repozytorium

- `EN/` – kod źródłowy angielskiej wersji aplikacji.
- `PL/` – kod źródłowy polskiej wersji aplikacji.
- `.github/workflows/` – niezależne mechanizmy kompilacji APK.

Obie wersje językowe wykorzystują identyczną logikę wykrywania obecności.

## Testy

Obie edycje zaliczyły po 141 automatycznych testów, kompilację i weryfikację podpisu APK.

Polska wersja została przetestowana na urządzeniu POCO z systemem HyperOS. Wersja angielska wymaga jeszcze weryfikacji na fizycznym urządzeniu.

## ☕ Wsparcie

Jeśli BeaconHome jest dla Ciebie przydatny, możesz wesprzeć jego rozwój, stawiając mi kawę!

[![Send caffeine](https://img.buymeacoffee.com/button-api/?text=Send%20caffeine&slug=janfedorowicz&button_colour=46bfc8&font_colour=000000&font_family=Comic&outline_colour=000000&coffee_colour=FFDD00)](https://www.buymeacoffee.com/janfedorowicz)

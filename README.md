# BeaconHome

[Polska wersja](README_PL.md)

BeaconHome is an Android application for intelligent presence detection using Bluetooth Low Energy beacons and Wi-Fi network verification.

Designed with Xiaomi and HyperOS devices in mind, BeaconHome helps automate home arrival and departure without relying exclusively on GPS-based geofencing.

## Features

- Bluetooth LE iBeacon presence detection.
- Adaptive background scanning.
- Detection with the screen turned off.
- Configurable presence and signal-loss confirmation times.
- Multiple home Wi-Fi networks.
- Protection against false departure events.
- Android Doze-aware departure verification.
- MacroDroid integration.
- Diagnostic history and TXT export.
- Optional presence change notifications.
- English and Polish editions.

## Application Interface

![BeaconHome – English interface](docs/screenshots/BeaconHome_EN.png)

## How It Works

BeaconHome monitors the selected iBeacon and verifies presence using Bluetooth LE advertisements.

When the beacon disappears, the application performs additional verification before reporting departure. Configured home Wi-Fi networks provide an additional safeguard against false detection events.

Departure requires corroborating BLE reception from another iBeacon. If independent confirmation is unavailable, departure may be delayed or suppressed.

Arrival detection works independently of home Wi-Fi connectivity.

## MacroDroid Integration

BeaconHome broadcasts the following Android intents:

- `BEACON_VISIBLE` – beacon presence confirmed.
- `BEACON_LOST` – beacon departure confirmed.

These intents can be used to trigger home automation, lighting, heating, Wi-Fi settings and other MacroDroid actions.

The broadcasts are unauthenticated. Additional safety conditions are recommended for automation controlling electrical equipment or heating.

## Download

Download the latest version from [Releases](https://github.com/janekfed/BeaconHome/releases/latest).

- `BeaconHome_v1.6_EN.apk` – English edition.
- `BeaconHome_v1.6_PL.apk` – Polish edition.

Both editions share the same application identity and signing configuration. They are alternative language editions rather than two separately installed applications.

## Get Started

1. Download and install the appropriate APK.
2. Grant nearby-device and precise location permissions.
3. Allow location access in the background.
4. Select your iBeacon.
5. Configure presence and departure confirmation times.
6. Add your home Wi-Fi networks if required.
7. Save settings and start monitoring.

## Xiaomi and HyperOS

For reliable background operation:

- Enable application autostart.
- Set battery usage to No restrictions.
- Allow location access at all times.
- Keep Bluetooth enabled.

Android and manufacturer-specific restrictions may affect background monitoring. Continuous detection cannot be guaranteed on every device.

## Requirements

- Android 13 or later.
- Bluetooth Low Energy.
- Compatible iBeacon transmitter.
- MacroDroid, if automation integration is required.

## Repository Structure

- `EN/` – English application source code.
- `PL/` – Polish application source code.
- `.github/workflows/` – independent APK build workflows.

Both language editions use identical presence detection logic.

## Testing

Both editions passed 141 automated tests each, Android compilation and signing verification.

The Polish edition has been tested on a Xiaomi POCO device running HyperOS. Physical-device testing of the English edition is pending.

## Support

If you find this tool useful, consider buying me a coffee!

[![Send caffeine](https://img.buymeacoffee.com/button-api/?text=Send%20caffeine&slug=janfedorowicz&button_colour=46bfc8&font_colour=000000&font_family=Comic&outline_colour=000000&coffee_colour=FFDD00)](https://www.buymeacoffee.com/janfedorowicz)

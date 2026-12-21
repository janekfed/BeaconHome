# BeaconHome 1.6

Android presence monitoring with Bluetooth LE iBeacons and Wi-Fi protection, designed for Xiaomi and HyperOS. Integrates with MacroDroid for home automation.

[Polska dokumentacja](README_PL.md)

## Downloads
Download the Polish (PL) or English (EN) APK from [Releases](https://github.com/janekfed/BeaconHome/releases).
Both editions have the same application ID, version and signing configuration; they are alternatives, not separately installed apps. Existing settings can be retained when installing over the other edition with the same signing key.

## Repository layout
- `PL/` – complete Polish Android project
- `EN/` – complete English Android project
- `.github/workflows/build-apk_PL.yml` – Polish APK build
- `.github/workflows/build-apk_EN.yml` – English APK build

Each workflow uses the existing repository secret `BEACON_KEYSTORE_B64`, runs tests, builds the APK, signs it with the permanent key and verifies its certificate. Signing material is not included. From **Actions**, select **Build APK PL** or **Build APK EN** and run the workflow. The migration branch `clean-structure-v1.6` also triggers both workflows on push, so both can be checked before merging.

## Features
- Filtered adaptive BLE scans, background monitoring, and wake recovery.
- Wi-Fi safeguards and verified departure; no loss event during Doze or explicit scanner errors. Another fresh iBeacon is required before reporting loss, so departure may be delayed.
- MacroDroid broadcasts `BEACON_VISIBLE` and `BEACON_LOST`.
- Editable beacon name, saved-settings feedback and diagnostic log export.

Requires Android 13+. Enable nearby-device and precise location permissions, allow location all the time, enable autostart, and set battery usage to No restrictions on HyperOS. Keep Play Protect enabled. Configure home Wi-Fi SSIDs.

Run local logic tests with `cd PL && bash tests/run.sh` (or `cd EN && bash tests/run.sh` from the repository root). English-edition physical-device validation and Android build verification remain pending. Monitoring cannot be guaranteed on every OEM firmware. Public broadcasts are unauthenticated; do not rely on BLE alone for critical control.

This independently written Java implementation and interface contain no original detector assets or source. Earlier experiments were inspired by BLE_Beacon_detector by Massimo De Sabbata. Verify rights to any previous repository history and choose an appropriate license before distribution.

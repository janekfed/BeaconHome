# BeaconHome 1.4
Independent Android iBeacon proximity monitor designed for Xiaomi / HyperOS users. Experimental Polish-language release; physical-device validation is pending.

- Hybrid BLE scan delivery (foreground ScanCallback, background filtered PendingIntent).
- Visible presence state, editable beacon label, and explicit persistent settings save.
- Optional home Wi-Fi corroboration and conservative loss verification.
- Existing MacroDroid intents: BEACON_VISIBLE and BEACON_LOST.
- Explicit scan errors never generate a departure. Loss may be delayed or suppressed when corroborating evidence is unavailable.
- Requires Android 13+; location and nearby-device permissions, background execution settings.

Build instructions and test procedure: [README_PL.md](README_PL.md). Run pure Java state-machine tests via `bash tests/run.sh`. Android compilation and signing use GitHub Actions with the existing private repository signing secret. No signing material is included.

This independently written version retains compatibility with the earlier private test builds. Before public release, use a fresh repository without previous proprietary/unlicensed code history, select a license, and configure a production signing key. The BeaconHome name is provisional. No guarantee of uninterrupted monitoring on any particular OEM firmware. Never rely on BLE broadcasts alone for critical control.

# S0PHIA OPS

An Android network security scanning application built with Kotlin, Jetpack Compose, and on-device analysis. Everything it observes stays on the phone: there is no account, no backend, and no telemetry.

## Features

### Scanning
- **Wi-Fi discovery** with security classification that understands WPA3 (SAE) and Enhanced Open (OWE), not just the literal WPA/WEP markers.
- **Bluetooth LE and classic discovery** in parallel, with bounded timeouts and explicit failure messages instead of a silent empty scan. Advertised BLE service UUIDs are retained so rules can match them.
- **Manual or continuous scanning** with a working Stop control, cooldown messaging, and handling for Android's scan-rate throttling.
- **Optional background collection** through a foreground service. It yields to a manual scan and applies the same risk-tuning settings.

### Investigation
- **Signal Atlas**: an interactive map of nearby Wi-Fi networks and Bluetooth devices. The dial turns with the phone's compass, and each blip's radius follows the distance estimated from its signal strength, so a device you walk toward moves closer to the centre. A compass button shows where north is and snaps the dial back to north-up (tap it again to follow the phone), so the orientation stays known after a manual spin. Zoom, pan, range and selectable targets are still available; distance is an estimate, not a measurement.
- **Device list** with search, filters and sorting. Risk chips come from the same mapping as the atlas.
- **Device details**: signal trend, review states (Trust / Watch / Clear), local labels and notes, and a read-only BLE GATT explorer that never pairs, writes or subscribes.
- **Local profiles**: save an explicit baseline per device and compare later observations (name, services, standard values, signal, risk). Missing data is never reported as a change.
- **History**: scan sessions plus a timeline of local analyst incidents with acknowledge/resolve, and PDF/CSV export through the Android share sheet.

### Risk and alerts
- **Watch rules** on a Wi-Fi SSID, BSSID/OUI prefix, Bluetooth name or service UUID, with **highlight**, **notify** and **mute** actions. Mute wins over notify for the same observation, and a broad rule sends at most three notifications per scan. Muted devices stay visible and are still scored — they just cannot raise a device-driven alert.
- Transparent, tunable scoring: score-sensitivity adjustment, nearby-signal threshold, trusted-device exclusion, watchlist alerts.
- In-device notifications only after a qualifying live scan, with a configurable cooldown.
- A **Daily Local Brief** on the Dashboard summarising today's incidents, open items and highest severity.

### AI
- **On-device chat** with Qwen2.5-0.5B-Instruct (int8, MediaPipe Tasks GenAI). The model is optional (about 521 MB), downloaded over HTTPS, and verified against a SHA-256 checksum.
- **Deterministic assessments** power the structured Local Assessment and target analysis. They are rule-based, never model output, so they cannot invent a device or address.
- Without a model the app runs an explicitly labelled offline assistant; it never pretends a model is loaded.

## Privacy

- No network access except the optional model download (`INTERNET` is declared only for that).
- Scan observations, notes, profiles and incidents are stored locally and excluded from Android cloud backup and device transfer (see `backup_rules.xml` and `data_extraction_rules.xml`).
- Reports leave the device only when you open the share sheet yourself.

## Requirements

- Android 10 (API 29) or newer; `targetSdk` 36, `compileSdk` 37.
- JDK 21 and the matching Android SDK platform to build.
- Roughly 1.5 GB of free RAM if you want to run the on-device model.

## Building

```bash
# Debug build
./gradlew assembleDebug

# Release build (R8 minification and resource shrinking)
./gradlew assembleRelease

# Unit tests
./gradlew test

# Android lint (reports are written to app/build/reports)
./gradlew lint
```

The build uses the Gradle wrapper (9.4.1) with AGP 9.2.1. Open the project in Android Studio, or provide an Android SDK via `ANDROID_HOME`/`local.properties`.

## The AI model

The model is optional and large. The supported path is in-app: open **Signal Atlas**, then use **Download** in the AI panel. The download is streamed to a temporary file, rejected if unexpectedly small, and only replaces the working model after the SHA-256 check passes.

For a **debug build** on a connected device you can also download it on the host and copy it into the app's private files:

```bash
./download_gemma3.sh          # fetches the Qwen2.5-0.5B-Instruct (int8) .task file
adb push model.task /data/local/tmp/model.task
adb shell run-as com.sophia.ops cp /data/local/tmp/model.task files/model.task
```

The script name is historical; it downloads the same URL as the app and verifies the same SHA-256 before reporting success. A file placed manually is not checksum-verified by the app, and release builds should use the in-app downloader.

Google removed the previously documented Gemma 2B `.task` file from its public bucket, which made the in-app download fail with HTTP 404. The default source is now the public, ungated LiteRT build of Qwen2.5-0.5B-Instruct, and the chat prompt is formatted with that model's ChatML template (`<|im_start|>` / `<|im_end|>`).

## Permissions

| Permission | Why it is needed |
|---|---|
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Wi-Fi scan results still require a location permission on every supported Android version, and Wi-Fi scanning requires Location to be enabled. |
| `NEARBY_WIFI_DEVICES` | Wi-Fi scanning on Android 13+, declared with `neverForLocation`. |
| `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` | Bluetooth discovery and reading device names on Android 12+. |
| `BLUETOOTH` / `BLUETOOTH_ADMIN` | Legacy Bluetooth discovery below Android 12. |
| `ACCESS_WIFI_STATE` / `CHANGE_WIFI_STATE` / `ACCESS_NETWORK_STATE` | Inspecting Wi-Fi state and requesting scans. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_CONNECTED_DEVICE` | Optional background scanning. |
| `POST_NOTIFICATIONS` | In-device alerts and the background-scan notification. |
| `INTERNET` | Downloading the optional AI model. |

If permissions are declined permanently, the app shows a rationale with a direct link to its system settings page instead of scanning silently and showing nothing.

## Data and retention

- Room database `sophia-db`, schema version 15, exported to `app/schemas` at build time (keep those files in version control so migrations stay verifiable).
- Bluetooth traces older than 24 hours are pruned, except favourites, named or annotated devices, ignored devices, and trusted/watchlisted addresses.
- Scan sessions are retained for 90 days.
- The 20 most recent analyst incidents are kept in app-private preferences.
- **Clear stored history** removes saved observations, scan sessions, incidents and review labels; display preferences are retained.

## Project structure

```
app/src/main/java/com/sophia/ops/
├── ai/            # Chat prompting, assessment models, on-device agent
├── alerts/        # Local notification channel and incident alerts
├── bluetooth/     # BLE/classic scanning, risk engine, read-only GATT explorer
├── data/          # Room database, DAOs, entities, stores, OUI lookup
├── model/         # NetworkDevice and the shared entity → UI mapping
├── navigation/    # Compose navigation graph
├── services/      # Optional background scan foreground service
├── ui/            # Compose screens (dashboard, atlas, devices, history, ...)
├── utils/         # Display-name resolution
├── viewmodel/     # ViewModels
└── wifi/          # Wi-Fi scanning, security classification, risk engine
```

## Testing

`./gradlew test` covers the deterministic parts of the app: Wi-Fi security classification and scoring, display-name resolution, OUI lookup, signal history, Bluetooth persistence, chat prompt assembly and the model checksum helper.

## Known limitations

- Risk scores are heuristics derived from radio metadata. They cannot establish ownership, identity or intent.
- Unnamed BLE peripherals score higher by design, which can be noisy in crowded spaces.
- Android throttles foreground Wi-Fi scans; the UI reports when a scan was limited rather than hiding it.
- UI copy is English-only and not yet externalised to `strings.xml`.
- Without the optional model, chat answers are a small deterministic assistant, not a language model.

## License

This project is provided as-is without warranty. See [LICENSE](LICENSE).

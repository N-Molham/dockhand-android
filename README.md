# Dockhand Android

Unofficial Android client for self-hosted [Dockhand](https://github.com/Finsys/dockhand) servers. Community port of the open-source iOS client [garanda21/dockhand_ios](https://github.com/garanda21/dockhand_ios) (MIT).

## Screenshots

| Dashboard | Containers | Stacks | Images |
| --- | --- | --- | --- |
| ![Dashboard](docs/screenshots/01-dashboard.png) | ![Containers](docs/screenshots/02-containers.png) | ![Stacks](docs/screenshots/03-stacks.png) | ![Images](docs/screenshots/04-images.png) |

Rendered from the real Compose UI by `ScreenshotTest` (Robolectric native graphics) with fixture data.

## Objectives

1. Performance: native Jetpack Compose, no webview, connection pooling, no blocking I/O on the main thread.
2. Privacy: no analytics or telemetry SDKs. Network calls go only to the Dockhand servers the user configures.
3. Security: API tokens and custom header values are encrypted with an Android Keystore AES-GCM key, cleartext HTTP is blocked per profile unless explicitly enabled, release builds are minified with R8, and secrets are never logged.
4. Reliability: pinned Maven Central dependencies, unit-tested API layer, environment-scoped destructive actions.

## Features

- Server profiles: add, edit, duplicate, delete; per-profile URL, token, cleartext opt-in and custom headers.
- Header breadcrumb: switch server, then environment (`Server ▾ › Environment ▾`), with health checks, a loading indicator while environments refresh and green checks on the active server and environment.
- Adaptive layout: bottom navigation on compact phones, a labelled left navigation rail on tablets, foldables and wide windows; the header fits both pickers inline when space allows and content stays within a readable width.
- Settings: appearance toggle for the header server picker, about section with version, source, docs and feedback links.
- Backup & transfer: export servers and their credentials to an encrypted JSON file (PBKDF2-SHA256 + AES-256-GCM, user password never stored) and import it on another device; imports keep names, URLs and cleartext flags, generate fresh profile IDs and never copy the selected environment.
- Hardware keyboard: Ctrl+1..4 switch tabs (Dashboard/Containers/Stacks/Images), Ctrl+R refreshes, Ctrl+, opens Settings and Esc closes Settings or the current detail overlay; typing in text fields is unaffected.
- Dashboard with container, image, volume, network, stack and host stats; update checks with live progress and per-container batch update results.
- Containers: searchable list, state filters, start/stop/restart/pause/unpause, live logs, interactive shell.
- Container detail: status, restart policy, PID, live stats when the API exposes them, bind mounts/volumes, networks and port bindings, labels with clickable reverse-proxy (Traefik/dockhand.url) links.
- Stacks: searchable list, detail with container actions, start/stop/restart/down/redeploy (job progress, including Git stacks), compose and .env editing with YAML/`KEY=VALUE` validation, syntax highlighting and line numbers.
- Images: list, inspect, pull with layer/byte progress, tag, delete, prune and scan.
- Backups: schedules with last-run state, manual runs with live job progress and stop, recent executions, destination health tests and restic snapshots; creating configs, destinations and restores stay in the Dockhand web UI.

## Releases

Run the **Android Build** workflow manually (Actions tab):

- `build_type`: `debug`, `release`, or `both` — always runs tests + lint.
- `tag_and_release`: when true, creates tag `v<versionName>` at the dispatched commit and publishes a GitHub release. The release body is a changelog grouped from conventional commits since the previous tag (Features, Fixes, Performance, Refactoring, Documentation, CI, Maintenance) with a full-compare link, and the built APK(s) are attached as `dockhand-android-{debug|release}-v<version>.apk`.

Bump `version.properties` before releasing; the workflow fails if the tag already exists. Signed release APKs require the four `DOCKHAND_*` repository secrets; without them the release APK is unsigned.

CI runs `verify` (tests + lint) and `assemble` in parallel. Regular release builds skip resource shrinking for speed; when `tag_and_release` is true the release APK is built fully shrunk.

The `verify` job is a reusable workflow (`.github/workflows/verify.yml`) and can also be dispatched standalone from the Actions tab when you only want tests and lint.

## Versioning

App version lives in `version.properties` (`versionCode`, `versionName`) and is the single source of truth for Gradle, the Settings screen and CI artifact names.

Policy: every change that lands on `main` updates it before commit.

- `feat:` → bump `versionName` minor (0.1.0 → 0.2.0)
- `fix:`, `perf:`, `refactor:` → bump `versionName` patch (0.1.0 → 0.1.1)
- breaking change → bump major, reset minor/patch
- every bump also increments `versionCode` by 1 (must always increase)

## Requirements

- JDK 17
- Android SDK with platform 37 and build-tools 37
- Gradle wrapper (bundled)

## Build and test

```sh
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug         # debug APK
./gradlew testDebugUnitTest     # JVM unit tests
./gradlew lintDebug             # Android lint
./gradlew assembleRelease       # minified release APK
```

`assembleRelease` is signed automatically when `keystore.properties` exists at the project root (or when the `DOCKHAND_KEYSTORE_*` environment variables are set); otherwise it produces an unsigned APK. Resource shrinking is on by default and can be skipped with `-Pdockhand.shrinkResources=false`.

## Integration tests

JVM integration tests are skipped unless a live Dockhand server is provided:

```sh
DOCKHAND_INTEGRATION_URL=http://your-host:3230 \
DOCKHAND_INTEGRATION_TOKEN=optional-token \
DOCKHAND_INTEGRATION_ENV=1 \
./gradlew testDebugUnitTest
```

## Architecture

- `api/`: models, tolerant JSON decoding, OkHttp service, SSE log parser, WebSocket shell protocol, error mapping.
- `data/`: DataStore preferences, Keystore-backed secret store, server profiles, encrypted profile export/import.
- `app/`: AppViewModel with profile, environment and scope state.
- `ui/`: Compose app shell (width-based bottom bar or NavigationRail plus header layout modes), breadcrumb header, feature screens, formatting helpers, syntax highlighting (`CodeHighlighting`), reverse-proxy link resolution (`TraefikUrlResolver`).
- `docs/`: historical port analysis and design notes.

## Security notes

- `androidx.security:security-crypto` is intentionally not used. Tokens and custom header values are encrypted directly with an Android Keystore AES-256-GCM key.
- Cleartext HTTP is disabled per profile by default; enabling it is an explicit user decision shown with a warning.
- Android Auto Backup is disabled so encrypted secrets never leave the device through backup.
- Header values and tokens are never written to logs, preferences or crash reports.

## Contributing

See `CONTRIBUTING.md`. Docs stay current via `node scripts/check-docs.mjs`, which runs first in the `Verify` workflow and fails when the README no longer matches `version.properties` or the workflow inputs.

## License

The Android port code in this repository is provided under the MIT License. It is an independent, unofficial client and is not affiliated with or endorsed by the Dockhand project.

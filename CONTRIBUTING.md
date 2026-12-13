# Contributing to Atamo

Thanks for helping. Bug reports, ideas and fixes are all welcome, and you don't
need to be a developer to open an issue.

## Before you start

- **Bugs and small fixes:** send a pull request directly.
- **Bigger features or redesigns:** open an issue first so we can talk it through.
- Atamo is offline by design. The only network traffic allowed is fetching
  lyrics. Anything that adds accounts, streaming, telemetry, analytics or other
  network calls won't be merged.

## Pull requests

- Branch from `main` with a descriptive name (`fix/lyrics-offset`, `docs/readme`).
- Keep each PR to one change; don't mix in unrelated refactors or reformatting.
- Say what changed, why, and how you tested it.
- New user-facing text goes in `app/src/main/res/values/strings.xml` so it can be translated.

## Setup

- JDK 21
- Android SDK and NDK with CMake 3.22.1+ (for the native DSD decoder in `app/src/main/cpp`)

## Build and test

```bash
./gradlew :app:assembleDevDebug        # Android debug APK
./gradlew :desktopApp:run              # Desktop app
./gradlew test                         # All unit tests
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

## Licensing

Atamo is licensed under the GNU GPL v3.0. Contributions and any new dependencies
must be GPLv3-compatible. Please avoid adding a dependency for something a few
lines of code can do.

# TeleDrive: notes for agents

Start with the shared rules in [android-core's AGENTS.md](https://github.com/aravind9643/android-core/blob/main/AGENTS.md)
(locally `../android-core/AGENTS.md`). This file only adds what is specific to TeleDrive.

- Package and application ID: `io.aravind9643.teledrive`. Release files: `TeleDrive-<version>-<abi>.apk`.
- Build and test: `mise x java@21.0.13.1+2.0.LTS -- ./gradlew.bat assembleRelease testDebugUnitTest`
  (add `--max-workers=2 "-Dorg.gradle.jvmargs=-Xmx2g"` when other builds are running).

## Specific to TeleDrive

- Telegram is reached through TDLib (JNI and reflection). **R8 stays off** for release until a shrunk build has been
  tried on a phone (sign-in, upload, download, backup); see `app/build.gradle.kts`.
- CI needs `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `TELEGRAM_API_ID`, `TELEGRAM_API_HASH` (alias `teledrive`,
  key password = store password). Never log or commit the Telegram API credentials.
- WorkManager stores workers by class name. `service/MovedWorkers.kt` maps older names; keep it, and add to it if a
  worker ever moves. WorkManager is started from `TeleDriveApplication`.
- Room schemas are exported to `app/schemas/` and checked by `MigrationTest`. Every schema change needs a migration
  and a test.
- The caption protocol (`data/remote/protocol`) is the on-Telegram format other installs read. Changes must stay
  backward compatible.
- The FileProvider and DocumentsProvider authorities are derived from the application ID; keep them that way.

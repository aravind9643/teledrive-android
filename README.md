# TeleDrive: your drive in Telegram, for Android

<p align="center">
  <img src="store-assets/icon.png" alt="TeleDrive app icon" width="128" />
</p>

![TeleDrive banner](store-assets/feature-graphic.png)

Keep your files in your own Telegram account. TeleDrive is a native Android app built with **Kotlin**, **Jetpack Compose**, **Material 3 Expressive** and **TDLib**.

There is no TeleDrive server and no new account: you sign in with Telegram, and your files live in a private, archived channel that only you can see.

## Screenshots

| Home | Photos | Files | Backup | Dark theme |
| :---: | :---: | :---: | :---: | :---: |
| ![Home](store-assets/screenshot-1-home.png) | ![Photos](store-assets/screenshot-2-photos.png) | ![Files](store-assets/screenshot-3-files.png) | ![Backup](store-assets/screenshot-4-backup.png) | ![Dark theme](store-assets/screenshot-5-dark.png) |

Shown with sample files.

## Features

**Files**

- Home for what you used lately, Starred, and Files for the drive as you filed it, with everything else in the side menu
- Folders, stars, search by name, date ("last month", "dec 2025") or text inside documents and photos, filters for type, date, starred and offline, list or grid, bulk actions
- Your own folders: make one wherever you choose where something goes, and send uploads, watched folders or a phone folder's backup to it
- Add files, a whole folder, a phone album, a camera shot or a scanned document
- When a name is taken you choose: keep both, replace (the old version waits in the trash) or skip
- Large files are split into 512 MiB parts and put back together on download
- Offline files, folders or the whole drive, which keep up with changes, over Wi-Fi only if you like
- Download many files, a folder as it is, an album or every photo to the phone's gallery and Download folder (Android 10 or newer; older versions save one file at a time)
- Undo for edits, a 30-day trash, and a view of duplicates and the biggest files
- TeleDrive shows up in Android's file picker, and recent folders in the share sheet

**Photos**

- Photos by day, or by month when zoomed out, with a date handle for quick scrolling, "On this day" and a search of their own
- Collections for favourites, recently added, videos, screenshots and each year, with your albums sorted the way you like
- A photo editor: crop, turn, mirror, light, colour and filters, saved as a copy so the original stays
- Photo backup by folder, into "Backup", which sorts by type: photos, videos, audio, documents and other files. A photo counts as backed up only once Telegram confirms it
- Mobile data rules: never, photos only or everything, with a monthly limit. Small copies can go first and the originals follow on Wi-Fi
- Free up space asks Telegram about every photo again before offering to remove it from the phone
- Google Photos import from one or more Takeout archives, with dates and albums, that carries on after a restart

**Telegram**

- Save files from any chat, or send a file from your drive to one
- Files you forward to the channel can go straight to the folder you name in the comment
- MTProto and SOCKS5 proxies, also before signing in

**The rest**

- Watched folders upload new files by themselves, with or without the folders inside them
- Drive health finds problems and fixes them: auto-delete, a public channel, lost parts, account expiry
- Activity: one answer to "is my stuff safe?", with pause, resume, retry and cancel for every transfer
- Works offline: edits apply at once and are sent when you're back online
- Viewer for photos, video and audio (streamed while downloading, resumed where you stopped), PDF and text
- Updates from GitHub: checked once a day if you like, verified, and installed when you confirm
- App lock (fingerprint, face or screen lock, after a timeout you choose), Private space, and encrypted storage for your API keys
- A short tour on first launch, with a folder you can fill by tapping file shapes; replay it from Settings → About
- Light, dark, black and wallpaper themes, accents, palettes, fonts and reduced motion, shared with the other apps of the family, and a layout for tablets

## Getting started

1. Download the latest APK from [Releases](../../releases) (`arm64-v8a` for most modern Android phones, or `universal`).
2. Sign in with your Telegram phone number or scan a QR code from Telegram on another device.
3. TeleDrive automatically creates or reconnects to your private archived **TeleDrive** channel.

**Coming from an older build (app ID com.teledrive.android)?** This one is `io.aravind9643.teledrive`, so it installs as a separate app and can't take over the old one's data. Sign in to Telegram again (your files are safe in Telegram), then uninstall the old one.

## Building from source

Requirements: JDK 21, Android SDK 37.

```bash
# Optional: bake Telegram API credentials into local builds via local.properties
# TELEGRAM_API_ID=12345678
# TELEGRAM_API_HASH=your_api_hash

./gradlew testDebugUnitTest
./gradlew assembleRelease
```

APKs are output to `app/build/outputs/apk/release/` (`TeleDrive-<version>-arm64-v8a.apk`, `armeabi-v7a`, `x86`, `x86_64` and `universal`).

For GitHub Actions release builds, configure `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` under **Settings → Secrets and variables → Actions** so released APKs open directly to phone number / QR sign-in.

### Signing releases

Android installs an update only when it carries the same key as the app it replaces. Run this once to make the key and store it in the repository's Actions secrets (`KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`):

```powershell
pwsh scripts/setup-signing.ps1
```

Keep a copy of the key file and its password. They can't be recovered, and tagged builds stop without them. The updater reads the newest GitHub release and expects a tag like `v1.0.0` and the APK names the workflow produces.

## Architecture

The sources follow [android-core](https://github.com/aravind9643/android-core)'s app structure:

- `TeleDriveApplication`, `MainActivity`: start-up, theme, lock and tour
- `app/`: `AppGraph` (the app's objects), `AppRoot` and `Home` (navigation), routes and the shared view models
- `data/local` (Room, phone folders), `data/prefs` (DataStore, API keys), `data/remote` (TDLib behind `TelegramGateway`, the caption protocol), `data/repository` (drive, transfers, backup, network, search), `data/model`
- `feature/<name>/`: one folder per screen, such as `library`, `timeline`, `viewer`, `backup`, `settings` and `intro`
- `ui/`: theme glue and components used across screens
- `service/`: workers, the pause receiver, the documents provider and share targets
- `util/`: small helpers
- Build setup, theme, motion, common components, formatting, the app lock, the tour and the updater come from android-core 1.1.0, shared by all of my apps
- Storage is Room and DataStore. Background work runs in WorkManager

The format of the channel's messages (`tddrive1`, `tdfile1`, and so on) stays the same between versions, so existing drives open as they are.

## License

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE). Uses [tdlib-android](https://github.com/AkashPriyadarshii/tdlib-android) for prebuilt TDLib Android AARs.

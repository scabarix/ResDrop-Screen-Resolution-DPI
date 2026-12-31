# ResDrop — Android screen resolution and DPI changer

ResDrop is a small Android app that changes the **screen resolution** and **DPI** (screen density) of your phone. It uses **root** or **Shizuku**, so it needs no computer and no ADB. You move two sliders, and the app runs `wm size` and `wm density` for you. Every change is temporary until you tap **Keep**, so a bad setting reverts on its own after 15 seconds.

Keywords: screen resolution, screen resolution changer, change screen resolution Android, DPI changer, screen density, `wm size`, `wm density`, Shizuku, root, display scaling, higher resolution, lower resolution, more content on screen.

## Features

- **Screen width slider** from half the native width up to the native width, always even. The height follows the aspect ratio.
- **DPI slider** from 60% to 140% of the native density. Text and UI get bigger or smaller right away.
- **Auto mode:** one slider follows the other, so the layout always looks right. Change the width, and the DPI is scaled to match; change the DPI, and the width is scaled to match.
- **Keep or Revert:** after you let go of a slider, ResDrop applies the value and shows a 15-second window. Tap **Keep** to save it, or do nothing and the old resolution and DPI come back.
- **Root or Shizuku:** if root is not available, allow ResDrop in Shizuku and it runs the commands through Shizuku.
- **Presets and Settings:** save custom resolution + DPI presets and reuse them with one tap.
- **Native values shown:** the card shows the current resolution, the current DPI, and the native resolution and DPI.
- **Inter font**, dark and light theme following the system.

## Requirements

- Android 13 (API 33) or newer
- Root access, or [Shizuku](https://shizuku.rikka.app/) running with ResDrop allowed

No root and no Shizuku means the app can show values but cannot change them.

## Install

Get the newest APK from the [Releases page](https://github.com/scabarix/ResDrop-Screen-Resolution-DPI/releases/latest). The file name is `ResDrop-<version>-release.apk`.

## Signed releases

Every release carries two signatures:

- **APK signature** from the release keystore. `apksigner verify --print-certs ResDrop-1.4-release.apk` shows the certificate SHA-256: `e77692c724011243fe849027ef062e7786ae0a70b8d3c6dab5cf4d4dff69623e`. This is the same key as ApkDrop releases, so both apps share one signer.
- **GPG signature** as a detached file `ResDrop-<version>-release.apk.asc` next to the APK.

GPG key fingerprint: `B7D38AAF728315B758BF43ABD7099D03BDA3203D` (`ApkDrop releases <niko@localhost>`). The public key is in the release as `apkdrop-signing-key.asc`.

Check a download:

```bash
gpg --import apkdrop-signing-key.asc
gpg --verify ResDrop-1.4-release.apk.asc ResDrop-1.4-release.apk
```

A good result says `Good signature from "ApkDrop releases <niko@localhost>"`.

## Build

1. Fork or clone this repo (keep the `.github` folder).
2. On GitHub, open **Actions**, select **build** and run it.
3. Download the `ResDrop` artifact, unzip it and install the APK.

The artifact from Actions is a debug build, signed with the debug key. It cannot update an APK from the Releases page. Uninstall the old app first.

To build locally, use JDK 17 or newer, Gradle 8.9 and the Android SDK (API 35):

```bash
gradle assembleDebug
```

### Release build

APKs on the Releases page are signed with a private release key. The key is not in this repo.

Write the key path and passwords to `~/.config/apkdrop/keystore.properties`:

```properties
storeFile=/home/you/.config/apkdrop/apkdrop-release.jks
storePassword=your-store-password
keyAlias=apkdrop
keyPassword=your-key-password
```

Then run:

```bash
gradle assembleRelease
```

Gradle reads the key from that file. If the file is missing, the build makes an unsigned release APK.

Keep the keystore and the passwords out of git. All later updates must use the same key, or Android refuses the install.

## Limitations

- ResDrop needs root or Shizuku. Without them it cannot run `wm size` and `wm density`.
- Some apps and launchers do not fit a very small DPI well. The 15-second Revert window protects you from a bad change.
- Only the display resolution and density are changed. Nothing else on the system is touched.

## Disclaimer

Use at your own risk. A very unusual resolution can make the UI hard to use until the Revert window ends or the device reboots. Not affiliated with Shizuku, Magisk or Google.

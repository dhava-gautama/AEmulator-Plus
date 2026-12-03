<div align="center">

<img src="docs/assets/logo.png" width="128" alt="AEmulator Plus logo"/>

# AEmulator Plus — Personal Patch

**An unofficial, personal patch build of [AEmulator Plus](https://github.com/somerandomusernam2/AEmulator-Plus).**
Not affiliated with, endorsed by, or supported by the upstream author. Built by GitHub Actions because the
maintenance PC is slow. Upstream features and credits are kept below.

[![Android CI](https://github.com/dhava-gautama/AEmulator-Plus/actions/workflows/android.yml/badge.svg)](https://github.com/dhava-gautama/AEmulator-Plus/actions/workflows/android.yml)

[🇬🇧 English](README.md) · [Upstream translations (may describe upstream, not this patch)](docs/i18n/)

</div>

---

> [!WARNING]
> **This is a personal patch, not an official AEmulator Plus release.**
> It is published so its few changes and reproducible CI builds can be inspected. Do not report problems with this
> build to the upstream author. Ask upstream first whether a bug also happens on an official release. The APK is signed
> with a personal key, so it **cannot update** an installed upstream/official build: uninstall that first (the VM images
> in the app's private storage are deleted with it, so export anything you need).
>
> Source and binaries are provided under GPL-3.0, without warranty. Android, vendor skins and firmware belong to their
> owners. See [NOTICE.md](NOTICE.md) and the [upstream licensing audit](docs/license-audit.md).

## What this patch is

This repository is a patch queue on top of upstream **0.0.0.3.16**, not a new emulator. The upstream app boots a real
Android 1.0–17 system image from a firmware file with a patched QEMU, a host-side binder/audio/GPU bridge and its own
importer. That engine is unchanged here.

The personal patch currently contains:

1. **Network ADB survives a restart** — the VM menu's *ADB over network* switch is stored per VM and the server starts
   again when the machine boots. Both the dialog switch and the `app.aemu.SHELL --ez adb` broadcast use the same path.
   The listen port stays dynamic (first free port in 5555–5585) on purpose: a fixed root shell on `0.0.0.0` is easier
   to find on a shared LAN (this is also the upstream maintainer's security argument).
   Fixes [upstream issue #126](https://github.com/somerandomusernam2/AEmulator-Plus/issues/126).
2. **Complete 3.16 translations** — the 38 new option strings and 18 missing keys are added to all 58 locales from
   [upstream PR #127](https://github.com/somerandomusernam2/AEmulator-Plus/pull/127) by @power690, with authorship kept
   in the commit.
3. **Personal build identity** — `0.0.0.3.16-personal.14` / version code `316014`, update checks and the GitHub link point
   at this fork instead of upstream, and CI builds both debug and release APKs.
4. **GitHub Actions builds** — [.github/workflows/android.yml](.github/workflows/android.yml) runs the unit tests and
   builds debug + release APKs on every push and tag. Nothing is compiled on the maintenance PC.
5. **A test suite that actually runs** — upstream 0.0.0.3.16 cannot execute `testReleaseUnitTest` (a duplicate test
   class, a missing `kotlin.test` dependency, stale call signatures, `android.jar`'s `org.json` stubs, a too-small test
   heap and some test drift). Those are repaired here, so CI is a real signal rather than a build-only check.
6. **Readable boot cards** — the boot note and the minimized boot pill now set `contentColor = onSurface`, the
   Sunset.37 contrast fix for translucent theme colours ([Sunset `47853d4`](https://github.com/drel4/AEmulator-Sunset/commit/47853d4)).
7. **Device identity profiles** — one-click Pixel 6 / 7 Pro / 8 / 9 and Galaxy S23 Ultra identities for API 31-35, a custom JSON profile, and
   an identity validator; cosmetic `Build.*` only, no attestation. See [docs/device-profiles.md](docs/device-profiles.md).
8. **ADB mDNS** — the ADB dialog advertises `_adb._tcp` and shows copyable `adb connect` lines, so the dynamic port is
   discoverable from a PC.
9. **Android 17 GSI Wi-Fi/Internet fix** — on 17 the Wi-Fi classes live in the `com.android.wifi` APEX and `NetworkAgent`
   in the `com.android.tethering` APEX, neither on the boot class path. The Wi-Fi and Ethernet stub processes now add
   `framework-wifi.jar` and `framework-connectivity.jar` to their `app_process` class path, so the Wi-Fi service can
   register and the network agent can connect. The stub logs are included in the exported log bundle.
10. **Android 17 Wi-Fi toggle fix** — the framework starts its own `WifiService` after our stub, replaces the `wifi`
    binder, fails to create `wlan0`, and leaves the toggle disabled. The stub is restarted once after boot so it owns
    `wifi` again and registers the emulated network. See [docs/personal-patch.md](docs/personal-patch.md).
11. **Android 17 Ethernet fallback** — the Ethernet placeholder also starts while Wi-Fi is enabled, so internet works
    even when the framework's Wi-Fi toggle is stuck off. Both networks use the host connection; ConnectivityService
    picks the default.
12. **Android 17 aconfigd fix** — start the disabled `system_aconfigd_socket_service` / mainline socket service that
    init starts in late-init. Without it, `SettingsToPropertiesMapper` retried a missing `aconfigd_system` socket for
    every staged flag (1,504 errors in the provided log).
13. **Android 17 rebind fix** — after the Wi-Fi stub takes `wifi` back, force-stop Settings and SystemUI once; both
    cache `IWifiManager` in `SystemServiceRegistry`, so without this they keep calling the framework service and the
    toggle stays off.
14. **JIT off without a boot image** — ART’s JIT code-cache flush fails in that mode (`Cache flush failed triggering
    code allocation failure`, 11,898 lines); the runtime stays interpreter-only until the boot image is turned back on.
15. **Android 17 stable network** — the framework repeatedly tears down the emulated Wi-Fi network (`NetworkAgent channel
    lost`, `the system no longer wants the network`), which closes Chrome sockets and makes TLS handshakes fail. On API 37
    the Wi-Fi stub no longer registers a NetworkAgent; the Ethernet placeholder is the single default network. `WifiInfo`
    also gets a non-null network key, and Chrome is restarted after the network switch.
16. **Invariant and property suite** — every testable invariant behind a personal fix is checked by
    `BugRegressionProperties` (finite domains exhaustively, unbounded ones with a replayable seed). See
    [docs/invariants.md](docs/invariants.md).
17. **One-command upstream sync** — [tools/upstream-sync.sh](tools/upstream-sync.sh) fetches upstream, creates a
    `sync/upstream-*` branch, merges and runs the tests. Conflict policy is in
    [docs/upstream-sync.md](docs/upstream-sync.md).
18. **Honest performance docs** — [docs/performance.md](docs/performance.md) explains why a "1000×" host-code claim
    is false and what can actually be measured. The ASCII `cleanSsid` fast path measured **~30×** in that pure helper on
    CI (240.2 → 8.1 ns/op); it is not an app-wide speedup.

See [docs/fix-traceability.md](docs/fix-traceability.md) for the fix-to-test map and
[docs/personal-patch.md](docs/personal-patch.md) for the exact diff, the [upstream triage](docs/upstream-triage.md)
for which open issues/PRs were considered, and the [upstream-of-upstream audit](docs/upstream-of-upstream.md) for why
Sunset and uxazu had no remaining safe bug-fix patches beyond the contrast fix.

## Download and install

1. Open [Releases](https://github.com/dhava-gautama/AEmulator-Plus/releases) and download the newest
   `AEmulator-Plus-*-app.aemu.plus.apk`.
2. Uninstall any official AEmulator Plus build first (different signing key, same package `app.aemu.plus`).
3. Install the APK, open it, and import a firmware you own. Import takes a few minutes; the first boot is slower.

Requirements are the upstream ones: Android 8.0+ on a 64-bit ARM phone (arm64-v8a), 1–3 GB free per firmware, and
ideally a Snapdragon SoC (Mali GPUs have known issues).

## Build

The tested toolchain is JDK 21, Android SDK platform 36, build-tools 36.0.0 and the checked-in Gradle 8.14.2 wrapper.
Kotlin/Java bytecode targets Java 17. AI agents should read [AGENT.md](AGENT.md) before changing anything.

### GitHub Actions (recommended here)

Push to `main`, open a pull request, or run **Actions → Android CI → Run workflow**. The workflow runs
`testReleaseUnitTest`, `assembleDebug` and `assembleRelease`, then uploads the APKs as artifacts. Pushing a tag such as
`v0.0.0.3.16-personal.14` also publishes a GitHub Release with an APK asset named
`AEmulator-Plus-personal-app.aemu.plus.apk` (the in-app updater only accepts names ending in `-app.aemu.plus.apk`).

Optional signing: add the repository secrets `SIGNING_KEYSTORE_BASE64` (base64 of a `.jks`),
`SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`. Without them the release APK is unsigned (the
debug APK uses the runner's throwaway debug key). See [docs/personal-patch.md](docs/personal-patch.md#release-signing).

### Locally

```bash
git clone https://github.com/dhava-gautama/AEmulator-Plus.git
cd AEmulator-Plus
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/Android/Sdk
sh gradlew --no-daemon testReleaseUnitTest assembleDebug
```

`./gradlew copyReleaseApks` copies the release APK to `release-apks/<version>/`. Release signing uses an untracked
`keystore.properties`; without it the release APK is unsigned. Upstream native/helper rebuilds (`native/*`) are **not**
part of the app build and are unchanged by this patch — see [docs/build-source.md](docs/build-source.md).

## Upstream and credits

This patch would not exist without the upstream work. Please support and report genuine app bugs upstream:

- Personal patch: [dhava-gautama/AEmulator-Plus](https://github.com/dhava-gautama/AEmulator-Plus)
- Upstream (base for this patch): [somerandomusernam2/AEmulator-Plus](https://github.com/somerandomusernam2/AEmulator-Plus)
- Upstream's base: [drel4/AEmulator-Sunset](https://github.com/drel4/AEmulator-Sunset) and
  [uxazu/AEmulator](https://github.com/uxazu/AEmulator)
- Original HTC Desire HD / One M7 engine author: [t.me/istratiit_ech](https://t.me/istratiit_ech)

Upstream contributors keep their credit: @RYuhMine (ZTE MMI images, Wear SDK fixes, `ro.hardware`), @afonsocarolas
(emulated SIM/Wi-Fi, Portuguese, `.sin`/`.ftf`, camera, 3D UI/skins), @felipevidal640-hue (microphone), @power690
(battery, resolution, boot card; also the translation completion used here), @TwrpGuy (ROM catalog), and RVM
(Mali/Samsung fixes).

## License

GPL-3.0; see [LICENSE](LICENSE), [NOTICE.md](NOTICE.md) and the [dated modification notices](docs/license-audit.md).
The GPL label is not a certification that every bundled prebuilt has complete matching source; that caveat is inherited
unchanged from upstream.

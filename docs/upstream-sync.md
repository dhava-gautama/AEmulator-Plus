# Keeping up with upstream

The fork is now based on upstream **0.0.0.3.18** for the internet-relevant changes, but a full merge is still not a
blind `git pull`: upstream and this fork both changed `GuestVm`, the settings UI, locales and the Wi-Fi stub.

## One command

```sh
sh tools/upstream-sync.sh
```

It fetches `upstream`, creates `sync/upstream-<tag-or-sha>`, merges, and runs the unit tests plus a debug build when
the merge is clean. It never rewrites `main` or force-pushes.

If it stops with conflicts, the policy that keeps the merge small is:

- **Take upstream** for `app/guest-wifi/**`, `app/src/main/assets/engines/**`, `app/src/main/jniLibs/**`, generated
  locale files, and upstream-only framework/UI code.
- **Keep personal** for:
  - `app/src/main/java/app/aemu/core/DeviceProfile.kt`, `DeviceProfileSection.kt`, `GuestClasspath.kt`
  - the personal adaptations in `GuestVm.kt` (device-profile overrides, APEX class path, Ethernet fallback,
    Settings/Chrome rebind, JIT-off-without-boot-image)
  - `docs/personal-patch.md`, `docs/invariants.md`, `docs/performance.md`, `tools/`
- **Merge by hand** in `GuestVm.kt`, `InitPlan.kt`, `SettingsSheet.kt`, `VmActivity.kt`, `strings.xml`: these carry
  both upstream and personal changes.

## Why not merge everything automatically?

Upstream 3.18 is ~31k lines across 656 files. The remaining groups (VPN/tund, shared storage, GPU presentation,
telephony, input, audio, lock screen) are orthogonal to the internet fix and need device tests. They should be
staged, one group per sync branch, so a regression can be attributed.

## After a clean sync

```sh
sh gradlew testReleaseUnitTest assembleDebug
git push -u origin HEAD   # only after reviewing the diff
```

Keep `app/build.gradle.kts`’s personal `versionCode`/`versionName`; upstream’s version bump must not overwrite it.

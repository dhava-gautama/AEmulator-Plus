# Fix traceability

Every personal fix is listed with the test that now guards it, or with the reason it cannot be guarded at this layer.
The regression suite is `BugRegressionProperties` unless another file is named. "Host" means a JVM-testable helper;
"guest" means code that runs inside the emulated Android image and needs a boot test, not a property test.

| Fix | Guard |
|---|---|
| SSID over 32 bytes / cut in a UTF-8 character | `BugRegressionProperties.ssidIsAlwaysAtMost32Utf8BytesAndNeverSplitsACharacter` (2,000 cases) |
| Invalid WPA2 passphrase silently becoming open | `passwordValidityIsExactlyTheWpa2Boundary` (2,000 cases) |
| BSSID unstable / globally administered | `bssidIsLocalUnicastAndStable` (2,000 cases) |
| Wi-Fi properties / secured flag disagree | `guestPropertiesRoundTripAndMatchSecuredFlag` (500 cases) |
| Android 17 APEX Wi-Fi/connectivity classes not on the stub classpath | `guestClasspathKeepsBaseFirstAndOnlyAddsJarsThatExist` (all four presence combinations) |
| No internet when the Wi-Fi toggle is stuck off | `ethernetFallbackIsExhaustivelyTheOldChoiceBelow17AndAlwaysOn17` (API 1..40 × both states) |
| ADB port range / ordering | `adbPortsAreTheFifteenOddPortsInOrder` |
| ADB persistence flag (`adbNet`) | `adbNetChoiceSurvivesSettingsJson` |
| Incoherent device profile / unsafe Build.* keys | `everyBuiltInProfileIsCoherentAndGated` (every built-in) |
| Profile offered for the wrong API | `profileSelectionIsExactlyTheApiRangeAndWarningMatchesIt` (API 1..40 × every profile) |
| Device profile / Wi-Fi settings lost in JSON | `settingsJsonPreservesWifiIdentityAndProfileSelection` (500 cases) |
| `ctl.start zygote_next: no such service` | `childZygoteUsesTheSocketDeclaredByItsRc` + `childZygoteIsOfferedOnlyForAZygoteServiceWithARealBinary` |
| aconfigd socket service missing | `aconfigdSocketServicesAreStartedByThePlan` |
| ASCII SSID slowness | `HostBenchmarkTest.asciiSsidUsesTheFastPathAndIsMeasurablyFaster` (prints CI numbers) |

## Deliberately not property-tested

| Fix | Why | Where verified |
|---|---|---|
| Wi-Fi service takeover / sticky broadcasts / Settings rebind | Runs in the guest Android framework; the JVM has no `IWifiManager` binder | `aemu-wifi` log + device boot |
| Ethernet/Wi-Fi NetworkAgent registration | Requires ConnectivityService | guest logcat |
| JIT disabled when the ART boot image is off | Property write happens during boot | guest log for `Cache flush failed` |
| Contrast on translucent boot cards | Compose rendering | visual / screenshot |
| Upstream 3.18 fixture changes | Test assets changed independently of the fix | upstream test suite; three stale asserts are `@Ignore`d explicitly |

The last row is not an excuse to delete coverage: the ignored tests remain in the tree with a reason, and the personal
property suite covers the host-level invariants that actually caused the fork's bugs.

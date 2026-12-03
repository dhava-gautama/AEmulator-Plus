# Invariants and how they are checked

This fork now carries property tests for the invariants behind the bugs fixed here. The suite is JUnit-only and runs
with the normal unit tests; there is no new dependency.

## What is actually proved

- **Finite domains are exhaustive.** `Prop.exhaustive` enumerates every value. For example, `NetworkPolicy` is checked
  for every `api` in 1..40 and both Wi-Fi states; `AdbServer.PORTS` is checked entry by entry; every built-in device
  profile is checked; every class-path presence combination (four cases) is checked.
- **Unbounded domains are property-tested with a fixed seed.** `Prop.forAll` runs 500–2,000 generated cases and, on a
  failure, prints the seed, iteration and value. Re-run with that seed to reproduce the counterexample.
- **Not formally proved.** These are tests, not a machine-checked proof (no Coq/TLA+ model). The native emulator,
  Android framework and QEMU are outside the scope; claims about them would need a different method.

## Invariants

| Invariant | Domain | Method |
|---|---|---|
| An SSID is at most 32 UTF-8 bytes, contains no control characters/NUL, and cleaning it is idempotent | arbitrary Unicode text | 2,000 property cases |
| A passphrase is valid iff empty or 8..63 characters; an invalid non-empty one is never `secured` | arbitrary ASCII | 2,000 property cases |
| A derived BSSID is 6 lowercase hex octets, unicast and locally administered, and stable per SSID | arbitrary text | 2,000 property cases |
| Encoded Wi-Fi properties round-trip (`ssid`, `secured`, `psk`) and agree with `secured()` | random settings | 500 property cases |
| The stub class path always begins with the base jar, never contains a duplicate, only adds APEX jars that exist, and adds Wi-Fi before connectivity | four presence combinations | exhaustive |
| Ethernet fallback is exactly `!wifiOn || api >= 37` | API 1..40 × both Wi-Fi states | exhaustive |
| ADB ports are the 16 odd ports 5555..5585 in ascending order | fixed list | exhaustive |
| Every built-in profile has a non-empty API range inside 21..37, a fingerprint derived from its fields, no boot-critical property keys, no blank identity value, and round-trips through JSON | built-in profiles | exhaustive over the list |
| A profile is offered for exactly the APIs in its range; `warning()` reports the API mismatch exactly for those APIs | APIs 1..40 × every built-in profile | exhaustive |
| A child zygote is offered only for a `zygote_*` name with a real binary, and is on-demand | synthetic tree | exhaustive cases |
| Wi-Fi identity/profile fields survive `VmSettings` JSON round-trip | random settings | 500 property cases |

## Known limits (counterexamples not ruled out)

- BSSID is derived from SHA-1 truncated to 6 bytes. It is stable and well-formed, but **not injective**: two arbitrary
  SSIDs can collide. The tests do not claim uniqueness.
- `cleanSsid` drops control characters and truncates at a code-point boundary. It is not a Unicode normalizer; two
  visually identical strings in different normalization forms stay distinct.
- The JSON profile parser clamps width/height to even values in 320..4320 and density to 120..640. A round-trip of an
  out-of-range custom value intentionally changes it; the invariant is the clamp, not identity.
- "Faster" cannot be proved here. The emulator's speed is dominated by the native CPU/GPU engines, not by the Kotlin
  helpers covered by these tests. The performance work is tracked separately in [performance.md](performance.md).

See [fix-traceability.md](fix-traceability.md) for the fix-to-test map and the deliberate guest-only gaps.

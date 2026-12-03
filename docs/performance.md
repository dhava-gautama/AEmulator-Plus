# Performance: what is realistic

There is no honest path to “1000× faster” from this codebase alone. The wall-clock cost of a VM is dominated by:

1. the native CPU translator / emulator (`libqemu_*`, `libaemu64_*`),
2. the guest Android runtime, SurfaceFlinger and the GPU bridge,
3. the phone's thermal and memory limits.

The Kotlin host code mostly configures the VM and serves small control channels. Rewriting it cannot produce a
three-orders-of-magnitude gain. Claiming otherwise would be fake.

What can be measured and improved:

- **Startup work**: avoid re-reading large trees/`.rc` files on every property-service question; cache per boot
  (`InitPlan.lazyAidlIndex` is an example).
- **Hot control paths**: ADB streams, input, frame copy and DNS use bulk I/O; prefer large buffers and no per-byte
  allocations.
- **Test-time cost**: pure functions are benchmarked separately; the property suite is deterministic but not a
  benchmark (a fixed seed and 1,000 cases keep it fast).
- **Upstream absorption**: the largest maintainability win is not micro-optimisation; it is deleting local forks of
  upstream code. Every adopted upstream commit removes code we would otherwise maintain.

Any performance claim should come with a repeatable measurement (device model, guest image, boot-to-launcher time,
frame time) and a before/after comparison. The repository does not fake those numbers.

## Measured host benchmark (GitHub Actions, 2026-12-03)

The first measured change is the printable-ASCII fast path in `WifiEmu.cleanSsid` (one char = one UTF-8 byte, no
code-point decoding or `StringBuilder`). GitHub Actions, JDK 21, median of seven 200,000-iteration rounds after warm-up:

```
BENCH cleanSsid ascii: legacy=240.2 ns/op  fast=8.1 ns/op  speedup=29.73x
BENCH guestClasspath=5803.5 ns/op  deviceProfile.props=2139.8 ns/op
```

This is a **~30× improvement in that pure helper**, not in VM speed. `cleanSsid` is called only when Wi-Fi settings are
written/booted, so the end-to-end effect is small. The numbers are printed by `HostBenchmarkTest` and uploaded in the CI
test-report artifact. Do not quote them as an app-wide speedup.

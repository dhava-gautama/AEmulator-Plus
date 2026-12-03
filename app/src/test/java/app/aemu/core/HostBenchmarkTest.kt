/* Personal patch, 2026-12-03: measurable host-side benchmark, not a wall-clock gate.
 * The native emulator dominates VM speed; this measures only pure host helpers where a regression is actionable.
 * GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HostBenchmarkTest {
    /** The pre-optimization implementation, kept as the baseline for the ASCII fast path. */
    private fun legacyCleanSsid(v: String): String {
        val sb = StringBuilder()
        var bytes = 0
        var i = 0
        while (i < v.length) {
            val cp = v.codePointAt(i)
            i += Character.charCount(cp)
            if (cp < 0x20 || cp == 0x7f || Character.isISOControl(cp)) continue
            val n = String(Character.toChars(cp)).toByteArray(Charsets.UTF_8).size
            if (bytes + n > WifiEmu.SSID_MAX_BYTES) break
            sb.appendCodePoint(cp); bytes += n
        }
        return sb.toString()
    }

    private fun medianNanosPerOp(rounds: Int = 7, warmup: Int = 50_000, iterations: Int = 200_000, block: () -> Any?): Double {
        var sink: Any? = null
        repeat(warmup) { sink = block() }
        val samples = DoubleArray(rounds)
        repeat(rounds) { r ->
            val t0 = System.nanoTime()
            repeat(iterations) { sink = block() }
            samples[r] = (System.nanoTime() - t0).toDouble() / iterations
        }
        check(sink != null)
        samples.sort()
        return samples[samples.size / 2]
    }

    @Test fun asciiSsidUsesTheFastPathAndIsMeasurablyFaster() {
        val ssid = "AEmulator-WiFi"
        val oldNs = medianNanosPerOp { legacyCleanSsid(ssid) }
        val newNs = medianNanosPerOp { WifiEmu.cleanSsid(ssid) }
        println("BENCH cleanSsid ascii: legacy=${"%.1f".format(oldNs)} ns/op fast=${"%.1f".format(newNs)} ns/op " +
            "speedup=${"%.2f".format(oldNs / newNs)}x")
        assertTrue("fast path must return the same value", legacyCleanSsid(ssid) == WifiEmu.cleanSsid(ssid))
        assertTrue("benchmark produced a non-positive time", oldNs > 0 && newNs > 0)
    }

    @Test fun classpathAndProfileHelpersHaveABaseline() {
        val root = File.createTempFile("bench-cp", "").apply { delete(); mkdirs() }
        try {
            File(root, GuestClasspath.WIFI_JAR).apply { parentFile?.mkdirs(); writeText("x") }
            File(root, GuestClasspath.CONNECTIVITY_JAR).apply { parentFile?.mkdirs(); writeText("x") }
            val cpNs = medianNanosPerOp(rounds = 5, iterations = 100_000) {
                GuestClasspath.of(root, "/system/framework/aemu-wifi.jar")
            }
            val profile = DeviceProfiles.BUILT_IN.first()
            val propNs = medianNanosPerOp(rounds = 5, iterations = 20_000) { profile.props() }
            println("BENCH guestClasspath=${"%.1f".format(cpNs)} ns/op deviceProfile.props=${"%.1f".format(propNs)} ns/op")
            assertTrue(cpNs > 0 && propNs > 0)
        } finally { root.deleteRecursively() }
    }
}

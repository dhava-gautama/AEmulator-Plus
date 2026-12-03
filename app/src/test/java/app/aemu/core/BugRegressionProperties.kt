/* Personal patch, 2026-12-03: property tests for the invariants behind fixes made in this fork.
 * GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.StringReader
import java.util.Properties

class BugRegressionProperties {
    // ---- Wi-Fi identity (fixes: SSID truncation, invalid passphrase, unstable/global BSSID) -------------------------

    @Test fun ssidIsAlwaysAtMost32Utf8BytesAndNeverSplitsACharacter() {
        Prop.forAll("cleanSsid", 2_000, gen = { r -> Prop.text(r) }) { raw ->
            val out = WifiEmu.cleanSsid(raw)
            assertTrue("SSID exceeds 32 bytes: $out", out.toByteArray(Charsets.UTF_8).size <= WifiEmu.SSID_MAX_BYTES)
            assertTrue("control character survived: $out", out.none { it == '\u0000' || it == '\n' || it == '\r' || it.code < 0x20 })
            assertEquals("cleanSsid must be idempotent", out, WifiEmu.cleanSsid(out))
        }
    }

    @Test fun passwordValidityIsExactlyTheWpa2Boundary() {
        Prop.forAll("passwordValid", 2_000, gen = { r -> Prop.ascii(r, 80) }) { p ->
            assertEquals(p.isEmpty() || p.length in 8..63, WifiEmu.passwordValid(p))
            if (p.isNotEmpty() && !WifiEmu.passwordValid(p)) {
                assertFalse("invalid passphrase must never count as secured",
                    WifiEmu.secured(VmSettings(wifi = true, wifiPassword = p)))
            }
        }
    }

    @Test fun bssidIsLocalUnicastAndStable() {
        Prop.forAll("bssid", 2_000, gen = { r -> Prop.text(r) }) { ssid ->
            val b = WifiEmu.bssid(ssid)
            assertTrue("BSSID format: $b", Regex("[0-9a-f]{2}(:[0-9a-f]{2}){5}").matches(b))
            val first = b.substring(0, 2).toInt(16)
            assertTrue("BSSID must be unicast: $b", first and 1 == 0)
            assertTrue("BSSID must be locally administered: $b", first and 2 == 2)
            assertEquals("BSSID must be stable", b, WifiEmu.bssid(ssid))
        }
    }

    @Test fun guestPropertiesRoundTripAndMatchSecuredFlag() {
        Prop.forAll("wifi properties", 500, gen = { r ->
            VmSettings(wifi = true, wifiSsid = Prop.text(r, 40), wifiPassword = Prop.ascii(r, 70))
        }) { s ->
            val p = Properties().apply {
                load(StringReader(String(WifiEmu.encode(WifiEmu.properties(s)), Charsets.ISO_8859_1)))
            }
            val expectedSsid = WifiEmu.cleanSsid(s.wifiSsid).ifEmpty { WifiEmu.DEFAULT_SSID }
            assertEquals(expectedSsid, p.getProperty("ssid"))
            assertEquals(WifiEmu.secured(s).toString(), p.getProperty("secured"))
            assertEquals(if (WifiEmu.secured(s)) s.wifiPassword else "", p.getProperty("psk"))
        }
    }

    // ---- APEX class path (fixes: Android 17 Wi-Fi/NetworkAgent classes not on bootclasspath) ----------------------

    @Test fun guestClasspathKeepsBaseFirstAndOnlyAddsJarsThatExist() {
        val wifi = GuestClasspath.WIFI_JAR
        val conn = GuestClasspath.CONNECTIVITY_JAR
        Prop.exhaustive("classpath presence", (0..3).map { it }) { mask ->
            val root = File.createTempFile("cp-prop", "").apply { delete(); mkdirs() }
            try {
                if (mask and 1 != 0) File(root, wifi).apply { parentFile?.mkdirs(); writeText("x") }
                if (mask and 2 != 0) File(root, conn).apply { parentFile?.mkdirs(); writeText("x") }
                val cp = GuestClasspath.of(root, "/system/framework/aemu-wifi.jar")
                val entries = cp.split(':')
                assertEquals("/system/framework/aemu-wifi.jar", entries.first())
                assertEquals(entries.distinct(), entries)
                if (mask and 1 != 0) assertTrue(cp.contains("/$wifi"))
                else assertFalse(cp.contains("/$wifi"))
                if (mask and 2 != 0) assertTrue(cp.contains("/$conn"))
                else assertFalse(cp.contains("/$conn"))
                if (mask == 3) assertTrue(cp.indexOf("/$wifi") < cp.indexOf("/$conn"))
            } finally { root.deleteRecursively() }
        }
    }

    // ---- network policy (fixes: no internet when Wi-Fi toggle is stuck off) ---------------------------------------

    @Test fun ethernetFallbackIsExhaustivelyTheOldChoiceBelow17AndAlwaysOn17() {
        Prop.exhaustive("network policy", (1..40).flatMap { api -> listOf(false to api, true to api) }) { (wifiOn, api) ->
            val expected = !wifiOn || api >= 37
            assertEquals("wifiOn=$wifiOn api=$api", expected, NetworkPolicy.ethernetFallback(wifiOn, api))
        }
    }

    // ---- ADB (fixes: dynamic port range / mDNS) -------------------------------------------------------------------

    @Test fun adbPortsAreTheFifteenOddPortsInOrder() {
        assertEquals(16, AdbServer.PORTS.size)
        assertEquals((5555..5585 step 2).toList(), AdbServer.PORTS)
        AdbServer.PORTS.zipWithNext().forEach { (a, b) -> assertEquals(2, b - a) }
    }

    // ---- device profiles (fixes: incoherent Build.*, bad ranges, unsafe properties) --------------------------------

    @Test fun everyBuiltInProfileIsCoherentAndGated() {
        val forbidden = setOf("ro.build.version.sdk", "ro.build.version.release", "ro.product.cpu.abilist",
            "ro.product.cpu.abilist64", "ro.product.cpu.abilist32", "ro.zygote", "ro.hardware", "ro.debuggable",
            "ro.secure", "persist.sys.usb.config", "init.svc.zygote")
        Prop.exhaustive("built-in profiles", DeviceProfiles.BUILT_IN) { p ->
            assertTrue("non-empty API range", !p.apis.isEmpty())
            assertTrue("API range inside 21..37", p.apis.first >= 21 && p.apis.last <= 37)
            assertEquals("${p.brand}/${p.product}/${p.device}:${p.release}/${p.buildId}/${p.incremental}:${p.type}/${p.tags}", p.fingerprint)
            val props = p.props()
            assertTrue("fingerprint coherent", props["ro.build.fingerprint"] == p.fingerprint)
            assertTrue("no boot-critical keys", forbidden.none { props.containsKey(it) })
            assertTrue("no empty identity value", props.values.none { it.isBlank() })
            val parsed = DeviceProfile.fromJson(p.toJson().toString())
            assertNotNull("profile JSON must parse: ${p.id}", parsed)
            assertEquals(p.id, parsed!!.id)
            assertEquals(p.fingerprint, parsed.fingerprint)
            assertEquals(p.apis, parsed.apis)
        }
    }

    @Test fun profileSelectionIsExactlyTheApiRangeAndWarningMatchesIt() {
        Prop.exhaustive("api selection", 1..40) { api ->
            val offered = DeviceProfiles.forApi(api)
            assertEquals(DeviceProfiles.BUILT_IN.filter { api in it.apis }, offered)
            for (p in DeviceProfiles.BUILT_IN) {
                val image = image(api, p.release)
                val warning = DeviceProfiles.warning(p, image)
                assertEquals("api=$api profile=${p.id}", api !in p.apis, warning?.contains("profile is for API") == true)
            }
        }
    }

    @Test fun settingsJsonPreservesWifiIdentityAndProfileSelection() {
        Prop.forAll("settings json", 500, gen = { r ->
            VmSettings(
                wifi = true,
                wifiSsid = WifiEmu.cleanSsid(Prop.text(r, 40)).ifBlank { "Home" },
                wifiPassword = WifiEmu.cleanPassword(Prop.ascii(r, 80)),
                deviceProfile = DeviceProfiles.BUILT_IN[r.nextInt(DeviceProfiles.BUILT_IN.size)].id,
            )
        }) { s ->
            val back = VmSettings.fromJson(s.toJson())
            assertEquals(s.wifi, back.wifi)
            assertEquals(s.wifiSsid, back.wifiSsid)
            assertEquals(s.wifiPassword, back.wifiPassword)
            assertEquals(s.deviceProfile, back.deviceProfile)
        }
    }

    @Test fun aconfigdSocketServicesAreStartedByThePlan() {
        val root = File.createTempFile("aconfig-prop", "").apply { delete(); mkdirs() }
        try {
            File(root, "system/bin").mkdirs()
            File(root, "system/bin/aconfigd-system").writeText("")
            val rc = File(root, "system/etc/init/aconfigd.rc").apply {
                parentFile?.mkdirs()
                writeText("""
                    service system_aconfigd_socket_service /system/bin/aconfigd-system start-socket
                        class core
                        user system
                        group system
                        oneshot
                        disabled
                        socket aconfigd_system stream 666 system system
                """.trimIndent())
            }
            val parsed = InitPlan.parse(listOf(rc))
            val planned = InitPlan.plan(parsed, 37, root)
            assertTrue("aconfigd socket service must be in the plan", planned.any { it.name == "system_aconfigd_socket_service" })
        } finally { root.deleteRecursively() }
    }

    // ---- child zygote (fixes: ctl.start zygote_next: no such service) ---------------------------------------------

    @Test fun adbNetChoiceSurvivesSettingsJson() {
        Prop.exhaustive("adbNet", listOf(false, true)) { v ->
            val back = VmSettings.fromJson(VmSettings(adbNet = v).toJson())
            assertEquals(v, back.adbNet)
        }
    }

    @Test fun childZygoteUsesTheSocketDeclaredByItsRc() {
        val root = File.createTempFile("zygote-rc", "").apply { delete(); mkdirs() }
        try {
            File(root, "system/bin").mkdirs()
            File(root, "system/bin/zygote_next").writeText("")
            File(root, "system/etc/init/zygote_next64.rc").apply {
                parentFile?.mkdirs()
                writeText("""
                    service zygote_next /system/bin/zygote_next --name zygote_next
                        class core
                        user root
                        group root
                        socket zygote_next seqpacket 660 root system
                        disabled
                """.trimIndent())
            }
            val svc = InitPlan.childZygote("zygote_next", root)
            assertNotNull(svc)
            assertEquals(mapOf("zygote_next" to "660,seqpacket"), svc!!.sockets)
        } finally { root.deleteRecursively() }
    }

    @Test fun childZygoteIsOfferedOnlyForAZygoteServiceWithARealBinary() {
        val root = File.createTempFile("zygote-prop", "").apply { delete(); mkdirs() }
        try {
            assertNull(InitPlan.childZygote("zygote_next", root))
            File(root, "system/bin").mkdirs()
            File(root, "system/bin/zygote_next").writeText("")
            val svc = InitPlan.childZygote("zygote_next", root)
            assertNotNull(svc)
            assertEquals("zygote_next", svc!!.name)
            assertEquals(listOf("/system/bin/zygote_next"), svc.argv)
            assertTrue(svc.onDemand)
            assertNull(InitPlan.childZygote("not_a_zygote", root))
        } finally { root.deleteRecursively() }
    }

    private fun image(api: Int, release: String) = GuestImage(
        id = "prop", name = "prop", release = release, api = api, brand = "b", model = "m", skin = "s",
        engine = Engine.N64, abi = "arm64-v8a", arch = GuestArch.ARM, bootclasspath = "", exports = emptyMap(),
        dirs = emptyList(), services = emptyList(), sdcardPath = "/sdcard", settings = VmSettings(), createdAt = 0,
    )
}

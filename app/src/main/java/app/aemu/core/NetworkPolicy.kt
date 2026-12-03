/* Personal patch, 2026-12-03: pure network-selection policy, extracted so it can be property-tested.
 * GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

/**
 * Which network agents a boot should start. On Android 17 the framework's WifiService can take the wifi binder,
 * fail to create wlan0 and leave the Wi-Fi network unusable; the Ethernet placeholder is then the stable default.
 * Below 17 the two are mutually exclusive, as before.
 */
object NetworkPolicy {
    fun ethernetFallback(wifiOn: Boolean, api: Int): Boolean = !wifiOn || api >= 37
}

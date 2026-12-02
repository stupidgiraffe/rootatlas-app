package com.vythera.modex

import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.core.util.epochMillis
import com.vythera.modex.core.util.long
import com.vythera.modex.core.util.obj
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.source.parseModuleProp
import com.vythera.modex.data.source.versionOrdinal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests aimed at the failures that produce a plausible *wrong* answer rather
 * than an obvious crash — a version that sorts backwards, an update that never
 * fires, a module silently dropped from the catalog.
 */
class ScraperTest {

    @Test
    fun `module prop keeps values containing equals signs`() {
        // Real file from the Alt Repo: updateJson carries a URL, and splitting
        // on every '=' rather than the first would truncate it.
        val props = parseModuleProp(
            """
            id=AdGuardDNS4Magisk
            name=AdGuardDNS4Magisk
            version=v2.7f
            versionCode=27
            description=Using the "AdGuard DNS" system-lessly!
            updateJson=https://example.com/update.json?ref=main&v=2
            """.trimIndent(),
        )

        assertEquals("AdGuardDNS4Magisk", props["id"])
        assertEquals("v2.7f", props["version"])
        assertEquals("27", props["versionCode"])
        assertEquals("https://example.com/update.json?ref=main&v=2", props["updateJson"])
    }

    @Test
    fun `module prop tolerates CRLF comments and blank lines`() {
        val props = parseModuleProp("# a comment\r\n\r\nid=demo\r\nname=Demo\r\n")
        assertEquals(2, props.size)
        assertEquals("demo", props["id"])
        assertEquals("Demo", props["name"])
    }

    @Test
    fun `versionCode parses whether quoted or numeric`() {
        // The Magisk update protocol documents an int; plenty of modules ship
        // a string. Reading it strictly would lose real updates.
        val quoted = LenientJson.parseToJsonElement("""{"versionCode":"27"}""").obj()
        val numeric = LenientJson.parseToJsonElement("""{"versionCode":1500}""").obj()
        val floaty = LenientJson.parseToJsonElement("""{"versionCode":27.0}""").obj()

        assertEquals(27L, quoted.long("versionCode"))
        assertEquals(1500L, numeric.long("versionCode"))
        assertEquals(27L, floaty.long("versionCode"))
        assertNull(LenientJson.parseToJsonElement("""{}""").obj().long("versionCode"))
    }

    @Test
    fun `timestamps normalise seconds and millis to the same scale`() {
        // MMRL publishes float seconds, the Alt Repo publishes millis. Treating
        // one as the other puts modules in 1970 or in the year 58000.
        val seconds = LenientJson.parseToJsonElement("""{"t":1786633618.0}""").obj()
        val millis = LenientJson.parseToJsonElement("""{"t":1702463603000}""").obj()

        assertEquals(1786633618000L, seconds.epochMillis("t"))
        assertEquals(1702463603000L, millis.epochMillis("t"))
        assertEquals(0L, LenientJson.parseToJsonElement("""{}""").obj().epochMillis("t"))
    }

    @Test
    fun `version ordinal orders messy real-world version strings`() {
        assertTrue(versionOrdinal("v2.7f") > versionOrdinal("v2.6f"))
        assertTrue(versionOrdinal("1.10.0") > versionOrdinal("1.9.0"))
        assertTrue(versionOrdinal("v1.5.0") > versionOrdinal("v1.4.0"))
        assertEquals(0L, versionOrdinal("nightly"))
    }

    @Test
    fun `kind inference prefers the more specific family`() {
        // A Zygisk module's blurb almost always mentions Magisk too, because
        // that is what it installs through. Specific must win.
        assertEquals(
            ModuleKind.ZYGISK,
            ModuleKind.infer("Shamiko", "A Zygisk module for Magisk 24+"),
        )
        assertEquals(
            ModuleKind.LSPOSED,
            ModuleKind.infer("GravityBox", "An Xposed module, needs LSPosed"),
        )
        assertEquals(ModuleKind.MAGISK, ModuleKind.infer("AdAway", "Systemless hosts"))
    }
}

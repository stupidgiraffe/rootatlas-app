package com.vythera.modex

import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.looksLikeCoordinate
import com.vythera.modex.data.model.readableId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The id-to-title fallback, which runs for every catalogue entry that ships no
 * display name — a large minority of them.
 */
class ReadableIdTest {

    @Test
    fun `reverse dns keeps only the meaningful segment`() {
        assertEquals("Privacykit", readableId("com.sal.privacykit"))
        assertEquals("Fanqiehook", readableId("dev.operit.fanqiehook"))
        assertEquals("Xiaoaiplug", readableId("io.mo.xiaoaiplug"))
    }

    @Test
    fun `a short final segment keeps its qualifier`() {
        // "hook" alone names nothing.
        assertEquals("Statusbarmod Hook", readableId("com.statusbarmod.hook"))
        assertEquals("Battery Mod", readableId("com.example.battery.mod"))
    }

    @Test
    fun `owner slash repo uses the repo half`() {
        assertEquals("Shamiko", readableId("LSPosed/Shamiko"))
        assertEquals("Zygisk Next", readableId("Dr-TSNG/ZygiskNext"))
    }

    @Test
    fun `camel case and separators become words`() {
        assertEquals("Ad Guard DNS4 Magisk", readableId("adGuardDNS4Magisk"))
        assertEquals("Play Integrity Fix", readableId("play_integrity_fix"))
        assertEquals("Systemless Hosts", readableId("systemless-hosts"))
    }

    /** Version and architecture suffixes must survive as one word. */
    @Test
    fun `digits stay attached to the word they qualify`() {
        assertEquals("Json V2", readableId("json-v2"))
        assertEquals("Zygisk X86", readableId("zygisk_x86"))
    }

    @Test
    fun `acronyms are not title cased into nonsense`() {
        assertEquals("MMRL", readableId("MMRL"))
    }

    @Test
    fun `degenerate input is returned rather than lost`() {
        assertEquals("", readableId(""))
        assertEquals("...", readableId("..."))
    }

    /**
     * The case that actually filled the catalogue with noise: the name is
     * present, and is the package again.
     */
    @Test
    fun `a published name that is really an address is recognised`() {
        assertTrue(looksLikeCoordinate("dev.operit.fanqiehook"))
        assertTrue(looksLikeCoordinate("com.statusbarmod.hook"))
        assertTrue(looksLikeCoordinate("LSPosed/Shamiko"))
    }

    @Test
    fun `real names are left alone`() {
        assertFalse(looksLikeCoordinate("json v2"))
        assertFalse(looksLikeCoordinate("Zygisk Next"))
        assertFalse(looksLikeCoordinate("MMRL"))
        assertFalse(looksLikeCoordinate("AdGuardDNS4Magisk"))
        // One dot is a plausible product name, not an address.
        assertFalse(looksLikeCoordinate("app.lawnchair"))
    }

    @Test
    fun `displayName prefers a real name and rewrites an address`() {
        assertEquals("Shamiko", module(name = "Shamiko", id = "LSPosed/Shamiko").displayName)
        assertEquals(
            "Fanqiehook",
            module(name = "dev.operit.fanqiehook", id = "dev.operit.fanqiehook").displayName,
        )
        assertEquals("Privacykit", module(name = "", id = "com.sal.privacykit").displayName)
    }

    private fun module(name: String, id: String) = Module(
        uid = "test:$id",
        moduleId = id,
        name = name,
        sourceId = "test",
    )
}

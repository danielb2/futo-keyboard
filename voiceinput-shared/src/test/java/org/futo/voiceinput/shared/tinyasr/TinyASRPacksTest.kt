package org.futo.voiceinput.shared.tinyasr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class TinyASRPacksTest {
    @Test
    fun catalogContainsAllPacksWithUniqueChecksums() {
        assertEquals(38, TINYASR_PACKS.size)
        assertEquals(TINYASR_PACKS.size, TINYASR_PACKS.map { it.fileName }.toSet().size)
        assertTrue(TINYASR_PACKS.all { it.checksum.length == 64 })
    }

    @Test
    fun selectsPackForRecognitionLanguage() {
        val selection = tinyASRSelectionForLocale(Locale.forLanguageTag("ru"))
        assertEquals("en-ru-uk", selection?.pack?.fileName)
        assertEquals("ru", selection?.language)
    }

    @Test
    fun defaultsEnglishAndKhmerToSharedPack() {
        val english = tinyASRSelectionForLocale(Locale.US)
        assertEquals("en-km", english?.pack?.fileName)
        assertEquals("en-km", tinyASRSelectionForLanguage("en")?.pack?.fileName)
        assertEquals("en-km", tinyASRSelectionForLocale(Locale.forLanguageTag("km"))?.pack?.fileName)
        listOf("es", "it", "pt").forEach { language ->
            assertEquals(
                "en-es-it-pt",
                tinyASRSelectionForLocale(Locale.forLanguageTag(language))?.pack?.fileName
            )
        }
    }

    @Test
    fun prefersDedicatedPackOverMultilingualPack() {
        assertEquals("bn", tinyASRSelectionForLocale(Locale.forLanguageTag("bn"))?.pack?.fileName)
    }

    @Test
    fun selectsScriptAndNorwegianVariants() {
        assertEquals("zh-Hant", tinyASRSelectionForLocale(Locale.forLanguageTag("zh-Hant"))?.language)
        assertEquals("uz-Cyrl", tinyASRSelectionForLocale(Locale.forLanguageTag("uz-Cyrl"))?.language)
        assertEquals("no-Nynorsk", tinyASRSelectionForLocale(Locale.forLanguageTag("nn"))?.language)
    }

    @Test
    fun selectsSavedLanguageCode() {
        assertEquals("en-ru-uk", tinyASRSelectionForLanguage("ru")?.pack?.fileName)
        assertEquals("zh-Hant", tinyASRSelectionForLanguage("zh-Hant")?.language)
    }

    @Test
    fun acceptsTarGzAliases() {
        assertEquals("en-ru-uk.tzf.gz", tinyASRRemoteFileForName("en-ru-uk.tar.gz")?.fileName)
        assertEquals("en-ru-uk.tzf.gz", tinyASRRemoteFileForName("en-ru-uk.tgz")?.fileName)
    }

    @Test
    fun auxiliaryRuntimeFilesAreNotImportable() {
        assertNull(tinyASRRemoteFileForName("silero_vad.onnx.gz"))
        assertNull(tinyASRRemoteFileForName("tinylid.bin.gz"))
    }

    @Test
    fun returnsNullForUnsupportedLanguage() {
        assertNull(tinyASRSelectionForLocale(Locale.forLanguageTag("xx")))
    }
}

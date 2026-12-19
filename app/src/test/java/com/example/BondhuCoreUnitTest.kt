package com.example

import com.example.core.SafetyUtils
import com.example.data.BondhuAiModels
import com.example.data.MediaProcessor
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BondhuCoreUnitTest {
    @Test
    fun highStakesTopicDetection_englishAndBengali() {
        assertTrue(SafetyUtils.isHighStakesTopic("What medicine should I take for fever?"))
        assertTrue(SafetyUtils.isHighStakesTopic("আমার ডাক্তার দেখানো উচিত কিনা বলো"))
        assertTrue(SafetyUtils.isHighStakesTopic("Need legal advice on a court lawsuit"))
        assertTrue(SafetyUtils.isHighStakesTopic("শেয়ার বাজারে বিনিয়োগ সম্পর্কে পরামর্শ দাও"))
        assertFalse(SafetyUtils.isHighStakesTopic("Tell me a fun fact about Sundarbans."))
        assertFalse(SafetyUtils.isHighStakesTopic("বাংলাদেশের জাতীয় ফুল কী?"))
    }

    @Test
    fun formatBytes_formatsReadableSizes() {
        assertEquals("512 B", MediaProcessor.formatBytes(512))
        assertEquals("2.0 KB", MediaProcessor.formatBytes(2048))
        assertEquals("1.50 MB", MediaProcessor.formatBytes((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun extractPdfText_readsBasicStreamOperators() {
        val samplePdf = """
            %PDF-1.4
            1 0 obj << /Length 44 >>
            stream
            BT /F1 12 Tf (Hello Bondhu AI) Tj ET
            endstream
            endobj
        """.trimIndent().toByteArray(Charsets.ISO_8859_1)

        val extracted = MediaProcessor.extractPdfText(samplePdf)
        assertTrue("Expected extracted PDF text to contain 'Hello Bondhu AI' but got: $extracted", extracted.contains("Hello Bondhu AI"))
    }

    @Test
    fun themeMode_parsesAndFallsBackSafely() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromId("dark"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromId("light"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId("system"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromId("unknown_future_mode"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromId(null))
    }

    @Test
    fun aiModels_useSupportedGeminiVersions() {
        assertEquals("gemini-4-hydrogen", BondhuAiModels.PRIMARY_MODEL)
        assertEquals("gemini-3.5-flash-lite", BondhuAiModels.FALLBACK_MODEL)
        assertFalse(BondhuAiModels.PRIMARY_MODEL.contains("1.5"))
        assertFalse(BondhuAiModels.PRIMARY_MODEL.contains("2.0"))
        assertFalse(BondhuAiModels.PRIMARY_MODEL.contains("2.5"))
    }

    @Test
    fun friendlyAiError_mapsCommonFailuresBilingually() {
        val appCheckErr = Exception("App Check token invalid (403)")
        assertTrue(SafetyUtils.friendlyAiError(appCheckErr, isBengali = false).contains("App Check"))
        assertTrue(SafetyUtils.friendlyAiError(appCheckErr, isBengali = true).contains("App Check"))

        val quotaErr = Exception("Quota exceeded 429")
        assertTrue(SafetyUtils.friendlyAiError(quotaErr, isBengali = false).contains("429"))
        assertTrue(SafetyUtils.friendlyAiError(quotaErr, isBengali = true).contains("সীমা"))
    }
}

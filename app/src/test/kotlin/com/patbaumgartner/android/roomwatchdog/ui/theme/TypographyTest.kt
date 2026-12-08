package com.patbaumgartner.android.roomwatchdog.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the full Manrope scale. Any slot left at Material's default would
 * silently render in the platform font, which is the inconsistency this
 * complete scale fixes.
 */
class TypographyTest {

    private val allStyles: List<Pair<String, TextStyle>> = with(WatchdogTypography) {
        listOf(
            "displayLarge" to displayLarge,
            "displayMedium" to displayMedium,
            "displaySmall" to displaySmall,
            "headlineLarge" to headlineLarge,
            "headlineMedium" to headlineMedium,
            "headlineSmall" to headlineSmall,
            "titleLarge" to titleLarge,
            "titleMedium" to titleMedium,
            "titleSmall" to titleSmall,
            "bodyLarge" to bodyLarge,
            "bodyMedium" to bodyMedium,
            "bodySmall" to bodySmall,
            "labelLarge" to labelLarge,
            "labelMedium" to labelMedium,
            "labelSmall" to labelSmall,
        )
    }

    @Test
    fun `every type slot uses the bundled Manrope family`() {
        for ((slot, style) in allStyles) {
            assertEquals("$slot is not Manrope", WatchdogFontFamily, style.fontFamily)
        }
        assertEquals("Material 3 exposes fifteen type slots", 15, allStyles.size)
    }

    @Test
    fun `every type slot declares a readable size and line height`() {
        for ((slot, style) in allStyles) {
            assertTrue("$slot has no size", style.fontSize.isSpecified && style.fontSize.value > 0f)
            if (style.lineHeight.isSpecified) {
                assertTrue("$slot line height is smaller than its size", style.lineHeight.value >= style.fontSize.value)
            }
        }
    }

    @Test
    fun `body and label slots stay in their intended size bands`() {
        val body = with(WatchdogTypography) { listOf(bodyLarge, bodyMedium, bodySmall) }
        val labels = with(WatchdogTypography) { listOf(labelLarge, labelMedium, labelSmall) }
        assertTrue("bodyLarge must lead bodyMedium", body[0].fontSize.value > body[1].fontSize.value)
        assertTrue("bodyMedium must lead bodySmall", body[1].fontSize.value > body[2].fontSize.value)
        assertTrue("labelLarge must lead labelMedium", labels[0].fontSize.value > labels[1].fontSize.value)
        assertTrue("labelMedium must lead labelSmall", labels[1].fontSize.value > labels[2].fontSize.value)
    }

    private val TextUnit.isSpecified: Boolean
        get() = this != TextUnit.Unspecified
}

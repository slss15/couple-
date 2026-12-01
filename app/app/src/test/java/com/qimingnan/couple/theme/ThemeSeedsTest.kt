package com.qimingnan.couple.theme

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 7 个种子色的强调色对比度校验。
 *
 * Palette.kt 的注释一直写着「见 ThemeSettingsTest 全种子对比度校验」，但仓库里从来没有这个文件，
 * 于是 6 个非默认种子（以及 linepuppy 的自定义强调色）一直没人校验过。这里补上。
 *
 * 只校验随种子变化的 4 组强调色（primary / primaryContainer / secondary / secondaryContainer）；
 * 中性色（background / surface / surfaceVariant …）与种子无关，已由 ThemeTokensTest 覆盖。
 */
class ThemeSeedsTest {

    private fun accentPairs(p: CouplePalette): Map<String, Pair<Long, Long>> = mapOf(
        "onPrimary/primary" to (p.onPrimary to p.primary),
        "onPrimaryContainer/primaryContainer" to (p.onPrimaryContainer to p.primaryContainer),
        "onSecondary/secondary" to (p.onSecondary to p.secondary),
        "onSecondaryContainer/secondaryContainer" to (p.onSecondaryContainer to p.secondaryContainer),
    )

    @Test fun everySeedAccentPassesTextContrast() {
        val failures = mutableListOf<String>()
        for (seed in ThemeSeeds.all) {
            for (dark in listOf(false, true)) {
                val palette = ThemeSeeds.palette(seed.id, dark)
                val mode = if (dark) "dark" else "light"
                accentPairs(palette).forEach { (pair, c) ->
                    val ratio = Contrast.ratio(c.first, c.second)
                    if (ratio < Contrast.MIN_TEXT) {
                        failures += "${seed.id}-$mode $pair = ${"%.2f".format(ratio)}"
                    }
                }
            }
        }
        assertTrue("种子色强调对对比度不足 4.5:1：\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    /**
     * StatusBanner 把语义色改成 14% 淡染底 + 语义色文字（原来是整块实心）。
     * 这组新配色不在原来的校验范围里：文字压在自己 14% 的染色上，对比度会掉。
     * 这里按 WCAG 的合成公式算一遍：底 = 语义色 14% 叠在 surfaceContainer 上。
     */
    @Test fun statusBannerTintKeepsTextContrast() {
        fun over(fg: Long, alpha: Double, bg: Long): Long {
            fun ch(shift: Int): Long {
                val f = ((fg shr shift) and 0xFF).toDouble()
                val b = ((bg shr shift) and 0xFF).toDouble()
                return (f * alpha + b * (1 - alpha)).toInt().toLong().coerceIn(0, 255)
            }
            return (0xFFL shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
        val failures = mutableListOf<String>()
        for (seed in ThemeSeeds.all) {
            for (dark in listOf(false, true)) {
                val p = ThemeSeeds.palette(seed.id, dark)
                val mode = if (dark) "dark" else "light"
                listOf("warning" to (p.warning to p.warning), "error" to (p.error to p.error), "success" to (p.success to p.success))
                    .forEach { (name, c) ->
                        val bg = over(c.second, com.qimingnan.couple.ui.components.BANNER_TINT_ALPHA.toDouble(), p.surfaceContainer)
                        val ratio = Contrast.ratio(c.first, bg)
                        if (ratio < Contrast.MIN_TEXT) failures += "${seed.id}-$mode $name = ${"%.2f".format(ratio)}"
                    }
            }
        }
        assertTrue("StatusBanner 淡染底上的文字对比度不足 4.5:1：\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    /** linepuppy 浅色额外覆盖了中性色（Tender Tangerine & Cream），这几个组合单独盯一下。 */
    @Test fun linepuppyLightNeutralsKeepTextContrast() {
        val p = ThemeSeeds.palette("linepuppy", dark = false)
        val pairs = mapOf(
            "onBackground/background" to (p.onBackground to p.background),
            "onSurface/surfaceContainer" to (p.onSurface to p.surfaceContainer),
            "onSurfaceVariant/surfaceVariant" to (p.onSurfaceVariant to p.surfaceVariant),
            "primary/surface" to (p.primary to p.surface),
        )
        pairs.forEach { (pair, c) ->
            val ratio = Contrast.ratio(c.first, c.second)
            assertTrue("linepuppy-light $pair 对比度 ${"%.2f".format(ratio)} < 4.5", ratio >= Contrast.MIN_TEXT)
        }
    }
}

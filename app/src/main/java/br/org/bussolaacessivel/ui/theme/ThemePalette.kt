package br.org.bussolaacessivel.ui.theme

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Paleta do aplicativo em Kotlin puro (cores ARGB), com cálculo de contraste WCAG 2.1.
 * Mantida fora do Compose para que os contrastes sejam verificados por testes unitários.
 */
object ThemePalette {

    const val WHITE = 0xFFFFFFFFL
    const val BLACK = 0xFF000000L
    const val DEFAULT_ACCENT = 0xFF0B4F8AL

    data class Palette(
        val dark: Boolean,
        val highContrast: Boolean,
        val accentApplied: Boolean,
        val background: Long,
        val onBackground: Long,
        val surface: Long,
        val onSurface: Long,
        val surfaceVariant: Long,
        val onSurfaceVariant: Long,
        val primary: Long,
        val onPrimary: Long,
        val primaryContainer: Long,
        val onPrimaryContainer: Long,
        val outline: Long,
        val error: Long,
        val onError: Long,
        val errorContainer: Long,
        val onErrorContainer: Long
    )

    fun parseHex(hex: String?): Long? {
        val cleaned = hex?.trim()?.removePrefix("#") ?: return null
        if (!Regex("^[0-9a-fA-F]{6}$").matches(cleaned)) return null
        return 0xFF000000L or cleaned.toLong(16)
    }

    /** Retorna a cor normalizada "#RRGGBB" ou null se inválida. */
    fun normalizeHex(hex: String?): String? {
        val argb = parseHex(hex) ?: return null
        return "#%06X".format(argb and 0xFFFFFFL)
    }

    fun relativeLuminance(argb: Long): Double {
        fun channel(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    /** Razão de contraste WCAG entre duas cores (1 a 21). */
    fun contrastRatio(a: Long, b: Long): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = max(la, lb)
        val lo = min(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** Preto ou branco, o que tiver maior contraste sobre o fundo indicado. */
    fun onColorFor(background: Long): Long =
        if (contrastRatio(background, WHITE) >= contrastRatio(background, BLACK)) WHITE else BLACK

    /** Mistura [fraction] da cor [other] na cor [base] (0 = base, 1 = other). */
    fun blend(base: Long, other: Long, fraction: Double): Long {
        fun ch(shift: Int): Int {
            val a = ((base shr shift) and 0xFF).toInt()
            val b = ((other shr shift) and 0xFF).toInt()
            return (a + (b - a) * fraction).roundToInt().coerceIn(0, 255)
        }
        return 0xFF000000L or (ch(16).toLong() shl 16) or (ch(8).toLong() shl 8) or ch(0).toLong()
    }

    /** Valida uma cor de destaque personalizada: formato hexadecimal e contraste suficiente com o texto. */
    fun isValidAccentHex(hex: String): Boolean {
        val color = parseHex(hex) ?: return false
        return contrastRatio(color, onColorFor(color)) >= 4.5
    }

    /**
     * Constrói a paleta final.
     * Em alto contraste, a cor personalizada é ignorada para preservar os limites WCAG AAA.
     */
    fun palette(dark: Boolean, highContrast: Boolean, accentHex: String?): Palette {
        if (highContrast) {
            return if (dark) {
                Palette(
                    dark = true, highContrast = true, accentApplied = false,
                    background = BLACK, onBackground = WHITE,
                    surface = BLACK, onSurface = WHITE,
                    surfaceVariant = 0xFF1C1C1CL, onSurfaceVariant = WHITE,
                    primary = 0xFFFFFF00L, onPrimary = BLACK,
                    primaryContainer = 0xFFFFFF00L, onPrimaryContainer = BLACK,
                    outline = WHITE,
                    error = 0xFFFF8A80L, onError = BLACK,
                    errorContainer = 0xFF5C0000L, onErrorContainer = 0xFFFFDAD6L
                )
            } else {
                Palette(
                    dark = false, highContrast = true, accentApplied = false,
                    background = WHITE, onBackground = BLACK,
                    surface = WHITE, onSurface = BLACK,
                    surfaceVariant = 0xFFFFFF00L, onSurfaceVariant = BLACK,
                    primary = BLACK, onPrimary = WHITE,
                    primaryContainer = 0xFFFFFF00L, onPrimaryContainer = BLACK,
                    outline = BLACK,
                    error = 0xFFA00000L, onError = WHITE,
                    errorContainer = 0xFFFFDAD6L, onErrorContainer = 0xFF410E0BL
                )
            }
        }
        val custom = parseHex(accentHex)?.takeIf { isValidAccentHex(accentHex ?: "") }
        return if (dark) {
            val primary = if (custom != null) blend(custom, WHITE, 0.5) else 0xFF9CCBFFL
            Palette(
                dark = true, highContrast = false, accentApplied = custom != null,
                background = 0xFF101418L, onBackground = 0xFFF2F4F6L,
                surface = 0xFF171E24L, onSurface = 0xFFF2F4F6L,
                surfaceVariant = 0xFF24303AL, onSurfaceVariant = 0xFFE1E8EEL,
                primary = primary, onPrimary = onColorFor(primary),
                primaryContainer = blend(primary, BLACK, 0.72),
                onPrimaryContainer = blend(primary, WHITE, 0.85),
                outline = 0xFFAAB4BEL,
                error = 0xFFF2B8B5L, onError = 0xFF601410L,
                errorContainer = 0xFF93000AL, onErrorContainer = 0xFFFFDAD6L
            )
        } else {
            val primary = custom ?: DEFAULT_ACCENT
            Palette(
                dark = false, highContrast = false, accentApplied = custom != null,
                background = WHITE, onBackground = 0xFF121212L,
                surface = WHITE, onSurface = 0xFF121212L,
                surfaceVariant = 0xFFE9EEF4L, onSurfaceVariant = 0xFF1F2A33L,
                primary = primary, onPrimary = onColorFor(primary),
                primaryContainer = blend(primary, WHITE, 0.84),
                onPrimaryContainer = 0xFF101418L,
                outline = 0xFF55606BL,
                error = 0xFFB3261EL, onError = WHITE,
                errorContainer = 0xFFF9DEDCL, onErrorContainer = 0xFF410E0BL
            )
        }
    }

    /** Conjunto de pares (fundo, texto) cujo contraste deve ser verificado. */
    fun contrastPairs(p: Palette): List<Pair<String, Pair<Long, Long>>> = listOf(
        "onBackground/background" to (p.onBackground to p.background),
        "onSurface/surface" to (p.onSurface to p.surface),
        "onSurfaceVariant/surfaceVariant" to (p.onSurfaceVariant to p.surfaceVariant),
        "onPrimary/primary" to (p.onPrimary to p.primary),
        "onPrimaryContainer/primaryContainer" to (p.onPrimaryContainer to p.primaryContainer),
        "onError/error" to (p.onError to p.error),
        "onErrorContainer/errorContainer" to (p.onErrorContainer to p.errorContainer),
        "outline/background" to (p.outline to p.background)
    )
}

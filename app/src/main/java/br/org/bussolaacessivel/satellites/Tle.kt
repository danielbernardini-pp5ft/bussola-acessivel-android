package br.org.bussolaacessivel.satellites

import kotlin.math.pow

/** Elementos orbitais extraídos de um TLE (unidades SGP4). */
data class TleElements(
    val noradId: Int,
    val epochYear: Int,
    val epochDayOfYear: Double,
    val epochMillis: Long,
    val epochJulianDate: Double,
    val bstar: Double,
    val ndot: Double,
    val nddot: Double,
    val eccentricity: Double,
    val inclinationRad: Double,
    val raanRad: Double,
    val argumentOfPerigeeRad: Double,
    val meanAnomalyRad: Double,
    val meanMotionRadPerMin: Double
)

/**
 * Conjunto de dois elementos (TLE) com o nome do objeto.
 * Linhas preservadas exatamente como recebidas da fonte (CelesTrak).
 */
data class Tle(
    val name: String,
    val noradId: Int,
    val line1: String,
    val line2: String
) {
    /** Instante da época em milissegundos UTC, ou null se inválido. */
    fun epochMillis(): Long? = TleParser.parseElements(this)?.epochMillis

    /** Idade dos elementos em dias em relação a [nowMillis]. */
    fun ageDays(nowMillis: Long): Double? {
        val epoch = epochMillis() ?: return null
        return (nowMillis - epoch) / 86_400_000.0
    }

    val epochYear: Int? get() = TleParser.parseElements(this)?.epochYear
}

/**
 * Parser e validador de TLE no formato NORAD padrão (linhas de 69 colunas).
 * Suporta texto com pares de 3 linhas (nome + linha 1 + linha 2) ou pares de 2 linhas.
 */
object TleParser {

    private const val XP_DOT_P = 1440.0 / (2.0 * Math.PI)

    /** Faz o parse de um bloco de texto TLE (3 linhas por satélite, ou 2). */
    fun parse(text: String): List<Tle> {
        val lines = text.lines().map { it.trimEnd('\r') }.dropLastWhile { it.isBlank() }
        val result = mutableListOf<Tle>()
        var i = 0
        while (i < lines.size) {
            val current = lines[i]
            if (current.isBlank()) { i++; continue }
            if (current.startsWith("1 ") && i + 1 < lines.size && lines[i + 1].startsWith("2 ")) {
                val tle = parseLines(current, lines[i + 1], null)
                if (tle != null) result.add(tle)
                i += 2
            } else if (i + 2 < lines.size && lines[i + 1].startsWith("1 ") && lines[i + 2].startsWith("2 ")) {
                val tle = parseLines(lines[i + 1], lines[i + 2], current)
                if (tle != null) result.add(tle)
                i += 3
            } else {
                i++
            }
        }
        return result
    }

    /** Faz o parse de um único TLE. Retorna null se o formato ou o checksum forem inválidos. */
    fun parseLines(line1Raw: String, line2Raw: String, name: String? = null): Tle? {
        val line1 = line1Raw.trimEnd()
        val line2 = line2Raw.trimEnd()
        if (!isValidLine1(line1) || !isValidLine2(line2)) return null
        if (line1.substring(2, 7) != line2.substring(2, 7)) return null
        val norad = line1.substring(2, 7).trim().toIntOrNull() ?: return null
        val cleanName = name?.trim().orEmpty().ifEmpty { "NORAD $norad" }
        return Tle(cleanName, norad, line1, line2)
    }

    /** Checksum TLE: soma dos dígitos; sinal '-' vale 1; resto 0; resultado módulo 10. */
    fun checksum(line: String): Int {
        var sum = 0
        for (c in line) {
            when {
                c.isDigit() -> sum += c - '0'
                c == '-' -> sum += 1
            }
        }
        return sum % 10
    }

    fun isValidLine1(line: String): Boolean {
        if (line.length != 69) return false
        if (!line.startsWith("1 ")) return false
        if (line[8] != ' ' || line[23] != '.' || line[32] != ' ' || line[34] != '.') return false
        if (line[43] != ' ' || line[52] != ' ' || line[61] != ' ' || line[63] != ' ') return false
        val checkChar = line[68]
        if (!checkChar.isDigit()) return false
        if (!line.regionMatches(0, "1 ", 0, 2)) return false
        // Posição 63 deve ser ' ' conforme formato; posição 62 é o tipo de efeméride (espaço/dígito).
        return checksum(line.substring(0, 68)) == (checkChar - '0')
    }

    fun isValidLine2(line: String): Boolean {
        if (line.length != 69) return false
        if (!line.startsWith("2 ")) return false
        if (line[7] != ' ' || line[11] != '.' || line[16] != ' ' || line[20] != '.') return false
        if (line[25] != ' ' || line[33] != ' ' || line[37] != '.' || line[42] != ' ' || line[46] != '.') return false
        if (line[51] != ' ') return false
        val checkChar = line[68]
        if (!checkChar.isDigit()) return false
        return checksum(line.substring(0, 68)) == (checkChar - '0')
    }

    /** Extrai os elementos orbitais para o propagador. */
    fun parseElements(tle: Tle): TleElements? {
        if (!isValidLine1(tle.line1) || !isValidLine2(tle.line2)) return null
        return try {
            val l1 = tle.line1
            val l2 = tle.line2
            val twoDigitYear = l1.substring(18, 20).trim().toInt()
            val epochDays = l1.substring(20, 32).trim().toDouble()
            val year = if (twoDigitYear < 57) twoDigitYear + 2000 else twoDigitYear + 1900

            val ndotRaw = l1.substring(33, 43).trim().toDouble()
            val nddotSign = l1.substring(44, 45).trim()
            val nddotMantissa = "0." + l1.substring(45, 50).replace(' ', '0')
            val nddotExp = l1.substring(50, 52).trim().toInt()
            val nddotRaw = (nddotSign + nddotMantissa).toDouble() * 10.0.pow(nddotExp)

            val bstarSign = l1.substring(53, 54).trim()
            val bstarMantissa = "0." + l1.substring(54, 59).replace(' ', '0')
            val bstarExp = l1.substring(59, 61).trim().toInt()
            val bstar = (bstarSign + bstarMantissa).toDouble() * 10.0.pow(bstarExp)

            val incloDeg = l2.substring(8, 16).trim().toDouble()
            val nodeoDeg = l2.substring(17, 25).trim().toDouble()
            val ecco = ("0." + l2.substring(26, 33).replace(' ', '0')).toDouble()
            val argpoDeg = l2.substring(34, 42).trim().toDouble()
            val moDeg = l2.substring(43, 51).trim().toDouble()
            val noKozai = l2.substring(52, 63).trim().toDouble() / XP_DOT_P

            val epochJulian = julianDate(year, 1, 0, 0, 0, 0.0) + epochDays
            val epochMillis = (epochJulian - 2440587.5) * 86_400_000.0

            TleElements(
                noradId = tle.noradId,
                epochYear = year,
                epochDayOfYear = epochDays,
                epochMillis = Math.round(epochMillis),
                epochJulianDate = epochJulian,
                bstar = bstar,
                ndot = ndotRaw / (XP_DOT_P * 1440.0),
                nddot = nddotRaw / (XP_DOT_P * 1440.0 * 1440.0),
                eccentricity = ecco,
                inclinationRad = Math.toRadians(incloDeg),
                raanRad = Math.toRadians(nodeoDeg),
                argumentOfPerigeeRad = Math.toRadians(argpoDeg),
                meanAnomalyRad = Math.toRadians(moDeg),
                meanMotionRadPerMin = noKozai
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Data juliana no formato de Vallado (equivalente a jday do código de referência). */
    internal fun julianDate(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Double): Double {
        val jd = (367.0 * year -
            kotlin.math.floor(7.0 * (year + kotlin.math.floor((month + 9) / 12.0)) * 0.25) +
            kotlin.math.floor(275.0 * month / 9.0) +
            day + 1721013.5)
        val fr = (second + minute * 60.0 + hour * 3600.0) / 86400.0
        return jd + fr
    }
}

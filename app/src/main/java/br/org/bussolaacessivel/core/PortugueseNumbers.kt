package br.org.bussolaacessivel.core

import kotlin.math.roundToLong

/**
 * Converte números inteiros (0 a 999) e graus para palavras em português.
 * Usado nos textos acessíveis para que os leitores de tela pronunciem
 * "quarenta e cinco graus" exatamente como nos exemplos da especificação.
 */
object PortugueseNumbers {

    private val units = arrayOf(
        "zero", "um", "dois", "três", "quatro", "cinco", "seis", "sete", "oito", "nove",
        "dez", "onze", "doze", "treze", "catorze", "quinze", "dezesseis", "dezessete", "dezoito", "dezenove"
    )
    private val tens = arrayOf(
        "", "", "vinte", "trinta", "quarenta", "cinquenta", "sessenta", "setenta", "oitenta", "noventa"
    )
    private val hundreds = arrayOf(
        "", "cento", "duzentos", "trezentos", "quatrocentos", "quinhentos",
        "seiscentos", "setecentos", "oitocentos", "novecentos"
    )
    private val digits = arrayOf(
        "zero", "um", "dois", "três", "quatro", "cinco", "seis", "sete", "oito", "nove"
    )

    /** Escreve um inteiro de 0 a 999 em palavras. */
    fun words(value: Int): String {
        require(value in 0..999) { "Valor fora do intervalo 0..999: $value" }
        if (value < 20) return units[value]
        if (value < 100) {
            val ten = value / 10
            val unit = value % 10
            return if (unit == 0) tens[ten] else "${tens[ten]} e ${units[unit]}"
        }
        if (value == 100) return "cem"
        val hundred = value / 100
        val rest = value % 100
        return if (rest == 0) hundreds[hundred] else "${hundreds[hundred]} e ${words(rest)}"
    }

    /** Formata um número com vírgula decimal (ex.: 20 -> "20"; 0.4 -> "0,4"). */
    fun formatNumber(value: Double, decimals: Int): String {
        if (!value.isFinite()) return "0"
        val places = decimals.coerceIn(0, 2)
        val rounded = AngleMath.roundTo(value, places)
        return if (places == 0) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.ROOT, "%.${places}f", rounded).replace('.', ',')
        }
    }

    /** Texto numérico com unidade: "20 graus", "1 grau", "0,4 graus". */
    fun degreeText(value: Double, decimals: Int): String {
        val number = formatNumber(kotlin.math.abs(value), decimals)
        val singular = number == "1" || number == "1,0" || number == "1,00"
        return if (singular) "$number grau" else "$number graus"
    }

    /**
     * Escreve um ângulo em graus com 0 ou 1 casa decimal.
     * Ex.: 0 -> "zero grau"; 45 -> "quarenta e cinco graus"; 45.3 -> "quarenta e cinco vírgula três graus".
     */
    fun degreeWords(degrees: Double, decimals: Int): String {
        if (!degrees.isFinite()) return "valor inválido"
        val places = decimals.coerceIn(0, 1)
        if (places == 0) {
            val value = degrees.roundToLong().toInt().coerceIn(0, 999)
            val unit = if (value == 0 || value == 1) "grau" else "graus"
            return "${words(value)} $unit"
        }
        val tenths = (degrees * 10.0).roundToLong()
        val whole = (tenths / 10).toInt().coerceIn(0, 999)
        val fraction = (tenths % 10).toInt().coerceIn(0, 9)
        val unit = if (whole == 0 && fraction == 0 || (whole == 1 && fraction == 0)) "grau" else "graus"
        return if (fraction == 0) {
            "${words(whole)} $unit"
        } else {
            "${words(whole)} vírgula ${digits[fraction]} $unit"
        }
    }
}

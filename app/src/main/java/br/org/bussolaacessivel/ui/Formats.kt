package br.org.bussolaacessivel.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.round

/** Formatação de números e datas em português do Brasil. */
object Formats {
    private val ptBr: Locale = Locale.forLanguageTag("pt-BR")

    fun km(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val absValue = abs(value)
        return if (absValue >= 1000.0) {
            NumberFormat.getIntegerInstance(ptBr).format(round(value).toLong()) + " km"
        } else {
            String.format(Locale.ROOT, "%.1f", round(value * 10.0) / 10.0).replace('.', ',') + " km"
        }
    }

    fun decimal(value: Double?, decimals: Int = 1): String {
        if (value == null || !value.isFinite()) return "—"
        return String.format(Locale.ROOT, "%.${decimals.coerceIn(0, 3)}f", value).replace('.', ',')
    }

    fun mhz(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        return String.format(Locale.ROOT, "%.4f", value).replace('.', ',').trimEnd('0').trimEnd(',') + " MHz"
    }

    fun offsetMhz(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val sign = if (value >= 0) "+" else "-"
        val text = String.format(Locale.ROOT, "%.4f", abs(value)).replace('.', ',').trimEnd('0').trimEnd(',')
        return "$sign$text MHz"
    }

    fun altitude(value: Double?): String = if (value == null || !value.isFinite()) "—" else "${decimal(value, 0)} m"

    fun meters(value: Double?): String = if (value == null || !value.isFinite()) "—" else "${decimal(value, 1)} m"

    fun dateTimeUtc(millis: Long): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(millis)) + " UTC"
    }

    fun dateUtc(millis: Long): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(millis))
    }

    fun dateTimeLocal(millis: Long): String =
        SimpleDateFormat("dd/MM 'às' HH:mm", ptBr).format(Date(millis))

    fun ageDays(days: Double?): String {
        if (days == null || !days.isFinite()) return "desconhecida"
        val rounded = round(days * 10.0) / 10.0
        val text = String.format(Locale.ROOT, "%.1f", rounded).replace('.', ',')
        return if (rounded == 1.0) "1 dia" else "$text dias"
    }

    fun number(value: Int): String = NumberFormat.getIntegerInstance(ptBr).format(value)
}

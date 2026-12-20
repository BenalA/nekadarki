package com.proyika.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Türkçe biçimlendirme yardımcıları. */
object Format {
    private val tr = Locale.forLanguageTag("tr-TR")
    var zone: ZoneId = ZoneId.systemDefault()

    private val months = listOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
    )
    private val days = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
    private val shortDays = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

    /** ₺1.200 / ₺1.200,50 / −₺50 */
    fun money(k: Kurus): String {
        val sign = if (k < 0) "−" else ""
        val a = abs(k)
        val lira = a / 100
        val kr = a % 100
        val grouped = lira.toString().reversed().chunked(3).joinToString(".").reversed()
        return if (kr == 0L) "$sign₺$grouped" else "$sign₺$grouped,${"%02d".format(kr)}"
    }

    fun signedMoney(k: Kurus): String = if (k > 0) "+${money(k)}" else money(k)

    fun number(v: Double): String {
        val r = Math.round(v * 100.0) / 100.0
        return if (r == Math.floor(r)) r.toLong().toString() else "%.2f".format(tr, r).trimEnd('0').trimEnd(',')
    }

    fun m2(v: Double): String = "${number(v)} m²"

    fun dims(w: Double?, l: Double?): String = if (w == null || l == null) "—" else "${number(w)} × ${number(l)} m"

    fun date(iso: String): String = date(LocalDate.parse(iso))

    fun date(d: LocalDate): String = "${d.dayOfMonth} ${months[d.monthValue - 1]} ${d.year}"

    fun dayTitle(d: LocalDate): String = "${d.dayOfMonth} ${months[d.monthValue - 1]} ${days[d.dayOfWeek.value - 1]}"

    fun shortDay(d: LocalDate): String = shortDays[d.dayOfWeek.value - 1]

    fun monthYear(d: LocalDate): String = "${months[d.monthValue - 1]} ${d.year}"

    fun localDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun dateTime(ms: Long): String {
        val z = Instant.ofEpochMilli(ms).atZone(zone)
        return "${z.dayOfMonth} ${months[z.monthValue - 1].take(3)} ${z.year} ${"%02d:%02d".format(z.hour, z.minute)}"
    }

    fun time(ms: Long): String = DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(ms).atZone(zone))

    fun duration(ms: Long): String {
        val totalMin = ms / 60000
        return "%02d:%02d".format(totalMin / 60, totalMin % 60)
    }

    /** "1.200" veya "1200,50" girdisini kuruşa çevirir. */
    fun parseMoney(text: String): Kurus? {
        val t = text.replace("₺", "").replace(" ", "").trim()
        if (t.isEmpty()) return null
        val normalized = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t.replace(".", "")
        return normalized.toDoubleOrNull()?.let { Math.round(it * 100) }
    }

    fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    fun moneyInput(k: Kurus): String = if (k % 100 == 0L) (k / 100).toString() else "%.2f".format(tr, k / 100.0)
}

package com.proyika.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * Sesle sipariş: konuşma metninden sipariş taslağı çıkarır.
 * Örnek: "Ayşe Hanım, iki halı. Biri ikiye üç, diğeri ikiye iki metre. Cuma sabahı alınacak."
 * Kural tabanlıdır; sonuç her zaman kullanıcıya onaylatılır (kaydetmeden önce kullanıcı onaylar).
 */
object VoiceOrderParser {

    data class Draft(
        val customerName: String? = null,
        val phone: String? = null,
        val carpetCount: Int? = null,
        val carpetSizes: List<Pair<Double, Double>> = emptyList(),
        val sofaModel: String? = null,
        val chairs: Int? = null,
        val date: LocalDate? = null,
        val dayPart: DayPart? = null,
        val district: String? = null,
        val rawText: String = "",
    ) {
        val totalM2: Double get() = Math.round(carpetSizes.sumOf { it.first * it.second } * 100) / 100.0
        val effectiveCarpetCount: Int get() = maxOf(carpetCount ?: 0, carpetSizes.size)
        val isEmpty: Boolean
            get() = customerName == null && phone == null && effectiveCarpetCount == 0 && sofaModel == null && chairs == null && date == null
    }

    enum class DayPart(val label: String, val startMin: Int, val endMin: Int) {
        SABAH("Sabah", 9 * 60, 12 * 60),
        OGLE("Öğle", 12 * 60, 14 * 60),
        OGLEDEN_SONRA("Öğleden sonra", 13 * 60, 17 * 60),
        AKSAM("Akşam", 17 * 60, 20 * 60),
    }

    private val tr = Locale.forLanguageTag("tr-TR")

    private val numberWords = mapOf(
        "bir" to 1.0, "iki" to 2.0, "üç" to 3.0, "dört" to 4.0, "beş" to 5.0, "altı" to 6.0,
        "yedi" to 7.0, "sekiz" to 8.0, "dokuz" to 9.0, "on" to 10.0, "yarım" to 0.5,
    )

    /** Datif ekli sayı biçimleri: ikiye, üçe, dörde, beşe, altıya, yediye, sekize, dokuza, ona, bire. */
    private val dativeWords = mapOf(
        "bire" to 1.0, "ikiye" to 2.0, "üçe" to 3.0, "dörde" to 4.0, "beşe" to 5.0, "altıya" to 6.0,
        "yediye" to 7.0, "sekize" to 8.0, "dokuza" to 9.0, "ona" to 10.0,
    )

    private val weekdays = mapOf(
        "pazartesi" to DayOfWeek.MONDAY, "salı" to DayOfWeek.TUESDAY, "çarşamba" to DayOfWeek.WEDNESDAY,
        "perşembe" to DayOfWeek.THURSDAY, "cuma" to DayOfWeek.FRIDAY, "cumartesi" to DayOfWeek.SATURDAY,
        "pazar" to DayOfWeek.SUNDAY,
    )

    fun parse(text: String, today: LocalDate): Draft {
        val lower = text.lowercase(tr)
        val tokens = lower.split(Regex("[^\\p{L}\\p{N},.'+]+")).map { it.trim(',', '.') }.filter { it.isNotEmpty() }

        return Draft(
            customerName = parseName(text),
            phone = Regex("(\\+?90)?\\s*0?\\s*5\\d{2}[\\s-]?\\d{3}[\\s-]?\\d{2}[\\s-]?\\d{2}").find(text)?.value?.filter { it.isDigit() || it == '+' },
            carpetCount = countBefore(tokens, setOf("halı", "halıyı", "halım", "halımız")),
            carpetSizes = parseSizes(lower, tokens),
            sofaModel = Regex("\\d(\\s*\\+\\s*\\d)+").find(lower)?.value?.replace(" ", "")
                ?: if (tokens.any { it.startsWith("koltuk") }) "3+3+1+1" else null,
            chairs = countBefore(tokens, setOf("sandalye", "sandalyeyi")),
            date = parseDate(tokens, today),
            dayPart = parseDayPart(lower),
            district = null,
            rawText = text,
        )
    }

    private fun parseName(text: String): String? {
        Regex("([A-ZÇĞİÖŞÜ][a-zçğıöşü]+(?:\\s+[A-ZÇĞİÖŞÜ][a-zçğıöşü]+)?)\\s+(Hanım|Bey|hanım|bey)").find(text)?.let {
            return "${it.groupValues[1]} ${it.groupValues[2].replaceFirstChar { c -> c.titlecase(tr) }}"
        }
        Regex("(?i)müşteri(?:\\s+adı)?\\s*:?\\s+([A-ZÇĞİÖŞÜ][a-zçğıöşü]+(?:\\s+[A-ZÇĞİÖŞÜ][a-zçğıöşü]+)?)").find(text)?.let {
            return it.groupValues[1]
        }
        return null
    }

    fun number(token: String): Double? {
        val t = token.trim().trimEnd('\'').replace(',', '.')
        t.toDoubleOrNull()?.let { return it }
        return numberWords[t]
    }

    private fun dativeNumber(token: String): Double? {
        dativeWords[token]?.let { return it }
        // "2'ye", "2ye", "2,5'e", "iki buçuğa" ayrı ele alınır
        val m = Regex("^(\\d+(?:[.,]\\d+)?)'?(?:ye|ya|e|a)$").find(token) ?: return null
        return m.groupValues[1].replace(',', '.').toDoubleOrNull()
    }

    private fun countBefore(tokens: List<String>, nouns: Set<String>): Int? {
        tokens.forEachIndexed { i, t ->
            if (t in nouns && i > 0) number(tokens[i - 1])?.let { if (it >= 1 && it <= 50) return it.toInt() }
        }
        return null
    }

    private fun parseSizes(lower: String, tokens: List<String>): List<Pair<Double, Double>> {
        val result = mutableListOf<Pair<Double, Double>>()
        // 1) Rakamla: 2x3, 2 x 3, 2*3, 2 çarpı 3, 2,5x3
        Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:x|×|\\*|çarpı)\\s*(\\d+(?:[.,]\\d+)?)").findAll(lower).forEach {
            val a = it.groupValues[1].replace(',', '.').toDouble()
            val b = it.groupValues[2].replace(',', '.').toDouble()
            result += a to b
        }
        if (result.isNotEmpty()) return result
        // 2) Sözlü: "ikiye üç", "iki buçuğa üç", "2'ye 3"
        var i = 0
        while (i < tokens.size - 1) {
            var first: Double? = dativeNumber(tokens[i])
            var consumed = 1
            if (first == null && i + 1 < tokens.size && tokens[i + 1] in setOf("buçuğa", "buçuga")) {
                number(tokens[i])?.let { first = it + 0.5; consumed = 2 }
            }
            if (first != null && i + consumed < tokens.size) {
                var second = number(tokens[i + consumed])
                var used = consumed + 1
                if (second != null && i + used < tokens.size && tokens[i + used] == "buçuk") {
                    second += 0.5
                    used++
                }
                if (second != null) {
                    result += first!! to second
                    i += used
                    continue
                }
            }
            i++
        }
        return result
    }

    private fun parseDate(tokens: List<String>, today: LocalDate): LocalDate? {
        if ("bugün" in tokens) return today
        if ("yarın" in tokens || "yarin" in tokens) return today.plusDays(1)
        if ("öbür" in tokens || "öbürgün" in tokens) return today.plusDays(2)
        tokens.forEach { t ->
            val key = weekdays.keys.sortedByDescending { it.length }.firstOrNull { t.startsWith(it) } ?: return@forEach
            // "cumartesi" "cuma" ile de başlar; uzun olan önce denenir.
            val dow = weekdays.getValue(key)
            var d = today
            while (d.dayOfWeek != dow) d = d.plusDays(1)
            return d
        }
        return null
    }

    private fun parseDayPart(lower: String): DayPart? = when {
        "öğleden sonra" in lower -> DayPart.OGLEDEN_SONRA
        "sabah" in lower -> DayPart.SABAH
        "öğle" in lower -> DayPart.OGLE
        "akşam" in lower -> DayPart.AKSAM
        else -> null
    }
}

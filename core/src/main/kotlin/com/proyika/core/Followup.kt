package com.proyika.core

import java.time.Instant
import java.time.LocalDate

/** Teklif takibi: otomatik hatırlatma zamanlaması ve durdurma kuralları. */
object QuoteFollowup {

    enum class StopReason(val label: String) {
        ONAYLANDI("Teklif onaylandı"),
        REDDEDILDI("Teklif reddedildi"),
        SURESI_DOLDU("Geçerlilik süresi doldu"),
        ILETISIM_ISTEMIYOR("Müşteri iletişim istemiyor"),
        LIMIT("En fazla mesaj sayısına ulaşıldı"),
        KAPALI("Teklif takibi kapalı"),
        GONDERILMEDI("Teklif henüz gönderilmedi"),
    }

    sealed interface Next {
        data class At(val at: Long, val index: Int) : Next
        data class Stopped(val reason: StopReason) : Next
    }

    fun expiresAt(quote: Quote): Long? = quote.sentAt?.let { it + quote.validityDays * 86_400_000L }

    fun isExpired(quote: Quote, now: Long): Boolean = expiresAt(quote)?.let { now > it } ?: false

    /** Gönderilecek sonraki hatırlatmanın zamanı (gönderim saatleri penceresine kaydırılmış). */
    fun next(quote: Quote, customer: Customer?, rules: ReminderRules, now: Long): Next {
        if (!rules.enabled) return Next.Stopped(StopReason.KAPALI)
        when (quote.status) {
            QuoteStatus.ONAYLANDI -> return Next.Stopped(StopReason.ONAYLANDI)
            QuoteStatus.REDDEDILDI -> return Next.Stopped(StopReason.REDDEDILDI)
            QuoteStatus.SURESI_DOLDU -> return Next.Stopped(StopReason.SURESI_DOLDU)
            QuoteStatus.TASLAK -> return Next.Stopped(StopReason.GONDERILMEDI)
            QuoteStatus.BEKLIYOR -> Unit
        }
        if (customer?.contactOptOut == true) return Next.Stopped(StopReason.ILETISIM_ISTEMIYOR)
        if (isExpired(quote, now)) return Next.Stopped(StopReason.SURESI_DOLDU)
        val sent = quote.sentAt ?: return Next.Stopped(StopReason.GONDERILMEDI)
        val count = quote.remindersSent.size
        if (count >= rules.maxMessages) return Next.Stopped(StopReason.LIMIT)
        val afterHours = if (count == 0) rules.firstAfterHours else rules.secondAfterHours
        val raw = sent + afterHours * 3_600_000L
        val at = shiftIntoWindow(raw, rules)
        val exp = expiresAt(quote)
        if (exp != null && at > exp) return Next.Stopped(StopReason.SURESI_DOLDU)
        return Next.At(at, count + 1)
    }

    fun isDue(quote: Quote, customer: Customer?, rules: ReminderRules, now: Long): Boolean =
        (next(quote, customer, rules, now) as? Next.At)?.let { it.at <= now } ?: false

    /** 09:00–18:00 dışındaki zamanları bir sonraki uygun gönderim saatine kaydırır. */
    fun shiftIntoWindow(ms: Long, rules: ReminderRules): Long {
        val z = Instant.ofEpochMilli(ms).atZone(Format.zone)
        val minute = z.hour * 60 + z.minute
        val dayStart = z.toLocalDate().atStartOfDay(Format.zone)
        return when {
            minute < rules.windowStartMin -> dayStart.plusMinutes(rules.windowStartMin.toLong()).toInstant().toEpochMilli()
            minute >= rules.windowEndMin -> dayStart.plusDays(1).plusMinutes(rules.windowStartMin.toLong()).toInstant().toEpochMilli()
            else -> ms
        }
    }

    fun message(rules: ReminderRules, customer: Customer?): String =
        rules.messageTemplate.replace("{ad}", customer?.let { politeName(it.name) } ?: "")

    /** "Ayşe Yılmaz" -> "Ayşe Hanım" (basit, isim bazlı cinsiyet tahmini yapmaz; yalnız ilk ad). */
    fun politeName(fullName: String): String = fullName.split(" ").firstOrNull().orEmpty()
}

/** Vefa kulübü ve bakım cüzdanı. */
object Loyalty {

    /** Tamamlanan ve ödenen her sipariş bir damga kazandırır; iptal ve ücretsiz tekrar işlemler sayılmaz. */
    fun stampOrders(data: AppData, customerId: String): List<Order> = data.orders.filter {
        it.customerId == customerId && it.status == OrderStatus.TESLIM_EDILDI && !it.isFreeRework &&
            Ledger.isPaid(data, it)
    }

    data class Card(val stamps: Int, val target: Int, val earnedRewards: Int, val issuedRewards: Int) {
        val inCurrentCard: Int get() = stamps % target
        val remainingForNext: Int get() = target - inCurrentCard
        val rewardsToIssue: Int get() = (earnedRewards - issuedRewards).coerceAtLeast(0)
    }

    fun card(data: AppData, customerId: String): Card {
        val s = data.settings.loyalty
        val stamps = stampOrders(data, customerId).size
        return Card(stamps, s.stampsForReward, stamps / s.stampsForReward, data.coupons.count { it.customerId == customerId })
    }

    fun isMember(data: AppData, customerId: String): Boolean = stampOrders(data, customerId).isNotEmpty()

    /** Eski müşteri indirimi: yüzde, üst sınırlı. */
    fun returningDiscount(settings: LoyaltySettings, subtotal: Kurus): Kurus =
        minOf(subtotal * settings.returningDiscountPercent / 100, settings.returningDiscountMax)

    fun couponValid(c: Coupon, now: Long): Boolean = c.usedOrderId == null && now <= c.issuedAt + c.validDays * 86_400_000L

    fun couponApplicable(c: Coupon, orderSubtotal: Kurus, now: Long): Boolean = couponValid(c, now) && orderSubtotal >= c.minOrder

    fun giftExpiresAt(g: GiftService): Long = g.purchasedAt + g.validDays * 86_400_000L

    fun activePackages(data: AppData, customerId: String, today: LocalDate): List<CarePackage> = data.carePackages.filter {
        it.customerId == customerId && !today.isBefore(LocalDate.parse(it.startDate)) && !today.isAfter(LocalDate.parse(it.endDate))
    }

    /**
     * Haklar tamamlanan hizmetten sonra düşer: sipariş teslim edildiğinde pakette uygun hak varsa kullanılır.
     * Dönen değer: güncellenmiş paket (değişiklik yoksa aynı paket).
     */
    fun consume(pkg: CarePackage, order: Order, at: Long): CarePackage {
        var changed = false
        val ents = pkg.entitlements.map { e ->
            val amount = when (e.kind) {
                ItemKind.HALI -> Pricing.totalAreaM2(order.items)
                else -> order.items.filter { it.kind == e.kind }.sumOf { it.quantity }.toDouble()
            }
            val use = minOf(amount, e.remaining)
            if (use > 0) {
                changed = true
                e.copy(used = e.used + use)
            } else e
        }
        if (!changed) return pkg
        return pkg.copy(entitlements = ents, usages = pkg.usages + PieceEvent(at, "${order.code} • ${Pricing.summary(order.items)}"))
    }
}

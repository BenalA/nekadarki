package com.proyika.core

import kotlin.math.roundToLong

/** Fiyat hesapları: kalem, sipariş, teklif, maliyet altı uyarısı ve katkı. */
object Pricing {

    fun area(widthM: Double?, lengthM: Double?): Double =
        if (widthM == null || lengthM == null) 0.0 else round2(widthM * lengthM)

    /** Kalemin fiyatlanan miktarı (m² ise alan × adet, koltukta oturum sayısı). */
    fun billableQuantity(item: OrderItem): Double = when (item.unit) {
        PricingUnit.M2 -> area(item.widthM, item.lengthM) * item.quantity
        PricingUnit.OTURUM -> (item.sofa?.seats ?: 0).toDouble() * item.quantity
        else -> item.quantity.toDouble()
    }

    fun itemTotal(item: OrderItem): Kurus = (billableQuantity(item) * item.unitPrice).roundToLong()

    /** Tarifedeki birim fiyat. */
    fun tariffPrice(tariff: Tariff, kind: ItemKind, carpetType: CarpetType? = null): Pair<PricingUnit, Kurus> = when (kind) {
        ItemKind.HALI -> PricingUnit.M2 to (tariff.carpetPerM2[carpetType ?: CarpetType.MAKINE] ?: 0)
        ItemKind.KOLTUK -> PricingUnit.OTURUM to tariff.sofaPerSeat
        ItemKind.SANDALYE -> PricingUnit.ADET to tariff.chairEach
        ItemKind.YATAK -> PricingUnit.ADET to tariff.mattressDouble
        ItemKind.DIGER -> PricingUnit.ADET to 0
    }

    fun itemsSubtotal(items: List<OrderItem>): Kurus = items.sumOf { itemTotal(it) }

    /** Sadece müşterinin onayladığı ek işlemler toplama eklenir. */
    fun approvedExtras(order: Order): Kurus =
        order.extras.filter { it.status == ApprovalStatus.ONAYLANDI }.sumOf { it.price }

    fun pendingExtras(order: Order): Kurus =
        order.extras.filter { it.status == ApprovalStatus.ONAY_BEKLIYOR }.sumOf { it.price }

    fun orderTotal(order: Order, couponAmount: Kurus = 0): Kurus =
        (itemsSubtotal(order.items) + approvedExtras(order) - order.discount - couponAmount).coerceAtLeast(0)

    fun totalAreaM2(items: List<OrderItem>): Double =
        round2(items.filter { it.kind == ItemKind.HALI }.sumOf { area(it.widthM, it.lengthM) * it.quantity })

    fun carpetCount(items: List<OrderItem>): Int = items.filter { it.kind == ItemKind.HALI }.sumOf { it.quantity }

    /** "2 halı • 12 m²" / "Koltuk takımı + 4 sandalye" gibi kısa özet. */
    fun summary(items: List<OrderItem>): String {
        val parts = mutableListOf<String>()
        val carpets = carpetCount(items)
        if (carpets > 0) parts += "$carpets halı • ${Format.m2(totalAreaM2(items))}"
        items.filter { it.kind == ItemKind.KOLTUK }.forEach { parts += "Koltuk ${it.sofa?.model ?: "takımı"}" }
        val chairs = items.filter { it.kind == ItemKind.SANDALYE }.sumOf { it.quantity }
        if (chairs > 0) parts += "$chairs sandalye"
        items.filter { it.kind == ItemKind.YATAK || it.kind == ItemKind.DIGER }.forEach { parts += it.description }
        return parts.joinToString(" + ").ifEmpty { "Kalem yok" }
    }

    // ---------------- Teklif ----------------

    fun lineTotal(line: QuoteLine): Kurus = (line.quantity * line.unitPrice).roundToLong()

    fun quoteSubtotal(quote: Quote): Kurus = quote.lines.filter { it.selected }.sumOf { lineTotal(it) }

    fun quoteTotal(quote: Quote): Kurus = (quoteSubtotal(quote) - quote.discount).coerceAtLeast(0)

    fun mainServicesTotal(quote: Quote): Kurus = quote.lines.filter { !it.optional }.sumOf { lineTotal(it) }

    fun selectedOptionalTotal(quote: Quote): Kurus =
        quote.lines.filter { it.optional && it.selected }.sumOf { lineTotal(it) }

    /** Teklif, aynı (seçili) kalemlerle siparişe dönüşür. */
    fun quoteLinesToItems(quote: Quote, idGen: () -> String): List<OrderItem> =
        quote.lines.filter { it.selected }.map { l ->
            OrderItem(
                id = idGen(),
                kind = l.kind,
                description = l.name,
                carpetType = l.carpetType,
                quantity = if (l.unit == PricingUnit.M2) 1 else l.quantity.roundToLong().toInt().coerceAtLeast(1),
                unit = if (l.unit == PricingUnit.M2) PricingUnit.ADET else l.unit,
                // m² kalemleri ölçü teslim alımda girilene kadar toplam tutar olarak taşınır.
                unitPrice = if (l.unit == PricingUnit.M2) lineTotal(l) else l.unitPrice,
                stainNote = l.detail,
            )
        }

    // ---------------- Maliyet & katkı ----------------

    data class FloorCheck(val price: Kurus, val cost: Kurus) {
        val belowCost: Boolean get() = cost > 0 && price < cost
        val gap: Kurus get() = cost - price
    }

    /** Doğrudan maliyetin altında fiyat uyarısı. Sabit giderler ve vergi dahil değildir. */
    fun floorCheck(price: Kurus, costs: DirectCosts) = FloorCheck(price, costs.total)

    /** Katkı = hizmet tutarı − doğrudan maliyetler. Net kâr değildir. */
    fun contribution(order: Order): Kurus = orderTotal(order) - order.costs.total

    private fun round2(v: Double) = Math.round(v * 100.0) / 100.0
}

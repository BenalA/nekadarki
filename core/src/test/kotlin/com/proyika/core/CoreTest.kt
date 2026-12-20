package com.proyika.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreTest {
    private val zone = ZoneId.of("Europe/Istanbul").also { Format.zone = it }
    private val today = LocalDate.of(2026, 10, 14)
    private fun at(d: LocalDate, h: Int, m: Int = 0) = d.atTime(LocalTime.of(h, m)).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun carpetPricing_matchesDesign() {
        // 2 × 3 m, 2 adet, ₺100/m² = 12 m², ₺1.200
        val item = OrderItem("i", ItemKind.HALI, carpetType = CarpetType.MAKINE, widthM = 2.0, lengthM = 3.0, quantity = 2, unit = PricingUnit.M2, unitPrice = tl(100))
        assertEquals(12.0, Pricing.billableQuantity(item))
        assertEquals(tl(1200), Pricing.itemTotal(item))
    }

    @Test
    fun sofaPricing_seatsTimesPrice() {
        val sofa = OrderItem("s", ItemKind.KOLTUK, quantity = 1, unit = PricingUnit.OTURUM, unitPrice = tl(300), sofa = SofaDetail("3+3+1+1"))
        val chairs = OrderItem("c", ItemKind.SANDALYE, quantity = 4, unit = PricingUnit.ADET, unitPrice = tl(150))
        assertEquals(tl(2400), Pricing.itemTotal(sofa))
        assertEquals(tl(3000), Pricing.itemsSubtotal(listOf(sofa, chairs)))
    }

    @Test
    fun pendingExtraOperation_notAddedUntilApproved() {
        val base = Order("o", "PR-1", "c", items = listOf(OrderItem("i", ItemKind.HALI, widthM = 2.0, lengthM = 3.0, unit = PricingUnit.M2, unitPrice = tl(100))))
        val pending = base.copy(extras = listOf(ExtraOperation("x", "Saçak onarımı", tl(250), status = ApprovalStatus.ONAY_BEKLIYOR)))
        assertEquals(tl(600), Pricing.orderTotal(pending))
        val approved = pending.copy(extras = pending.extras.map { it.copy(status = ApprovalStatus.ONAYLANDI) })
        assertEquals(tl(850), Pricing.orderTotal(approved))
    }

    @Test
    fun priceFloor_warnsBelowDirectCost() {
        val check = Pricing.floorCheck(tl(650), DirectCosts(tl(400), tl(120), tl(30), tl(150)))
        assertTrue(check.belowCost)
        assertEquals(tl(50), check.gap)
    }

    @Test
    fun quote_selectableTotal_andConversion() {
        val data = SampleData.build(today)
        val q = data.quotes.first { it.code == "TK-1042" }
        assertEquals(tl(1600), Pricing.quoteTotal(q))
        val (d2, order) = Actions.approveQuote(data, q.id, at(today, 12), "Benal")
        assertNotNull(order)
        assertEquals(tl(1600), Ledger.orderTotal(d2, order))
        assertEquals(QuoteStatus.ONAYLANDI, d2.quotes.first { it.id == q.id }.status)
    }

    @Test
    fun partialPayment_updatesBalance() {
        val data = SampleData.build(today)
        val o = data.orders.first { it.code == "PR-1024" }
        assertEquals(tl(1200), Ledger.orderTotal(data, o))
        assertEquals(tl(500), Ledger.balance(data, o))
        assertEquals(tl(500), Pricing.contribution(o))
    }

    @Test
    fun deliveryCannotCompleteUntilAllPiecesScanned() {
        var data = SampleData.build(today)
        val o = data.orders.first { it.code == "PR-1024" }
        assertFalse(Operations.deliveryVerification(data, o.id).canComplete)
        val r = Operations.scanForDelivery(data, o.id, "HALI-024-01")
        assertIs<Operations.ScanResult.Ok>(r)
        data = data.copy(pieces = data.pieces.map { if (it.code == "HALI-024-01") it.copy(deliveryVerified = true) else it })
        assertEquals(1, Operations.deliveryVerification(data, o.id).verified)
        assertFalse(Operations.deliveryVerification(data, o.id).canComplete)
        assertIs<Operations.ScanResult.WrongOrder>(Operations.scanForDelivery(data, o.id, "HALI-026-01"))
    }

    @Test
    fun scheduleConflict_suggestsNextSlot() {
        val o = Order("a", "PR-1", "c")
        val a = Operations.PlanEntry(o, TimeSlot("2026-10-16", 10 * 60 + 30, 12 * 60), false)
        val b = Operations.PlanEntry(o, TimeSlot("2026-10-16", 11 * 60 + 30, 12 * 60 + 30), false)
        val c = Operations.conflicts(listOf(a, b), travelBufferMin = 30)
        assertEquals(1, c.size)
        assertEquals(12 * 60 + 30, c.first().suggestedStartMin)
    }

    @Test
    fun reminders_followRules() {
        val rules = ReminderRules()
        val sent = at(today, 10)
        val q = Quote("q", "TK-1", "c", status = QuoteStatus.BEKLIYOR, sentAt = sent, validityDays = 5)
        val n1 = QuoteFollowup.next(q, null, rules, sent)
        assertIs<QuoteFollowup.Next.At>(n1)
        assertEquals(sent + 24 * 3_600_000L, n1.at)
        val q2 = q.copy(remindersSent = listOf(n1.at))
        val n2 = QuoteFollowup.next(q2, null, rules, n1.at)
        assertIs<QuoteFollowup.Next.At>(n2)
        assertEquals(2, n2.index)
        val q3 = q2.copy(remindersSent = q2.remindersSent + n2.at)
        assertEquals(QuoteFollowup.Next.Stopped(QuoteFollowup.StopReason.LIMIT), QuoteFollowup.next(q3, null, rules, n2.at))
        val optOut = Customer("c", "X", contactOptOut = true)
        assertEquals(QuoteFollowup.Next.Stopped(QuoteFollowup.StopReason.ILETISIM_ISTEMIYOR), QuoteFollowup.next(q, optOut, rules, sent))
        // 20:00 -> ertesi gün 09:00
        val late = at(today, 20)
        assertEquals(at(today.plusDays(1), 9), QuoteFollowup.shiftIntoWindow(late, rules))
    }

    @Test
    fun fasonAccount_matchesDesignNumbers() {
        val f = Factory("f", "Merkez Yıkama Fabrikası", mapOf(CarpetType.MAKINE to tl(40), CarpetType.SHAGGY to tl(60)))
        val s = FactoryShipment("s", "SV-1", "f", at(today, 9), listOf(Fason.line(f, CarpetType.MAKINE, 30.0, 6), Fason.line(f, CarpetType.SHAGGY, 10.0, 2)))
        val data = AppData(factories = listOf(f), shipments = listOf(s), factoryPayments = listOf(FactoryPayment("p", "f", tl(800), at(today, 12))))
        val acc = Fason.account(data, f)
        assertEquals(40.0, acc.sentM2)
        assertEquals(tl(1800), acc.washingFee)
        assertEquals(tl(1000), acc.debt)
        assertEquals(40.0, acc.atFactoryM2)
    }

    @Test
    fun sampleFason_dikmen() {
        val data = SampleData.build(today)
        val acc = Fason.account(data, data.factories.first { it.id == "f-dikmen" }, YearMonth.from(today))
        assertEquals(tl(4000), acc.washingFee)
        assertEquals(tl(2500), acc.debt)
    }

    @Test
    fun voiceParser_designExample() {
        val d = VoiceOrderParser.parse("Ayşe Hanım, iki halı. Biri ikiye üç, diğeri ikiye iki metre. Cuma sabahı alınacak.", today)
        assertEquals("Ayşe Hanım", d.customerName)
        assertEquals(2, d.effectiveCarpetCount)
        assertEquals(listOf(2.0 to 3.0, 2.0 to 2.0), d.carpetSizes)
        assertEquals(10.0, d.totalM2)
        assertEquals(LocalDate.of(2026, 10, 16), d.date) // 14 Ekim Çarşamba -> Cuma 16 Ekim
        assertEquals(VoiceOrderParser.DayPart.SABAH, d.dayPart)
    }

    @Test
    fun voiceParser_numericAndSofa() {
        val d = VoiceOrderParser.parse("Mehmet Bey 3+3+1+1 koltuk ve 4 sandalye, yarın öğleden sonra, halı 2x3 ve 1,5x2", today)
        assertEquals("Mehmet Bey", d.customerName)
        assertEquals("3+3+1+1", d.sofaModel)
        assertEquals(4, d.chairs)
        assertEquals(today.plusDays(1), d.date)
        assertEquals(VoiceOrderParser.DayPart.OGLEDEN_SONRA, d.dayPart)
        assertEquals(9.0, d.totalM2)
    }

    @Test
    fun measurement_homographyRecoversCarpetSize() {
        // Basit perspektif: dünya (metre) -> görüntü için bilinen bir homografi uygula, sonra geri ölç.
        val toImage = doubleArrayOf(300.0, 40.0, 100.0, 10.0, 260.0, 120.0, 0.05, 0.08, 1.0)
        fun img(x: Double, y: Double) = Measurement.apply(toImage, Measurement.Pt(x, y))!!
        val card = listOf(img(0.5, 1.0), img(0.7, 1.0), img(0.7, 1.2), img(0.5, 1.2))
        val carpet = listOf(img(0.0, 0.0), img(2.0, 0.0), img(2.0, 3.0), img(0.0, 3.0))
        val r = Measurement.estimate(card, 0.2, 0.2, carpet)
        assertNotNull(r)
        assertEquals(2.0, r.widthM, 0.02)
        assertEquals(3.0, r.lengthM, 0.02)
        assertEquals(6.0, r.areaM2, 0.1)
    }

    @Test
    fun loyalty_onlyPaidCompletedOrdersCount() {
        val data = SampleData.build(today)
        assertEquals(1, Loyalty.card(data, "c-ayse").stamps) // PR-0988 tamamlandı ve ödendi
        assertEquals(0, Loyalty.card(data, "c-deniz").stamps)
        assertEquals(tl(100), Loyalty.returningDiscount(LoyaltySettings(), tl(1000)))
        assertEquals(tl(300), Loyalty.returningDiscount(LoyaltySettings(), tl(5000)))
    }

    @Test
    fun careWallet_consumedOnDelivery() {
        var data = SampleData.build(today)
        val o = data.orders.first { it.code == "PR-1024" }
        data = Actions.setStatus(data, o.id, OrderStatus.TESLIM_EDILDI, at(today, 18), "Benal")
        val hali = data.carePackages.first().entitlements.first { it.kind == ItemKind.HALI }
        assertEquals(8.0, hali.remaining) // 20 m² kalmıştı, 12 m² kullanıldı
    }

    @Test
    fun equipmentPrep_detectsMachineConflictAndAlternative() {
        val data = SampleData.build(today)
        val o = data.orders.first { it.code == "PR-1025" }
        val s = Operations.prepStatus(data, o)
        assertEquals(4 + 0, s.readyCount) // makine, döşeme, örtü, bez
        assertTrue(s.missing.any { it.id == "eq-dar" })
        assertNotNull(s.machineIssue)
        assertEquals("mk2", s.machineIssue.alternative?.id)
        val reserved = data.copy(preps = data.preps.map { it.copy(reservedMachineId = "mk2") })
        assertNull(Operations.prepStatus(reserved, o).machineIssue)
    }

    @Test
    fun createOrder_generatesCodesAndPassports() {
        val data = SampleData.build(today)
        val draft = Order("", "", "c-ayse", items = listOf(OrderItem("i", ItemKind.HALI, carpetType = CarpetType.MAKINE, widthM = 2.0, lengthM = 3.0, quantity = 2, unit = PricingUnit.M2, unitPrice = tl(100))))
        val (d2, order) = Actions.createOrder(data, draft, at(today, 12), "Benal")
        assertEquals("PR-1028", order.code)
        assertEquals(listOf("HALI-028-01", "HALI-028-02"), d2.pieces.filter { it.orderId == order.id }.map { it.code })
        assertTrue(d2.changes.any { !it.synced })
    }

    @Test
    fun alarms_flagStuckQualityControl() {
        val data = SampleData.build(today)
        val alarms = Operations.alarms(data, at(today, 12))
        assertTrue(alarms.any { it.order.code == "PR-1026" && it.action == Operations.AlarmAction.SORUMLU_ATA })
        assertTrue(alarms.any { it.order.code == "PR-1019" })
    }

    @Test
    fun money_format() {
        assertEquals("₺1.200", Format.money(tl(1200)))
        assertEquals("₺48.400", Format.money(tl(48400)))
        assertEquals("−₺100", Format.money(-tl(100)))
        assertEquals(tl(1200), Format.parseMoney("1.200"))
        assertEquals(125050L, Format.parseMoney("1250,50"))
    }
}

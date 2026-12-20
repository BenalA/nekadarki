package com.proyika.core

import java.time.LocalDate
import java.time.LocalTime

/**
 * Tasarım görsellerindeki örnek kayıtlara benzeyen başlangıç verisi.
 * İsimler, tutarlar, tarihler ve fiyatlar temsilidir; Ayarlar'dan silinebilir.
 */
object SampleData {

    fun build(today: LocalDate): AppData {
        fun at(day: LocalDate, h: Int, m: Int = 0): Long =
            day.atTime(LocalTime.of(h, m)).atZone(Format.zone).toInstant().toEpochMilli()

        val tomorrow = today.plusDays(1)
        val t = Tariff()

        val ayse = Customer(
            "c-ayse", "Ayşe Yılmaz", "0532 000 00 01",
            listOf(Address("a-ayse", "Ev", "Çankaya", "Dikmen", "Zirve Apt. Daire 3", buildingId = "b-zirve", unit = "Daire 3")),
            notes = "Gelmeden 30 dakika önce arayın.", source = CustomerSource.INSTAGRAM, createdAt = at(today.minusDays(40), 10),
        )
        val mehmet = Customer("c-mehmet", "Mehmet Demir", "0532 000 00 02", listOf(Address("a-mehmet", "Ev", "Çankaya", "Ayrancı")), source = CustomerSource.TAVSIYE, createdAt = at(today.minusDays(20), 10))
        val elif = Customer("c-elif", "Elif Kaya", "0532 000 00 03", listOf(Address("a-elif", "Ev", "Çankaya", "İlker", "Zirve Apt. Daire 12", "b-zirve", "Daire 12")), source = CustomerSource.GOOGLE, createdAt = at(today.minusDays(60), 10))
        val can = Customer("c-can", "Can Yıldız", "0532 000 00 04", listOf(Address("a-can", "Ev", "Çankaya", "Öveçler", "Zirve Apt. Daire 8", "b-zirve", "Daire 8")), notes = "Zile basma, telefonla haber ver.", createdAt = at(today.minusDays(10), 10))
        val deniz = Customer("c-deniz", "Deniz Acar", "0532 000 00 05", listOf(Address("a-deniz", "Ev", "Yenimahalle", "Batıkent")), createdAt = at(today.minusDays(15), 10))

        fun carpet(id: String, w: Double, l: Double, qty: Int = 1, type: CarpetType = CarpetType.MAKINE, color: String = "", stain: String = "") =
            OrderItem(id, ItemKind.HALI, type.label, type, w, l, qty, PricingUnit.M2, t.carpetPerM2.getValue(type), color = color, stainNote = stain)

        fun ev(s: OrderStatus, ms: Long) = StatusEvent(s, ms, "Benal")

        val o1024 = Order(
            "o-1024", "PR-1024", ayse.id, "a-ayse",
            items = listOf(
                carpet("i-1024-1", 2.0, 3.0, color = "Krem / Turuncu", stain = "Sağ köşede eski çay lekesi"),
                carpet("i-1024-2", 2.0, 3.0, color = "Gri / Bej"),
            ),
            pickup = TimeSlot(today.minusDays(2).toString(), 9 * 60, 10 * 60),
            delivery = TimeSlot(tomorrow.toString(), 16 * 60, 18 * 60),
            status = OrderStatus.YIKAMADA,
            history = listOf(
                ev(OrderStatus.RANDEVU, at(today.minusDays(2), 9, 12)),
                ev(OrderStatus.TESLIM_ALINDI, at(today.minusDays(2), 9, 30)),
                ev(OrderStatus.KONTROL_EDILDI, at(today.minusDays(2), 10, 0)),
                ev(OrderStatus.YIKAMADA, at(today.minusDays(2), 10, 30)),
            ),
            assignee = "Benal",
            extras = listOf(ExtraOperation("x-1", "Saçak onarımı", tl(250), "HALI-024-01", status = ApprovalStatus.ONAY_BEKLIYOR, requestedAt = at(today.minusDays(1), 15))),
            costs = DirectCosts(tl(400), tl(120), tl(30), tl(150)),
            checklist = OperationChecklist(countVerified = true, stainsRecorded = true),
            notes = "Bir halıda çay lekesi mevcut.",
            buildingId = "b-zirve", unitLabel = "Daire 3",
            createdAt = at(today.minusDays(2), 9, 12),
            promisedDeliveryAt = at(tomorrow, 18),
        )
        val o1025 = Order(
            "o-1025", "PR-1025", mehmet.id, "a-mehmet",
            items = listOf(
                OrderItem("i-1025-1", ItemKind.KOLTUK, "Koltuk takımı", quantity = 1, unit = PricingUnit.OTURUM, unitPrice = t.sofaPerSeat, sofa = SofaDetail("3+3+1+1"), stainNote = "Kolçaklarda yoğun kir"),
                OrderItem("i-1025-2", ItemKind.SANDALYE, "Sandalye", quantity = 4, unit = PricingUnit.ADET, unitPrice = t.chairEach),
            ),
            pickup = TimeSlot(today.toString(), 14 * 60 + 30, 16 * 60),
            deliveryMode = DeliveryMode.YERINDE,
            status = OrderStatus.RANDEVU,
            history = listOf(ev(OrderStatus.RANDEVU, at(today.minusDays(1), 11))),
            assignee = "Emre",
            pet = PetInfo(PetPresence.VAR, setOf(PetSpecies.KEDI), 2, FurDensity.FAZLA, setOf(PetCondition.YOGUN_TUY, PetCondition.IDRAR), "Sağ oturum", "Bilinmiyor", "Hayvanlar çalışma alanından ayrı tutulacak."),
            createdAt = at(today, 8, 40),
        )
        val o1026 = Order(
            "o-1026", "PR-1026", elif.id, "a-elif",
            items = listOf(carpet("i-1026-1", 2.0, 3.0, 2, color = "Mavi"), carpet("i-1026-2", 1.5, 2.0, type = CarpetType.SHAGGY, color = "Beyaz")),
            pickup = TimeSlot(today.minusDays(4).toString(), 11 * 60, 12 * 60),
            delivery = TimeSlot(tomorrow.toString(), 17 * 60, 18 * 60),
            status = OrderStatus.KALITE_KONTROL,
            history = listOf(
                ev(OrderStatus.RANDEVU, at(today.minusDays(5), 10)),
                ev(OrderStatus.TESLIM_ALINDI, at(today.minusDays(4), 11)),
                ev(OrderStatus.YIKAMADA, at(today.minusDays(4), 14)),
                ev(OrderStatus.KURUTMADA, at(today.minusDays(3), 9)),
                ev(OrderStatus.KALITE_KONTROL, at(today.minusDays(2), 10)),
            ),
            assignee = "Zeynep", buildingId = "b-zirve", unitLabel = "Daire 12",
            createdAt = at(today.minusDays(5), 10),
            promisedDeliveryAt = at(tomorrow, 10),
        )
        val o1027 = Order(
            "o-1027", "PR-1027", can.id, "a-can",
            items = listOf(carpet("i-1027-1", 2.0, 2.0, 2, color = "Kırmızı")),
            pickup = TimeSlot(today.minusDays(1).toString(), 10 * 60, 11 * 60),
            delivery = TimeSlot(today.toString(), 18 * 60, 19 * 60),
            status = OrderStatus.TESLIMATA_HAZIR,
            history = listOf(ev(OrderStatus.RANDEVU, at(today.minusDays(3), 10)), ev(OrderStatus.TESLIM_ALINDI, at(today.minusDays(3), 12)), ev(OrderStatus.TESLIMATA_HAZIR, at(today.minusDays(1), 16))),
            assignee = "Benal", buildingId = "b-zirve", unitLabel = "Daire 8",
            createdAt = at(today.minusDays(3), 10),
        )
        val o1019 = Order(
            "o-1019", "PR-1019", deniz.id, "a-deniz",
            items = listOf(carpet("i-1019-1", 2.5, 3.5, type = CarpetType.EL_DOKUMA, color = "Lacivert")),
            pickup = TimeSlot(today.minusDays(8).toString(), 10 * 60, 11 * 60),
            status = OrderStatus.TESLIMATA_HAZIR,
            history = listOf(ev(OrderStatus.RANDEVU, at(today.minusDays(9), 10)), ev(OrderStatus.TESLIMATA_HAZIR, at(today.minusDays(3), 10))),
            assignee = "İlker", createdAt = at(today.minusDays(9), 10),
        )
        val o0988 = Order(
            "o-0988", "PR-0988", ayse.id, "a-ayse",
            items = listOf(OrderItem("i-0988-1", ItemKind.KOLTUK, "Koltuk takımı", quantity = 1, unit = PricingUnit.OTURUM, unitPrice = t.sofaPerSeat, sofa = SofaDetail("3+3+1+1"))),
            pickup = TimeSlot(today.minusDays(14).toString(), 10 * 60, 12 * 60),
            status = OrderStatus.TESLIM_EDILDI,
            history = listOf(ev(OrderStatus.RANDEVU, at(today.minusDays(15), 10)), ev(OrderStatus.TESLIM_EDILDI, at(today.minusDays(14), 13))),
            deliveryMode = DeliveryMode.YERINDE,
            costs = DirectCosts(0, tl(120), 0, tl(600)),
            createdAt = at(today.minusDays(15), 10),
        )
        val orders = listOf(o0988, o1019, o1024, o1025, o1026, o1027)

        var data = AppData(
            customers = listOf(ayse, mehmet, elif, can, deniz),
            orders = orders,
            buildings = listOf(Building("b-zirve", "Zirve Apartmanı", "Çankaya", "Dikmen")),
            counters = mapOf("order" to 1027, "quote" to 1044, "shipment" to 24),
        )
        data = data.copy(pieces = orders.flatMap { Actions.piecesFor(it, it.code.filter(Char::isDigit).toInt()) })
        data = data.copy(pieces = data.pieces.map { p ->
            when (p.code) {
                "HALI-024-01" -> p.copy(
                    intake = IntakeCondition(fringeWear = true, oldStain = true, note = "Sağ köşede eski çay lekesi.", recordedAt = at(today.minusDays(2), 9, 30)),
                    location = StorageLocation("B", "Askı 12"),
                    moves = listOf(LocationMove(StorageLocation("B", "Askı 12"), at(today.minusDays(1), 10, 45), "Benal")),
                    placement = RoomPlacement("Salon", "Uzun kenar pencereye doğru", "Desenli uç balkon tarafında"),
                )
                "HALI-027-01", "HALI-027-02" -> p.copy(location = StorageLocation("A", "Raf 04"), routeDate = today.toString(), loadedOnVehicle = p.code.endsWith("01"))
                else -> p
            }
        })

        data = data.copy(
            cushions = listOf(
                CushionMapping("cm1", o0988.id, "Salon", "Üçlü Koltuk A", "A1", "Sol oturum"),
                CushionMapping("cm2", o0988.id, "Salon", "Üçlü Koltuk A", "A2", "Orta oturum"),
                CushionMapping("cm3", o0988.id, "Salon", "Üçlü Koltuk A", "A3", "Sağ oturum"),
            ),
            payments = listOf(
                Payment("p1", o0988.id, ayse.id, tl(2400), PaymentMethod.KART, at(today.minusDays(14), 13)),
                Payment("p2", o1024.id, ayse.id, tl(700), PaymentMethod.NAKIT, at(today.minusDays(1), 14, 32), "Kısmi ödeme alındı"),
                Payment("p3", o1026.id, elif.id, tl(1500), PaymentMethod.HAVALE, at(today.minusDays(4), 12)),
                Payment("p4", o1019.id, deniz.id, tl(500), PaymentMethod.NAKIT, at(today.minusDays(8), 11)),
            ),
            expenses = listOf(
                Expense("e1", ExpenseCategory.YAKIT, tl(1000), at(today.minusDays(2), 11, 20)),
                Expense("e2", ExpenseCategory.TEMIZLIK_URUNU, tl(1200), at(today.minusDays(6), 9)),
                Expense("e3", ExpenseCategory.PERSONEL, tl(12000), at(today.minusDays(10), 18)),
            ),
            quotes = listOf(
                Quote(
                    "q1042", "TK-1042", ayse.id,
                    lines = listOf(
                        QuoteLine("ql1", "Halı Yıkama", "Salon halısı", 10.0, PricingUnit.M2, tl(100), kind = ItemKind.HALI, carpetType = CarpetType.MAKINE),
                        QuoteLine("ql2", "4 Sandalye Yıkama", "Yemek masası sandalyeleri", 4.0, PricingUnit.ADET, tl(150), optional = true, kind = ItemKind.SANDALYE),
                        QuoteLine("ql3", "Çift Kişilik Yatak Yıkama", "Yatak ve baza", 1.0, PricingUnit.ADET, tl(900), optional = true, selected = false, kind = ItemKind.YATAK),
                    ),
                    status = QuoteStatus.BEKLIYOR, createdAt = at(today.minusDays(1), 9, 50), sentAt = at(today.minusDays(1), 10),
                    estimatedCost = DirectCosts(tl(400), tl(120), tl(30), tl(150)),
                ),
                Quote(
                    "q1043", "TK-1043", can.id,
                    lines = listOf(QuoteLine("ql4", "Koltuk Yıkama", "3+3+1+1", 8.0, PricingUnit.OTURUM, tl(300), kind = ItemKind.KOLTUK)),
                    status = QuoteStatus.BEKLIYOR, createdAt = at(today.minusDays(2), 14), sentAt = at(today.minusDays(2), 14),
                ),
                Quote(
                    "q1044", "TK-1044", elif.id,
                    lines = listOf(QuoteLine("ql5", "Yatak Yıkama", "Çift kişilik", 1.0, PricingUnit.ADET, tl(900), kind = ItemKind.YATAK)),
                    status = QuoteStatus.BEKLIYOR, createdAt = at(today.minusDays(2), 11), sentAt = at(today.minusDays(2), 11),
                    remindersSent = listOf(at(today.minusDays(1), 11)),
                ),
            ),
            promises = listOf(
                CustomerPromise("pr1", ayse.id, o1024.id, "Gelmeden 30 dakika önce ara", PromiseKind.ARAMA, tomorrow.toString()),
                CustomerPromise("pr2", elif.id, o1026.id, "Cumartesi 12:00 öncesi teslim", PromiseKind.TESLIMAT, today.plusDays(2).toString()),
                CustomerPromise("pr3", can.id, o1027.id, "Zile basma, telefonla haber ver", PromiseKind.ARAMA, today.toString()),
            ),
            materials = listOf(
                Material("m-koltuk", "Koltuk Şampuanı", "L", 5.0, listOf(StockMovement(at(today.minusDays(20), 9), 20.0, "Alım"), StockMovement(at(today.minusDays(3), 9), -12.0, "Kullanım"))),
                Material("m-hali", "Halı Şampuanı", "L", 5.0, listOf(StockMovement(at(today.minusDays(20), 9), 20.0, "Alım"), StockMovement(at(today.minusDays(2), 9), -17.0, "Kullanım"))),
                Material("m-poset", "Ambalaj Poşeti", "adet", 50.0, listOf(StockMovement(at(today.minusDays(20), 9), 200.0, "Alım"), StockMovement(at(today.minusDays(1), 9), -160.0, "Kullanım"))),
            ),
            machines = listOf(
                Machine("mk1", "Koltuk Yıkama Makinesi 01", MachineStatus.KULLANIMDA, "Emre", 14 * 60 + 15, today.minusDays(40).toString(), today.plusDays(10).toString(),
                    records = listOf(MaintenanceRecord(at(today.minusDays(40), 10), "Filtre bakımı tamamlandı", "Benal"))),
                Machine("mk2", "Koltuk Yıkama Makinesi 02", MachineStatus.DEPODA, lastMaintenance = today.toString(), nextCheck = today.plusDays(30).toString(), location = "Depo"),
            ),
            equipment = listOf(
                EquipmentItem("eq-makine", "Koltuk yıkama makinesi", "Depo", machineId = "mk1"),
                EquipmentItem("eq-doseme", "Döşeme aparatı", "Raf A / Kutu 2"),
                EquipmentItem("eq-dar", "Dar alan aparatı", "Raf B / Kutu 3"),
                EquipmentItem("eq-kablo", "Uzatma kablosu", "Raf A / Kutu 1"),
                EquipmentItem("eq-ortu", "Zemin koruyucu örtü", "Raf C"),
                EquipmentItem("eq-bez", "Temiz bez seti", "Raf C"),
                EquipmentItem("eq-tuy", "Tüy toplama aparatı", "Raf B / Kutu 1"),
                EquipmentItem("eq-vakum", "Döşeme vakum başlığı", "Raf B / Kutu 2"),
                EquipmentItem("eq-ayribez", "Ayrı bez seti", "—", inStock = false),
                EquipmentItem("eq-hali-arac", "Halı taşıma kayışı", "Araç"),
            ),
            templates = listOf(
                EquipmentTemplate(ItemKind.KOLTUK, listOf("eq-makine", "eq-doseme", "eq-dar", "eq-kablo", "eq-ortu", "eq-bez"), listOf("eq-tuy", "eq-vakum", "eq-ayribez")),
                EquipmentTemplate(ItemKind.SANDALYE, listOf("eq-doseme", "eq-bez")),
                EquipmentTemplate(ItemKind.HALI, listOf("eq-hali-arac")),
            ),
            preps = listOf(JobPrep(o1025.id, loaded = setOf("eq-makine", "eq-doseme", "eq-ortu", "eq-bez"), departureMin = 13 * 60 + 45)),
            factories = listOf(
                Factory("f-dikmen", "Dikmen Fabrikası", mapOf(CarpetType.MAKINE to tl(40), CarpetType.SHAGGY to tl(60), CarpetType.BAMBU to tl(80))),
                Factory("f-cankaya", "Çankaya Fabrikası", mapOf(CarpetType.MAKINE to tl(45), CarpetType.SHAGGY to tl(65), CarpetType.BAMBU to tl(85))),
            ),
            shipments = listOf(
                FactoryShipment("s23", "SV-023", "f-dikmen", at(today.minusDays(9), 9), listOf(ShipmentLine(CarpetType.MAKINE, 70.0, 12, tl(40)), ShipmentLine(CarpetType.SHAGGY, 0.0, 0, tl(60)))),
                FactoryShipment("s24", "SV-024", "f-dikmen", at(today.minusDays(6), 9), listOf(ShipmentLine(CarpetType.MAKINE, 30.0, 6, tl(40)))),
                FactoryShipment("s22", "SV-022", "f-cankaya", at(today.minusDays(7), 9), listOf(ShipmentLine(CarpetType.MAKINE, 40.0, 8, tl(45)), ShipmentLine(CarpetType.SHAGGY, 10.0, 2, tl(65)))),
            ),
            factoryReturns = listOf(
                FactoryReturn("r1", "f-dikmen", "s23", 70.0, 12, at(today.minusDays(5), 15)),
                FactoryReturn("r2", "f-cankaya", "s22", 35.0, 7, at(today.minusDays(3), 15)),
            ),
            factoryPayments = listOf(
                FactoryPayment("fp1", "f-dikmen", tl(1500), at(today.minusDays(4), 12)),
                FactoryPayment("fp2", "f-cankaya", tl(800), at(today.minusDays(2), 12)),
            ),
            carePackages = listOf(
                CarePackage("cp1", ayse.id, "Yıllık Ev Bakım Paketi", today.minusDays(1).toString(), today.plusDays(363).toString(),
                    listOf(Entitlement(ItemKind.HALI, PricingUnit.M2, 40.0, 20.0), Entitlement(ItemKind.KOLTUK, PricingUnit.TAKIM, 1.0, 0.0)),
                    listOf(PieceEvent(at(today.minusDays(1), 12), "20 m² halı"))),
            ),
            gifts = listOf(
                GiftService("g1", "HD-1001", ayse.id, "Ayşe Yılmaz", "Elif Kaya", "", "Koltuk yıkama", "3+3+1+1 takım • Standart kumaş", tl(2400), "Çankaya", "Yeni evinizde güle güle oturun!", at(today.minusDays(3), 10), paid = true),
            ),
        )
        return data
    }
}

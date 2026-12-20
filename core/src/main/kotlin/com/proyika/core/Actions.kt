package com.proyika.core

import java.util.UUID

/**
 * Veri üzerindeki tüm değişiklikler saf fonksiyonlardır: AppData alır, yeni AppData döner.
 * Her değişiklik, çevrimdışı eşitleme için bir ChangeRecord bırakır.
 */
object Actions {

    fun newId(): String = UUID.randomUUID().toString().substring(0, 12)

    private fun AppData.log(now: Long, entity: String, entityId: String, summary: String): AppData =
        copy(changes = changes + ChangeRecord(newId(), now, entity, entityId, summary))

    private fun AppData.nextCounter(key: String, start: Int): Pair<AppData, Int> {
        val n = (counters[key] ?: start) + 1
        return copy(counters = counters + (key to n)) to n
    }

    // ---------------- Müşteri ----------------

    fun upsertCustomer(data: AppData, c: Customer, now: Long): AppData {
        val exists = data.customers.any { it.id == c.id }
        val list = if (exists) data.customers.map { if (it.id == c.id) c else it } else data.customers + c.copy(createdAt = now)
        return data.copy(customers = list).log(now, "Müşteri", c.id, if (exists) "${c.name} güncellendi" else "Yeni müşteri: ${c.name}")
    }

    // ---------------- Sipariş ----------------

    private fun piecePrefix(kind: ItemKind) = when (kind) {
        ItemKind.HALI -> "HALI"
        ItemKind.KOLTUK -> "KLTK"
        ItemKind.SANDALYE -> "SAND"
        ItemKind.YATAK -> "YTK"
        ItemKind.DIGER -> "PRC"
    }

    /** Her halı adedi için ayrı pasaport kodu üretir (HALI-024-01, HALI-024-02 ...). */
    fun piecesFor(order: Order, orderNo: Int): List<Piece> {
        val suffix = "%03d".format(orderNo % 1000)
        val counters = mutableMapOf<String, Int>()
        return order.items.flatMap { item ->
            val count = if (item.kind == ItemKind.HALI) item.quantity else 1
            (1..count).map {
                val prefix = piecePrefix(item.kind)
                val n = (counters[prefix] ?: 0) + 1
                counters[prefix] = n
                Piece(
                    code = "$prefix-$suffix-${"%02d".format(n)}",
                    orderId = order.id,
                    itemId = item.id,
                    kind = item.kind,
                    carpetType = item.carpetType,
                    widthM = item.widthM,
                    lengthM = item.lengthM,
                    color = item.color,
                    photo = item.photos.firstOrNull(),
                    events = listOf(PieceEvent(order.createdAt, "Sipariş ${order.code} ile oluşturuldu")),
                )
            }
        }
    }

    /** Yeni sipariş: kod üretir, parça pasaportlarını oluşturur. */
    fun createOrder(data: AppData, draft: Order, now: Long, by: String): Pair<AppData, Order> {
        val (d1, no) = data.nextCounter("order", 1000)
        val order = draft.copy(
            id = draft.id.ifBlank { newId() },
            code = "PR-%04d".format(no),
            createdAt = now,
            updatedAt = now,
            history = listOf(StatusEvent(draft.status, now, by, "Sipariş alındı")),
        )
        val pieces = piecesFor(order, no)
        val d2 = d1.copy(orders = d1.orders + order, pieces = d1.pieces + pieces)
            .log(now, "Sipariş", order.id, "Yeni sipariş ${order.code}")
        return d2 to order
    }

    fun updateOrder(data: AppData, order: Order, now: Long, summary: String): AppData =
        data.copy(orders = data.orders.map { if (it.id == order.id) order.copy(updatedAt = now) else it })
            .log(now, "Sipariş", order.id, "${order.code}: $summary")

    /** Ölçü veya kalem değişince yeni halılar için parça ekler, mevcut kodları korur. */
    fun syncPieces(data: AppData, order: Order): AppData {
        val existing = data.pieces.filter { it.orderId == order.id }
        val no = order.code.filter { it.isDigit() }.toIntOrNull() ?: 0
        val fresh = piecesFor(order, no)
        val merged = fresh.map { f ->
            existing.firstOrNull { it.code == f.code }?.let { e ->
                e.copy(itemId = f.itemId, carpetType = f.carpetType, widthM = f.widthM, lengthM = f.lengthM, color = f.color.ifBlank { e.color })
            } ?: f
        }
        return data.copy(pieces = data.pieces.filter { it.orderId != order.id } + merged)
    }

    fun setStatus(data: AppData, orderId: String, status: OrderStatus, now: Long, by: String, note: String = ""): AppData {
        val o = data.orders.firstOrNull { it.id == orderId } ?: return data
        var updated = o.copy(status = status, history = o.history + StatusEvent(status, now, by, note))
        var d = updateOrder(data, updated, now, "Durum: ${status.label}")
        if (status == OrderStatus.TESLIM_EDILDI) {
            d = d.copy(carePackages = d.carePackages.map { p ->
                if (p.customerId == o.customerId) Loyalty.consume(p, updated, now) else p
            })
            d = issueLoyaltyRewards(d, o.customerId, now)
        }
        if (status == OrderStatus.KURUTMADA) {
            d = d.copy(pieces = d.pieces.map {
                if (it.orderId == orderId && it.drying.startedAt == null) it.copy(drying = it.drying.copy(startedAt = now)) else it
            })
        }
        updated = d.orders.first { it.id == orderId }
        return d.copy(pieces = d.pieces.map {
            if (it.orderId == updated.id) it.copy(events = it.events + PieceEvent(now, status.label, by)) else it
        })
    }

    fun advance(data: AppData, orderId: String, now: Long, by: String): AppData {
        val o = data.orders.firstOrNull { it.id == orderId } ?: return data
        val next = o.status.next() ?: return data
        return setStatus(data, orderId, next, now, by)
    }

    // ---------------- Parça ----------------

    fun updatePiece(data: AppData, piece: Piece, now: Long, summary: String, by: String = ""): AppData {
        val p = piece.copy(events = piece.events + PieceEvent(now, summary, by))
        return data.copy(pieces = data.pieces.map { if (it.code == piece.code) p else it }).log(now, "Parça", piece.code, "${piece.code}: $summary")
    }

    fun movePiece(data: AppData, code: String, location: StorageLocation, now: Long, by: String): AppData {
        val p = data.pieces.firstOrNull { it.code == code } ?: return data
        return updatePiece(data, p.copy(location = location, moves = p.moves + LocationMove(location, now, by)), now, "Konum: ${location.label}", by)
    }

    // ---------------- Tahsilat & gider ----------------

    fun addPayment(data: AppData, p: Payment, now: Long): AppData =
        issueLoyaltyRewards(data.copy(payments = data.payments + p), p.customerId, now)
            .log(now, "Tahsilat", p.id, "${Format.money(p.amount)} ${p.method.label}")

    fun addExpense(data: AppData, e: Expense, now: Long): AppData =
        data.copy(expenses = data.expenses + e).log(now, "Gider", e.id, "${e.category.label} ${Format.money(e.amount)}")

    // ---------------- Vefa ----------------

    /** Kazanılmış ama henüz verilmemiş ödül kuponlarını üretir. */
    fun issueLoyaltyRewards(data: AppData, customerId: String, now: Long): AppData {
        val card = Loyalty.card(data, customerId)
        if (card.rewardsToIssue <= 0) return data
        val s = data.settings.loyalty
        val newCoupons = (1..card.rewardsToIssue).map {
            Coupon(newId(), customerId, s.rewardAmount, s.rewardMinOrder, now, s.rewardValidDays)
        }
        return data.copy(coupons = data.coupons + newCoupons)
    }

    // ---------------- Teklif ----------------

    fun createQuote(data: AppData, q: Quote, now: Long): Pair<AppData, Quote> {
        val (d1, no) = data.nextCounter("quote", 1040)
        val quote = q.copy(id = q.id.ifBlank { newId() }, code = "TK-%04d".format(no), createdAt = now)
        return d1.copy(quotes = d1.quotes + quote).log(now, "Teklif", quote.id, "Yeni teklif ${quote.code}") to quote
    }

    fun updateQuote(data: AppData, q: Quote, now: Long, summary: String): AppData =
        data.copy(quotes = data.quotes.map { if (it.id == q.id) q else it }).log(now, "Teklif", q.id, "${q.code}: $summary")

    /** Onaylanan teklif aynı kalemlerle siparişe dönüşür. */
    fun approveQuote(data: AppData, quoteId: String, now: Long, by: String): Pair<AppData, Order?> {
        val q = data.quotes.firstOrNull { it.id == quoteId } ?: return data to null
        if (q.orderId != null) return data to data.orders.firstOrNull { it.id == q.orderId }
        val customer = data.customers.firstOrNull { it.id == q.customerId }
        val draft = Order(
            id = "",
            code = "",
            customerId = q.customerId,
            addressId = customer?.addresses?.firstOrNull()?.id,
            items = Pricing.quoteLinesToItems(q, ::newId),
            discount = q.discount,
            costs = q.estimatedCost,
            quoteId = q.id,
            notes = "Teklif ${q.code} onayıyla oluşturuldu",
        )
        val (d1, order) = createOrder(data, draft, now, by)
        val d2 = updateQuote(d1, q.copy(status = QuoteStatus.ONAYLANDI, decidedAt = now, orderId = order.id), now, "Onaylandı → ${order.code}")
        return d2 to order
    }

    /** Süresi dolan teklifleri işaretler. */
    fun expireQuotes(data: AppData, now: Long): AppData {
        val expired = data.quotes.filter { it.status == QuoteStatus.BEKLIYOR && QuoteFollowup.isExpired(it, now) }
        if (expired.isEmpty()) return data
        return data.copy(quotes = data.quotes.map { q -> if (expired.any { it.id == q.id }) q.copy(status = QuoteStatus.SURESI_DOLDU) else q })
    }

    // ---------------- Tekrar işlem ----------------

    /** İlk sipariş ve geçmiş korunur; tekrar işlem yeni bir siparişle takip edilir. */
    fun openRework(data: AppData, r: Rework, now: Long, by: String): AppData {
        val original = data.orders.firstOrNull { it.id == r.originalOrderId } ?: return data
        val piece = r.pieceCode?.let { c -> data.pieces.firstOrNull { it.code == c } }
        val item = piece?.let { p -> original.items.firstOrNull { it.id == p.itemId } }
        val items = listOf(
            (item ?: original.items.first()).copy(
                id = newId(),
                quantity = 1,
                unit = PricingUnit.ADET,
                unitPrice = r.chargeCustomer,
                description = "Yeniden yıkama • ${r.reason}",
                stainNote = r.description,
            ),
        )
        val draft = Order(
            id = "", code = "", customerId = original.customerId, addressId = original.addressId,
            items = items, status = OrderStatus.RANDEVU, assignee = r.responsible,
            costs = DirectCosts(labor = r.extraCost), reworkId = r.id, isFreeRework = r.chargeCustomer == 0L,
            notes = "İlk sipariş: ${original.code}${r.pieceCode?.let { " • $it" } ?: ""}",
        )
        val (d1, order) = createOrder(data, draft, now, by)
        var d2 = d1.copy(reworks = d1.reworks + r.copy(newOrderId = order.id, createdAt = now))
        if (piece != null) d2 = updatePiece(d2, piece, now, "Tekrar işlem açıldı: ${r.reason} → ${order.code}", by)
        return d2.log(now, "Tekrar işlem", r.id, "${original.code} için tekrar işlem")
    }

    // ---------------- Stok & makine ----------------

    fun stockMove(data: AppData, materialId: String, qty: Double, note: String, now: Long): AppData =
        data.copy(materials = data.materials.map {
            if (it.id == materialId) it.copy(movements = it.movements + StockMovement(now, qty, note)) else it
        }).log(now, "Stok", materialId, "${if (qty >= 0) "Giriş" else "Çıkış"} ${Format.number(kotlin.math.abs(qty))}")

    fun machineRecord(data: AppData, machineId: String, rec: MaintenanceRecord, nextCheck: String?): AppData =
        data.copy(machines = data.machines.map { m ->
            if (m.id != machineId) m
            else m.copy(
                records = m.records + rec,
                status = if (rec.isFault) MachineStatus.ARIZALI else m.status,
                lastMaintenance = if (rec.isFault) m.lastMaintenance else Format.localDate(rec.at).toString(),
                nextCheck = nextCheck ?: m.nextCheck,
            )
        }).log(rec.at, "Makine", machineId, rec.text)

    // ---------------- Fason ----------------

    fun addShipment(data: AppData, s: FactoryShipment, now: Long): AppData {
        val (d1, no) = data.nextCounter("shipment", 20)
        val shipment = s.copy(code = "SV-%03d".format(no))
        return d1.copy(
            shipments = d1.shipments + shipment,
            pieces = d1.pieces.map { if (it.code in s.pieceCodes) it.copy(factoryShipmentId = shipment.id) else it },
        ).log(now, "Fason", shipment.id, "Sevkiyat ${shipment.code} • ${Format.m2(shipment.areaM2)}")
    }

    fun addFactoryReturn(data: AppData, r: FactoryReturn, now: Long): AppData =
        data.copy(factoryReturns = data.factoryReturns + r).log(now, "Fason", r.id, "Geri alım ${Format.m2(r.areaM2)}")

    fun addFactoryPayment(data: AppData, p: FactoryPayment, now: Long): AppData =
        data.copy(factoryPayments = data.factoryPayments + p).log(now, "Fason", p.id, "Fabrika ödemesi ${Format.money(p.amount)}")

    // ---------------- Senkron ----------------

    fun markSynced(data: AppData, now: Long): AppData =
        data.copy(changes = data.changes.map { it.copy(synced = true) }, lastSyncAt = now)
}

package com.proyika.core

import java.time.LocalDate

/** Günlük operasyon kuralları: gün planı, çakışma, teslimat/yükleme doğrulama, alarmlar. */
object Operations {

    // ---------------- Gün planı & çakışma ----------------

    data class PlanEntry(val order: Order, val slot: TimeSlot, val isDelivery: Boolean)

    fun dayPlan(data: AppData, date: LocalDate): List<PlanEntry> {
        val iso = date.toString()
        val entries = data.orders.filter { it.status != OrderStatus.IPTAL }.flatMap { o ->
            buildList {
                if (o.pickup?.date == iso && o.status == OrderStatus.RANDEVU) add(PlanEntry(o, o.pickup, false))
                if (o.delivery?.date == iso && o.status != OrderStatus.TESLIM_EDILDI) add(PlanEntry(o, o.delivery, true))
            }
        }
        return entries.sortedBy { it.slot.startMin }
    }

    data class Conflict(val first: PlanEntry, val second: PlanEntry, val suggestedStartMin: Int)

    /**
     * Bir önceki işin bitişi + yol tamponu, sonraki işin başlangıcını aşıyorsa çakışma vardır.
     * Önerilen saat: önceki bitiş + tampon (15 dakikaya yuvarlanır).
     */
    fun conflicts(plan: List<PlanEntry>, travelBufferMin: Int = 30): List<Conflict> {
        val sorted = plan.sortedBy { it.slot.startMin }
        return sorted.zipWithNext().mapNotNull { (a, b) ->
            val earliest = a.slot.endMin + travelBufferMin
            if (b.slot.startMin < earliest) Conflict(a, b, roundUp15(earliest)) else null
        }
    }

    fun slotConflictsWith(data: AppData, slot: TimeSlot, excludeOrderId: String? = null, travelBufferMin: Int = 30): PlanEntry? {
        val plan = dayPlan(data, LocalDate.parse(slot.date)).filter { it.order.id != excludeOrderId }
        return plan.firstOrNull { e ->
            slot.startMin < e.slot.endMin + travelBufferMin && e.slot.startMin < slot.endMin + travelBufferMin
        }
    }

    private fun roundUp15(min: Int) = ((min + 14) / 15) * 15

    // ---------------- Teslimat doğrulama ----------------

    data class DeliveryVerification(val pieces: List<Piece>) {
        val verified: Int get() = pieces.count { it.deliveryVerified }
        val total: Int get() = pieces.size
        /** Tüm parçalar taranmadan teslimat tamamlanamaz. */
        val canComplete: Boolean get() = total > 0 && verified == total
        val missing: List<Piece> get() = pieces.filter { !it.deliveryVerified }
    }

    fun deliveryVerification(data: AppData, orderId: String) = DeliveryVerification(data.pieces.filter { it.orderId == orderId })

    sealed interface ScanResult {
        data class Ok(val piece: Piece) : ScanResult
        data class AlreadyScanned(val piece: Piece) : ScanResult
        data class WrongOrder(val piece: Piece) : ScanResult
        data object Unknown : ScanResult
    }

    fun scanForDelivery(data: AppData, orderId: String, code: String): ScanResult {
        val piece = data.pieces.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: return ScanResult.Unknown
        return when {
            piece.orderId != orderId -> ScanResult.WrongOrder(piece)
            piece.deliveryVerified -> ScanResult.AlreadyScanned(piece)
            else -> ScanResult.Ok(piece)
        }
    }

    // ---------------- Araç yükleme ----------------

    data class LoadingStatus(val routePieces: List<Piece>, val wrongRoute: List<Piece>) {
        val loaded: Int get() = routePieces.count { it.loadedOnVehicle }
        val total: Int get() = routePieces.size
        val canStart: Boolean get() = total > 0 && loaded == total && wrongRoute.isEmpty()
    }

    /** Rotaya ait parçalar: o gün teslimatı planlanmış siparişlerin parçaları. */
    fun routePieces(data: AppData, date: LocalDate): List<Piece> {
        val orderIds = data.orders.filter { it.delivery?.date == date.toString() && it.status.isActive }.map { it.id }.toSet()
        return data.pieces.filter { it.orderId in orderIds }
    }

    fun loadingStatus(data: AppData, date: LocalDate): LoadingStatus {
        val route = routePieces(data, date)
        val routeCodes = route.map { it.code }.toSet()
        val wrong = data.pieces.filter { it.loadedOnVehicle && it.code !in routeCodes }
        return LoadingStatus(route, wrong)
    }

    // ---------------- Bekleyen iş alarmı ----------------

    enum class Priority(val label: String) { YUKSEK("Yüksek"), ORTA("Orta"), DUSUK("Düşük") }

    data class Alarm(val order: Order, val reason: String, val priority: Priority, val action: AlarmAction)

    enum class AlarmAction(val label: String) { SORUMLU_ATA("Sorumlu Ata"), MUSTERIYI_ARA("Müşteriyi Ara"), TALEBI_GOR("Talebi Gör"), SIPARISI_AC("Siparişi Aç") }

    private fun lastEventAt(order: Order, status: OrderStatus): Long? = order.history.lastOrNull { it.status == status }?.at

    fun alarms(data: AppData, now: Long): List<Alarm> {
        val t = data.settings.alarms
        val hour = 3_600_000L
        val result = mutableListOf<Alarm>()
        data.orders.filter { it.status.isActive }.forEach { o ->
            val since = lastEventAt(o, o.status)
            if (o.status == OrderStatus.KALITE_KONTROL && since != null && now - since > t.qualityControlMaxHours * hour) {
                result += Alarm(o, "Kalite kontrolde ${ago(now - since)} bekliyor", Priority.YUKSEK, AlarmAction.SORUMLU_ATA)
            }
            if (o.status == OrderStatus.TESLIMATA_HAZIR && since != null && now - since > t.readyWaitMaxDays * 24 * hour) {
                result += Alarm(o, "Teslimata hazır • ${ago(now - since)} bekliyor", Priority.YUKSEK, AlarmAction.MUSTERIYI_ARA)
            }
            o.extras.filter { it.status == ApprovalStatus.ONAY_BEKLIYOR && it.requestedAt != null }.forEach { e ->
                val waited = now - e.requestedAt!!
                if (waited > t.extraApprovalMaxHours * hour) {
                    result += Alarm(o, "Ek işlem onayı bekliyor • ${ago(waited)}", Priority.ORTA, AlarmAction.TALEBI_GOR)
                }
            }
            o.promisedDeliveryAt?.let { due ->
                if (now > due) result += Alarm(o, "Söz verilen teslim tarihi geçti", Priority.YUKSEK, AlarmAction.MUSTERIYI_ARA)
                else if (due - now < t.dueSoonHours * hour && o.status.ordinal < OrderStatus.TESLIMATA_HAZIR.ordinal) {
                    result += Alarm(o, "Teslim tarihi yaklaşıyor, iş henüz hazır değil", Priority.ORTA, AlarmAction.SIPARISI_AC)
                }
            }
        }
        return result.sortedBy { it.priority.ordinal }
    }

    fun ago(ms: Long): String {
        val h = ms / 3_600_000
        return if (h >= 48) "${h / 24} gündür" else "$h saat"
    }

    // ---------------- Bugün ne yapmalıyım? ----------------

    data class Today(
        val newOrders: Int,
        val washing: Int,
        val ready: Int,
        val pendingBalance: Kurus,
        val notLoaded: Int,
        val tomorrowDeliveries: Int,
        val pendingApprovals: Int,
        val collectToday: Kurus,
        val readyWaiting: Int,
        val todayJobs: List<PlanEntry>,
    )

    fun today(data: AppData, today: LocalDate): Today {
        val active = data.orders.filter { it.status.isActive }
        val todayIso = today.toString()
        return Today(
            newOrders = data.orders.count { Format.localDate(it.createdAt) == today },
            washing = active.count { it.status == OrderStatus.YIKAMADA || it.status == OrderStatus.KURUTMADA },
            ready = active.count { it.status == OrderStatus.TESLIMATA_HAZIR },
            pendingBalance = Ledger.pendingCollections(data).sumOf { it.balance },
            notLoaded = routePieces(data, today).count { !it.loadedOnVehicle },
            tomorrowDeliveries = active.count { it.delivery?.date == today.plusDays(1).toString() },
            pendingApprovals = active.sumOf { o -> o.extras.count { it.status == ApprovalStatus.ONAY_BEKLIYOR } },
            collectToday = active.filter { it.delivery?.date == todayIso }.sumOf { Ledger.balance(data, it).coerceAtLeast(0) },
            readyWaiting = active.count { it.status == OrderStatus.TESLIMATA_HAZIR && it.delivery == null },
            todayJobs = dayPlan(data, today),
        )
    }

    // ---------------- Ekipman hazırlığı ----------------

    data class PrepStatus(
        val required: List<EquipmentItem>,
        val loaded: Set<String>,
        val machineIssue: MachineIssue?,
    ) {
        val missing: List<EquipmentItem> get() = required.filter { it.id !in loaded }
        val readyCount: Int get() = required.count { it.id in loaded }
        /** Eksik kalemler giderilmeden hazırlık tamamlanmaz. */
        val canComplete: Boolean get() = missing.isEmpty() && machineIssue == null
    }

    data class MachineIssue(val machine: Machine, val alternative: Machine?)

    fun requiredEquipment(data: AppData, order: Order): List<EquipmentItem> {
        val kinds = order.items.map { it.kind }.toSet()
        val petHas = order.pet?.presence == PetPresence.VAR
        val ids = data.templates.filter { it.kind in kinds }
            .flatMap { it.equipmentIds + if (petHas) it.petExtraIds else emptyList() }
            .distinct()
        return ids.mapNotNull { id -> data.equipment.firstOrNull { it.id == id } }
    }

    fun prepStatus(data: AppData, order: Order): PrepStatus {
        val prep = data.preps.firstOrNull { it.orderId == order.id } ?: JobPrep(order.id)
        val required = requiredEquipment(data, order)
        val departure = prep.departureMin ?: order.pickup?.startMin?.minus(45)
        val issue = required.mapNotNull { it.machineId }.firstNotNullOfOrNull { mid ->
            val chosen = prep.reservedMachineId?.let { r -> data.machines.firstOrNull { it.id == r } }
                ?: data.machines.firstOrNull { it.id == mid }
                ?: return@firstNotNullOfOrNull null
            if (machineAvailable(chosen, departure)) null
            else MachineIssue(chosen, data.machines.firstOrNull { it.id != chosen.id && machineAvailable(it, departure) && sameFamily(it, chosen) })
        }
        return PrepStatus(required, prep.loaded, issue)
    }

    private fun sameFamily(a: Machine, b: Machine) = a.name.substringBeforeLast(' ') == b.name.substringBeforeLast(' ')

    /** Ortak cihaz başka ekipteyse ve dönüşü çıkış saatine yetişmiyorsa kullanılamaz. */
    fun machineAvailable(m: Machine, departureMin: Int?): Boolean = when (m.status) {
        MachineStatus.DEPODA -> true
        MachineStatus.KULLANIMDA -> departureMin != null && m.expectedReturnMin != null && m.expectedReturnMin <= departureMin
        else -> false
    }
}

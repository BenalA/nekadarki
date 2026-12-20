package com.proyika.core

import kotlinx.serialization.Serializable

/*
 * Proyika veri modeli.
 * Para tutarları kuruş cinsinden Long olarak tutulur (₺1 = 100).
 * Tarih/saatler epoch milisaniye (Long), günler ISO "yyyy-MM-dd" metni olarak saklanır.
 */

typealias Kurus = Long

fun tl(lira: Long): Kurus = lira * 100

// ---------------------------------------------------------------------------
// Temel sözlükler
// ---------------------------------------------------------------------------

@Serializable
enum class ItemKind(val label: String) {
    HALI("Halı"),
    KOLTUK("Koltuk"),
    SANDALYE("Sandalye"),
    YATAK("Yatak"),
    DIGER("Diğer"),
}

@Serializable
enum class PricingUnit(val label: String) {
    M2("m²"),
    ADET("adet"),
    TAKIM("takım"),
    OTURUM("oturum"),
}

@Serializable
enum class CarpetType(val label: String) {
    MAKINE("Makine halısı"),
    SHAGGY("Shaggy"),
    EL_DOKUMA("El dokuması"),
    BAMBU("Bambu"),
    YUN("Yün"),
    DIGER("Diğer"),
}

@Serializable
enum class FabricType(val label: String) {
    DOKUMA("Dokuma"),
    KADIFE("Kadife"),
    KETEN("Keten"),
    DERI("Deri"),
    MIKRO("Mikrofiber"),
    DIGER("Diğer"),
}

/** Sipariş işlem süreci. Sıra, ekranlardaki zaman çizgisini takip eder. */
@Serializable
enum class OrderStatus(val label: String) {
    RANDEVU("Randevu / Alınacak"),
    TESLIM_ALINDI("Teslim Alındı"),
    KONTROL_EDILDI("Kontrol Edildi"),
    YIKAMADA("Yıkamada"),
    KURUTMADA("Kurutmada"),
    KALITE_KONTROL("Kalite Kontrol"),
    TESLIMATA_HAZIR("Teslimata Hazır"),
    TESLIM_EDILDI("Teslim Edildi"),
    IPTAL("İptal");

    val isActive: Boolean get() = this != TESLIM_EDILDI && this != IPTAL

    fun next(): OrderStatus? = when (this) {
        TESLIM_EDILDI, IPTAL -> null
        else -> entries[ordinal + 1].takeIf { it != IPTAL }
    }

    companion object {
        val flow: List<OrderStatus> = entries.filter { it != IPTAL }
    }
}

@Serializable
enum class DeliveryMode(val label: String) {
    ADRESTEN_ALIM("Adresten alım"),
    SUBEYE_GETIRIR("Müşteri getirir"),
    YERINDE("Yerinde yıkama"),
}

@Serializable
enum class PaymentMethod(val label: String) {
    NAKIT("Nakit"),
    KART("Kart"),
    HAVALE("Havale"),
}

@Serializable
enum class ExpenseCategory(val label: String) {
    PERSONEL("Personel"),
    YAKIT("Yakıt"),
    TEMIZLIK_URUNU("Temizlik Ürünleri"),
    BAKIM("Bakım / Tamir"),
    FASON("Fason yıkama"),
    DIGER("Diğer"),
}

@Serializable
enum class CustomerSource(val label: String) {
    BILINMIYOR("Bilinmiyor"),
    TAVSIYE("Tavsiye"),
    INSTAGRAM("Instagram reklamı"),
    GOOGLE("Google"),
    FACEBOOK("Facebook"),
    BROSUR("Broşür"),
    TABELA("Tabela / yoldan"),
    TEKRAR("Eski müşteri"),
}

// ---------------------------------------------------------------------------
// Müşteri
// ---------------------------------------------------------------------------

@Serializable
data class Address(
    val id: String,
    val label: String = "Ev",
    val district: String = "",
    val neighborhood: String = "",
    val line: String = "",
    val buildingId: String? = null,
    val unit: String? = null,
) {
    val short: String get() = listOf(neighborhood, district).filter { it.isNotBlank() }.joinToString(" / ")
}

@Serializable
data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val addresses: List<Address> = emptyList(),
    val notes: String = "",
    val source: CustomerSource = CustomerSource.BILINMIYOR,
    /** Müşteri hatırlatma/pazarlama mesajı istemiyor. */
    val contactOptOut: Boolean = false,
    val createdAt: Long = 0,
) {
    val initials: String
        get() = name.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }
}

// ---------------------------------------------------------------------------
// Sipariş
// ---------------------------------------------------------------------------

@Serializable
data class SofaDetail(
    /** Örn. "3+3+1+1". */
    val model: String = "3+3+1+1",
    val fabric: FabricType = FabricType.DOKUMA,
    val fixedCushions: Boolean = true,
    /** Bakım etiketi kontrol edildi mi? */
    val careLabelChecked: Boolean = false,
) {
    /** Modeldeki toplam oturum (kişi) sayısı: "3+3+1+1" -> 8. */
    val seats: Int get() = model.split('+').sumOf { part -> part.trim().takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}

@Serializable
data class OrderItem(
    val id: String,
    val kind: ItemKind,
    val description: String = kind.label,
    val carpetType: CarpetType? = null,
    val widthM: Double? = null,
    val lengthM: Double? = null,
    val quantity: Int = 1,
    val unit: PricingUnit = PricingUnit.ADET,
    val unitPrice: Kurus = 0,
    val sofa: SofaDetail? = null,
    val color: String = "",
    val stainNote: String = "",
    val photos: List<String> = emptyList(),
)

@Serializable
enum class ApprovalStatus(val label: String) {
    TASLAK("Taslak"),
    ONAY_BEKLIYOR("Onay bekliyor"),
    ONAYLANDI("Onaylandı"),
    REDDEDILDI("Reddedildi"),
    IPTAL("İptal"),
}

/** Saçak onarımı gibi müşteri onayı gerektiren ek işlem. */
@Serializable
data class ExtraOperation(
    val id: String,
    val name: String,
    val price: Kurus,
    val pieceCode: String? = null,
    val photo: String? = null,
    val status: ApprovalStatus = ApprovalStatus.TASLAK,
    val requestedAt: Long? = null,
    val decidedAt: Long? = null,
)

/** İş başına doğrudan maliyetler (katkı hesabı için). */
@Serializable
data class DirectCosts(
    val washing: Kurus = 0,
    val transport: Kurus = 0,
    val packaging: Kurus = 0,
    val labor: Kurus = 0,
) {
    val total: Kurus get() = washing + transport + packaging + labor
}

@Serializable
data class StatusEvent(
    val status: OrderStatus,
    val at: Long,
    val by: String = "",
    val note: String = "",
)

/** Randevu: gün + dakika cinsinden başlangıç/bitiş (00:00'dan itibaren). */
@Serializable
data class TimeSlot(
    val date: String,
    val startMin: Int,
    val endMin: Int,
) {
    val label: String get() = "${hm(startMin)} – ${hm(endMin)}"

    companion object {
        fun hm(min: Int): String = "%02d:%02d".format(min / 60, min % 60)
    }
}

@Serializable
enum class PetPresence(val label: String) { YOK("Yok"), VAR("Var"), BILINMIYOR("Bilinmiyor") }

@Serializable
enum class PetSpecies(val label: String) { KEDI("Kedi"), KOPEK("Köpek"), DIGER("Diğer") }

@Serializable
enum class FurDensity(val label: String) { AZ("Az"), ORTA("Orta"), FAZLA("Fazla") }

@Serializable
enum class PetCondition(val label: String) {
    YOGUN_TUY("Yüzeyde yoğun tüy"),
    IDRAR("İdrar lekesi / kokusu"),
    KUSMUK("Kusmuk / mide lekesi"),
    DIGER("Diğer kirlenme"),
}

@Serializable
data class PetInfo(
    val presence: PetPresence = PetPresence.BILINMIYOR,
    val species: Set<PetSpecies> = emptySet(),
    val count: Int = 0,
    val furDensity: FurDensity? = null,
    val conditions: Set<PetCondition> = emptySet(),
    val affectedArea: String = "",
    val previousTreatment: String = "Bilinmiyor",
    val workdayNote: String = "",
)

@Serializable
data class QualityCheck(
    /** Koltuk ön kontrolü. */
    val careLabel: Boolean = false,
    val hiddenAreaTest: Boolean = false,
    val damagePhotos: Boolean = false,
    val applicationSuitable: Boolean = false,
    val preNote: String = "",
    val beforePhotos: List<String> = emptyList(),
    val afterPhotos: List<String> = emptyList(),
    val afterNote: String = "",
    val shareWithCustomer: Boolean = false,
    /** Tanıtımda kullanım ayrı izindir. */
    val marketingConsent: Boolean = false,
) {
    val preCheckComplete: Boolean get() = careLabel && hiddenAreaTest && damagePhotos && applicationSuitable
}

@Serializable
data class OperationChecklist(
    val countVerified: Boolean = false,
    val stainsRecorded: Boolean = false,
    val packagingDone: Boolean = false,
)

@Serializable
data class Order(
    val id: String,
    val code: String,
    val customerId: String,
    val addressId: String? = null,
    val items: List<OrderItem> = emptyList(),
    val pickup: TimeSlot? = null,
    val delivery: TimeSlot? = null,
    val deliveryMode: DeliveryMode = DeliveryMode.ADRESTEN_ALIM,
    val status: OrderStatus = OrderStatus.RANDEVU,
    val history: List<StatusEvent> = emptyList(),
    val assignee: String = "",
    val discount: Kurus = 0,
    val extras: List<ExtraOperation> = emptyList(),
    val costs: DirectCosts = DirectCosts(),
    val pet: PetInfo? = null,
    val quality: QualityCheck = QualityCheck(),
    val checklist: OperationChecklist = OperationChecklist(),
    val notes: String = "",
    val quoteId: String? = null,
    val buildingId: String? = null,
    val unitLabel: String? = null,
    /** Bu sipariş bir yeniden işlem kaydından açıldıysa. */
    val reworkId: String? = null,
    /** Vefa kuponu / indirim kodu kullanıldıysa. */
    val couponId: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    /** Ücretsiz tekrar işlemler vefa damgası kazandırmaz. */
    val isFreeRework: Boolean = false,
    /** Teslim tarihi sözü verildiyse (gecikme alarmı için). */
    val promisedDeliveryAt: Long? = null,
)

// ---------------------------------------------------------------------------
// Parça (halı pasaportu)
// ---------------------------------------------------------------------------

@Serializable
data class IntakeCondition(
    val fringeWear: Boolean = false,
    val tear: Boolean = false,
    val oldStain: Boolean = false,
    val note: String = "",
    val photos: List<String> = emptyList(),
    val recordedAt: Long? = null,
)

@Serializable
data class StorageLocation(
    val section: String,
    val slot: String,
) {
    val label: String get() = "$section Bölümü / $slot"
}

@Serializable
data class LocationMove(
    val location: StorageLocation,
    val at: Long,
    val by: String,
)

@Serializable
data class DryingCheck(
    val startedAt: Long? = null,
    val surfaceChecked: Boolean = false,
    val edgesChecked: Boolean = false,
    val readyForPacking: Boolean = false,
    val photos: List<String> = emptyList(),
) {
    /** Geçen süre tek başına kuruluk onayı değildir: tüm personel kontrolleri gerekir. */
    val canPack: Boolean get() = surfaceChecked && edgesChecked && readyForPacking
}

@Serializable
data class PieceEvent(
    val at: Long,
    val text: String,
    val by: String = "",
)

/** Evde yerleşim hafızası. */
@Serializable
data class RoomPlacement(
    val room: String = "Salon",
    val direction: String = "",
    val note: String = "",
    val photo: String? = null,
)

@Serializable
data class Piece(
    /** Örn. HALI-024-01. */
    val code: String,
    val orderId: String,
    val itemId: String,
    val kind: ItemKind,
    val carpetType: CarpetType? = null,
    val widthM: Double? = null,
    val lengthM: Double? = null,
    val color: String = "",
    val photo: String? = null,
    val intake: IntakeCondition = IntakeCondition(),
    val location: StorageLocation? = null,
    val moves: List<LocationMove> = emptyList(),
    val drying: DryingCheck = DryingCheck(),
    val placement: RoomPlacement? = null,
    val events: List<PieceEvent> = emptyList(),
    val deliveryVerified: Boolean = false,
    val loadedOnVehicle: Boolean = false,
    /** Hangi teslimat rotasına (gün) ait. */
    val routeDate: String? = null,
    /** Fason fabrikaya gönderildiyse sevkiyat id'si. */
    val factoryShipmentId: String? = null,
) {
    val areaM2: Double get() = (widthM ?: 0.0) * (lengthM ?: 0.0)
}

/** Koltuk minderi / parça eşleştirme (ev yerleşim hafızası). */
@Serializable
data class CushionMapping(
    val id: String,
    val orderId: String,
    val room: String,
    val sofaLabel: String,
    /** A1, A2, S1 ... A: oturum, S: sırt. */
    val partCode: String,
    val position: String,
    val photo: String? = null,
    val verifiedOnDelivery: Boolean = false,
)

// ---------------------------------------------------------------------------
// Tahsilat ve gider
// ---------------------------------------------------------------------------

@Serializable
data class Payment(
    val id: String,
    val orderId: String,
    val customerId: String,
    val amount: Kurus,
    val method: PaymentMethod,
    val at: Long,
    val note: String = "",
)

@Serializable
data class Expense(
    val id: String,
    val category: ExpenseCategory,
    val amount: Kurus,
    val at: Long,
    val note: String = "",
    val orderId: String? = null,
)

// ---------------------------------------------------------------------------
// Teklif
// ---------------------------------------------------------------------------

@Serializable
data class QuoteLine(
    val id: String,
    val name: String,
    val detail: String = "",
    val quantity: Double = 1.0,
    val unit: PricingUnit = PricingUnit.ADET,
    val unitPrice: Kurus,
    /** İsteğe bağlı kalemi müşteri seçebilir. */
    val optional: Boolean = false,
    val selected: Boolean = true,
    val kind: ItemKind = ItemKind.DIGER,
    val carpetType: CarpetType? = null,
)

@Serializable
enum class QuoteStatus(val label: String) {
    TASLAK("Taslak"),
    BEKLIYOR("Yanıt bekliyor"),
    ONAYLANDI("Onaylandı"),
    REDDEDILDI("Reddedildi"),
    SURESI_DOLDU("Süresi doldu"),
}

@Serializable
data class Quote(
    val id: String,
    val code: String,
    val customerId: String,
    val lines: List<QuoteLine> = emptyList(),
    val discount: Kurus = 0,
    val validityDays: Int = 3,
    val status: QuoteStatus = QuoteStatus.TASLAK,
    val createdAt: Long = 0,
    val sentAt: Long? = null,
    val remindersSent: List<Long> = emptyList(),
    val decidedAt: Long? = null,
    val orderId: String? = null,
    val estimatedCost: DirectCosts = DirectCosts(),
    /** Maliyet altı fiyata gerekçeyle devam edildiyse. */
    val belowCostReason: String = "",
)

@Serializable
data class ReminderRules(
    val enabled: Boolean = true,
    val firstAfterHours: Int = 24,
    val secondAfterHours: Int = 72,
    val maxMessages: Int = 2,
    val windowStartMin: Int = 9 * 60,
    val windowEndMin: Int = 18 * 60,
    val messageTemplate: String = "Merhaba {ad}, teklifinizle ilgili sorunuz varsa yardımcı olabiliriz.",
)

// ---------------------------------------------------------------------------
// Günlük operasyon
// ---------------------------------------------------------------------------

@Serializable
enum class PromiseKind(val label: String) {
    ARAMA("Arama"),
    SAAT("Saat"),
    TESLIMAT("Teslimat"),
    DIGER("Diğer"),
}

/** Müşteriye verilen söz (ör. "Gelmeden 30 dakika önce ara"). */
@Serializable
data class CustomerPromise(
    val id: String,
    val customerId: String,
    val orderId: String? = null,
    val text: String,
    val kind: PromiseKind = PromiseKind.DIGER,
    val date: String,
    val done: Boolean = false,
)

/** Apartmandan toplu alım: her dairenin hesabı ayrı sipariş olarak tutulur. */
@Serializable
data class Building(
    val id: String,
    val name: String,
    val district: String = "",
    val neighborhood: String = "",
)

// ---------------------------------------------------------------------------
// Tekrar işlem
// ---------------------------------------------------------------------------

@Serializable
data class Rework(
    val id: String,
    val originalOrderId: String,
    val pieceCode: String? = null,
    val reason: String,
    val description: String,
    val photos: List<String> = emptyList(),
    val extraCost: Kurus = 0,
    val chargeCustomer: Kurus = 0,
    val responsible: String,
    val createdAt: Long,
    val newOrderId: String? = null,
)

// ---------------------------------------------------------------------------
// Stok, makine, ekipman
// ---------------------------------------------------------------------------

@Serializable
data class StockMovement(
    val at: Long,
    /** Giriş pozitif, çıkış negatif. */
    val quantity: Double,
    val note: String = "",
)

@Serializable
data class Material(
    val id: String,
    val name: String,
    val unit: String,
    val minLevel: Double,
    val movements: List<StockMovement> = emptyList(),
) {
    val current: Double get() = movements.sumOf { it.quantity }
    val isLow: Boolean get() = current < minLevel
}

@Serializable
enum class MachineStatus(val label: String) {
    DEPODA("Depoda"),
    KULLANIMDA("Kullanımda"),
    BAKIMDA("Bakımda"),
    ARIZALI("Arızalı"),
}

@Serializable
data class MaintenanceRecord(
    val at: Long,
    val text: String,
    val by: String = "",
    val isFault: Boolean = false,
)

@Serializable
data class Machine(
    val id: String,
    val name: String,
    val status: MachineStatus = MachineStatus.DEPODA,
    val holder: String? = null,
    /** Kullanımdaysa tahmini dönüş (gün içi dakika). */
    val expectedReturnMin: Int? = null,
    val lastMaintenance: String? = null,
    val nextCheck: String? = null,
    val checklist: List<String> = listOf("Hortum ve bağlantılar", "Filtre kontrolü", "Kablo ve gövde kontrolü"),
    val records: List<MaintenanceRecord> = emptyList(),
    val location: String = "",
)

@Serializable
data class EquipmentItem(
    val id: String,
    val name: String,
    val location: String = "",
    /** Bu kalem bir makineye karşılık geliyorsa (ortak cihaz). */
    val machineId: String? = null,
    val inStock: Boolean = true,
)

/** İşletmenin hizmet şablonu: hizmet türüne göre gerekli ekipman listesi. */
@Serializable
data class EquipmentTemplate(
    val kind: ItemKind,
    val equipmentIds: List<String>,
    /** Evcil hayvan kaydı varsa eklenecek kontrol önerileri. */
    val petExtraIds: List<String> = emptyList(),
)

@Serializable
data class JobPrep(
    val orderId: String,
    val loaded: Set<String> = emptySet(),
    val reservedMachineId: String? = null,
    val departureMin: Int? = null,
    val purchaseList: List<PurchaseItem> = emptyList(),
    val customerQuestions: List<String> = emptyList(),
)

@Serializable
data class PurchaseItem(
    val name: String,
    val have: String = "0",
    val need: String = "1",
    val pendingReview: Boolean = false,
)

// ---------------------------------------------------------------------------
// Fason yıkama
// ---------------------------------------------------------------------------

@Serializable
data class Factory(
    val id: String,
    val name: String,
    /** Halı türüne göre m² fiyatı. */
    val prices: Map<CarpetType, Kurus> = emptyMap(),
    val phone: String = "",
)

@Serializable
data class ShipmentLine(
    val carpetType: CarpetType,
    val areaM2: Double,
    val pieceCount: Int,
    /** Gönderim anındaki fabrika fiyatı (sonradan fiyat değişse de hesap bozulmaz). */
    val unitPrice: Kurus,
) {
    val total: Kurus get() = Math.round(areaM2 * unitPrice)
}

@Serializable
data class FactoryShipment(
    val id: String,
    val code: String,
    val factoryId: String,
    val at: Long,
    val lines: List<ShipmentLine>,
    val pieceCodes: List<String> = emptyList(),
    val note: String = "",
) {
    val areaM2: Double get() = lines.sumOf { it.areaM2 }
    val pieceCount: Int get() = lines.sumOf { it.pieceCount }
    val total: Kurus get() = lines.sumOf { it.total }
}

@Serializable
data class FactoryReturn(
    val id: String,
    val factoryId: String,
    val shipmentId: String? = null,
    val areaM2: Double,
    val pieceCount: Int = 0,
    val at: Long,
)

@Serializable
data class FactoryPayment(
    val id: String,
    val factoryId: String,
    val amount: Kurus,
    val at: Long,
    val note: String = "",
)

// ---------------------------------------------------------------------------
// Müşteri tarafı: vefa, hediye, bakım cüzdanı, destek
// ---------------------------------------------------------------------------

@Serializable
data class LoyaltySettings(
    val stampsForReward: Int = 5,
    val rewardAmount: Kurus = tl(250),
    val rewardMinOrder: Kurus = tl(1500),
    val rewardValidDays: Int = 90,
    val returningDiscountPercent: Int = 10,
    val returningDiscountMax: Kurus = tl(300),
    val returningDiscountUntil: String = "",
)

@Serializable
data class Coupon(
    val id: String,
    val customerId: String,
    val amount: Kurus,
    val minOrder: Kurus,
    val issuedAt: Long,
    val validDays: Int,
    val usedOrderId: String? = null,
)

@Serializable
data class GiftService(
    val id: String,
    val code: String,
    val giverCustomerId: String?,
    val giverName: String,
    val recipientName: String,
    val recipientPhone: String = "",
    val service: String,
    val scope: String,
    val price: Kurus,
    val region: String,
    val message: String = "",
    val purchasedAt: Long,
    val validDays: Int = 90,
    val paid: Boolean = false,
    val requestedSlot: TimeSlot? = null,
    val requestedAddress: String = "",
    val usedOrderId: String? = null,
)

@Serializable
data class Entitlement(
    val kind: ItemKind,
    val unit: PricingUnit,
    val total: Double,
    val used: Double = 0.0,
) {
    val remaining: Double get() = (total - used).coerceAtLeast(0.0)
}

@Serializable
data class CarePackage(
    val id: String,
    val customerId: String,
    val name: String,
    val startDate: String,
    val endDate: String,
    val entitlements: List<Entitlement>,
    val usages: List<PieceEvent> = emptyList(),
)

@Serializable
enum class SupportCategory(val label: String) { LEKE("Leke"), KOKU("Koku"), TESLIMAT("Teslimat"), DIGER("Diğer") }

@Serializable
data class SupportTicket(
    val id: String,
    val orderId: String,
    val category: SupportCategory?,
    val rating: Int?,
    val satisfied: Boolean?,
    val description: String,
    val photos: List<String> = emptyList(),
    val createdAt: Long,
    val resolved: Boolean = false,
)

// ---------------------------------------------------------------------------
// Ayarlar ve senkron
// ---------------------------------------------------------------------------

@Serializable
data class Tariff(
    val carpetPerM2: Map<CarpetType, Kurus> = mapOf(
        CarpetType.MAKINE to tl(100),
        CarpetType.SHAGGY to tl(130),
        CarpetType.EL_DOKUMA to tl(180),
        CarpetType.BAMBU to tl(150),
        CarpetType.YUN to tl(160),
        CarpetType.DIGER to tl(100),
    ),
    /** Koltukta oturum (kişi) başı fiyat: 3+3+1+1 = 8 oturum × 300 = ₺2.400. */
    val sofaPerSeat: Kurus = tl(300),
    val chairEach: Kurus = tl(150),
    val mattressDouble: Kurus = tl(900),
    val mattressSingle: Kurus = tl(600),
)

@Serializable
data class AlarmThresholds(
    val qualityControlMaxHours: Int = 24,
    val readyWaitMaxDays: Int = 2,
    val extraApprovalMaxHours: Int = 12,
    val dueSoonHours: Int = 24,
)

@Serializable
data class Settings(
    val businessName: String = "Proyika Halı ve Koltuk Yıkama",
    val userName: String = "Benal",
    val staff: List<String> = listOf("Benal", "Emre", "Zeynep", "İlker"),
    val tariff: Tariff = Tariff(),
    val reminderRules: ReminderRules = ReminderRules(),
    val loyalty: LoyaltySettings = LoyaltySettings(),
    val alarms: AlarmThresholds = AlarmThresholds(),
    val trackingBaseUrl: String = "https://nekadarki.com/takip/",
    val sections: List<String> = listOf("A", "B", "C", "D"),
)

/** Çevrimdışı çalışma: eşitlenmemiş yerel değişiklik kaydı. */
@Serializable
data class ChangeRecord(
    val id: String,
    val at: Long,
    val entity: String,
    val entityId: String,
    val summary: String,
    val synced: Boolean = false,
    val conflict: Boolean = false,
)

/** Uygulamanın tüm yerel verisi. */
@Serializable
data class AppData(
    val schemaVersion: Int = 1,
    val customers: List<Customer> = emptyList(),
    val orders: List<Order> = emptyList(),
    val pieces: List<Piece> = emptyList(),
    val cushions: List<CushionMapping> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val quotes: List<Quote> = emptyList(),
    val promises: List<CustomerPromise> = emptyList(),
    val buildings: List<Building> = emptyList(),
    val reworks: List<Rework> = emptyList(),
    val materials: List<Material> = emptyList(),
    val machines: List<Machine> = emptyList(),
    val equipment: List<EquipmentItem> = emptyList(),
    val templates: List<EquipmentTemplate> = emptyList(),
    val preps: List<JobPrep> = emptyList(),
    val factories: List<Factory> = emptyList(),
    val shipments: List<FactoryShipment> = emptyList(),
    val factoryReturns: List<FactoryReturn> = emptyList(),
    val factoryPayments: List<FactoryPayment> = emptyList(),
    val coupons: List<Coupon> = emptyList(),
    val gifts: List<GiftService> = emptyList(),
    val carePackages: List<CarePackage> = emptyList(),
    val tickets: List<SupportTicket> = emptyList(),
    val changes: List<ChangeRecord> = emptyList(),
    val settings: Settings = Settings(),
    val lastSyncAt: Long? = null,
    val counters: Map<String, Int> = emptyMap(),
)

package com.proyika.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.proyika.app.Routes
import com.proyika.app.data.Device
import com.proyika.app.ui.*
import com.proyika.app.ui.Badge
import com.proyika.app.ui.Divider
import com.proyika.core.*
import java.time.LocalDate

// ---------------------------------------------------------------------------
// Müşteri Takip Sayfası (uygulama indirmeden açılan bağlantının önizlemesi)
// ---------------------------------------------------------------------------

@Composable
fun TrackingPreviewScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val context = LocalContext.current
    val o = d.order(orderId) ?: return
    val c = d.customer(o.customerId)
    val total = Ledger.orderTotal(d, o)
    val balance = Ledger.balance(d, o)
    val link = "${d.settings.trackingBaseUrl}${o.code}"
    val steps = listOf(
        "Alındı" to o.history.firstOrNull { it.status == OrderStatus.TESLIM_ALINDI }?.at,
        "Yıkandı" to o.history.firstOrNull { it.status == OrderStatus.KURUTMADA }?.at,
        "Kurutuluyor" to o.history.firstOrNull { it.status == OrderStatus.KURUTMADA }?.at,
        "Teslimat" to o.history.firstOrNull { it.status == OrderStatus.TESLIM_EDILDI }?.at,
    )
    val stepIndex = when {
        o.status == OrderStatus.TESLIM_EDILDI -> 3
        o.status.ordinal >= OrderStatus.KURUTMADA.ordinal -> 2
        o.status.ordinal >= OrderStatus.YIKAMADA.ordinal -> 1
        o.status.ordinal >= OrderStatus.TESLIM_ALINDI.ordinal -> 0
        else -> -1
    }

    Screen("Müşteri Takip Sayfası", onBack, subtitle = "Müşterinin göreceği önizleme", bottomBar = {
        BottomActions {
            PrimaryButton("Bağlantıyı Gönder", Icons.Default.Send) { c?.let { Device.whatsapp(context, it.phone, trackingMessage(d, o)) } }
            SecondaryButton("Bağlantıyı Paylaş", Icons.Default.Share) { Device.shareText(context, link) }
        }
    }) {
        item { Note("Uygulama indirmeden: müşteri siparişini bu bağlantıdan takip eder. Web sayfası nekadarki.com tarafında yayınlanacak.", NoteKind.INFO) }
        item {
            SectionCard {
                Text("Merhaba ${c?.name?.split(" ")?.firstOrNull() ?: ""}", style = MaterialTheme.typography.titleLarge)
                Text("Halılarınızın son durumu aşağıdadır.", color = P.Muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("#${o.code}", fontWeight = FontWeight.Bold)
                        Text(orderSummary(o), color = P.Muted)
                    }
                    StatusBadge(o.status)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    steps.forEachIndexed { i, (label, at) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(if (i <= stepIndex) (if (i == stepIndex) P.Orange else P.Green) else P.GreySoft), contentAlignment = Alignment.Center) {
                                if (i < stepIndex) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Text(label, fontSize = 11.sp, fontWeight = if (i == stepIndex) FontWeight.Bold else FontWeight.Normal)
                            Text(at?.let { Format.dateTime(it).substringBeforeLast(' ').substringBeforeLast(' ') } ?: "", fontSize = 10.sp, color = P.Muted)
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Planlanan Teslimat", Icons.Default.Event) {
                Text(o.delivery?.let { "${Format.date(it.date)} • ${it.label}" } ?: "Henüz planlanmadı", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Saat değişirse bilgilendirilirsiniz.", color = P.Muted, fontSize = 13.sp)
            }
        }
        item {
            SectionCard("Kalan Ödeme", Icons.Default.CreditCard) {
                KeyValue("Sipariş Tutarı", Format.money(total))
                KeyValue("Kalan Ödeme", Format.money(balance.coerceAtLeast(0)), P.Orange, bold = true)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction("Teslimat Saatini Onayla", Icons.Default.Check, Modifier.weight(1f)) {}
                SmallAction("Değişiklik Talep Et", Icons.Default.EditCalendar, Modifier.weight(1f)) {}
            }
            Text("Bu düğmeler müşteri web sayfasında çalışır (önizleme).", color = P.Muted, fontSize = 12.sp)
        }
    }
}

// ---------------------------------------------------------------------------
// Hizmet Sonrası Takip (memnuniyet + destek talebi)
// ---------------------------------------------------------------------------

@Composable
fun FeedbackScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val o = d.order(orderId) ?: return
    var rating by remember { mutableIntStateOf(0) }
    var satisfied by remember { mutableStateOf<Boolean?>(null) }
    var cat by remember { mutableStateOf<SupportCategory?>(null) }
    var desc by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf(listOf<String>()) }
    var done by remember { mutableStateOf(false) }
    val existing = d.tickets.filter { it.orderId == o.id }

    Screen("Hizmet Sonrası Takip", onBack, subtitle = "#${o.code} • ${o.status.label}", bottomBar = {
        BottomActions {
            PrimaryButton(if (satisfied == true) "Değerlendirmeyi Kaydet" else "Destek Talebi Oluştur", Icons.Default.Send, enabled = rating > 0 || cat != null) {
                s.update { it.copy(tickets = it.tickets + SupportTicket(Actions.newId(), o.id, cat, rating.takeIf { r -> r > 0 }, satisfied, desc.trim(), photos, s.now, resolved = satisfied == true && cat == null)) }
                done = true
            }
        }
    }) {
        if (done) item { Note("Talebiniz sipariş kaydınızla birlikte incelenir.", NoteKind.OK, "Kaydedildi") }
        if (o.status != OrderStatus.TESLIM_EDILDI) item { Note("Bu sipariş henüz teslim edilmedi (${o.status.label}). Değerlendirme normalde teslimattan sonra istenir.", NoteKind.INFO) }
        item {
            SectionCard("Hizmetiniz nasıl geçti?", Icons.Default.Star) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { i ->
                        Icon(if (i <= rating) Icons.Default.Star else Icons.Default.StarBorder, "$i yıldız", tint = P.Orange, modifier = Modifier.size(40.dp).clickable { rating = i })
                    }
                }
                // Dar ekranda "Destek İstiyorum" iki satıra kaymasın diye alt alta.
                SecondaryButton("Memnunum", Icons.Default.SentimentSatisfied, color = if (satisfied == true) P.Orange else P.Text) { satisfied = true }
                SecondaryButton("Destek İstiyorum", Icons.Default.SupportAgent, color = if (satisfied == false) P.Orange else P.Text) { satisfied = false }
            }
        }
        if (satisfied == false) item {
            SectionCard("Sorun Bildir", Icons.Default.ReportProblem) {
                Text("Karşılaştığınız bir sorun varsa bizimle paylaşın.", color = P.Muted)
                Segmented(SupportCategory.entries, cat, { it.label }) { cat = it }
                PhotoStrip(photos, 4, onAdd = { photos = photos + it }, onRemove = { photos = photos - it })
                Field("Açıklama yazın", desc, { desc = it }, singleLine = false, maxLength = 500, placeholder = "Yaşadığınız durumu kısaca paylaşın.")
            }
        }
        if (existing.isNotEmpty()) item {
            SectionCard("Önceki kayıtlar", Icons.Default.History) {
                existing.forEach { t -> Text("${Format.dateTime(t.createdAt)} • ${t.rating?.let { "$it★ " } ?: ""}${t.category?.label ?: ""} ${t.description}", fontSize = 13.sp) }
            }
        }
    }
}

@Composable
fun TicketsScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val open = d.tickets.filter { !it.resolved }.sortedByDescending { it.createdAt }
    val closed = d.tickets.filter { it.resolved }.sortedByDescending { it.createdAt }
    Screen("Destek Talepleri", onBack) {
        if (d.tickets.isEmpty()) item { Empty("Destek talebi yok.") }
        (open + closed).forEach { t ->
            item(key = t.id) {
                val o = d.order(t.orderId)
                SectionCard(onClick = { o?.let { go(Routes.order(it.id)) } }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(o?.let { orderLine(d, it) } ?: "—", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (t.resolved) Badge("Çözüldü", P.Green, P.GreenSoft) else Badge(t.category?.label ?: "Açık", P.Red, P.RedSoft)
                    }
                    Text("${t.rating?.let { "$it★ • " } ?: ""}${t.description.ifBlank { "Açıklama yok" }}", fontSize = 13.sp)
                    Text(Format.dateTime(t.createdAt), color = P.Muted, fontSize = 12.sp)
                    if (!t.resolved) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallAction("Çözüldü", Icons.Default.Check) { s.update { it.copy(tickets = it.tickets.map { x -> if (x.id == t.id) x.copy(resolved = true) else x }) } }
                        if (o != null) SmallAction("Tekrar İşlem", Icons.Default.Replay) { go(Routes.rework(o.id)) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Vefa Kulübü
// ---------------------------------------------------------------------------

@Composable
fun LoyaltyScreen(customerId: String, onBack: () -> Unit, onRepeat: () -> Unit) {
    val d = appData()
    val s = store()
    val c = d.customer(customerId) ?: return
    val ls = d.settings.loyalty
    val card = Loyalty.card(d, c.id)
    val last = d.orders.filter { it.customerId == c.id && it.status == OrderStatus.TESLIM_EDILDI }.maxByOrNull { it.createdAt }
    val coupons = d.coupons.filter { it.customerId == c.id && Loyalty.couponValid(it, s.now) }
    val selected = remember { mutableStateListOf<String>().apply { last?.items?.map { it.id }?.let { addAll(it) } } }

    Screen("Vefa Kulübü", onBack, subtitle = "Eski müşteriye özel avantajlar ve kolay tekrar sipariş") {
        item {
            SectionCard(container = P.Dark) {
                Text("Yeniden hoş geldiniz, ${c.name.split(" ").first()}", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text(if (card.stamps > 0) "Vefa Üyesi • ${card.stamps} tamamlanan sipariş" else "Henüz tamamlanan ve ödenen sipariş yok", color = P.Orange)
                last?.let { Text("Son hizmet: ${Format.date(Format.localDate(it.createdAt))}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp) }
            }
        }
        item {
            SectionCard("Bir Sonraki Yıkamada", Icons.Default.LocalOffer, container = P.OrangeSoft) {
                Text("%${ls.returningDiscountPercent} İndirim", color = P.Orange, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Halı ve koltuk yıkamada • En fazla ${Format.money(ls.returningDiscountMax)}${if (ls.returningDiscountUntil.isNotBlank()) " • ${Format.date(ls.returningDiscountUntil)}'a kadar" else ""}", fontSize = 13.sp)
                Text("Diğer indirimlerle birleşmez. Kampanya koşulları Ayarlar'dan belirlenir.", color = P.Muted, fontSize = 12.sp)
            }
        }
        last?.let { o ->
            item {
                SectionCard("Aynı Hizmeti Yeniden Al", Icons.Default.Replay) {
                    Text("Önceki Siparişiniz: ${orderSummary(o)}", color = P.Muted)
                    o.items.forEach { it2 -> CheckRow(itemTitle(it2), it2.id in selected) { on -> if (on) selected += it2.id else selected -= it2.id } }
                    val items = o.items.filter { it.id in selected }.map { item ->
                        val (_, p) = Pricing.tariffPrice(d.settings.tariff, item.kind, item.carpetType)
                        item.copy(id = Actions.newId(), unitPrice = if (item.kind == ItemKind.YATAK || item.kind == ItemKind.DIGER) item.unitPrice else p, photos = emptyList(), stainNote = "")
                    }
                    val sub = Pricing.itemsSubtotal(items)
                    val disc = Loyalty.returningDiscount(ls, sub)
                    KeyValue("Güncel tarife ile ara toplam", Format.money(sub))
                    KeyValue("Vefa indirimi", "−${Format.money(disc)}", P.Orange)
                    TotalBar("Tahmini Toplam", Format.money(sub - disc))
                    Text("Güncel tarife kullanılır; ölçüler teslim alımda kontrol edilir.", color = P.Muted, fontSize = 12.sp)
                    PrimaryButton("Randevu Talebi Oluştur", Icons.Default.ChevronRight, enabled = items.isNotEmpty()) {
                        s.pendingDraft = Order("", "", c.id, o.addressId, items, discount = disc, notes = "Vefa: ${o.code} tekrar siparişi")
                        onRepeat()
                    }
                }
            }
        }
        item {
            SectionCard("Vefa Ödülleri", Icons.Default.WorkspacePremium) {
                Text("${card.inCurrentCard} / ${card.target} sipariş tamamlandı", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..card.target).forEach { i ->
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (i <= card.inCurrentCard) P.Orange else P.GreySoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Check, null, tint = Color.White)
                        }
                    }
                }
                Text("Ödülünüze ${card.remainingForNext} sipariş kaldı", color = P.Muted)
                Divider()
                Text("${ls.stampsForReward}. sipariş sonrası ${Format.money(ls.rewardAmount)} hizmet kuponu", fontWeight = FontWeight.SemiBold)
                Text("Sonraki siparişte geçerli • En az ${Format.money(ls.rewardMinOrder)} hizmet tutarı • Düzenlendikten sonra ${ls.rewardValidDays} gün geçerli • Diğer indirimlerle birleşmez", color = P.Muted, fontSize = 12.sp)
                Note("Tamamlanan ve ödenen her sipariş bir damga kazandırır; iptal ve ücretsiz tekrar işlemler sayılmaz.", NoteKind.INFO, "Nasıl kazanılır?")
                coupons.forEach { cp -> Badge("Geçerli kupon: ${Format.money(cp.amount)}", P.Green, P.GreenSoft, Icons.Default.Redeem) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Bakım Cüzdanı
// ---------------------------------------------------------------------------

@Composable
fun WalletScreen(customerId: String, onBack: () -> Unit, onBook: () -> Unit) {
    val d = appData()
    val s = store()
    val c = d.customer(customerId) ?: return
    val pkgs = d.carePackages.filter { it.customerId == c.id }
    var add by remember { mutableStateOf(false) }

    Screen("Bakım Cüzdanı", onBack, subtitle = c.name, bottomBar = { BottomActions { SecondaryButton("Paket Tanımla", Icons.Default.Add) { add = true } } }) {
        if (pkgs.isEmpty()) item { Empty("Tanımlı bakım paketi yok.") }
        pkgs.forEach { p ->
            item(key = p.id) {
                SectionCard(container = P.Dark) {
                    Text(p.name, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text("${Format.date(p.startDate)} – ${Format.date(p.endDate)}", color = Color.White.copy(alpha = 0.8f))
                }
                Spacer(Modifier.height(8.dp))
                SectionCard("Hizmet Haklarım", Icons.Default.AccountBalanceWallet) {
                    p.entitlements.forEach { e ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${e.kind.label} Yıkama", fontWeight = FontWeight.Bold)
                                Text("Toplam ${Format.number(e.total)} ${e.unit.label} • Kullanılan ${Format.number(e.used)}", color = P.Muted, fontSize = 13.sp)
                                LinearProgressIndicator(progress = { if (e.total == 0.0) 0f else (e.used / e.total).toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), color = P.Orange, trackColor = P.GreySoft, gapSize = 0.dp, drawStopIndicator = {})
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Kalan", color = P.Muted, fontSize = 12.sp)
                                Text("${Format.number(e.remaining)} ${e.unit.label}", color = P.Orange, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                        }
                    }
                    Text("Son Kullanımlar", fontWeight = FontWeight.SemiBold)
                    p.usages.reversed().take(5).forEach { u -> Text("${Format.date(Format.localDate(u.at))} • ${u.text}", fontSize = 13.sp) }
                    Note("Haklar tamamlanan hizmetten sonra düşer.", NoteKind.INFO)
                    PrimaryButton("Haklarımla Randevu Al", Icons.Default.Event) {
                        s.pendingDraft = Order("", "", c.id, c.addresses.firstOrNull()?.id, emptyList(), notes = "Bakım paketi: ${p.name}")
                        onBook()
                    }
                }
            }
        }
    }

    if (add) {
        var name by remember { mutableStateOf("Yıllık Ev Bakım Paketi") }
        var m2 by remember { mutableStateOf("40") }
        var sets by remember { mutableStateOf("1") }
        AlertDialog(
            onDismissRequest = { add = false },
            title = { Text("Bakım Paketi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Paket adı", name, { name = it })
                    Field("Halı hakkı (m²)", m2, { m2 = it }, keyboard = KeyboardType.Decimal)
                    Field("Koltuk hakkı (takım)", sets, { sets = it }, keyboard = KeyboardType.Number)
                    Text("Süre: bugünden itibaren 1 yıl", color = P.Muted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val ents = listOfNotNull(
                        Format.parseDecimal(m2)?.takeIf { it > 0 }?.let { Entitlement(ItemKind.HALI, PricingUnit.M2, it) },
                        sets.toIntOrNull()?.takeIf { it > 0 }?.let { Entitlement(ItemKind.KOLTUK, PricingUnit.TAKIM, it.toDouble()) },
                    )
                    s.update { it.copy(carePackages = it.carePackages + CarePackage(Actions.newId(), c.id, name.trim(), s.today.toString(), s.today.plusYears(1).minusDays(1).toString(), ents)) }
                    add = false
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { add = false }) { Text("Vazgeç") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Hediye Hizmet
// ---------------------------------------------------------------------------

@Composable
fun GiftsScreen(onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    var create by remember { mutableStateOf(false) }

    Screen("Hediye Hizmet", onBack, subtitle = "Sevdiklerinize temiz yaşam alanları hediye edin", bottomBar = {
        BottomActions { PrimaryButton("Temizlik Hediye Et", Icons.Default.CardGiftcard) { create = true } }
    }) {
        if (d.gifts.isEmpty()) item { Empty("Hediye kaydı yok.") }
        d.gifts.sortedByDescending { it.purchasedAt }.forEach { g ->
            item(key = g.id) {
                val expires = Loyalty.giftExpiresAt(g)
                val expired = s.now > expires
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CardGiftcard, null, tint = P.Orange, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${g.service} • ${g.code}", fontWeight = FontWeight.Bold)
                            Text("${g.giverName} → ${g.recipientName} • ${g.scope}", color = P.Muted, fontSize = 13.sp)
                            Text("Son kullanım: ${Format.date(Format.localDate(expires))} • ${g.region}", color = P.Muted, fontSize = 12.sp)
                        }
                        when {
                            g.usedOrderId != null -> Badge("Kullanıldı", P.Green, P.GreenSoft)
                            expired -> Badge("Süresi doldu", P.Red, P.RedSoft)
                            !g.paid -> Badge("Ödeme bekliyor", P.Amber, P.AmberSoft)
                            else -> Badge("Kullanılmadı", P.Orange, P.OrangeSoft)
                        }
                    }
                    if (g.message.isNotBlank()) Text("“${g.message}”", fontSize = 13.sp)
                    KeyValue("Fiyat", Format.money(g.price))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!g.paid) SmallAction("Ödendi", Icons.Default.Payments) { s.update { it.copy(gifts = it.gifts.map { x -> if (x.id == g.id) x.copy(paid = true) else x }) } }
                        if (g.paid && g.usedOrderId == null) SmallAction("Hediye bağlantısını gönder", Icons.Default.Send) {
                            Device.shareText(context, "Size bir temizlik hediyesi var! ${g.giverName} tarafından: ${g.service} (${g.scope}). Hediye kodu: ${g.code}. Son kullanım: ${Format.date(Format.localDate(expires))}. Randevu: ${d.settings.trackingBaseUrl}hediye/${g.code}")
                        }
                    }
                    Text("1 hizmet hakkı • Satın alımdan itibaren ${g.validDays} gün • Ek parçalar ayrıca teklif edilir. Talep, işletme onayıyla kesinleşir.", color = P.Muted, fontSize = 12.sp)
                }
            }
        }
    }

    if (create) {
        var giver by remember { mutableStateOf<String?>(d.customers.firstOrNull()?.id) }
        var recipient by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var service by remember { mutableStateOf("Koltuk yıkama") }
        var scope by remember { mutableStateOf("3+3+1+1 takım • Standart kumaş") }
        var price by remember { mutableStateOf("2400") }
        var region by remember { mutableStateOf("Çankaya") }
        var msg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { create = false },
            title = { Text("Temizlik Hediye Et") },
            text = {
                Column(Modifier.heightIn(max = 520.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Select("Hizmet", service, listOf("Koltuk yıkama", "Halı yıkama", "Yatak yıkama"), { it }) { service = it }
                    Field("Kapsam", scope, { scope = it })
                    Field("Fiyat", price, { price = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                    Select("Hediye eden", giver, d.customers.map { it.id }, { d.customer(it)?.name ?: "" }) { giver = it }
                    Field("Hediye alacak", recipient, { recipient = it })
                    Field("Alıcı telefonu", phone, { phone = it }, keyboard = KeyboardType.Phone)
                    Field("Hizmet bölgesi", region, { region = it })
                    Field("Hediye mesajı", msg, { msg = it }, singleLine = false, maxLength = 160)
                }
            },
            confirmButton = {
                TextButton(enabled = recipient.isNotBlank(), onClick = {
                    s.update { data ->
                        val n = (data.counters["gift"] ?: 1000) + 1
                        data.copy(
                            counters = data.counters + ("gift" to n),
                            gifts = data.gifts + GiftService(Actions.newId(), "HD-$n", giver, data.customer(giver)?.name ?: "", recipient.trim(), phone.trim(), service, scope.trim(), Format.parseMoney(price) ?: 0, region.trim(), msg.trim(), s.now),
                        )
                    }
                    create = false
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { create = false }) { Text("Vazgeç") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Ayarlar
// ---------------------------------------------------------------------------

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    var st by remember { mutableStateOf(d.settings) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val prices = remember { mutableStateMapOf<CarpetType, String>().apply { st.tariff.carpetPerM2.forEach { (k, v) -> put(k, Format.moneyInput(v)) } } }
    var seat by remember { mutableStateOf(Format.moneyInput(st.tariff.sofaPerSeat)) }
    var chair by remember { mutableStateOf(Format.moneyInput(st.tariff.chairEach)) }
    var md by remember { mutableStateOf(Format.moneyInput(st.tariff.mattressDouble)) }
    var ms by remember { mutableStateOf(Format.moneyInput(st.tariff.mattressSingle)) }
    var staff by remember { mutableStateOf(st.staff.joinToString(", ")) }

    fun save() {
        val tariff = st.tariff.copy(
            carpetPerM2 = prices.mapNotNull { (k, v) -> Format.parseMoney(v)?.let { k to it } }.toMap(),
            sofaPerSeat = Format.parseMoney(seat) ?: st.tariff.sofaPerSeat,
            chairEach = Format.parseMoney(chair) ?: st.tariff.chairEach,
            mattressDouble = Format.parseMoney(md) ?: st.tariff.mattressDouble,
            mattressSingle = Format.parseMoney(ms) ?: st.tariff.mattressSingle,
        )
        val ns = st.copy(tariff = tariff, staff = staff.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { st.staff })
        s.update { it.copy(settings = ns) }
        st = ns
    }

    Screen("Ayarlar", onBack, bottomBar = { BottomActions { PrimaryButton("Kaydet", Icons.Default.Save) { save(); onBack() } } }) {
        item {
            SectionCard("İşletme", Icons.Default.Store) {
                Field("İşletme adı", st.businessName, { st = st.copy(businessName = it) })
                Field("Kullanıcı adı (sizin adınız)", st.userName, { st = st.copy(userName = it) })
                Field("Personel (virgülle)", staff, { staff = it })
                Field("Müşteri takip bağlantısı", st.trackingBaseUrl, { st = st.copy(trackingBaseUrl = it) })
            }
        }
        item {
            SectionCard("Kayıtlı Tarife", Icons.Default.PriceChange) {
                CarpetType.entries.forEach { t -> Field("${t.label} (₺/m²)", prices[t] ?: "", { prices[t] = it }, keyboard = KeyboardType.Decimal) }
                Field("Koltuk • oturum başı (₺)", seat, { seat = it }, keyboard = KeyboardType.Decimal)
                Field("Sandalye • adet (₺)", chair, { chair = it }, keyboard = KeyboardType.Decimal)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Çift yatak", md, { md = it }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("Tek yatak", ms, { ms = it }, Modifier.weight(1f), KeyboardType.Decimal)
                }
                Text("Fiyatlar örnektir; kendi tarifenizi girin.", color = P.Muted, fontSize = 12.sp)
            }
        }
        item {
            SectionCard("Vefa Kulübü Koşulları", Icons.Default.WorkspacePremium) {
                val l = st.loyalty
                Select("Ödül için sipariş", l.stampsForReward, listOf(3, 4, 5, 6, 8, 10), { "$it sipariş" }) { st = st.copy(loyalty = l.copy(stampsForReward = it)) }
                Field("Ödül kuponu (₺)", Format.moneyInput(l.rewardAmount), { v -> Format.parseMoney(v)?.let { st = st.copy(loyalty = l.copy(rewardAmount = it)) } }, keyboard = KeyboardType.Decimal)
                Field("Kupon için en az tutar (₺)", Format.moneyInput(l.rewardMinOrder), { v -> Format.parseMoney(v)?.let { st = st.copy(loyalty = l.copy(rewardMinOrder = it)) } }, keyboard = KeyboardType.Decimal)
                Select("Eski müşteri indirimi", l.returningDiscountPercent, listOf(0, 5, 10, 15, 20), { "%$it" }) { st = st.copy(loyalty = l.copy(returningDiscountPercent = it)) }
                Field("İndirim üst sınırı (₺)", Format.moneyInput(l.returningDiscountMax), { v -> Format.parseMoney(v)?.let { st = st.copy(loyalty = l.copy(returningDiscountMax = it)) } }, keyboard = KeyboardType.Decimal)
            }
        }
        item {
            SectionCard("Veri", Icons.Default.Storage) {
                Text("${d.customers.size} müşteri • ${d.orders.size} sipariş • ${d.pieces.size} parça", color = P.Muted)
                SecondaryButton("Yedeği Paylaş (JSON)", Icons.Default.Backup) { Device.shareFile(context, "proyika-yedek-${LocalDate.now()}.json", s.exportJson(), "application/json") }
                SecondaryButton("Örnek Verileri Yükle", Icons.Default.Restore, color = P.Text) { confirm = "sample" }
                SecondaryButton("Tüm Verileri Sil", Icons.Default.DeleteForever, color = P.Red) { confirm = "clear" }
                Note("Ekranlardaki isimler, tutarlar ve fiyatlar örnektir.", NoteKind.INFO)
                Text("Uygulama sürümü: ${com.proyika.app.BuildConfig.VERSION_NAME}", color = P.Muted, fontSize = 12.sp)
            }
        }
    }
    confirm?.let { what ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (what == "clear") "Tüm veriler silinsin mi?" else "Örnek veriler yüklensin mi?") },
            text = { Text("Mevcut kayıtların yerini alır. Önce yedek almanız önerilir. Bu işlem geri alınamaz.") },
            confirmButton = { TextButton(onClick = { if (what == "clear") s.clearAll() else s.resetToSample(); confirm = null; onBack() }) { Text("Onayla", color = P.Red) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Vazgeç") } },
        )
    }
}

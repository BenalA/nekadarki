package com.proyika.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import java.time.YearMonth

// ---------------------------------------------------------------------------
// Teklif Takibi (işletme ekranı)
// ---------------------------------------------------------------------------

@Composable
fun QuotesScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    LaunchedEffect(Unit) { s.update { Actions.expireQuotes(it, s.now) } }
    var tab by remember { mutableStateOf(QuoteStatus.BEKLIYOR) }
    val list = d.quotes.filter { it.status == tab }.sortedByDescending { it.sentAt ?: it.createdAt }
    val rules = d.settings.reminderRules

    Screen(
        "Teklif Takibi", onBack,
        actions = { IconButton(onClick = { go(Routes.REMINDER_RULES) }) { Icon(Icons.Default.Settings, "Takip kuralları") } },
        bottomBar = { BottomActions { PrimaryButton("Teklif Hazırla", Icons.Default.Add) { go(Routes.NEW_QUOTE) } } },
    ) {
        item {
            Segmented(listOf(QuoteStatus.BEKLIYOR, QuoteStatus.ONAYLANDI, QuoteStatus.REDDEDILDI, QuoteStatus.SURESI_DOLDU, QuoteStatus.TASLAK), tab, { st ->
                val n = d.quotes.count { it.status == st }
                when (st) { QuoteStatus.BEKLIYOR -> "Bekleyen ($n)"; QuoteStatus.ONAYLANDI -> "Onaylanan"; QuoteStatus.REDDEDILDI -> "Reddedilen"; QuoteStatus.SURESI_DOLDU -> "Süresi dolan"; else -> "Taslak ($n)" }
            }) { tab = it }
        }
        if (list.isEmpty()) item { Empty("Bu durumda teklif yok.") }
        list.forEach { q ->
            item(key = q.id) {
                val c = d.customer(q.customerId)
                val next = QuoteFollowup.next(q, c, rules, s.now)
                SectionCard(onClick = { go(Routes.quote(q.id)) }) {
                    ListRow("${c?.name ?: "—"} • ${q.code}", "${Format.money(Pricing.quoteTotal(q))} • ${q.status.label}", leadingText = c?.initials ?: "?")
                    q.sentAt?.let { Text("Gönderim: ${Format.dateTime(it)} • ${q.remindersSent.size} hatırlatma", color = P.Muted, fontSize = 12.sp) }
                    if (q.status == QuoteStatus.BEKLIYOR) when (next) {
                        is QuoteFollowup.Next.At -> {
                            val due = next.at <= s.now
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (due) "${next.index}. hatırlatma zamanı geldi" else "${next.index}. hatırlatma: ${Format.dateTime(next.at)}", color = if (due) P.Orange else P.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                if (due && c != null) TextButton(onClick = {
                                    Device.whatsapp(context, c.phone, QuoteFollowup.message(rules, c))
                                    s.update { Actions.updateQuote(it, q.copy(remindersSent = q.remindersSent + s.now), s.now, "Hatırlatma gönderildi") }
                                }) { Text("Gönder", color = P.Orange) }
                            }
                        }
                        is QuoteFollowup.Next.Stopped -> Text("Takip durdu: ${next.reason.label}", color = P.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        if (tab == QuoteStatus.BEKLIYOR) item {
            StatTile("Bekleyen Teklif Tutarı", Format.money(list.sumOf { Pricing.quoteTotal(it) }), Icons.Default.BarChart, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ---------------------------------------------------------------------------
// Teklif Hazırla / düzenle (+ müşteri önizlemesi, fiyat alt sınırı)
// ---------------------------------------------------------------------------

@Composable
fun QuoteEditScreen(quoteId: String?, go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val existing = quoteId?.let { id -> d.quotes.firstOrNull { it.id == id } }
    var q by remember(existing?.id) {
        mutableStateOf(existing ?: Quote("", "", d.customers.firstOrNull()?.id ?: "", estimatedCost = DirectCosts()))
    }
    var discount by remember(existing?.id) { mutableStateOf(if (q.discount > 0) Format.moneyInput(q.discount) else "") }
    var preview by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf(q.belowCostReason) }
    var addOpen by remember { mutableStateOf(false) }
    val c = d.customer(q.customerId)
    val current = q.copy(discount = Format.parseMoney(discount) ?: 0)
    val total = Pricing.quoteTotal(current)
    val floor = Pricing.floorCheck(total, q.estimatedCost)
    val editable = q.status == QuoteStatus.TASLAK || q.status == QuoteStatus.BEKLIYOR

    fun persist(status: QuoteStatus? = null, sent: Boolean = false): Quote {
        var saved = current.copy(belowCostReason = reason, status = status ?: current.status, sentAt = if (sent) s.now else current.sentAt)
        s.update { data ->
            if (saved.id.isBlank()) {
                val (d2, created) = Actions.createQuote(data, saved, s.now)
                saved = created; d2
            } else Actions.updateQuote(data, saved, s.now, "Teklif güncellendi")
        }
        q = saved
        return saved
    }

    Screen(
        if (existing == null) "Teklif Hazırla" else "Teklif ${q.code}", onBack,
        actions = { IconButton(onClick = { preview = !preview }) { Icon(Icons.Default.Visibility, "Önizleme") } },
        bottomBar = {
            BottomActions {
                when (q.status) {
                    QuoteStatus.TASLAK -> PrimaryButton("Müşteriye Gönder", Icons.Default.Send, enabled = q.lines.isNotEmpty() && c != null && (!floor.belowCost || reason.isNotBlank())) {
                        val saved = persist(QuoteStatus.BEKLIYOR, sent = true)
                        c?.let { Device.whatsapp(context, it.phone, quoteText(d, saved)) }
                    }
                    QuoteStatus.BEKLIYOR -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton("Onaylandı", Icons.Default.Check, modifier = Modifier.weight(1f)) {
                                val saved = persist()
                                var orderId: String? = null
                                s.update { data -> val (d2, o) = Actions.approveQuote(data, saved.id, s.now, s.user); orderId = o?.id; d2 }
                                orderId?.let { go(Routes.order(it)) }
                            }
                            SecondaryButton("Reddedildi", Icons.Default.Close, modifier = Modifier.weight(1f), color = P.Red) {
                                persist(QuoteStatus.REDDEDILDI); s.update { Actions.updateQuote(it, q.copy(decidedAt = s.now), s.now, "Reddedildi") }
                            }
                        }
                        SecondaryButton("Değişiklikleri Kaydet ve Yeniden Gönder", Icons.Default.Send) { val saved = persist(sent = true); c?.let { Device.whatsapp(context, it.phone, quoteText(d, saved)) } }
                    }
                    QuoteStatus.ONAYLANDI -> PrimaryButton("Siparişi Aç", Icons.Default.OpenInNew) { q.orderId?.let { go(Routes.order(it)) } }
                    else -> PrimaryButton("Kopyasını Taslak Yap", Icons.Default.ContentCopy) {
                        q = q.copy(id = "", code = "", status = QuoteStatus.TASLAK, sentAt = null, remindersSent = emptyList(), decidedAt = null, orderId = null)
                    }
                }
            }
        },
    ) {
        item {
            SectionCard {
                Select("Müşteri", q.customerId, d.customers.sortedBy { it.name }.map { it.id }, { id -> d.customer(id)?.name ?: "Seçin" }) { q = q.copy(customerId = it) }
                if (c?.contactOptOut == true) Note("Müşteri iletişim istemiyor; otomatik hatırlatma gönderilmez.", NoteKind.WARN)
            }
        }
        if (preview) item { QuoteCustomerView(d, current) { lineId, sel -> q = q.copy(lines = q.lines.map { if (it.id == lineId) it.copy(selected = sel) else it }) } }
        item {
            SectionCard("Hizmet Kalemleri", Icons.Default.List, trailing = { if (editable) TextButton(onClick = { addOpen = true }) { Text("+ Kalem Ekle", color = P.Orange) } }) {
                if (q.lines.isEmpty()) Empty("Kalem ekleyin.")
                q.lines.forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // İsteğe bağlı kalem: müşterinin seçimine göre teklife dahil edilir/çıkarılır.
                        if (l.optional) Checkbox(
                            checked = l.selected,
                            onCheckedChange = { sel -> q = q.copy(lines = q.lines.map { if (it.id == l.id) it.copy(selected = sel) else it }) },
                            enabled = editable,
                            colors = CheckboxDefaults.colors(checkedColor = P.Orange),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(l.name + if (l.optional) " (isteğe bağlı)" else "", fontWeight = FontWeight.SemiBold)
                            Text("${Format.number(l.quantity)} ${l.unit.label} × ${Format.money(l.unitPrice)}${if (l.detail.isNotBlank()) " • ${l.detail}" else ""}", color = P.Muted, fontSize = 13.sp)
                        }
                        Text(Format.money(Pricing.lineTotal(l)), fontWeight = FontWeight.Bold, color = if (l.selected) P.Text else P.Grey)
                        if (editable) IconButton(onClick = { q = q.copy(lines = q.lines - l) }) { Icon(Icons.Default.Delete, "Sil", tint = P.Grey) }
                    }
                }
                Divider()
                KeyValue("Ara Toplam", Format.money(Pricing.quoteSubtotal(current)))
                Field("İndirim", discount, { discount = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                TotalBar("Teklif", Format.money(total))
                Select("Geçerlilik", q.validityDays, listOf(1, 2, 3, 5, 7, 14, 30), { "$it gün" }) { q = q.copy(validityDays = it) }
                Note("Onay sonrası teklif, aynı kalemlerle siparişe dönüşür. Yalnızca seçilen hizmetler eklenir.", NoteKind.INFO)
            }
        }
        item {
            SectionCard("Fiyat Alt Sınırı", Icons.Default.Calculate) {
                var w by remember(q.id) { mutableStateOf(Format.moneyInput(q.estimatedCost.washing)) }
                var t by remember(q.id) { mutableStateOf(Format.moneyInput(q.estimatedCost.transport)) }
                var p by remember(q.id) { mutableStateOf(Format.moneyInput(q.estimatedCost.packaging)) }
                var l by remember(q.id) { mutableStateOf(Format.moneyInput(q.estimatedCost.labor)) }
                fun upd() { q = q.copy(estimatedCost = DirectCosts(Format.parseMoney(w) ?: 0, Format.parseMoney(t) ?: 0, Format.parseMoney(p) ?: 0, Format.parseMoney(l) ?: 0)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Yıkama", w, { w = it; upd() }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("Ulaşım", t, { t = it; upd() }, Modifier.weight(1f), KeyboardType.Decimal)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Paketleme", p, { p = it; upd() }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("İşçilik", l, { l = it; upd() }, Modifier.weight(1f), KeyboardType.Decimal)
                }
                KeyValue("Tahmini Doğrudan Maliyet", Format.money(q.estimatedCost.total))
                if (floor.belowCost) {
                    Note("Maliyet tahminini veya teklif tutarını kontrol edin.", NoteKind.ERROR, "Teklif maliyetin ${Format.money(floor.gap)} altında")
                    Field("Gerekçeyle devam et", reason, { reason = it }, placeholder = "Ör. eski müşteri, kampanya")
                }
                Text("Sabit giderler ve vergi bu hesapta yoktur.", color = P.Muted, fontSize = 12.sp)
            }
        }
        if (q.status == QuoteStatus.TASLAK) item { SecondaryButton("Taslak Olarak Kaydet", Icons.Default.Save) { persist(QuoteStatus.TASLAK) } }
    }

    if (addOpen) QuoteLineDialog(d.settings.tariff, onDismiss = { addOpen = false }) { line -> q = q.copy(lines = q.lines + line); addOpen = false }
}

fun quoteText(d: AppData, q: Quote): String {
    val c = d.customer(q.customerId)
    return buildString {
        appendLine("Merhaba ${c?.name?.split(" ")?.firstOrNull() ?: ""}, ${d.settings.businessName} teklifiniz (${q.code}):")
        q.lines.forEach { l -> appendLine("${if (l.optional) "☐ (isteğe bağlı)" else "•"} ${l.name}: ${Format.money(Pricing.lineTotal(l))}") }
        if (q.discount > 0) appendLine("İndirim: −${Format.money(q.discount)}")
        appendLine("Toplam: ${Format.money(Pricing.quoteTotal(q))}")
        appendLine("Geçerlilik: ${q.validityDays} gün")
        append("Onaylamak veya sorunuz için bu mesaja yanıt verebilirsiniz.")
    }
}

/** Müşterinin göreceği "Teklifini Oluştur" ekranının önizlemesi (isteğe bağlı hizmet seçimi). */
@Composable
private fun QuoteCustomerView(d: AppData, q: Quote, onToggle: (String, Boolean) -> Unit) {
    SectionCard("Müşteri ekranı önizlemesi", Icons.Default.PhoneAndroid, container = P.OrangeSoft) {
        Text("Teklifini Oluştur • ${q.code.ifBlank { "yeni" }}", fontWeight = FontWeight.Bold)
        Text("Ana Hizmet", fontWeight = FontWeight.SemiBold)
        q.lines.filter { !it.optional }.forEach { KeyValue("${it.name}${if (it.unit == PricingUnit.M2) " • ${Format.number(it.quantity)} m²" else ""}", Format.money(Pricing.lineTotal(it))) }
        if (q.lines.any { it.optional }) {
            Text("İsteğe Bağlı Hizmetler", fontWeight = FontWeight.SemiBold)
            q.lines.filter { it.optional }.forEach { l ->
                CheckRow(l.name, l.selected, l.detail, trailing = { Text(Format.money(Pricing.lineTotal(l)), fontWeight = FontWeight.Bold) }) { onToggle(l.id, it) }
            }
        }
        Divider()
        KeyValue("Ana Hizmet", Format.money(Pricing.mainServicesTotal(q)))
        KeyValue("Seçilen Ek Hizmet", Format.money(Pricing.selectedOptionalTotal(q)))
        TotalBar("Toplam", Format.money(Pricing.quoteTotal(q)))
        Text("Yalnızca seçtiğiniz hizmetler siparişe eklenir.", color = P.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun QuoteLineDialog(tariff: Tariff, onDismiss: () -> Unit, onAdd: (QuoteLine) -> Unit) {
    var kind by remember { mutableStateOf(ItemKind.HALI) }
    var carpet by remember { mutableStateOf(CarpetType.MAKINE) }
    var name by remember { mutableStateOf("Halı Yıkama") }
    var detail by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("10") }
    var price by remember { mutableStateOf(Format.moneyInput(tariff.carpetPerM2[CarpetType.MAKINE] ?: 0)) }
    var optional by remember { mutableStateOf(false) }
    val (unit, _) = Pricing.tariffPrice(tariff, kind, carpet)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kalem Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Select("Hizmet", kind, ItemKind.entries, { it.label }) { k ->
                    kind = k
                    val (_, p) = Pricing.tariffPrice(tariff, k, carpet)
                    price = Format.moneyInput(p)
                    name = when (k) { ItemKind.HALI -> "Halı Yıkama"; ItemKind.KOLTUK -> "Koltuk Yıkama"; ItemKind.SANDALYE -> "Sandalye Yıkama"; ItemKind.YATAK -> "Yatak Yıkama"; else -> "Hizmet" }
                    qty = when (k) { ItemKind.KOLTUK -> "8"; ItemKind.SANDALYE -> "4"; ItemKind.HALI -> "10"; else -> "1" }
                }
                if (kind == ItemKind.HALI) Select("Halı türü", carpet, CarpetType.entries, { it.label }) { t -> carpet = t; price = Format.moneyInput(tariff.carpetPerM2[t] ?: 0) }
                Field("Ad", name, { name = it })
                Field("Açıklama", detail, { detail = it }, placeholder = "Salon halısı")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Miktar (${unit.label})", qty, { qty = it }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("Birim fiyat", price, { price = it }, Modifier.weight(1f), KeyboardType.Decimal)
                }
                CheckRow("İsteğe bağlı (müşteri seçer)", optional) { optional = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onAdd(QuoteLine(Actions.newId(), name.trim(), detail.trim(), Format.parseDecimal(qty) ?: 1.0, unit, Format.parseMoney(price) ?: 0, optional, !optional, kind, if (kind == ItemKind.HALI) carpet else null))
            }) { Text("Ekle", color = P.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

// ---------------------------------------------------------------------------
// Hatırlatma Kuralları
// ---------------------------------------------------------------------------

@Composable
fun ReminderRulesScreen(onBack: () -> Unit) {
    val d = appData()
    val s = store()
    var r by remember { mutableStateOf(d.settings.reminderRules) }
    Screen("Hatırlatma Kuralları", onBack, bottomBar = {
        BottomActions { PrimaryButton("Kuralları Kaydet", Icons.Default.Save) { s.update { it.copy(settings = it.settings.copy(reminderRules = r)) }; onBack() } }
    }) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Teklif Takibi", fontWeight = FontWeight.Bold)
                        Text("Bekleyen tekliflere hatırlatma zamanı geldiğinde uyarır.", color = P.Muted, fontSize = 12.sp)
                    }
                    Switch(checked = r.enabled, onCheckedChange = { r = r.copy(enabled = it) }, colors = SwitchDefaults.colors(checkedTrackColor = P.Orange))
                }
            }
        }
        item {
            SectionCard("Hatırlatma Ayarları", Icons.Default.Schedule) {
                Select("1. Hatırlatma", r.firstAfterHours, listOf(4, 12, 24, 48), { "$it saat sonra" }) { r = r.copy(firstAfterHours = it) }
                Select("2. Hatırlatma", r.secondAfterHours, listOf(48, 72, 96, 120), { "${it / 24} gün sonra" }) { r = r.copy(secondAfterHours = it) }
                Select("En fazla", r.maxMessages, listOf(1, 2, 3), { "$it mesaj" }) { r = r.copy(maxMessages = it) }
                Select("Gönderim saatleri", r.windowStartMin to r.windowEndMin, listOf(9 * 60 to 18 * 60, 10 * 60 to 19 * 60, 9 * 60 to 21 * 60), { "${TimeSlot.hm(it.first)} – ${TimeSlot.hm(it.second)}" }) { r = r.copy(windowStartMin = it.first, windowEndMin = it.second) }
            }
        }
        item {
            SectionCard("Takibi Durdur", Icons.Default.Block) {
                listOf("Teklif onaylandı", "Teklif reddedildi", "Geçerlilik süresi doldu", "Müşteri iletişim istemiyor").forEach {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.CheckBox, null, tint = P.Orange); Spacer(Modifier.width(8.dp)); Text(it) }
                }
                Text("Bu koşullarda takip her zaman durur.", color = P.Muted, fontSize = 12.sp)
            }
        }
        item {
            SectionCard("Mesaj Önizleme", Icons.Default.Sms) {
                Field("Şablon ({ad} müşteri adıyla değişir)", r.messageTemplate, { r = r.copy(messageTemplate = it) }, singleLine = false)
                Text(QuoteFollowup.message(r, d.customers.firstOrNull()), color = P.Muted)
                Note("İletişim tercihleri ve kanal izinleri uygulanır. Otomatik gönderim için sunucu/WhatsApp Business entegrasyonu gerekir; şu an hatırlatma zamanı gelince uygulama uyarır ve tek dokunuşla gönderilir.", NoteKind.INFO)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Finans ve Tahsilat
// ---------------------------------------------------------------------------

@Composable
fun FinanceScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    var month by remember { mutableStateOf(YearMonth.from(s.today)) }
    val sum = remember(d, month) { Ledger.period(d, month) }
    val pending = remember(d) { Ledger.pendingCollections(d) }
    val daily = remember(d) { Ledger.dailyCollections(d, s.today) }
    var expenseOpen by remember { mutableStateOf(false) }

    Screen(
        "Finans ve Tahsilat", onBack,
        actions = { IconButton(onClick = { Device.shareFile(context, "proyika-rapor-$month.csv", Ledger.exportCsv(d), "text/csv") }) { Icon(Icons.Default.FileDownload, "Raporu indir") } },
        bottomBar = { BottomActions { PrimaryButton("Gider Ekle", Icons.Default.Add) { expenseOpen = true } } },
    ) {
        item {
            Select("Dönem", month, (0..11).map { YearMonth.from(s.today).minusMonths(it.toLong()) }, { Format.monthYear(it.atDay(1)) }) { month = it }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Hizmet Tutarı", Format.money(sum.serviceTotal), Icons.Default.Receipt, P.Green, P.GreenSoft, Modifier.weight(1f))
                StatTile("Tahsil Edilen", Format.money(sum.collected), Icons.Default.Payments, P.Blue, P.BlueSoft, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Bekleyen Bakiye", Format.money(sum.pending), Icons.Default.Schedule, modifier = Modifier.weight(1f))
                StatTile("Kaydedilen Gider", Format.money(sum.expenses), Icons.Default.AccountBalanceWallet, P.Red, P.RedSoft, Modifier.weight(1f))
            }
        }
        item {
            SectionCard("Son 7 Gün — Tahsilat", Icons.Default.BarChart) {
                val max = (daily.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
                Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    daily.forEach { (day, amount) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            if (amount > 0) Text(Format.money(amount).removePrefix("₺").let { "₺$it" }, fontSize = 9.sp, color = P.Muted, maxLines = 1)
                            Box(Modifier.fillMaxWidth().height((110f * amount / max).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(P.Orange))
                            Text(Format.shortDay(day), fontSize = 11.sp, color = P.Muted)
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Tahsilat Yöntemleri", Icons.Default.CreditCard) {
                val maxM = (sum.byMethod.values.maxOrNull() ?: 0).coerceAtLeast(1)
                sum.byMethod.forEach { (m, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.label, modifier = Modifier.width(64.dp))
                        Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(P.GreySoft)) {
                            Box(Modifier.fillMaxWidth(v.toFloat() / maxM).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(when (m) { PaymentMethod.NAKIT -> P.Orange; PaymentMethod.KART -> P.Blue; PaymentMethod.HAVALE -> P.Green }))
                        }
                        Text(Format.money(v), modifier = Modifier.width(90.dp).padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            SectionCard("Gider Dağılımı", Icons.Default.PieChart) {
                if (sum.byExpense.isEmpty()) Empty("Bu dönemde gider yok.")
                sum.byExpense.forEach { (c, v) -> KeyValue(c.label, Format.money(v)) }
            }
        }
        item {
            SectionCard("Hizmet Dağılımı", Icons.Default.DonutSmall) {
                KeyValue("Halı", "${sum.carpetOrders} sipariş • ${Format.m2(sum.carpetM2)}")
                KeyValue("Koltuk", "${sum.sofaOrders} sipariş • ${sum.sofaSets} takım")
                KeyValue("Toplam sipariş", "${sum.orderCount}")
            }
        }
        item {
            SectionCard("Bekleyen Tahsilatlar", Icons.Default.HourglassTop) {
                if (pending.isEmpty()) Empty("Bekleyen tahsilat yok.")
                pending.forEach { p ->
                    ListRow("${p.customer?.name ?: "—"} • ${p.order.code}", "Toplam ${Format.money(p.total)} • Ödenen ${Format.money(p.paid)}", leadingText = p.customer?.initials ?: "?",
                        trailing = { TextButton(onClick = { go(Routes.pay(p.order.id)) }) { Text(Format.money(p.balance), color = P.Orange, fontWeight = FontWeight.Bold) } })
                }
                Divider()
                KeyValue("Toplam Bekleyen", Format.money(pending.sumOf { it.balance }), P.Orange, bold = true)
            }
        }
        item {
            SectionCard("Son Hareketler", Icons.Default.SwapVert) {
                Ledger.recentMovements(d, 8).forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Icon(if (m.amount >= 0) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, null, tint = if (m.amount >= 0) P.Green else P.Red)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Format.signedMoney(m.amount), color = if (m.amount >= 0) P.Green else P.Red, fontWeight = FontWeight.Bold)
                            Text(m.title, color = P.Muted, fontSize = 13.sp)
                        }
                        Text(Format.dateTime(m.at), color = P.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (expenseOpen) {
        var cat by remember { mutableStateOf(ExpenseCategory.YAKIT) }
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { expenseOpen = false },
            title = { Text("Gider Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Select("Kategori", cat, ExpenseCategory.entries, { it.label }) { cat = it }
                    Field("Tutar", amount, { amount = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                    Field("Açıklama", note, { note = it })
                }
            },
            confirmButton = {
                TextButton(enabled = Format.parseMoney(amount) != null, onClick = {
                    s.update { Actions.addExpense(it, Expense(Actions.newId(), cat, Format.parseMoney(amount) ?: 0, s.now, note.trim()), s.now) }
                    expenseOpen = false
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { expenseOpen = false }) { Text("Vazgeç") } },
        )
    }
}

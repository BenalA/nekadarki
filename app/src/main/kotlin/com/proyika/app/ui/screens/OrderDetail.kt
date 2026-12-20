package com.proyika.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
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

@Composable
fun OrderDetailScreen(orderId: String, go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val o = d.order(orderId) ?: run { Screen("Sipariş", onBack) { item { Empty("Sipariş bulunamadı.") } }; return }
    val c = d.customer(o.customerId)
    val pieces = d.pieces.filter { it.orderId == o.id }
    val total = Ledger.orderTotal(d, o)
    val paid = Ledger.paidFor(d, o.id)
    var editSlots by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }

    fun advance() {
        val next = o.status.next() ?: return
        if (next == OrderStatus.TESLIM_EDILDI) go(Routes.deliver(o.id))
        else s.update { Actions.advance(it, o.id, s.now, s.user) }
    }

    Screen(
        title = "Sipariş Detayı",
        subtitle = "#${o.code}",
        onBack = onBack,
        actions = {
            IconButton(onClick = { statusMenu = true }) { Icon(Icons.Default.MoreVert, "Diğer") }
            DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                OrderStatus.entries.filter { it != o.status }.forEach { st ->
                    DropdownMenuItem(text = { Text("Durum: ${st.label}") }, onClick = {
                        statusMenu = false
                        if (st == OrderStatus.IPTAL) confirmCancel = true else s.update { Actions.setStatus(it, o.id, st, s.now, s.user, "Elle güncellendi") }
                    })
                }
                DropdownMenuItem(text = { Text("Etiketleri yazdır") }, onClick = {
                    statusMenu = false
                    pieces.forEach { p -> Device.printLabel(context, p.code, "${c?.name ?: ""} • ${o.code}") }
                })
            }
        },
        bottomBar = {
            if (o.status.isActive) BottomActions {
                PrimaryButton(
                    if (o.status.next() == OrderStatus.TESLIM_EDILDI) "Teslimatı Doğrula" else "Sonraki Aşamaya Geç: ${o.status.next()?.label ?: ""}",
                    Icons.AutoMirrored.Filled.ArrowForward,
                ) { advance() }
                SecondaryButton("Müşteriye Bilgi Ver", Icons.AutoMirrored.Filled.Chat) { c?.let { Device.whatsapp(context, it.phone, trackingMessage(d, o)) } }
            }
        },
    ) {
        // Başlık
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PhotoThumb(pieces.firstOrNull { it.photo != null }?.photo ?: o.items.flatMap { it.photos }.firstOrNull(), 64.dp, kindIcon(o))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c?.name ?: "—", style = MaterialTheme.typography.titleLarge)
                        Text("${d.addressOf(o)}${o.unitLabel?.let { " • $it" } ?: ""}", color = P.Muted)
                        Text("${orderSummary(o)} • ${Format.money(total)}", color = P.Muted, fontSize = 13.sp)
                    }
                    StatusBadge(o.status)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallAction("Ara", Icons.Default.Call, Modifier.weight(1f)) { c?.let { Device.call(context, it.phone) } }
                    SmallAction("Mesaj", Icons.AutoMirrored.Filled.Chat, Modifier.weight(1f)) { c?.let { Device.sms(context, it.phone, "") } }
                    SmallAction("Müşteri", Icons.Default.Person, Modifier.weight(1f)) { go(Routes.customer(o.customerId)) }
                }
                if (c?.notes?.isNotBlank() == true) Note(c.notes, NoteKind.WARN, "Müşteri Notu")
            }
        }

        // İşlem süreci
        item {
            SectionCard("İşlem Süreci", Icons.Default.Timeline) {
                if (o.status == OrderStatus.IPTAL) Note("Sipariş iptal edildi.", NoteKind.ERROR)
                OrderStatus.flow.forEach { st ->
                    val ev = o.history.lastOrNull { it.status == st }
                    val done = o.status != OrderStatus.IPTAL && st.ordinal <= o.status.ordinal
                    val currentStep = st == o.status
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Box(
                            Modifier.size(20.dp).clip(CircleShape).background(if (done) P.Orange else P.GreySoft),
                            contentAlignment = Alignment.Center,
                        ) { if (done && !currentStep) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Text(if (st == OrderStatus.RANDEVU) "Sipariş Alındı" else st.label, fontWeight = if (currentStep) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                        Text(ev?.let { Format.dateTime(it.at) } ?: "—", color = P.Muted, fontSize = 12.sp)
                        if (ev?.by?.isNotBlank() == true) Text("  ${ev.by}", color = P.Muted, fontSize = 12.sp)
                    }
                }
            }
        }

        // Kontrol listesi
        item {
            SectionCard("Kontrol Listesi", Icons.Default.Checklist) {
                val cl = o.checklist
                CheckRow("Halı adedi doğrulandı", cl.countVerified) { v -> s.update { Actions.updateOrder(it, o.copy(checklist = cl.copy(countVerified = v)), s.now, "Kontrol listesi") } }
                CheckRow("Mevcut lekeler kaydedildi", cl.stainsRecorded) { v -> s.update { Actions.updateOrder(it, o.copy(checklist = cl.copy(stainsRecorded = v)), s.now, "Kontrol listesi") } }
                CheckRow("Paketleme tamamlandı", cl.packagingDone) { v -> s.update { Actions.updateOrder(it, o.copy(checklist = cl.copy(packagingDone = v)), s.now, "Kontrol listesi") } }
            }
        }

        // Parçalar
        item {
            SectionCard("Siparişteki Parçalar", Icons.Default.Inventory2) {
                if (pieces.isEmpty()) Empty("Parça yok.")
                pieces.forEach { p ->
                    ListRow(
                        "${p.code}${if (p.areaM2 > 0) " • ${Format.m2(p.areaM2)}" else ""}",
                        listOfNotNull(p.carpetType?.label ?: p.kind.label, p.color.ifBlank { null }, p.location?.label).joinToString(" • "),
                        leading = if (p.kind == ItemKind.HALI) Icons.Default.Texture else Icons.Default.Chair,
                        trailing = { if (p.deliveryVerified) Badge("Tarandı", P.Green, P.GreenSoft) else if (p.factoryShipmentId != null) Badge("Fabrikada", P.Purple, P.PurpleSoft) },
                        onClick = { go(Routes.piece(p.code)) },
                    )
                }
            }
        }

        // Tutarlar
        item {
            SectionCard("Ücret ve Tahsilat", Icons.Default.Payments) {
                o.items.forEach { KeyValue(itemTitle(it), Format.money(Pricing.itemTotal(it))) }
                o.extras.filter { it.status == ApprovalStatus.ONAYLANDI }.forEach { KeyValue("${it.name} (onaylı)", Format.money(it.price)) }
                val pending = Pricing.pendingExtras(o)
                if (pending > 0) Text("Onay bekleyen ek işlem ${Format.money(pending)} henüz toplama eklenmedi.", color = P.Amber, fontSize = 13.sp)
                if (o.discount > 0) KeyValue("İndirim", "−${Format.money(o.discount)}", P.Green)
                val coupon = Ledger.couponAmount(d, o)
                if (coupon > 0) KeyValue("Vefa kuponu", "−${Format.money(coupon)}", P.Green)
                Divider()
                KeyValue("Sipariş Tutarı", Format.money(total), bold = true)
                KeyValue("Tahsil Edilen", Format.money(paid), P.Green)
                KeyValue("Kalan Bakiye", Format.money(total - paid), if (total - paid > 0) P.Orange else P.Green, bold = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Tahsilat Ekle", Icons.Default.Add, modifier = Modifier.weight(1f)) { go(Routes.pay(o.id)) }
                    SecondaryButton("Ek İşlem", Icons.Default.Build, modifier = Modifier.weight(1f)) { go(Routes.extras(o.id)) }
                }
            }
        }

        // Kazanç
        item {
            val contribution = Pricing.contribution(o)
            SectionCard("İşin Kazancı", Icons.Default.TrendingUp, onClick = { go(Routes.costs(o.id)) }) {
                KeyValue("Hizmet Tutarı", Format.money(Ledger.orderTotal(d, o)))
                KeyValue("Doğrudan Maliyet", Format.money(o.costs.total))
                KeyValue("Katkı Tutarı", Format.money(contribution), if (contribution >= 0) P.Green else P.Red, bold = true)
                Text("Sabit gider ve vergi öncesi; net kâr değildir.", color = P.Muted, fontSize = 12.sp)
            }
        }

        // Planlama
        item {
            SectionCard("Planlama", Icons.Default.Event, trailing = { TextButton(onClick = { editSlots = !editSlots }) { Text(if (editSlots) "Kapat" else "Düzenle", color = P.Orange) } }) {
                KeyValue("Alım", o.pickup?.let { "${Format.date(it.date)} • ${it.label}" } ?: "—")
                KeyValue("Teslimat", o.delivery?.let { "${Format.date(it.date)} • ${it.label}" } ?: "Planlanmadı")
                KeyValue("Teslimat şekli", o.deliveryMode.label)
                KeyValue("Sorumlu", o.assignee.ifBlank { "—" })
                if (editSlots) {
                    SlotPicker("Alım randevusu", o.pickup, s.today) { sl -> s.update { Actions.updateOrder(it, o.copy(pickup = sl), s.now, "Alım randevusu") } }
                    SlotPicker("Teslimat planı", o.delivery, s.today) { sl ->
                        s.update { Actions.updateOrder(it, o.copy(delivery = sl, promisedDeliveryAt = sl?.let { x -> java.time.LocalDate.parse(x.date).atStartOfDay(Format.zone).toInstant().toEpochMilli() + x.endMin * 60_000L }), s.now, "Teslimat planı") }
                    }
                    Select("Sorumlu personel", o.assignee, d.settings.staff, { it }) { a -> s.update { Actions.updateOrder(it, o.copy(assignee = a), s.now, "Sorumlu: $a") } }
                    Select("Teslimat şekli", o.deliveryMode, DeliveryMode.entries, { it.label }) { m -> s.update { Actions.updateOrder(it, o.copy(deliveryMode = m), s.now, "Teslimat şekli") } }
                }
                (o.pickup ?: o.delivery)?.let { _ ->
                    SecondaryButton("Navigasyonu Aç", Icons.Default.Navigation) { Device.navigate(context, d.fullAddressOf(o)) }
                }
            }
        }

        // Modüller
        item {
            SectionCard("İşlemler") {
                ListRow("Teslim Alma ve Halı Pasaportu", "Mevcut durum, leke, yırtık, fotoğraf", Icons.Default.QrCode2, onClick = { pieces.firstOrNull()?.let { go(Routes.piece(it.code)) } })
                Divider()
                ListRow("Kalite Kontrol", "Ön kontrol, gizli alan testi, önce/sonra", Icons.Default.FactCheck, onClick = { go(Routes.quality(o.id)) })
                Divider()
                ListRow("Ev Yerleşim Hafızası", "Oda, yön, minder eşleştirme", Icons.Default.Weekend, onClick = { go(Routes.placement(o.id)) })
                Divider()
                ListRow("Evcil Hayvan ve Malzeme", o.pet?.presence?.let { "Evcil hayvan: ${it.label}" } ?: "Bilgi girilmedi", Icons.Default.Pets, onClick = { go(Routes.pet(o.id)) })
                Divider()
                ListRow("Yola Çıkmadan Hazırlık", "İşe özel ekipman, ortak cihaz", Icons.Default.Handyman, onClick = { go(Routes.prep(o.id)) })
                Divider()
                ListRow("Teslimat Doğrulama", "Tüm parçalar taranmadan teslimat kapanmaz", Icons.Default.QrCodeScanner, onClick = { go(Routes.deliver(o.id)) })
                Divider()
                ListRow("Müşteri Takip Sayfası", "Uygulama indirmeden takip bağlantısı", Icons.Default.Link, onClick = { go(Routes.track(o.id)) })
                Divider()
                ListRow("Hizmet Sonrası Takip", "Memnuniyet ve destek talebi", Icons.Default.SupportAgent, onClick = { go(Routes.feedback(o.id)) })
                Divider()
                ListRow("Yeniden Yıkama Kaydı", "Leke şikâyeti vb. tekrar işlem", Icons.Default.Replay, onClick = { go(Routes.rework(o.id)) })
            }
        }

        if (o.notes.isNotBlank()) item { SectionCard("Notlar", Icons.Default.StickyNote2) { Text(o.notes) } }
    }

    if (confirmCancel) AlertDialog(
        onDismissRequest = { confirmCancel = false },
        title = { Text("Sipariş iptal edilsin mi?") },
        text = { Text("Sipariş kaydı ve geçmişi korunur; tutar finans hesaplarına katılmaz.") },
        confirmButton = { TextButton(onClick = { confirmCancel = false; s.update { Actions.setStatus(it, o.id, OrderStatus.IPTAL, s.now, s.user) } }) { Text("İptal Et", color = P.Red) } },
        dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Vazgeç") } },
    )
}

// ---------------------------------------------------------------------------
// Tahsilat Ekle
// ---------------------------------------------------------------------------

@Composable
fun PaymentScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val o = d.order(orderId) ?: return
    val c = d.customer(o.customerId)
    val balance = Ledger.balance(d, o)
    var amount by remember { mutableStateOf(if (balance > 0) Format.moneyInput(balance) else "") }
    var method by remember { mutableStateOf(PaymentMethod.NAKIT) }
    var date by remember { mutableStateOf(s.today) }
    var note by remember { mutableStateOf("") }
    val value = Format.parseMoney(amount) ?: 0

    Screen(
        "Tahsilat Ekle", onBack,
        bottomBar = {
            BottomActions {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Vazgeç", modifier = Modifier.weight(1f), color = P.Text) { onBack() }
                    PrimaryButton("Tahsilatı Kaydet", enabled = value > 0, modifier = Modifier.weight(1.4f)) {
                        val at = if (date == s.today) s.now else date.atTime(12, 0).atZone(Format.zone).toInstant().toEpochMilli()
                        s.update { Actions.addPayment(it, Payment(Actions.newId(), o.id, o.customerId, value, method, at, note.trim().ifBlank { if (value < balance) "Kısmi ödeme alındı" else "" }), s.now) }
                        onBack()
                    }
                }
            }
        },
    ) {
        item {
            SectionCard {
                ListRow(c?.name ?: "—", "#${o.code}", leadingText = c?.initials ?: "?")
                Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(P.OrangeSoft).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Kalan Bakiye", color = P.Orange)
                    Text(Format.money(balance), color = P.Orange, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            SectionCard {
                Field("Tahsil edilen tutar", amount, { amount = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                Text("Ödeme Yöntemi", fontWeight = FontWeight.SemiBold)
                Segmented(PaymentMethod.entries, method, { it.label }) { method = it }
                Text("Tarih", fontWeight = FontWeight.SemiBold)
                DateChips(date, s.today, 8, backwards = true) { date = it }
                Field("Açıklama", note, { note = it }, placeholder = "Kısmi ödeme alındı")
            }
        }
        item {
            SectionCard {
                KeyValue("Önceki Bakiye", Format.money(balance))
                KeyValue("Bu Ödeme", "−${Format.money(value)}")
                Divider()
                KeyValue("Yeni Bakiye", Format.money(balance - value), P.Orange, bold = true)
                if (value > balance && balance >= 0) Note("Tutar bakiyeden fazla; fazla ödeme müşteri hesabına alacak olarak yansır.", NoteKind.WARN)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Ek İşlem Onayı
// ---------------------------------------------------------------------------

@Composable
fun ExtrasScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val o = d.order(orderId) ?: return
    val c = d.customer(o.customerId)
    var name by remember { mutableStateOf("Saçak onarımı") }
    var price by remember { mutableStateOf("250") }
    var pieceCode by remember { mutableStateOf<String?>(d.pieces.firstOrNull { it.orderId == o.id }?.code) }
    var photo by remember { mutableStateOf<String?>(null) }
    val take = rememberPhotoTaker { photo = it }

    fun setStatus(x: ExtraOperation, st: ApprovalStatus) = s.update {
        Actions.updateOrder(it, o.copy(extras = o.extras.map { e -> if (e.id == x.id) e.copy(status = st, decidedAt = if (st == ApprovalStatus.ONAYLANDI || st == ApprovalStatus.REDDEDILDI) s.now else e.decidedAt, requestedAt = if (st == ApprovalStatus.ONAY_BEKLIYOR) s.now else e.requestedAt) else e }), s.now, "${x.name}: ${st.label}")
    }

    Screen("Ek İşlem Onayı", onBack, subtitle = "#${o.code} • ${c?.name ?: ""}") {
        item { Note("İşlem öncesi müşteri onayı gerekir. Onaylanmadan toplam tutara eklenmez.", NoteKind.INFO) }
        o.extras.forEach { x ->
            item(key = x.id) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PhotoThumb(x.photo, 64.dp, Icons.Default.Build)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(x.name, fontWeight = FontWeight.Bold)
                            Text("Ek ücret ${Format.money(x.price)}${x.pieceCode?.let { " • $it" } ?: ""}", color = P.Muted, fontSize = 13.sp)
                        }
                        ApprovalBadge(x.status)
                    }
                    when (x.status) {
                        ApprovalStatus.TASLAK -> PrimaryButton("Onay Talebi Gönder", Icons.AutoMirrored.Filled.Send) {
                            setStatus(x, ApprovalStatus.ONAY_BEKLIYOR)
                            c?.let { Device.whatsapp(context, it.phone, "Merhaba, ${o.code} siparişinizde ${x.pieceCode ?: "halınız"} için ${x.name} öneriyoruz. Ek ücret: ${Format.money(x.price)}. Onaylıyor musunuz?") }
                        }
                        ApprovalStatus.ONAY_BEKLIYOR -> {
                            Note("Onay bekliyor. Henüz toplam tutara eklenmedi.", NoteKind.WARN)
                            Text("Müşterinin yanıtı:", color = P.Muted, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryButton("Onayla", Icons.Default.Check, modifier = Modifier.weight(1f), color = P.Green) { setStatus(x, ApprovalStatus.ONAYLANDI) }
                                SecondaryButton("Reddet", Icons.Default.Close, modifier = Modifier.weight(1f), color = P.Red) { setStatus(x, ApprovalStatus.REDDEDILDI) }
                            }
                            SecondaryButton("Talebi İptal Et", color = P.Text) { setStatus(x, ApprovalStatus.IPTAL) }
                        }
                        else -> {}
                    }
                }
            }
        }
        item {
            SectionCard("Yeni Ek İşlem", Icons.Default.Add) {
                Field("İşlem", name, { name = it })
                Field("Ek ücret", price, { price = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                val codes = d.pieces.filter { it.orderId == o.id }.map { it.code }
                if (codes.isNotEmpty()) Select("Parça", pieceCode, listOf<String?>(null) + codes, { it ?: "Tüm sipariş" }) { pieceCode = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PhotoThumb(photo, 64.dp, onClick = take)
                    Spacer(Modifier.width(8.dp))
                    Text("Durumu gösteren fotoğraf", color = P.Muted)
                }
                PrimaryButton("Ek İşlem Ekle", Icons.Default.Add, enabled = name.isNotBlank() && Format.parseMoney(price) != null) {
                    val x = ExtraOperation(Actions.newId(), name.trim(), Format.parseMoney(price) ?: 0, pieceCode, photo)
                    s.update { Actions.updateOrder(it, o.copy(extras = o.extras + x), s.now, "Ek işlem: ${x.name}") }
                    photo = null
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// İşin Kazancı (doğrudan maliyetler)
// ---------------------------------------------------------------------------

@Composable
fun CostsScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val o = d.order(orderId) ?: return
    var washing by remember { mutableStateOf(Format.moneyInput(o.costs.washing)) }
    var transport by remember { mutableStateOf(Format.moneyInput(o.costs.transport)) }
    var packaging by remember { mutableStateOf(Format.moneyInput(o.costs.packaging)) }
    var labor by remember { mutableStateOf(Format.moneyInput(o.costs.labor)) }
    val costs = DirectCosts(Format.parseMoney(washing) ?: 0, Format.parseMoney(transport) ?: 0, Format.parseMoney(packaging) ?: 0, Format.parseMoney(labor) ?: 0)
    val total = Ledger.orderTotal(d, o)
    val floor = Pricing.floorCheck(total, costs)

    Screen("İşin Kazancı", onBack, subtitle = "#${o.code} • ${orderSummary(o)}",
        bottomBar = { BottomActions { PrimaryButton("Maliyetleri Kaydet", Icons.Default.Save) { s.update { Actions.updateOrder(it, o.copy(costs = costs), s.now, "Maliyetler güncellendi") }; onBack() } } },
    ) {
        item { SectionCard { KeyValue("Hizmet Tutarı", Format.money(total), bold = true) } }
        item {
            SectionCard("Doğrudan Maliyetler", Icons.Default.Calculate) {
                Field("Yıkama / Fason", washing, { washing = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                Field("Ulaşım", transport, { transport = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                Field("Paketleme", packaging, { packaging = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                Field("İşçilik payı", labor, { labor = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                Divider()
                KeyValue("Toplam Doğrudan Maliyet", Format.money(costs.total), bold = true)
            }
        }
        item { TotalBar("Katkı Tutarı", Format.money(total - costs.total), if (total >= costs.total) P.Green else P.Red) }
        if (floor.belowCost) item { Note("Fiyat doğrudan maliyetin ${Format.money(floor.gap)} altında. Maliyet tahminini veya fiyatı kontrol edin.", NoteKind.ERROR, "Maliyetin altında") }
        item { Note("Sabit gider ve vergi öncesi; net kâr değildir.", NoteKind.INFO) }
    }
}

// ---------------------------------------------------------------------------
// Teslimat Doğrulama
// ---------------------------------------------------------------------------

@Composable
fun DeliveryVerifyScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val o = d.order(orderId) ?: return
    val c = d.customer(o.customerId)
    val v = Operations.deliveryVerification(d, o.id)
    val cushions = d.cushions.filter { it.orderId == o.id }
    var manual by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<Pair<String, NoteKind>?>(null) }
    val cushionsOk = cushions.all { it.verifiedOnDelivery }

    fun scan(code: String) {
        message = when (val r = Operations.scanForDelivery(d, o.id, code)) {
            is Operations.ScanResult.Ok -> {
                s.update { Actions.updatePiece(it, r.piece.copy(deliveryVerified = true), s.now, "Teslimatta tarandı", s.user) }
                "${r.piece.code} doğrulandı." to NoteKind.OK
            }
            is Operations.ScanResult.AlreadyScanned -> "${r.piece.code} zaten tarandı." to NoteKind.INFO
            is Operations.ScanResult.WrongOrder -> "${r.piece.code} bu siparişe ait değil! (${d.order(r.piece.orderId)?.code})" to NoteKind.ERROR
            Operations.ScanResult.Unknown -> "Kod bulunamadı: $code" to NoteKind.ERROR
        }
    }

    Screen(
        "Teslimat Doğrulama", onBack, subtitle = "${c?.name ?: ""} • ${o.code}",
        bottomBar = {
            BottomActions {
                PrimaryButton("Etiketi Tara", Icons.Default.QrCodeScanner) { Device.scan(context) { scan(it) } }
                SecondaryButton("Teslimatı Tamamla", Icons.Default.Check, enabled = v.canComplete && cushionsOk && o.status != OrderStatus.TESLIM_EDILDI, color = P.Green) {
                    s.update { Actions.setStatus(it, o.id, OrderStatus.TESLIM_EDILDI, s.now, s.user, "Tüm parçalar doğrulandı") }
                    val bal = Ledger.balance(d, o)
                    message = (if (bal > 0) "Teslim edildi. Kalan bakiye: ${Format.money(bal)} — tahsilatı unutmayın." else "Teslim edildi.") to NoteKind.OK
                }
            }
        },
    ) {
        item {
            SectionCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { if (v.total == 0) 0f else v.verified.toFloat() / v.total }, modifier = Modifier.size(120.dp), color = P.Orange, strokeWidth = 10.dp, trackColor = P.GreySoft)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${v.verified} / ${v.total}", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("parça doğrulandı", fontSize = 12.sp, color = P.Muted)
                        }
                    }
                }
                if (o.status.ordinal < OrderStatus.TESLIMATA_HAZIR.ordinal) Note("Sipariş henüz \"Teslimata Hazır\" değil (${o.status.label}). Teslimattan önce kalite kontrol ve paketlemeyi tamamlayın.", NoteKind.WARN)
                if (!v.canComplete) Note("Tüm parçalar taranmadan teslimat tamamlanamaz. Eksik parça varsa teslimat kapanmaz.", NoteKind.WARN, "${v.missing.firstOrNull()?.code ?: "Parça"} bekleniyor")
                message?.let { Note(it.first, it.second) }
            }
        }
        item {
            SectionCard("Siparişteki Parçalar", Icons.Default.Inventory2) {
                v.pieces.forEach { p ->
                    ListRow(
                        "${p.code}${if (p.areaM2 > 0) " • ${Format.m2(p.areaM2)}" else ""}",
                        listOfNotNull(p.carpetType?.label ?: p.kind.label, p.color.ifBlank { null }).joinToString(" • "),
                        leading = Icons.Default.Texture,
                        trailing = { if (p.deliveryVerified) Badge("Tarandı", P.Green, P.GreenSoft, Icons.Default.CheckCircle) else Badge("Bekleniyor", P.Muted, P.GreySoft, Icons.Default.Schedule) },
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Kodu elle gir", manual, { manual = it.uppercase() }, Modifier.weight(1f))
                    SmallAction("Doğrula") { if (manual.isNotBlank()) { scan(manual); manual = "" } }
                }
            }
        }
        if (cushions.isNotEmpty()) item {
            SectionCard("Minder / parça yerleşimi", Icons.Default.Weekend) {
                cushions.forEach { m ->
                    CheckRow("${m.partCode} • ${m.position}", m.verifiedOnDelivery, "${m.room} • ${m.sofaLabel}") { on ->
                        s.update { it.copy(cushions = it.cushions.map { x -> if (x.id == m.id) x.copy(verifiedOnDelivery = on) else x }) }
                    }
                }
                if (!cushionsOk) Text("Son kontrol personel tarafından yapılır.", color = P.Muted, fontSize = 12.sp)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Müşteri Profili
// ---------------------------------------------------------------------------

@Composable
fun CustomerDetailScreen(customerId: String, go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val c = d.customer(customerId) ?: return
    val acc = Ledger.customerAccount(d, c.id)
    val orders = d.orders.filter { it.customerId == c.id }.sortedByDescending { it.createdAt }
    var tab by remember { mutableStateOf("Siparişler") }
    var edit by remember { mutableStateOf(false) }
    val card = Loyalty.card(d, c.id)
    val pkgs = Loyalty.activePackages(d, c.id, s.today)

    Screen(
        "Müşteri Profili", onBack,
        actions = { IconButton(onClick = { edit = true }) { Icon(Icons.Default.Edit, "Düzenle") } },
        bottomBar = { BottomActions { PrimaryButton("Yeni Sipariş", Icons.Default.Add) { go(Routes.newOrder(c.id)) } } },
    ) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.initials, 64.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleLarge)
                        Text(c.addresses.firstOrNull()?.short ?: "", color = P.Muted)
                        Text("Kaynak: ${c.source.label}", color = P.Muted, fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Ara", Icons.Default.Call, modifier = Modifier.weight(1f)) { Device.call(context, c.phone) }
                    SecondaryButton("Mesaj", Icons.AutoMirrored.Filled.Chat, modifier = Modifier.weight(1f), color = P.Text) { Device.whatsapp(context, c.phone, "") }
                }
                if (c.contactOptOut) Note("Müşteri hatırlatma/kampanya mesajı istemiyor.", NoteKind.WARN)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Toplam İşlem", Format.money(acc.total), Icons.Default.BarChart, modifier = Modifier.weight(1f))
                StatTile("Ödenen", Format.money(acc.paid), Icons.Default.CheckCircle, P.Green, P.GreenSoft, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            StatTile("Bakiye", Format.money(acc.balance), Icons.Default.Schedule, P.Orange, P.OrangeSoft, Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction("Vefa ${card.inCurrentCard}/${card.target}", Icons.Default.WorkspacePremium, Modifier.weight(1f)) { go(Routes.loyalty(c.id)) }
                SmallAction("Bakım Cüzdanı${if (pkgs.isNotEmpty()) " (${pkgs.size})" else ""}", Icons.Default.AccountBalanceWallet, Modifier.weight(1f)) { go(Routes.wallet(c.id)) }
            }
        }
        item { Segmented(listOf("Siparişler", "Notlar", "Adresler"), tab, { it }) { tab = it } }
        when (tab) {
            "Siparişler" -> {
                if (orders.isEmpty()) item { Empty("Henüz sipariş yok.") }
                orders.forEach { o -> item(key = o.id) { OrderCard(d, o) { go(Routes.order(o.id)) } } }
            }
            "Notlar" -> item {
                SectionCard("Müşteri Notu", Icons.Default.StickyNote2) {
                    Text(c.notes.ifBlank { "Not yok." })
                    d.promises.filter { it.customerId == c.id && !it.done }.forEach { Text("• Söz: ${it.text} (${Format.date(it.date)})", color = P.Muted) }
                }
            }
            else -> item {
                SectionCard("Adresler", Icons.Default.Place) {
                    c.addresses.forEach { a ->
                        ListRow(a.label, listOf(a.line, a.neighborhood, a.district).filter { it.isNotBlank() }.joinToString(", "), Icons.Default.Home,
                            onClick = { Device.navigate(context, listOf(a.line, a.neighborhood, a.district).joinToString(" ")) })
                    }
                }
            }
        }
    }
    if (edit) CustomerEditDialog(c, onDismiss = { edit = false }) { edit = false }
}

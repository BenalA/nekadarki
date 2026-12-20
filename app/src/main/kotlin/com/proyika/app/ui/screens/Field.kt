package com.proyika.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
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
// Akıllı Gün Planı
// ---------------------------------------------------------------------------

@Composable
fun DayPlanScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    var day by remember { mutableStateOf(s.today) }
    val plan = Operations.dayPlan(d, day)
    val conflicts = Operations.conflicts(plan)

    Screen("Akıllı Gün Planı", onBack, subtitle = Format.dayTitle(day), bottomBar = {
        BottomActions {
            PrimaryButton("Rotayı Haritada Aç", Icons.Default.Navigation, enabled = plan.isNotEmpty()) { Device.route(context, plan.map { d.fullAddressOf(it.order) }) }
        }
    }) {
        item { DateChips(day, s.today.minusDays(1), 10) { day = it } }
        item { Text("${plan.size} iş • ${plan.count { it.isDelivery }} teslimat • ${plan.count { !it.isDelivery }} alım", color = P.Muted) }
        conflicts.forEach { cf ->
            item {
                SectionCard(container = P.AmberSoft) {
                    Text("${TimeSlot.hm(cf.second.slot.startMin)} randevusu önceki işle çakışıyor.", color = P.Amber, fontWeight = FontWeight.Bold)
                    Text("${orderLine(d, cf.first.order)} ${cf.first.slot.label} → ${orderLine(d, cf.second.order)}", fontSize = 13.sp)
                    Text("Önerilen saat: ${TimeSlot.hm(cf.suggestedStartMin)} (30 dk yol payı ile)", fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Öneriyi Uygula", modifier = Modifier.weight(1f)) {
                            val o = cf.second.order
                            val len = cf.second.slot.endMin - cf.second.slot.startMin
                            val newSlot = cf.second.slot.copy(startMin = cf.suggestedStartMin, endMin = cf.suggestedStartMin + len)
                            s.update { Actions.updateOrder(it, if (cf.second.isDelivery) o.copy(delivery = newSlot) else o.copy(pickup = newSlot), s.now, "Randevu kaydırıldı: ${newSlot.label}") }
                            d.customer(o.customerId)?.let { c -> Device.whatsapp(context, c.phone, "Merhaba, ${o.code} randevunuz ${Format.date(newSlot.date)} ${newSlot.label} olarak güncellenmiştir.") }
                        }
                        SecondaryButton("Planı Düzenle", modifier = Modifier.weight(1f)) { go(Routes.order(cf.second.order.id)) }
                    }
                }
            }
        }
        if (plan.isEmpty()) item { Empty("Bu gün için randevu yok.") }
        plan.forEachIndexed { i, e ->
            item {
                val c = d.customer(e.order.customerId)
                SectionCard(onClick = { go(Routes.order(e.order.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(P.Orange), contentAlignment = Alignment.Center) { Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${e.slot.label} • ${d.addressOf(e.order)}", fontWeight = FontWeight.Bold)
                            Text("${c?.name ?: ""} • ${if (e.isDelivery) "Teslimat" else "Alım"} • ${orderSummary(e.order)}", color = P.Muted, fontSize = 13.sp)
                            if (e.isDelivery) {
                                val bal = Ledger.balance(d, e.order)
                                Text(if (bal > 0) "Tahsilat ${Format.money(bal)}" else "Ödendi", color = if (bal > 0) P.Orange else P.Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        IconButton(onClick = { Device.navigate(context, d.fullAddressOf(e.order)) }) { Icon(Icons.Default.Directions, "Yol tarifi", tint = P.Orange) }
                    }
                    d.promises.filter { it.orderId == e.order.id && !it.done }.forEach { Text("Söz: ${it.text}", color = P.Purple, fontSize = 12.sp) }
                }
            }
        }
        item { Note("Yol süresi harita bağlantısıyla hesaplanır. Çakışma kontrolünde işler arasında 30 dk yol payı kullanılır.", NoteKind.INFO) }
    }
}

// ---------------------------------------------------------------------------
// Sesle Sipariş
// ---------------------------------------------------------------------------

@Composable
fun VoiceOrderScreen(onBack: () -> Unit, onDraftReady: () -> Unit) {
    val d = appData()
    val s = store()
    var text by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    val draft = remember(text) { if (text.isBlank()) null else VoiceOrderParser.parse(text, s.today) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        listening = false
        if (res.resultCode == Activity.RESULT_OK) {
            res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { text = it }
        }
    }
    val context = LocalContext.current

    fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Siparişi anlatın")
        try {
            listening = true; launcher.launch(intent)
        } catch (e: Exception) {
            listening = false
            android.widget.Toast.makeText(context, "Ses tanıma bulunamadı; metni yazabilirsiniz.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun toOrder(v: VoiceOrderParser.Draft) {
        val t = d.settings.tariff
        val items = mutableListOf<OrderItem>()
        if (v.carpetSizes.isNotEmpty()) v.carpetSizes.forEach { (w, l) ->
            items += OrderItem(Actions.newId(), ItemKind.HALI, CarpetType.MAKINE.label, CarpetType.MAKINE, w, l, 1, PricingUnit.M2, t.carpetPerM2[CarpetType.MAKINE] ?: 0)
        }
        val missing = (v.carpetCount ?: 0) - v.carpetSizes.size
        repeat(missing.coerceAtLeast(0)) {
            items += OrderItem(Actions.newId(), ItemKind.HALI, CarpetType.MAKINE.label, CarpetType.MAKINE, 2.0, 3.0, 1, PricingUnit.M2, t.carpetPerM2[CarpetType.MAKINE] ?: 0, stainNote = "Ölçü sesle belirtilmedi")
        }
        v.sofaModel?.let { items += OrderItem(Actions.newId(), ItemKind.KOLTUK, "Koltuk takımı", quantity = 1, unit = PricingUnit.OTURUM, unitPrice = t.sofaPerSeat, sofa = SofaDetail(it)) }
        v.chairs?.let { items += OrderItem(Actions.newId(), ItemKind.SANDALYE, "Sandalye", quantity = it, unit = PricingUnit.ADET, unitPrice = t.chairEach) }
        val first = v.customerName?.split(" ")?.firstOrNull()
        val match = first?.let { f -> d.customers.filter { it.name.startsWith(f, true) } }?.singleOrNull()
        val part = v.dayPart ?: VoiceOrderParser.DayPart.SABAH
        s.pendingDraft = Order(
            id = "", code = "", customerId = match?.id ?: "",
            items = items,
            pickup = v.date?.let { TimeSlot(it.toString(), part.startMin, part.endMin) },
            notes = listOfNotNull(v.customerName?.takeIf { match == null }?.let { "Müşteri: $it" }, "Sesle alındı: \"${v.rawText}\"").joinToString("\n"),
        )
        onDraftReady()
    }

    Screen("Sesle Sipariş", onBack, subtitle = "Konuşun, siparişi sizin için anlayalım") {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(110.dp).clip(CircleShape).background(if (listening) P.Orange else P.OrangeSoft), contentAlignment = Alignment.Center) {
                    IconButton(onClick = { listen() }, modifier = Modifier.size(110.dp)) {
                        Icon(Icons.Default.Mic, "Dinle", tint = if (listening) Color.White else P.Orange, modifier = Modifier.size(52.dp))
                    }
                }
                Text(if (listening) "Dinleniyor..." else "Mikrofona dokunun", color = P.Orange, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            SectionCard("Konuşma metni", Icons.Default.Chat) {
                Field("Metni düzeltebilirsiniz", text, { text = it }, singleLine = false, placeholder = "Ayşe Hanım, iki halı. Biri ikiye üç, diğeri ikiye iki metre. Cuma sabahı alınacak.")
            }
        }
        draft?.let { v ->
            item {
                SectionCard("Algılanan Bilgiler", Icons.Default.FactCheck) {
                    KeyValue("Müşteri", v.customerName ?: "—", icon = Icons.Default.Person)
                    if (v.phone != null) KeyValue("Telefon", v.phone!!, icon = Icons.Default.Phone)
                    KeyValue("Halı", if (v.effectiveCarpetCount > 0) "${v.effectiveCarpetCount} adet" else "—", icon = Icons.Default.Layers)
                    if (v.carpetSizes.isNotEmpty()) KeyValue("Ölçüler", v.carpetSizes.joinToString(", ") { "${Format.number(it.first)}×${Format.number(it.second)}" }, icon = Icons.Default.Straighten)
                    if (v.totalM2 > 0) KeyValue("Toplam", Format.m2(v.totalM2), icon = Icons.Default.CropFree)
                    v.sofaModel?.let { KeyValue("Koltuk", it, icon = Icons.Default.Chair) }
                    v.chairs?.let { KeyValue("Sandalye", "$it adet", icon = Icons.Default.EventSeat) }
                    KeyValue("Alım", listOfNotNull(v.date?.let { Format.dayTitle(it) }, v.dayPart?.label).joinToString(" ").ifBlank { "—" }, icon = Icons.Default.Event)
                    if (v.isEmpty) Note("Bilgi algılanamadı. Metni düzenleyin veya tekrar konuşun.", NoteKind.WARN)
                    PrimaryButton("Bilgileri Kontrol Et", Icons.Default.ChevronRight, enabled = !v.isEmpty) { toOrder(v) }
                    Note("Kaydetmeden önce siz onaylarsınız. Taslak, Yeni Sipariş ekranında düzenlenebilir.", NoteKind.INFO)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Çevrimdışı Çalışma / Eşitleme
// ---------------------------------------------------------------------------

@Composable
fun SyncScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val pending = d.changes.filter { !it.synced }
    val byEntity = pending.groupBy { it.entity }
    var info by remember { mutableStateOf(false) }
    Screen("Çevrimdışı Çalışma", onBack, subtitle = "Bağlantı olmasa bile işinize devam edin", bottomBar = {
        BottomActions {
            PrimaryButton("Yeni Kayıt Oluştur", Icons.Default.AddCircle) { go(Routes.newOrder()) }
            SecondaryButton("Şimdi Eşitle", Icons.Default.Sync, enabled = pending.isNotEmpty()) { info = true }
        }
    }) {
        item { Note("Kayıtlarınız telefonda güvenle saklanıyor.", NoteKind.WARN, "Tüm veriler cihazda") }
        item {
            SectionCard("Telefona Kaydedilenler", Icons.Default.Storage) {
                if (byEntity.isEmpty()) Empty("Eşitlenmeyi bekleyen kayıt yok.")
                byEntity.forEach { (entity, list) ->
                    ListRow("${list.size} $entity kaydı", list.takeLast(2).joinToString(" • ") { it.summary }, Icons.Default.Description, trailing = { Badge("Senkron bekliyor", P.Orange, P.OrangeSoft) })
                }
            }
        }
        item {
            SectionCard("Son Eşitleme", Icons.Default.Sync) {
                Text(d.lastSyncAt?.let { Format.dateTime(it) } ?: "Henüz eşitlenmedi", fontWeight = FontWeight.SemiBold)
                Note("Bağlantı geldiğinde kayıtlar eşitlenir. Çakışan değişiklikler incelemeye alınır.", NoteKind.INFO)
                val conflicts = d.changes.filter { it.conflict }
                if (conflicts.isNotEmpty()) conflicts.forEach { Text("İnceleme: ${it.summary}", color = P.Red) }
            }
        }
    }
    if (info) AlertDialog(
        onDismissRequest = { info = false },
        title = { Text("Sunucu henüz bağlı değil") },
        text = { Text("Bu sürümde veriler yalnızca bu telefonda tutulur. Ekip içi eşitleme için sunucu (nekadarki.com) bağlantısı sonraki adımda eklenecek. Kayıtlar kaybolmaz; sunucu eklenince \"senkron bekliyor\" kayıtları gönderilir.") },
        confirmButton = { TextButton(onClick = { info = false }) { Text("Tamam", color = P.Orange) } },
    )
}

// ---------------------------------------------------------------------------
// Müşteriye Verilen Sözler
// ---------------------------------------------------------------------------

@Composable
fun PromisesScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    var tab by remember { mutableStateOf("Bugün") }
    var add by remember { mutableStateOf(false) }
    val today = s.today.toString()
    val list = when (tab) {
        "Bugün" -> d.promises.filter { !it.done && it.date <= today }
        "Yaklaşan" -> d.promises.filter { !it.done && it.date > today }
        else -> d.promises.filter { it.done }
    }.sortedBy { it.date }

    Screen("Müşteriye Verilen Sözler", onBack, subtitle = "Müşterilere verdiğimiz sözleri takip edelim", bottomBar = {
        BottomActions { PrimaryButton("Hatırlatma Ekle", Icons.Default.Add) { add = true } }
    }) {
        item {
            Segmented(listOf("Bugün", "Yaklaşan", "Tamamlanan"), tab, { t ->
                val n = when (t) { "Bugün" -> d.promises.count { !it.done && it.date <= today }; "Yaklaşan" -> d.promises.count { !it.done && it.date > today }; else -> d.promises.count { it.done } }
                "$t ($n)"
            }) { tab = it }
        }
        if (list.isEmpty()) item { Empty("Kayıt yok.") }
        list.forEach { p ->
            item(key = p.id) {
                val c = d.customer(p.customerId)
                val o = d.order(p.orderId)
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${c?.name ?: "—"}${o?.let { " • ${it.code}" } ?: ""}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Badge(p.kind.label, P.Purple, P.PurpleSoft)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (p.kind == PromiseKind.ARAMA) Icons.Default.Call else Icons.Default.Event, null, tint = P.Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(p.text)
                    }
                    Text(Format.dayTitle(LocalDate.parse(p.date)), color = P.Muted, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CheckRow("Tamamlandı", p.done) { on -> s.update { it.copy(promises = it.promises.map { x -> if (x.id == p.id) x.copy(done = on) else x }) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (c != null) SmallAction("Ara", Icons.Default.Call) { Device.call(context, c.phone) }
                        if (o != null) SmallAction("Sipariş", Icons.Default.OpenInNew) { go(Routes.order(o.id)) }
                    }
                }
            }
        }
    }

    if (add) {
        var cid by remember { mutableStateOf(d.customers.firstOrNull()?.id ?: "") }
        var text by remember { mutableStateOf("Gelmeden 30 dakika önce ara") }
        var kind by remember { mutableStateOf(PromiseKind.ARAMA) }
        var date by remember { mutableStateOf(s.today) }
        val orders = d.orders.filter { it.customerId == cid && it.status.isActive }
        var oid by remember(cid) { mutableStateOf(orders.firstOrNull()?.id) }
        AlertDialog(
            onDismissRequest = { add = false },
            title = { Text("Hatırlatma Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Select("Müşteri", cid, d.customers.map { it.id }, { d.customer(it)?.name ?: "" }) { cid = it }
                    if (orders.isNotEmpty()) Select("Sipariş", oid, listOf<String?>(null) + orders.map { it.id }, { id -> d.order(id)?.code ?: "—" }) { oid = it }
                    Select("Tür", kind, PromiseKind.entries, { it.label }) { kind = it }
                    Field("Söz", text, { text = it })
                    DateChips(date, s.today, 10) { date = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    s.update { it.copy(promises = it.promises + CustomerPromise(Actions.newId(), cid, oid, text.trim(), kind, date.toString())) }
                    add = false
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { add = false }) { Text("Vazgeç") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Apartmandan Toplu Alım
// ---------------------------------------------------------------------------

@Composable
fun BuildingsScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    var add by remember { mutableStateOf(false) }
    Screen("Apartmandan Toplu Alım", onBack, bottomBar = { BottomActions { PrimaryButton("Apartman Ekle", Icons.Default.Add) { add = true } } }) {
        if (d.buildings.isEmpty()) item { Empty("Kayıtlı apartman yok.") }
        d.buildings.forEach { b ->
            item(key = b.id) {
                val orders = d.orders.filter { it.buildingId == b.id && it.status.isActive }
                SectionCard(onClick = { go(Routes.building(b.id)) }) {
                    ListRow(b.name, "${b.neighborhood} / ${b.district} • ${orders.size} daire • ${orders.sumOf { Pricing.carpetCount(it.items) }} halı", Icons.Default.Apartment)
                }
            }
        }
    }
    if (add) {
        var name by remember { mutableStateOf("") }
        var hood by remember { mutableStateOf("") }
        var district by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { add = false },
            title = { Text("Apartman Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Apartman adı", name, { name = it })
                    Field("Mahalle", hood, { hood = it })
                    Field("İlçe", district, { district = it })
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    s.update { it.copy(buildings = it.buildings + Building(Actions.newId(), name.trim(), district.trim(), hood.trim())) }
                    add = false
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { add = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
fun BuildingScreen(buildingId: String, go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val b = d.buildings.firstOrNull { it.id == buildingId } ?: return
    val orders = d.orders.filter { it.buildingId == b.id && it.status != OrderStatus.IPTAL }.sortedBy { it.unitLabel }
    val active = orders.filter { it.status.isActive }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var addUnit by remember { mutableStateOf(false) }

    Screen(b.name, onBack, subtitle = "${b.neighborhood} / ${b.district}", bottomBar = {
        BottomActions {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Daire Ekle", Icons.Default.AddCircle, modifier = Modifier.weight(1f), color = P.Text) { addUnit = true }
                PrimaryButton("Alıma Başla", Icons.Default.PlayArrow, enabled = selected.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    selected.forEach { id -> s.update { Actions.setStatus(it, id, OrderStatus.TESLIM_ALINDI, s.now, s.user, "Toplu alım") } }
                    selected = emptySet()
                }
            }
        }
    }) {
        item {
            SectionCard {
                Text("${active.size} Daire • ${active.sumOf { Pricing.carpetCount(it.items) }} Halı", fontWeight = FontWeight.Bold)
                val alinacak = active.filter { it.status == OrderStatus.RANDEVU }.map { it.id }.toSet()
                if (alinacak.isNotEmpty()) CheckRow("Tümünü seç (alınacaklar)", selected.containsAll(alinacak)) { on -> selected = if (on) alinacak else emptySet() }
                else Text("Alınacak daire yok.", color = P.Muted, fontSize = 13.sp)
            }
        }
        orders.forEach { o ->
            item(key = o.id) {
                val c = d.customer(o.customerId)
                SectionCard(onClick = { go(Routes.order(o.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (o.status == OrderStatus.RANDEVU) Checkbox(checked = o.id in selected, onCheckedChange = { on -> selected = if (on) selected + o.id else selected - o.id })
                        Column(Modifier.weight(1f)) {
                            Text("${o.unitLabel ?: "Daire ?"} • ${c?.name ?: ""}", fontWeight = FontWeight.Bold)
                            Text(orderSummary(o), color = P.Muted, fontSize = 13.sp)
                        }
                        if (o.status == OrderStatus.RANDEVU) Badge("Alınacak", P.Orange, P.OrangeSoft) else StatusBadge(o.status)
                    }
                    KeyValue("Bakiye", Format.money(Ledger.balance(d, o)))
                }
            }
        }
        item { Note("Her dairenin hesabı ayrı tutulur.", NoteKind.INFO) }
    }

    if (addUnit) {
        var unit by remember { mutableStateOf("Daire ") }
        var cid by remember { mutableStateOf<String?>(null) }
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var count by remember { mutableStateOf("2") }
        AlertDialog(
            onDismissRequest = { addUnit = false },
            title = { Text("Daire Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Daire", unit, { unit = it })
                    Select("Müşteri", cid, listOf<String?>(null) + d.customers.map { it.id }, { d.customer(it)?.name ?: "+ Yeni müşteri" }) { cid = it }
                    if (cid == null) {
                        Field("Ad soyad", name, { name = it })
                        Field("Telefon", phone, { phone = it }, keyboard = KeyboardType.Phone)
                    }
                    Field("Halı adedi (ölçü alımda girilir)", count, { count = it }, keyboard = KeyboardType.Number)
                }
            },
            confirmButton = {
                TextButton(enabled = unit.isNotBlank() && (cid != null || name.isNotBlank()), onClick = {
                    s.update { data ->
                        var dd = data
                        var customerId = cid
                        val addr = Address(Actions.newId(), "Ev", b.district, b.neighborhood, "${b.name} ${unit.trim()}", b.id, unit.trim())
                        if (customerId == null) {
                            val c = Customer(Actions.newId(), name.trim(), phone.trim(), listOf(addr))
                            customerId = c.id
                            dd = Actions.upsertCustomer(dd, c, s.now)
                        }
                        val n = count.toIntOrNull()?.coerceIn(1, 20) ?: 1
                        val t = dd.settings.tariff
                        val order = Order(
                            id = Actions.newId(), code = "", customerId = customerId!!, addressId = addr.id,
                            items = listOf(OrderItem(Actions.newId(), ItemKind.HALI, CarpetType.MAKINE.label, CarpetType.MAKINE, null, null, n, PricingUnit.M2, t.carpetPerM2[CarpetType.MAKINE] ?: 0)),
                            pickup = TimeSlot(s.today.toString(), 9 * 60, 12 * 60),
                            buildingId = b.id, unitLabel = unit.trim(), assignee = s.user,
                        )
                        Actions.createOrder(dd, order, s.now, s.user).first
                    }
                    addUnit = false
                }) { Text("Ekle", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { addUnit = false }) { Text("Vazgeç") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Bekleyen İş Alarmı
// ---------------------------------------------------------------------------

@Composable
fun AlarmsScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val alarms = Operations.alarms(d, s.now)
    var priority by remember { mutableStateOf<Operations.Priority?>(null) }
    var settings by remember { mutableStateOf(false) }
    var assignFor by remember { mutableStateOf<Order?>(null) }
    val list = alarms.filter { priority == null || it.priority == priority }

    Screen("Bekleyen İş Alarmı", onBack, bottomBar = { BottomActions { PrimaryButton("Uyarı Sürelerini Ayarla", Icons.Default.Settings) { settings = true } } }) {
        item { Segmented(listOf<Operations.Priority?>(null) + Operations.Priority.entries, priority, { it?.let { p -> "Öncelik: ${p.label}" } ?: "Tümü (${alarms.size})" }) { priority = it } }
        if (list.isEmpty()) item { Note("Bekleyen veya geciken iş yok.", NoteKind.OK) }
        // Aynı siparişin birden çok uyarısı tek kartta toplanır.
        list.groupBy { it.order.id }.values.forEach { group ->
            val a = group.first()
            item(key = a.order.id) {
                val c = d.customer(a.order.customerId)
                SectionCard(onClick = { go(Routes.order(a.order.id)) }) {
                    Text("#${a.order.code} • ${c?.name ?: ""}", fontWeight = FontWeight.Bold)
                    group.forEach { g ->
                        Text(g.reason, color = if (g.priority == Operations.Priority.YUKSEK) P.Red else P.Amber, fontSize = 13.sp)
                    }
                    Text("Planlanan teslim: ${a.order.delivery?.let { "${Format.date(it.date)} ${TimeSlot.hm(it.startMin)}" } ?: "—"}", color = P.Muted, fontSize = 13.sp)
                    group.map { it.action }.distinct().forEachIndexed { i, action ->
                        val icon = when (action) {
                            Operations.AlarmAction.SORUMLU_ATA -> Icons.Default.PersonAdd
                            Operations.AlarmAction.MUSTERIYI_ARA -> Icons.Default.Call
                            Operations.AlarmAction.TALEBI_GOR -> Icons.Default.Description
                            Operations.AlarmAction.SIPARISI_AC -> Icons.Default.OpenInNew
                        }
                        val run = {
                            when (action) {
                                Operations.AlarmAction.SORUMLU_ATA -> assignFor = a.order
                                Operations.AlarmAction.MUSTERIYI_ARA -> c?.let { Device.call(context, it.phone) }
                                Operations.AlarmAction.TALEBI_GOR -> go(Routes.extras(a.order.id))
                                Operations.AlarmAction.SIPARISI_AC -> go(Routes.order(a.order.id))
                            }
                            Unit
                        }
                        if (i == 0) PrimaryButton(action.label, icon) { run() } else SecondaryButton(action.label, icon) { run() }
                    }
                }
            }
        }
    }

    assignFor?.let { o ->
        AlertDialog(
            onDismissRequest = { assignFor = null },
            title = { Text("Sorumlu Ata • ${o.code}") },
            text = { Column { d.settings.staff.forEach { st -> TextButton(onClick = { s.update { Actions.updateOrder(it, o.copy(assignee = st), s.now, "Sorumlu: $st") }; assignFor = null }) { Text(st) } } } },
            confirmButton = { TextButton(onClick = { assignFor = null }) { Text("Kapat") } },
        )
    }
    if (settings) {
        var t by remember { mutableStateOf(d.settings.alarms) }
        AlertDialog(
            onDismissRequest = { settings = false },
            title = { Text("Uyarı Süreleri") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Select("Kalite kontrolde en fazla", t.qualityControlMaxHours, listOf(6, 12, 24, 48), { "$it saat" }) { t = t.copy(qualityControlMaxHours = it) }
                    Select("Teslimata hazır bekleme", t.readyWaitMaxDays, listOf(1, 2, 3, 5, 7), { "$it gün" }) { t = t.copy(readyWaitMaxDays = it) }
                    Select("Ek işlem onayı bekleme", t.extraApprovalMaxHours, listOf(4, 12, 24, 48), { "$it saat" }) { t = t.copy(extraApprovalMaxHours = it) }
                    Select("Teslim tarihi yaklaşıyor uyarısı", t.dueSoonHours, listOf(12, 24, 48), { "$it saat kala" }) { t = t.copy(dueSoonHours = it) }
                }
            },
            confirmButton = { TextButton(onClick = { s.update { it.copy(settings = it.settings.copy(alarms = t)) }; settings = false }) { Text("Kaydet", color = P.Orange) } },
            dismissButton = { TextButton(onClick = { settings = false }) { Text("Vazgeç") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Kamerayla Halı Ölçümü (referans kartı + köşe işaretleme)
// ---------------------------------------------------------------------------

@Composable
fun MeasureScreen(onBack: () -> Unit, onAddToOrder: () -> Unit) {
    val d = appData()
    val s = store()
    var photo by remember { mutableStateOf<String?>(null) }
    val take = rememberPhotoTaker { photo = it; }
    val bitmap = remember(photo) { photo?.let { BitmapFactory.decodeFile(it) } }
    val points = remember { mutableStateListOf<Measurement.Pt>() }
    var cardCm by remember { mutableStateOf("20") }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var type by remember { mutableStateOf<CarpetType?>(null) }
    var confirmed by remember { mutableStateOf(false) }
    var manualW by remember { mutableStateOf("") }
    var manualL by remember { mutableStateOf("") }

    val cardM = (Format.parseDecimal(cardCm) ?: 20.0) / 100.0
    val result = if (points.size == 8) Measurement.estimate(points.subList(0, 4).toList(), cardM, cardM, points.subList(4, 8).toList()) else null
    val w = Format.parseDecimal(manualW) ?: result?.widthM
    val l = Format.parseDecimal(manualL) ?: result?.lengthM
    val area = if (w != null && l != null) Math.round(w * l * 100) / 100.0 else null
    val unitPrice = type?.let { d.settings.tariff.carpetPerM2[it] } ?: 0
    val stepText = when {
        bitmap == null -> "Halının fotoğrafını çekin. Dört köşe ve referans kartı görünmeli."
        points.size < 4 -> "Referans kartın köşelerine dokunun: ${listOf("sol-üst", "sağ-üst", "sağ-alt", "sol-alt")[points.size]} (${points.size}/4)"
        points.size < 8 -> "Halının köşelerine dokunun: ${listOf("sol-üst", "sağ-üst", "sağ-alt", "sol-alt")[points.size - 4]} (${points.size - 4}/4)"
        else -> "Ölçüm hesaplandı. Gerekirse düzeltin."
    }

    Screen("Kamerayla Halı Ölçümü", onBack, subtitle = "Halıyı çek • Ölçüyü doğrula • Fiyatı gör") {
        item {
            SectionCard {
                Note(stepText, NoteKind.INFO)
                if (bitmap != null) {
                    val img = remember(bitmap) { bitmap.asImageBitmap() }
                    Box(Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat() / bitmap.height).clip(RoundedCornerShape(12.dp)).onSizeChanged { boxSize = it }
                        .pointerInput(bitmap, points.size) {
                            detectTapGestures { off ->
                                if (points.size < 8 && boxSize.width > 0) {
                                    val sx = bitmap.width.toDouble() / boxSize.width
                                    val sy = bitmap.height.toDouble() / boxSize.height
                                    points += Measurement.Pt(off.x * sx, off.y * sy)
                                }
                            }
                        }) {
                        Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                        Canvas(Modifier.fillMaxSize()) {
                            if (boxSize.width == 0) return@Canvas
                            val kx = size.width / bitmap.width; val ky = size.height / bitmap.height
                            fun o(p: Measurement.Pt) = Offset((p.x * kx).toFloat(), (p.y * ky).toFloat())
                            points.forEachIndexed { i, p -> drawCircle(if (i < 4) Color(0xFF2F6FED) else Color(0xFFF26B1D), 10f, o(p)) }
                            fun poly(list: List<Measurement.Pt>, c: Color) {
                                for (i in list.indices) if (i > 0) drawLine(c, o(list[i - 1]), o(list[i]), 4f)
                                if (list.size == 4) drawLine(c, o(list[3]), o(list[0]), 4f)
                            }
                            poly(points.take(4), Color(0xFF2F6FED))
                            if (points.size > 4) poly(points.drop(4), Color(0xFFF26B1D))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallAction("Son noktayı sil", Icons.Default.Undo, Modifier.weight(1f)) { if (points.isNotEmpty()) points.removeAt(points.lastIndex) }
                        SmallAction("Yeniden çek", Icons.Default.CameraAlt, Modifier.weight(1f)) { points.clear(); take() }
                    }
                } else PrimaryButton("Fotoğraf Çek", Icons.Default.CameraAlt) { take() }
                Field("Referans kartı kenarı (cm)", cardCm, { cardCm = it }, keyboard = KeyboardType.Decimal)
            }
        }
        item {
            SectionCard("Ölçü ve Tür Kontrolü", Icons.Default.Straighten) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Tahmini en (m)", manualW, { manualW = it }, Modifier.weight(1f), KeyboardType.Decimal, placeholder = result?.widthM?.let { Format.number(it) })
                    Field("Tahmini boy (m)", manualL, { manualL = it }, Modifier.weight(1f), KeyboardType.Decimal, placeholder = result?.lengthM?.let { Format.number(it) })
                }
                KeyValue("Hesaplanan alan", area?.let { Format.m2(it) } ?: "—", bold = true)
                Text("Görsel tür tahmini — kullanıcı onayı gerekli", fontWeight = FontWeight.SemiBold)
                Segmented(listOf(CarpetType.MAKINE, CarpetType.SHAGGY, CarpetType.EL_DOKUMA, CarpetType.BAMBU, CarpetType.DIGER), type, { if (it == CarpetType.DIGER) "Emin değilim" else it.label }) { type = it }
                Note("Lif içeriği fotoğraftan kesin belirlenemez. Daha doğru sonuç için bakım etiketini kontrol edin.", NoteKind.INFO)
                PrimaryButton("Bilgileri Onayla", Icons.Default.Check, enabled = area != null && type != null) { confirmed = true }
            }
        }
        if (confirmed && area != null && type != null) item {
            SectionCard("Otomatik Fiyat Hesabı", Icons.Default.Calculate) {
                KeyValue("Onaylanan tür", type!!.label)
                KeyValue("Ölçü", Format.dims(w, l))
                KeyValue("Alan", Format.m2(area))
                KeyValue("Kayıtlı tarife", "${Format.money(unitPrice)} / m²")
                TotalBar("Toplam", Format.money(Math.round(area * unitPrice)))
                Text("Fiyat, işletmenin kayıtlı tarifesinden hesaplanır.", color = P.Muted, fontSize = 12.sp)
                Note("Nihai ücret, teslimde yapılacak ölçüme göre farklılık gösterebilir.", NoteKind.WARN, "Ölçüm tahminidir; teslim alırken kontrol edilir.")
                PrimaryButton("Siparişe Ekle", Icons.Default.Add) {
                    s.pendingDraft = Order(
                        id = "", code = "", customerId = "",
                        items = listOf(OrderItem(Actions.newId(), ItemKind.HALI, type!!.label, type, w, l, 1, PricingUnit.M2, unitPrice, photos = listOfNotNull(photo))),
                        notes = "Kamerayla ölçüldü (tahmini)",
                    )
                    onAddToOrder()
                }
            }
        }
    }
}

package com.proyika.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.proyika.app.Routes
import com.proyika.app.data.Device
import com.proyika.app.ui.*
import com.proyika.app.ui.Badge
import com.proyika.app.ui.Divider
import com.proyika.core.*

// ---------------------------------------------------------------------------
// Bugün — "Bugün Ne Yapmalıyım?"
// ---------------------------------------------------------------------------

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val d = appData()
    val s = store()
    val today = s.today
    val t = remember(d) { Operations.today(d, today) }
    val alarms = remember(d) { Operations.alarms(d, s.now) }
    val dueQuotes = remember(d) { d.quotes.count { q -> QuoteFollowup.isDue(q, d.customer(q.customerId), d.settings.reminderRules, s.now) } }
    val unsynced = d.changes.count { !it.synced }

    Screen(
        title = "Proyika",
        subtitle = "Halı ve Koltuk Yıkama",
        actions = {
            IconButton(onClick = { go(Routes.ALARMS) }) {
                BadgedBox(badge = { if (alarms.isNotEmpty()) androidx.compose.material3.Badge { Text("${alarms.size}") } }) {
                    Icon(Icons.Default.Notifications, "Uyarılar")
                }
            }
        },
    ) {
        item {
            Column {
                Text(Format.dayTitle(today), color = P.Muted)
                Text("Merhaba, ${d.settings.userName}", style = MaterialTheme.typography.headlineSmall)
                Text("Günün işlerini hızlıca gözden geçir.", color = P.Muted)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Yeni Sipariş", "${t.newOrders}", Icons.AutoMirrored.Filled.Assignment, P.Blue, P.BlueSoft, Modifier.weight(1f)) { go(Routes.ORDERS) }
                StatTile("Yıkamada", "${t.washing}", Icons.Default.WaterDrop, P.Orange, P.OrangeSoft, Modifier.weight(1f)) { go(Routes.ORDERS) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Teslimata Hazır", "${t.ready}", Icons.Default.LocalShipping, P.Green, P.GreenSoft, Modifier.weight(1f)) { go(Routes.ORDERS) }
                StatTile("Bekleyen Tahsilat", Format.money(t.pendingBalance), Icons.Default.AccountBalanceWallet, P.Red, P.RedSoft, Modifier.weight(1f)) { go(Routes.FINANCE) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Yeni Sipariş", Icons.Default.Add, modifier = Modifier.weight(1f)) { go(Routes.newOrder()) }
                SecondaryButton("Sesle", Icons.Default.Mic, modifier = Modifier.weight(0.6f)) { go(Routes.VOICE) }
            }
        }
        if (unsynced > 0) item {
            Note("$unsynced değişiklik telefonda kayıtlı, sunucuyla eşitlenmeyi bekliyor.", NoteKind.INFO)
        }
        item { TodoCard("Araca yüklenmeyen", "${t.notLoaded} parça", Icons.Default.LocalShipping, "Yüklemeyi Kontrol Et") { go(Routes.LOADING) } }
        item { TodoCard("Yarın teslim edilecek", "${t.tomorrowDeliveries} sipariş", Icons.AutoMirrored.Filled.Assignment, "Gün Planını Aç") { go(Routes.DAY_PLAN) } }
        item { TodoCard("Onay bekleyen", "${t.pendingApprovals} ek işlem", Icons.Default.PendingActions, "Onayları Gör") { go(Routes.ALARMS) } }
        item { TodoCard("Bugün alınacak ödeme", Format.money(t.collectToday), Icons.Default.Payments, "Tahsilat Listesi") { go(Routes.FINANCE) } }
        item { TodoCard("Hazır bekleyen (teslimat planı yok)", "${t.readyWaiting} sipariş", Icons.Default.Inventory2, "Teslimat Planla") { go(Routes.ORDERS) } }
        if (dueQuotes > 0) item { TodoCard("Hatırlatma zamanı gelen teklif", "$dueQuotes teklif", Icons.Default.NotificationsActive, "Teklif Takibi") { go(Routes.QUOTES) } }

        item {
            SectionCard("Bugünün İşleri", Icons.Default.Today, trailing = { TextButton(onClick = { go(Routes.DAY_PLAN) }) { Text("Tümünü Gör", color = P.Orange) } }) {
                if (t.todayJobs.isEmpty()) Empty("Bugün planlı randevu yok.")
                t.todayJobs.forEach { e ->
                    val c = d.customer(e.order.customerId)
                    ListRow(
                        title = c?.name ?: e.order.code,
                        subtitle = "${if (e.isDelivery) "Teslimat" else "Alım"} • ${orderSummary(e.order)}\n${d.addressOf(e.order)} • ${e.slot.label}",
                        leading = if (e.order.items.any { it.kind == ItemKind.KOLTUK }) Icons.Default.Chair else Icons.Default.Texture,
                        trailing = { StatusBadge(e.order.status) },
                        onClick = { go(Routes.order(e.order.id)) },
                    )
                }
            }
        }
        if (alarms.isNotEmpty()) item {
            SectionCard("Bekleyen İş Alarmı", Icons.Default.Warning, onClick = { go(Routes.ALARMS) }) {
                alarms.take(3).forEach { a -> Text("• ${orderLine(d, a.order)}: ${a.reason}", fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun TodoCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: String, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = P.Dark, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = P.Muted, fontSize = 13.sp)
                Text(value, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = P.Orange), contentPadding = PaddingValues(horizontal = 12.dp)) {
                Text(action, fontSize = 13.sp)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Siparişler — iş takibi
// ---------------------------------------------------------------------------

private enum class OrderFilter(val label: String, val match: (Order) -> Boolean) {
    AKTIF("Aktif", { it.status.isActive }),
    ALINACAK("Alınacak", { it.status == OrderStatus.RANDEVU }),
    YIKAMADA("Yıkamada", { it.status in setOf(OrderStatus.TESLIM_ALINDI, OrderStatus.KONTROL_EDILDI, OrderStatus.YIKAMADA) }),
    KURUTMADA("Kurutmada", { it.status in setOf(OrderStatus.KURUTMADA, OrderStatus.KALITE_KONTROL) }),
    HAZIR("Hazır", { it.status == OrderStatus.TESLIMATA_HAZIR }),
    TAMAMLANAN("Tamamlanan", { it.status == OrderStatus.TESLIM_EDILDI }),
    TUMU("Tümü", { true }),
}

@Composable
fun OrdersScreen(go: (String) -> Unit) {
    val d = appData()
    var filter by rememberSaveable { mutableStateOf(OrderFilter.AKTIF) }
    var query by rememberSaveable { mutableStateOf("") }
    var assignee by rememberSaveable { mutableStateOf("Tümü") }
    val list = remember(d, filter, query, assignee) {
        d.orders.filter(filter.match)
            .filter { assignee == "Tümü" || it.assignee == assignee }
            .filter { o ->
                query.isBlank() || o.code.contains(query, true) ||
                    (d.customer(o.customerId)?.let { it.name.contains(query, true) || it.phone.contains(query) } ?: false)
            }
            .sortedByDescending { it.createdAt }
    }
    val context = LocalContext.current

    Screen(
        title = "İş Takibi",
        actions = {
            IconButton(onClick = { go(Routes.QUOTES) }) { Icon(Icons.Default.RequestQuote, "Teklifler") }
            IconButton(onClick = { Device.shareFile(context, "proyika-siparisler.csv", Ledger.exportCsv(d), "text/csv") }) { Icon(Icons.Default.FileDownload, "Dışa aktar") }
        },
        bottomBar = { BottomActions { PrimaryButton("Yeni Sipariş", Icons.Default.Add) { go(Routes.newOrder()) } } },
    ) {
        item { Field("Sipariş veya müşteri ara", query, { query = it }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Alınacak", "${d.orders.count(OrderFilter.ALINACAK.match)}", Icons.Default.LocalShipping, P.Blue, P.BlueSoft, Modifier.weight(1f), highlight = filter == OrderFilter.ALINACAK, compact = true) { filter = OrderFilter.ALINACAK }
                StatTile("Yıkamada", "${d.orders.count(OrderFilter.YIKAMADA.match)}", Icons.Default.WaterDrop, modifier = Modifier.weight(1f), highlight = filter == OrderFilter.YIKAMADA, compact = true) { filter = OrderFilter.YIKAMADA }
                StatTile("Hazır", "${d.orders.count(OrderFilter.HAZIR.match)}", Icons.Default.CheckCircle, P.Green, P.GreenSoft, Modifier.weight(1f), highlight = filter == OrderFilter.HAZIR, compact = true) { filter = OrderFilter.HAZIR }
            }
        }
        item { Segmented(OrderFilter.entries, filter, { it.label }) { filter = it } }
        item { Select("Sorumlu Personel", assignee, listOf("Tümü") + d.settings.staff, { it }) { assignee = it } }
        if (list.isEmpty()) item { Empty("Bu filtrede sipariş yok.") }
        items(list, key = { it.id }) { o -> OrderCard(d, o) { go(Routes.order(o.id)) } }
    }
}

@Composable
fun OrderCard(d: AppData, o: Order, onClick: () -> Unit) {
    val c = d.customer(o.customerId)
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp)) {
                val photo = d.pieces.firstOrNull { it.orderId == o.id && it.photo != null }?.photo
                PhotoThumb(photo, 52.dp, kindIcon(o))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("#${o.code} • ${c?.name ?: "—"}", fontWeight = FontWeight.Bold)
                Text(orderSummary(o), color = P.Muted, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(o.status)
                    if (o.unitLabel != null) Badge(o.unitLabel!!, P.Muted, P.GreySoft)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Format.money(Ledger.orderTotal(d, o)), fontWeight = FontWeight.Bold)
                if (o.assignee.isNotBlank()) Text(o.assignee, fontSize = 12.sp, color = P.Muted)
                (o.pickup ?: o.delivery)?.let { Text(TimeSlot.hm(it.startMin), fontSize = 12.sp, color = P.Muted) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tara — parça kodu tarama / arama
// ---------------------------------------------------------------------------

@Composable
fun ScanScreen(go: (String) -> Unit) {
    val d = appData()
    val context = LocalContext.current
    var code by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun open(raw: String) {
        val c = raw.trim().substringAfterLast('/')
        val piece = d.pieces.firstOrNull { it.code.equals(c, true) }
        val order = d.orders.firstOrNull { it.code.equals(c, true) || it.code.equals("PR-$c", true) }
        when {
            piece != null -> { error = null; go(Routes.piece(piece.code)) }
            order != null -> { error = null; go(Routes.order(order.id)) }
            else -> error = "\"$c\" kodlu parça veya sipariş bulunamadı."
        }
    }

    val matches = remember(d, code) {
        if (code.length < 2) emptyList() else d.pieces.filter { it.code.contains(code, true) }.take(10)
    }

    Screen(title = "Etiket Tara") {
        item {
            SectionCard("Halı Pasaportu", Icons.Default.QrCode2) {
                Text("Her parça ayrı takip edilir. Etiketi tarayın veya kodu yazın.", color = P.Muted)
                PrimaryButton("Etiketi Tara", Icons.Default.QrCodeScanner) { Device.scan(context) { open(it) } }
                Field("Parça / sipariş kodu (ör. HALI-024-01)", code, { code = it.uppercase() })
                SecondaryButton("Kodu Aç", Icons.Default.Search, enabled = code.isNotBlank()) { open(code) }
                error?.let { Note(it, NoteKind.ERROR) }
            }
        }
        items(matches, key = { it.code }) { p ->
            val o = d.order(p.orderId)
            SectionCard(onClick = { go(Routes.piece(p.code)) }) {
                ListRow(p.code, "${o?.let { orderLine(d, it) } ?: ""} • ${p.carpetType?.label ?: p.kind.label}", leading = Icons.Default.Texture)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Raf / Askı", Icons.Default.Warehouse, modifier = Modifier.weight(1f)) { go(Routes.STORAGE) }
                SecondaryButton("Araç Yükleme", Icons.Default.LocalShipping, modifier = Modifier.weight(1f)) { go(Routes.LOADING) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Müşteriler
// ---------------------------------------------------------------------------

@Composable
fun CustomersScreen(go: (String) -> Unit) {
    val d = appData()
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Customer?>(null) }
    val list = remember(d, query) {
        d.customers.filter { query.isBlank() || it.name.contains(query, true) || it.phone.contains(query) || it.addresses.any { a -> a.short.contains(query, true) } }
            .sortedBy { it.name }
    }
    Screen(
        title = "Müşteriler",
        bottomBar = { BottomActions { PrimaryButton("Yeni Müşteri", Icons.Default.PersonAdd) { editing = Customer(Actions.newId(), "") } } },
    ) {
        item { Field("Ad, telefon veya bölge ara", query, { query = it }) }
        items(list, key = { it.id }) { c ->
            val acc = Ledger.customerAccount(d, c.id)
            SectionCard(onClick = { go(Routes.customer(c.id)) }) {
                ListRow(
                    c.name,
                    "${c.addresses.firstOrNull()?.short ?: ""} • ${d.orders.count { it.customerId == c.id }} sipariş",
                    leadingText = c.initials,
                    trailing = { if (acc.balance > 0) Badge(Format.money(acc.balance), P.Orange, P.OrangeSoft) },
                )
            }
        }
    }
    editing?.let { c -> CustomerEditDialog(c, onDismiss = { editing = null }) { editing = null; go(Routes.customer(it.id)) } }
}

@Composable
fun CustomerEditDialog(initial: Customer, onDismiss: () -> Unit, onSaved: (Customer) -> Unit) {
    val s = store()
    var name by remember { mutableStateOf(initial.name) }
    var phone by remember { mutableStateOf(initial.phone) }
    val a0 = initial.addresses.firstOrNull()
    var district by remember { mutableStateOf(a0?.district ?: "") }
    var hood by remember { mutableStateOf(a0?.neighborhood ?: "") }
    var line by remember { mutableStateOf(a0?.line ?: "") }
    var notes by remember { mutableStateOf(initial.notes) }
    var source by remember { mutableStateOf(initial.source) }
    var optOut by remember { mutableStateOf(initial.contactOptOut) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.name.isBlank()) "Yeni Müşteri" else "Müşteriyi Düzenle") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Müşteri adı", name, { name = it })
                Field("Telefon", phone, { phone = it }, keyboard = androidx.compose.ui.text.input.KeyboardType.Phone)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Mahalle", hood, { hood = it }, Modifier.weight(1f))
                    Field("İlçe", district, { district = it }, Modifier.weight(1f))
                }
                Field("Adres (sokak, bina, daire)", line, { line = it }, singleLine = false)
                Field("Özel not", notes, { notes = it }, singleLine = false, maxLength = 500)
                Select("Müşteri kaynağı", source, CustomerSource.entries, { it.label }) { source = it }
                CheckRow("Hatırlatma / kampanya mesajı istemiyor", optOut) { optOut = it }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                val addr = (a0 ?: Address(Actions.newId())).copy(district = district.trim(), neighborhood = hood.trim(), line = line.trim())
                val c = initial.copy(
                    name = name.trim(), phone = phone.trim(), notes = notes.trim(), source = source, contactOptOut = optOut,
                    addresses = listOf(addr) + initial.addresses.drop(1),
                )
                s.update { Actions.upsertCustomer(it, c, s.now) }
                onSaved(c)
            }) { Text("Kaydet", color = P.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

// ---------------------------------------------------------------------------
// Diğer — tüm modüller
// ---------------------------------------------------------------------------

@Composable
fun MoreScreen(go: (String) -> Unit) {
    val d = appData()
    data class Entry(val title: String, val sub: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val route: String)
    val groups = listOf(
        "Saha" to listOf(
            Entry("Akıllı Gün Planı", "Randevular, çakışma uyarısı, rota", Icons.Default.Route, Routes.DAY_PLAN),
            Entry("Sesle Sipariş", "Konuşun, taslağı onaylayın", Icons.Default.Mic, Routes.VOICE),
            Entry("Kamerayla Halı Ölçümü", "Referans kartıyla ölçü ve fiyat", Icons.Default.Straighten, Routes.MEASURE),
            Entry("Apartmandan Toplu Alım", "Her dairenin hesabı ayrı", Icons.Default.Apartment, Routes.BUILDINGS),
            Entry("Müşteriye Verilen Sözler", "Arama, saat ve teslimat sözleri", Icons.Default.Handshake, Routes.PROMISES),
            Entry("Çevrimdışı Çalışma", "${d.changes.count { !it.synced }} kayıt senkron bekliyor", Icons.Default.CloudOff, Routes.SYNC),
        ),
        "Operasyon" to listOf(
            Entry("Araç Yükleme Kontrolü", "Rotaya göre parça yükleme", Icons.Default.LocalShipping, Routes.LOADING),
            Entry("Raf ve Askı Konumu", "Depo konumu ve hareket geçmişi", Icons.Default.Warehouse, Routes.STORAGE),
            Entry("Bekleyen İş Alarmı", "Geciken ve onay bekleyen işler", Icons.Default.Alarm, Routes.ALARMS),
            Entry("Malzeme Stoğu", "Giriş/çıkış, alt sınır uyarısı", Icons.Default.Inventory2, Routes.STOCK),
            Entry("Makine ve Bakım", "Bakım takvimi, arıza kaydı", Icons.Default.Build, Routes.MACHINES),
            Entry("Fason Yıkama Takibi", "Fabrika m², sevkiyat, borç", Icons.Default.Factory, Routes.FASON),
        ),
        "Satış ve Finans" to listOf(
            Entry("Teklifler", "Kalemli teklif, onay, otomatik takip", Icons.Default.RequestQuote, Routes.QUOTES),
            Entry("Finans ve Tahsilat", "Tahsilat, gider, katkı, rapor", Icons.Default.BarChart, Routes.FINANCE),
            Entry("Hediye Hizmet", "Temizlik hediye et, hediye kodları", Icons.Default.CardGiftcard, Routes.GIFTS),
            Entry("Destek Talepleri", "Hizmet sonrası sorun bildirimleri", Icons.Default.SupportAgent, Routes.TICKETS),
        ),
        "Uygulama" to listOf(
            Entry("Ayarlar", "Tarife, personel, uyarı süreleri, veri", Icons.Default.Settings, Routes.SETTINGS),
        ),
    )
    Screen(title = "Diğer") {
        groups.forEach { (title, entries) ->
            item { Text(title, style = MaterialTheme.typography.titleMedium, color = P.Muted) }
            item {
                SectionCard {
                    entries.forEachIndexed { i, e ->
                        if (i > 0) Divider()
                        ListRow(e.title, e.sub, leading = e.icon, onClick = { go(e.route) })
                    }
                }
            }
        }
    }
}


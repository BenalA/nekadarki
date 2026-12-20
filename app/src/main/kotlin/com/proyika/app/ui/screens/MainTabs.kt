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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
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
        subtitle = Format.dayTitle(today),
        actions = {
            IconButton(onClick = { go(Routes.ALARMS) }) {
                BadgedBox(badge = { if (alarms.isNotEmpty()) androidx.compose.material3.Badge(containerColor = P.Orange) { Text("${alarms.size}") } }) {
                    Icon(Icons.Default.NotificationsNone, "Uyarılar")
                }
            }
        },
    ) {
        // Karşılama kartı
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(P.Orange, Color(0xFFFF8A3D))))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Merhaba, ${d.settings.userName}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Bugün ${t.todayJobs.size} iş planlı • ${t.ready} sipariş teslimata hazır",
                    color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroChip("Yeni Sipariş", Icons.Default.Add, Modifier.weight(1f)) { go(Routes.newOrder()) }
                    HeroChip("Sesle", Icons.Default.Mic, Modifier.weight(0.7f)) { go(Routes.VOICE) }
                }
            }
        }
        // Özet
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Yeni sipariş", "${t.newOrders}", Icons.AutoMirrored.Filled.Assignment, P.Blue, P.BlueSoft, Modifier.weight(1f)) { go(Routes.ORDERS) }
                StatTile("Yıkamada", "${t.washing}", Icons.Default.WaterDrop, P.Orange, P.OrangeSoft, Modifier.weight(1f)) { go(Routes.ORDERS) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Teslimata hazır", "${t.ready}", Icons.Default.LocalShipping, P.Green, P.GreenSoft, Modifier.weight(1f)) { go(Routes.ORDERS) }
                StatTile("Bekleyen tahsilat", Format.money(t.pendingBalance), Icons.Default.AccountBalanceWallet, P.Red, P.RedSoft, Modifier.weight(1f)) { go(Routes.FINANCE) }
            }
        }
        // Hızlı işlemler
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QuickAction("Gün Planı", Icons.Default.Route) { go(Routes.DAY_PLAN) }
                QuickAction("Ölçüm", Icons.Default.Straighten) { go(Routes.MEASURE) }
                QuickAction("Teklif", Icons.Default.RequestQuote) { go(Routes.QUOTES) }
                QuickAction("Finans", Icons.Default.BarChart) { go(Routes.FINANCE) }
            }
        }
        if (alarms.isNotEmpty()) item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.RedSoft).clickable { go(Routes.ALARMS) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Warning, null, tint = P.Red, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("${alarms.map { it.order.id }.distinct().size} iş dikkat bekliyor", fontWeight = FontWeight.SemiBold, color = P.Red, fontSize = 14.sp)
                    Text(alarms.first().let { "${it.order.code}: ${it.reason}" }, color = P.Text, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Default.ChevronRight, null, tint = P.Red)
            }
        }
        // Yapılacaklar
        item {
            SectionCard("Bugün ne yapmalıyım?", Icons.Default.Checklist) {
                TodoRow("Araca yüklenmeyen", "${t.notLoaded} parça", Icons.Default.LocalShipping, t.notLoaded > 0) { go(Routes.LOADING) }
                TodoRow("Yarın teslim edilecek", "${t.tomorrowDeliveries} sipariş", Icons.Default.Event, t.tomorrowDeliveries > 0) { go(Routes.DAY_PLAN) }
                TodoRow("Onay bekleyen ek işlem", "${t.pendingApprovals}", Icons.Default.PendingActions, t.pendingApprovals > 0) { go(Routes.ALARMS) }
                TodoRow("Bugün alınacak ödeme", Format.money(t.collectToday), Icons.Default.Payments, t.collectToday > 0) { go(Routes.FINANCE) }
                TodoRow("Hazır, teslimat planı yok", "${t.readyWaiting} sipariş", Icons.Default.Inventory2, t.readyWaiting > 0) { go(Routes.ORDERS) }
                if (dueQuotes > 0) TodoRow("Hatırlatma zamanı gelen teklif", "$dueQuotes", Icons.Default.NotificationsActive, true) { go(Routes.QUOTES) }
            }
        }
        // Bugünün işleri
        item { SectionTitle("Bugünün işleri", "Tümünü gör") { go(Routes.DAY_PLAN) } }
        if (t.todayJobs.isEmpty()) item { SectionCard { Empty("Bugün planlı randevu yok.") } }
        t.todayJobs.forEach { e ->
            item {
                val c = d.customer(e.order.customerId)
                SectionCard(onClick = { go(Routes.order(e.order.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(kindIcon(e.order), size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c?.name ?: e.order.code, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                            Text("${if (e.isDelivery) "Teslimat" else "Alım"} • ${orderSummary(e.order)}", color = P.Muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(d.addressOf(e.order), color = P.Muted, fontSize = 12.5.sp, maxLines = 1)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(TimeSlot.hm(e.slot.startMin), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            StatusBadge(e.order.status)
                        }
                    }
                }
            }
        }
        if (unsynced > 0) item { Note("$unsynced değişiklik telefonda kayıtlı, sunucuyla eşitlenmeyi bekliyor.", NoteKind.INFO) }
    }
}

@Composable
private fun HeroChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).clickable(onClick = onClick).padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = P.Orange, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = P.Orange, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun QuickAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Column(
        Modifier.width(78.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(54.dp).softCard(shape = RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = P.Orange, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = P.Text, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TodoRow(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon, if (active) P.Orange else P.Grey, if (active) P.OrangeSoft else P.GreySoft, 34.dp)
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f), color = if (active) P.Text else P.Muted)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (active) P.Text else P.Grey)
        Icon(Icons.Default.ChevronRight, null, tint = P.Grey, modifier = Modifier.size(20.dp))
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
            IconButton(onClick = { Device.shareFile(context, "proyika-siparisler.csv", Ledger.exportCsv(d), "text/csv") }) { Icon(Icons.Default.FileDownload, "Dışa aktar") }
            IconButton(onClick = { go(Routes.newOrder()) }) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(P.Orange), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, "Yeni sipariş", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        },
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
        item { Segmented(listOf("Tümü") + d.settings.staff, assignee, { if (it == "Tümü") "Tüm personel" else it }) { assignee = it } }
        if (list.isEmpty()) item { Empty("Bu filtrede sipariş yok.") }
        items(list, key = { it.id }) { o -> OrderCard(d, o) { go(Routes.order(o.id)) } }
    }
}

@Composable
fun OrderCard(d: AppData, o: Order, onClick: () -> Unit) {
    val c = d.customer(o.customerId)
    val photo = d.pieces.firstOrNull { it.orderId == o.id && it.photo != null }?.photo
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PhotoThumb(photo, 50.dp, kindIcon(o))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c?.name ?: "—", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("#${o.code} • ${orderSummary(o)}", color = P.Muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(Format.money(Ledger.orderTotal(d, o)), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusBadge(o.status)
            if (o.unitLabel != null) Badge(o.unitLabel!!, P.Muted, P.GreySoft)
            Spacer(Modifier.weight(1f))
            val meta = listOfNotNull(o.assignee.ifBlank { null }, (o.pickup ?: o.delivery)?.let { TimeSlot.hm(it.startMin) }).joinToString(" • ")
            if (meta.isNotBlank()) Text(meta, fontSize = 12.sp, color = P.Muted)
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
            Entry("Halı Ölçümü", "Referans kartıyla ölçü ve fiyat", Icons.Default.Straighten, Routes.MEASURE),
            Entry("Toplu Alım", "Her dairenin hesabı ayrı", Icons.Default.Apartment, Routes.BUILDINGS),
            Entry("Verilen Sözler", "Arama, saat ve teslimat sözleri", Icons.Default.Handshake, Routes.PROMISES),
            Entry("Çevrimdışı", "${d.changes.count { !it.synced }} kayıt senkron bekliyor", Icons.Default.CloudOff, Routes.SYNC),
        ),
        "Operasyon" to listOf(
            Entry("Araç Yükleme", "Rotaya göre parça yükleme", Icons.Default.LocalShipping, Routes.LOADING),
            Entry("Raf ve Askı", "Depo konumu ve hareket geçmişi", Icons.Default.Warehouse, Routes.STORAGE),
            Entry("İş Alarmları", "Geciken ve onay bekleyen işler", Icons.Default.Alarm, Routes.ALARMS),
            Entry("Malzeme Stoğu", "Giriş/çıkış, alt sınır uyarısı", Icons.Default.Inventory2, Routes.STOCK),
            Entry("Makine ve Bakım", "Bakım takvimi, arıza kaydı", Icons.Default.Build, Routes.MACHINES),
            Entry("Fason Takip", "Fabrika m², sevkiyat, borç", Icons.Default.Factory, Routes.FASON),
        ),
        "Satış ve Finans" to listOf(
            Entry("Teklifler", "Kalemli teklif, onay, otomatik takip", Icons.Default.RequestQuote, Routes.QUOTES),
            Entry("Finans", "Tahsilat, gider, katkı, rapor", Icons.Default.BarChart, Routes.FINANCE),
            Entry("Hediye Hizmet", "Temizlik hediye et, hediye kodları", Icons.Default.CardGiftcard, Routes.GIFTS),
            Entry("Destek Talepleri", "Hizmet sonrası sorun bildirimleri", Icons.Default.SupportAgent, Routes.TICKETS),
        ),
        "Uygulama" to listOf(
            Entry("Ayarlar", "Tarife, personel, uyarı süreleri, veri", Icons.Default.Settings, Routes.SETTINGS),
        ),
    )
    Screen(title = "Diğer", subtitle = "Tüm modüller • Sürüm ${com.proyika.app.BuildConfig.VERSION_NAME}") {
        groups.forEach { (title, entries) ->
            item { SectionTitle(title) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { e -> ModuleTile(e.title, e.icon, Modifier.weight(1f)) { go(e.route) } }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(104.dp).softCard().clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        IconBubble(icon, size = 38.dp)
        Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
    }
}


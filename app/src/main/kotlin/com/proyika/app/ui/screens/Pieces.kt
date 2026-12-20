package com.proyika.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------
// Halı Pasaportu + Teslim Alma Kaydı + Konum + Kuruma
// ---------------------------------------------------------------------------

@Composable
fun PieceScreen(code: String, go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val p = d.pieces.firstOrNull { it.code == code } ?: return
    val o = d.order(p.orderId)
    val c = o?.let { d.customer(it.customerId) }
    var tab by rememberSaveable { mutableStateOf("Pasaport") }
    var showQr by remember { mutableStateOf(false) }

    fun save(np: Piece, summary: String) = s.update { Actions.updatePiece(it, np, s.now, summary, s.user) }

    Screen("Halı Pasaportu", onBack, subtitle = p.code, actions = {
        IconButton(onClick = { Device.printLabel(context, p.code, "${c?.name ?: ""} • ${o?.code ?: ""}") }) { Icon(Icons.Default.Print, "Etiket yazdır") }
    }) {
        item { Segmented(listOf("Pasaport", "Teslim Alma", "Konum", "Kuruma", "Geçmiş"), tab, { it }) { tab = it } }
        when (tab) {
            "Pasaport" -> {
                item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val take = rememberPhotoTaker { path -> save(p.copy(photo = path), "Fotoğraf eklendi") }
                            PhotoThumb(p.photo, 110.dp, onClick = take)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.code, style = MaterialTheme.typography.titleLarge)
                                Text(c?.name ?: "—", fontWeight = FontWeight.SemiBold)
                                Text("Sipariş ${o?.code ?: "—"}", color = P.Muted)
                                o?.let { StatusBadge(it.status) }
                            }
                        }
                        Divider()
                        KeyValue("Tür", p.carpetType?.label ?: p.kind.label, icon = Icons.Default.Category)
                        if (p.widthM != null) KeyValue("Ölçü", Format.dims(p.widthM, p.lengthM), icon = Icons.Default.Straighten)
                        if (p.areaM2 > 0) KeyValue("Alan", Format.m2(p.areaM2), icon = Icons.Default.CropFree)
                        KeyValue("Renk", p.color.ifBlank { "—" }, icon = Icons.Default.Palette)
                        KeyValue("Konum", p.location?.label ?: "—", icon = Icons.Default.Place)
                        if (p.factoryShipmentId != null) KeyValue("Fason", d.shipments.firstOrNull { it.id == p.factoryShipmentId }?.let { "${it.code} • ${d.factories.firstOrNull { f -> f.id == it.factoryId }?.name}" } ?: "—", icon = Icons.Default.Factory)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton("Örnek Etiket", Icons.Default.QrCode2, modifier = Modifier.weight(1f)) { showQr = !showQr }
                            SecondaryButton("Siparişe Git", Icons.Default.OpenInNew, modifier = Modifier.weight(1f)) { o?.let { go(Routes.order(it.id)) } }
                        }
                        if (showQr) {
                            val bmp = remember(p.code) { Device.qr(p.code, 360).asImageBitmap() }
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(bmp, "QR", Modifier.size(180.dp))
                                Text(p.code, fontWeight = FontWeight.Bold)
                            }
                        }
                        Note("Her parça ayrı takip edilir.", NoteKind.WARN)
                    }
                }
                if (p.kind == ItemKind.HALI) item {
                    SectionCard("Ölçü düzeltme", Icons.Default.Straighten) {
                        var w by remember(p.code) { mutableStateOf(p.widthM?.let { Format.number(it) } ?: "") }
                        var l by remember(p.code) { mutableStateOf(p.lengthM?.let { Format.number(it) } ?: "") }
                        var color by remember(p.code) { mutableStateOf(p.color) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("En (m)", w, { w = it }, Modifier.weight(1f), androidx.compose.ui.text.input.KeyboardType.Decimal)
                            Field("Boy (m)", l, { l = it }, Modifier.weight(1f), androidx.compose.ui.text.input.KeyboardType.Decimal)
                        }
                        Field("Renk", color, { color = it })
                        Select("Halı türü", p.carpetType ?: CarpetType.MAKINE, CarpetType.entries, { it.label }) { t -> save(p.copy(carpetType = t), "Tür: ${t.label}") }
                        SecondaryButton("Teslim alımdaki ölçüyü kaydet", Icons.Default.Save) {
                            val nw = Format.parseDecimal(w); val nl = Format.parseDecimal(l)
                            save(p.copy(widthM = nw, lengthM = nl, color = color.trim()), "Ölçü: ${Format.dims(nw, nl)}")
                        }
                        Text("Not: Parça ölçüsü değişirse sipariş kalemindeki fiyatı sipariş ekranından güncelleyin.", color = P.Muted, fontSize = 12.sp)
                    }
                }
            }
            "Teslim Alma" -> item {
                val ic = p.intake
                SectionCard("Mevcut Durum", Icons.Default.Checklist) {
                    CheckRow("Saçak aşınması", ic.fringeWear) { save(p.copy(intake = ic.copy(fringeWear = it, recordedAt = s.now)), "Teslim alma: saçak aşınması") }
                    CheckRow("Önceden oluşmuş leke", ic.oldStain) { save(p.copy(intake = ic.copy(oldStain = it, recordedAt = s.now)), "Teslim alma: eski leke") }
                    CheckRow("Yırtık", ic.tear) { save(p.copy(intake = ic.copy(tear = it, recordedAt = s.now)), "Teslim alma: yırtık") }
                    var note by remember(p.code) { mutableStateOf(ic.note) }
                    Field("Not", note, { note = it }, singleLine = false, maxLength = 500, placeholder = "Sağ köşede eski çay lekesi.")
                    Text("Fotoğraflar (ön, arka, detay)", color = P.Muted, fontSize = 13.sp)
                    PhotoStrip(ic.photos, 6, onAdd = { ph -> save(p.copy(intake = ic.copy(photos = ic.photos + ph, recordedAt = s.now)), "Teslim alma fotoğrafı") })
                    PrimaryButton("Teslim Alma Kaydını Kaydet", Icons.Default.Save) {
                        save(p.copy(intake = ic.copy(note = note.trim(), recordedAt = s.now)), "Teslim alma kaydı")
                    }
                    if (ic.recordedAt != null) Text("Son kayıt: ${Format.dateTime(ic.recordedAt!!)}", color = P.Muted, fontSize = 12.sp)
                    o?.let { order ->
                        val count = d.pieces.count { it.orderId == order.id }
                        Note("$count parça teslim alındı • Sipariş ${order.code} kapsamında", NoteKind.INFO)
                        SecondaryButton("Müşteri Onayına Gönder", Icons.Default.Send) {
                            c?.let { cc ->
                                val txt = "Merhaba, ${order.code} kapsamında teslim aldığımız ${p.code} için mevcut durum: " +
                                    listOfNotNull("saçak aşınması".takeIf { ic.fringeWear }, "eski leke".takeIf { ic.oldStain }, "yırtık".takeIf { ic.tear }).ifEmpty { listOf("sorun yok") }.joinToString(", ") +
                                    (if (ic.note.isNotBlank()) ". Not: ${ic.note}" else "") + ". Bilginize."
                                Device.whatsapp(context, cc.phone, txt)
                            }
                        }
                    }
                }
            }
            "Konum" -> item {
                var section by remember(p.code) { mutableStateOf(p.location?.section ?: d.settings.sections.first()) }
                var slot by remember(p.code) { mutableStateOf(p.location?.slot ?: "Raf 01") }
                SectionCard("Raf ve Askı Konumu", Icons.Default.Warehouse) {
                    KeyValue("Mevcut konum", p.location?.label ?: "Atanmadı", bold = true)
                    p.moves.lastOrNull()?.let { Text("Son güncelleme: ${Format.dateTime(it.at)} • ${it.by}", color = P.Muted, fontSize = 12.sp) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Select("Yeni bölüm", section, d.settings.sections, { it }, Modifier.weight(1f)) { section = it }
                        Select("Yeni konum", slot, (1..12).map { "Raf %02d".format(it) } + (1..30).map { "Askı $it" }, { it }, Modifier.weight(1f)) { slot = it }
                    }
                    PrimaryButton("Konumu Güncelle", Icons.Default.Save) { s.update { Actions.movePiece(it, p.code, StorageLocation(section, slot), s.now, s.user) } }
                    Note("Her taşıma işleminde konum kaydedilir.", NoteKind.INFO)
                }
                Spacer(Modifier.height(12.dp))
                SectionCard("Hareket Geçmişi", Icons.Default.History) {
                    if (p.moves.isEmpty()) Empty("Hareket yok.")
                    p.moves.reversed().forEach { m -> KeyValue(m.location.label, "${Format.dateTime(m.at)} • ${m.by}") }
                }
            }
            "Kuruma" -> item {
                val dr = p.drying
                var nowMs by remember { mutableLongStateOf(s.now) }
                LaunchedEffect(Unit) { while (true) { delay(30_000); nowMs = System.currentTimeMillis() } }
                SectionCard("Kuruma ve Son Kontrol", Icons.Default.Air) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Geçen süre", color = P.Muted)
                            Text(dr.startedAt?.let { Format.duration(nowMs - it) } ?: "--:--", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Kuruma süresi ortam koşullarına göre değişiklik gösterebilir.", color = P.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    }
                    if (dr.startedAt == null) SecondaryButton("Kurumayı Başlat", Icons.Default.PlayArrow) { save(p.copy(drying = dr.copy(startedAt = s.now)), "Kuruma başladı") }
                    Text("Personel Kontrolü", fontWeight = FontWeight.SemiBold)
                    CheckRow("Yüzey kontrol edildi", dr.surfaceChecked) { save(p.copy(drying = dr.copy(surfaceChecked = it)), "Yüzey kontrolü") }
                    CheckRow("Taban ve kenarlar kontrol edildi", dr.edgesChecked) { save(p.copy(drying = dr.copy(edgesChecked = it)), "Taban/kenar kontrolü") }
                    CheckRow("Paketlemeye uygun", dr.readyForPacking) { save(p.copy(drying = dr.copy(readyForPacking = it)), "Paketlemeye uygun") }
                    Note("Süre tek başına kuruluk onayı değildir.", NoteKind.INFO)
                    Text("Kontrol fotoğrafları (isteğe bağlı)", color = P.Muted, fontSize = 13.sp)
                    PhotoStrip(dr.photos, 4, onAdd = { ph -> save(p.copy(drying = dr.copy(photos = dr.photos + ph)), "Kontrol fotoğrafı") })
                    PrimaryButton("Paketlemeye Geç", Icons.Default.Inventory, enabled = dr.canPack) {
                        save(p, "Paketlendi")
                        o?.let { order ->
                            val all = d.pieces.filter { it.orderId == order.id }.all { it.code == p.code || it.drying.canPack }
                            if (all && order.status.ordinal < OrderStatus.TESLIMATA_HAZIR.ordinal) {
                                s.update { Actions.setStatus(it, order.id, OrderStatus.TESLIMATA_HAZIR, s.now, s.user, "Tüm parçalar paketlemeye uygun") }
                            }
                        }
                    }
                }
            }
            else -> item {
                SectionCard("Geçmiş İşlemler", Icons.Default.History) {
                    p.events.reversed().forEach { e -> ListRow(e.text, "${Format.dateTime(e.at)}${if (e.by.isNotBlank()) " • ${e.by}" else ""}") }
                    val reworks = d.reworks.filter { it.pieceCode == p.code }
                    reworks.forEach { r -> Note("Tekrar işlem: ${r.reason} • ${Format.dateTime(r.createdAt)}", NoteKind.WARN) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Raf ve Askı (depo arama)
// ---------------------------------------------------------------------------

@Composable
fun StorageScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val context = LocalContext.current
    var q by remember { mutableStateOf("") }
    val inStore = d.pieces.filter { pc -> d.order(pc.orderId)?.status?.let { it.isActive && it != OrderStatus.RANDEVU } == true }
    val list = inStore.filter { q.isBlank() || it.code.contains(q, true) || (d.order(it.orderId)?.let { o -> d.customer(o.customerId)?.name?.contains(q, true) } == true) }
    Screen("Raf ve Askı Konumu", onBack) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Halı kodunu ara", q, { q = it.uppercase() }, Modifier.weight(1f))
                IconButton(onClick = { Device.scan(context) { code -> d.pieces.firstOrNull { it.code.equals(code, true) }?.let { go(Routes.piece(it.code)) } } }) {
                    Icon(Icons.Default.QrCodeScanner, "Tara", tint = P.Orange)
                }
            }
        }
        d.settings.sections.forEach { sec ->
            val here = list.filter { it.location?.section == sec }
            if (here.isNotEmpty()) item {
                SectionCard("$sec Bölümü", Icons.Default.Warehouse) {
                    here.forEach { pc -> ListRow("${pc.code} • ${pc.location?.slot}", d.order(pc.orderId)?.let { orderLine(d, it) }, Icons.Default.Texture, onClick = { go(Routes.piece(pc.code)) }) }
                }
            }
        }
        val noLoc = list.filter { it.location == null }
        if (noLoc.isNotEmpty()) item {
            SectionCard("Konumu atanmamış", Icons.Default.Warning) {
                noLoc.forEach { pc -> ListRow(pc.code, d.order(pc.orderId)?.let { orderLine(d, it) }, Icons.Default.Texture, onClick = { go(Routes.piece(pc.code)) }) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Araç Yükleme Kontrolü
// ---------------------------------------------------------------------------

@Composable
fun LoadingScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    var day by remember { mutableStateOf(s.today) }
    val st = Operations.loadingStatus(d, day)
    val stops = Operations.dayPlan(d, day).filter { it.isDelivery }
    var msg by remember { mutableStateOf<Pair<String, NoteKind>?>(null) }

    fun scan(code: String) {
        val p = d.pieces.firstOrNull { it.code.equals(code.trim(), true) }
        msg = when {
            p == null -> "Kod bulunamadı: $code" to NoteKind.ERROR
            st.routePieces.none { it.code == p.code } -> {
                s.update { Actions.updatePiece(it, p.copy(loadedOnVehicle = true), s.now, "Araca yüklendi (rota dışı!)", s.user) }
                "Yanlış rota: ${p.code} bu parça başka teslimat planında." to NoteKind.ERROR
            }
            else -> {
                s.update { Actions.updatePiece(it, p.copy(loadedOnVehicle = true, routeDate = day.toString()), s.now, "Araca yüklendi", s.user) }
                "${p.code} yüklendi." to NoteKind.OK
            }
        }
    }

    Screen("Araç Yükleme Kontrolü", onBack, bottomBar = {
        BottomActions {
            PrimaryButton("Etiket Tara", Icons.Default.QrCodeScanner) { Device.scan(context) { scan(it) } }
            SecondaryButton("Rotayı Başlat", Icons.Default.PlayArrow, enabled = st.canStart) { Device.route(context, stops.map { d.fullAddressOf(it.order) }) }
        }
    }) {
        item { DateChips(day, s.today, 7) { day = it } }
        item {
            SectionCard {
                Text(stops.joinToString(" → ") { d.addressOf(it.order).substringBefore(" /") }.ifBlank { "Bu gün teslimat yok" }, fontWeight = FontWeight.SemiBold)
                Progress(st.loaded, st.total, "${st.loaded} / ${st.total} parça yüklendi")
            }
        }
        msg?.let { item { Note(it.first, it.second) } }
        st.wrongRoute.forEach { p ->
            item {
                SectionCard(container = P.RedSoft) {
                    ListRow("Yanlış rota: ${p.code}", "Bu parça başka teslimat planında. Araçtan indirin.", Icons.Default.Block, trailing = {
                        TextButton(onClick = { s.update { Actions.updatePiece(it, p.copy(loadedOnVehicle = false), s.now, "Araçtan indirildi", s.user) } }) { Text("İndir", color = P.Red) }
                    })
                }
            }
        }
        item {
            SectionCard("Rotadaki Parçalar", Icons.Default.LocalShipping) {
                if (st.routePieces.isEmpty()) Empty("Rotada parça yok. Sipariş detayından teslimat planlayın.")
                st.routePieces.forEach { p ->
                    ListRow(p.code, d.order(p.orderId)?.let { d.customer(it.customerId)?.name }, Icons.Default.Texture, trailing = {
                        if (p.loadedOnVehicle) Badge("Yüklendi", P.Green, P.GreenSoft, Icons.Default.CheckCircle)
                        else TextButton(onClick = { scan(p.code) }) { Badge("Eksik", P.Amber, P.AmberSoft, Icons.Default.Error) }
                    }, onClick = { go(Routes.piece(p.code)) })
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Kalite: Koltuk Ön Kontrolü + Önce / Sonra
// ---------------------------------------------------------------------------

@Composable
fun QualityScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val o = d.order(orderId) ?: return
    val q = o.quality
    val c = d.customer(o.customerId)
    fun save(nq: QualityCheck, msg: String) = s.update { Actions.updateOrder(it, o.copy(quality = nq), s.now, msg) }
    val sofa = o.items.firstOrNull { it.kind == ItemKind.KOLTUK }

    Screen("Kalite Kontrol", onBack, subtitle = "#${o.code}") {
        item {
            SectionCard("Ön Kontrol", Icons.Default.FactCheck) {
                Text("Temizlik öncesi mevcut durumu kaydedin.", color = P.Muted)
                sofa?.let { item ->
                    Select("Kumaş", item.sofa?.fabric ?: FabricType.DOKUMA, FabricType.entries, { it.label }) { f ->
                        s.update { Actions.updateOrder(it, o.copy(items = o.items.map { x -> if (x.id == item.id) x.copy(sofa = (x.sofa ?: SofaDetail()).copy(fabric = f)) else x }), s.now, "Kumaş: ${f.label}") }
                    }
                }
                CheckRow("Bakım etiketi kontrol edildi", q.careLabel) { save(q.copy(careLabel = it), "Bakım etiketi") }
                CheckRow("Gizli alanda renk testi", q.hiddenAreaTest) { save(q.copy(hiddenAreaTest = it), "Gizli alan testi") }
                CheckRow("Mevcut hasar fotoğrafı", q.damagePhotos) { save(q.copy(damagePhotos = it), "Hasar fotoğrafı") }
                CheckRow("Uygulama uygunluğu", q.applicationSuitable) { save(q.copy(applicationSuitable = it), "Uygulama uygunluğu") }
                var note by remember { mutableStateOf(q.preNote) }
                Field("Not", note, { note = it }, singleLine = false, maxLength = 500, placeholder = "Sol kolçakta renk açılması mevcut.")
                if (!q.preCheckComplete) Note("Kontrol tamamlanmadan işleme geçmeyin.", NoteKind.WARN)
                PrimaryButton("Kontrolü Tamamla", Icons.Default.Check, enabled = q.preCheckComplete) {
                    save(q.copy(preNote = note.trim()), "Ön kontrol tamamlandı")
                    if (o.status.ordinal < OrderStatus.KONTROL_EDILDI.ordinal) s.update { Actions.setStatus(it, o.id, OrderStatus.KONTROL_EDILDI, s.now, s.user) }
                }
            }
        }
        item {
            SectionCard("Önce / Sonra Kaydı", Icons.Default.Compare) {
                Text("Aynı açıdan çekilen fotoğraflarla sonucu kaydedin. Daha tutarlı karşılaştırma için aynı açı önerilir.", color = P.Muted, fontSize = 13.sp)
                Text("Önce", fontWeight = FontWeight.SemiBold)
                PhotoStrip(q.beforePhotos, 4, onAdd = { save(q.copy(beforePhotos = q.beforePhotos + it), "Önce fotoğrafı") })
                Text("Sonra", fontWeight = FontWeight.SemiBold)
                PhotoStrip(q.afterPhotos, 4, onAdd = { save(q.copy(afterPhotos = q.afterPhotos + it), "Sonra fotoğrafı") })
                var note by remember { mutableStateOf(q.afterNote) }
                Field("İşlem notu", note, { note = it }, singleLine = false, maxLength = 500, placeholder = "Genel temizlik tamamlandı. Eski renk kaybı devam ediyor.")
                Text("Paylaşım Seçenekleri", fontWeight = FontWeight.SemiBold)
                CheckRow("Müşteriye gönder", q.shareWithCustomer, "Temizlik sonrası önizleme gönderilir.") { save(q.copy(shareWithCustomer = it, afterNote = note), "Paylaşım izni") }
                CheckRow("Tanıtımda kullanım izni", q.marketingConsent, "Sadece müşteri izin verirse kullanılabilir.") { save(q.copy(marketingConsent = it, afterNote = note), "Tanıtım izni") }
                Note("Tanıtım paylaşımı ayrı izin gerektirir.", NoteKind.INFO)
                PrimaryButton("Müşteriye Önizleme Gönder", Icons.Default.Send, enabled = q.shareWithCustomer) {
                    save(q.copy(afterNote = note.trim()), "Önizleme gönderildi")
                    c?.let { Device.whatsapp(context, it.phone, "Merhaba, ${o.code} siparişinizin temizliği tamamlandı. ${note.trim()}") }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Ev Yerleşim Hafızası
// ---------------------------------------------------------------------------

@Composable
fun PlacementScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val o = d.order(orderId) ?: return
    val pieces = d.pieces.filter { it.orderId == o.id && it.kind == ItemKind.HALI }
    val cushions = d.cushions.filter { it.orderId == o.id }
    var tab by remember { mutableStateOf("Odayı Kaydet") }

    Screen("Ev Yerleşim Hafızası", onBack, subtitle = "Halı hangi odadaydı? Minder hangi koltuğa aitti?") {
        item { Segmented(listOf("Odayı Kaydet", "Koltuk Parça", "Yerine Yerleştirme"), tab, { it }) { tab = it } }
        when (tab) {
            "Odayı Kaydet" -> {
                if (pieces.isEmpty()) item { Empty("Bu siparişte halı yok.") }
                pieces.forEach { p ->
                    item(key = p.code) {
                        val pl = p.placement ?: RoomPlacement()
                        var room by remember(p.code) { mutableStateOf(pl.room) }
                        var dir by remember(p.code) { mutableStateOf(pl.direction) }
                        var note by remember(p.code) { mutableStateOf(pl.note) }
                        var photo by remember(p.code) { mutableStateOf(pl.photo) }
                        val take = rememberPhotoTaker { photo = it }
                        SectionCard("${p.code} • ${Format.dims(p.widthM, p.lengthM)}", Icons.Default.Texture) {
                            PhotoThumb(photo, 140.dp, onClick = take)
                            Select("Oda", room, listOf("Salon", "Oturma odası", "Yatak odası", "Çocuk odası", "Koridor", "Mutfak", "Çalışma odası", "Diğer"), { it }) { room = it }
                            Select("Yön", dir.ifBlank { "Uzun kenar pencereye doğru" }, listOf("Uzun kenar pencereye doğru", "Kısa kenar pencereye doğru", "Uzun kenar kapıya doğru", "Kısa kenar kapıya doğru", "Koltuğa paralel", "Ortada"), { it }) { dir = it }
                            Field("Not", note, { note = it }, placeholder = "Desenli uç balkon tarafında")
                            Note("Yalnızca gerekli alanı çekin.", NoteKind.INFO)
                            PrimaryButton("Oda ve Yönü Kaydet", Icons.Default.Save) {
                                s.update { Actions.updatePiece(it, p.copy(placement = RoomPlacement(room, dir.ifBlank { "Uzun kenar pencereye doğru" }, note.trim(), photo)), s.now, "Yerleşim: $room", s.user) }
                            }
                        }
                    }
                }
            }
            "Koltuk Parça" -> {
                item {
                    var sofaLabel by remember { mutableStateOf("Üçlü Koltuk A") }
                    var room by remember { mutableStateOf("Salon") }
                    var code by remember { mutableStateOf("A1") }
                    var pos by remember { mutableStateOf("Sol oturum") }
                    SectionCard("Parça ekle", Icons.Default.Add) {
                        Text("Yön: koltuğa karşıdan bakış • A: oturum • S: sırt", color = P.Muted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Oda", room, { room = it }, Modifier.weight(1f))
                            Field("Koltuk", sofaLabel, { sofaLabel = it }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Select("Kod", code, listOf("A1", "A2", "A3", "A4", "S1", "S2", "S3", "S4", "K1", "K2"), { it }, Modifier.weight(1f)) { code = it }
                            Select("Konum", pos, listOf("Sol oturum", "Orta oturum", "Sağ oturum", "Sol sırt", "Orta sırt", "Sağ sırt", "Kolçak"), { it }, Modifier.weight(1f)) { pos = it }
                        }
                        PrimaryButton("Eşleştirmeyi Ekle", Icons.Default.Add) {
                            s.update { it.copy(cushions = it.cushions + CushionMapping(Actions.newId(), o.id, room, sofaLabel, code, pos)) }
                        }
                    }
                }
                cushions.forEach { m ->
                    item(key = m.id) {
                        val take = rememberPhotoTaker { ph -> s.update { it.copy(cushions = it.cushions.map { x -> if (x.id == m.id) x.copy(photo = ph) else x }) } }
                        SectionCard {
                            ListRow("${m.partCode} • ${m.position}", "${m.room} • ${m.sofaLabel}", Icons.Default.Weekend, trailing = {
                                if (m.photo != null) Badge("Kaydedildi", P.Green, P.GreenSoft, Icons.Default.CheckCircle)
                                else TextButton(onClick = take) { Text("Fotoğraf", color = P.Orange) }
                            })
                        }
                    }
                }
                item { Note("Parçalar fotoğraf ve uygun çıkarılabilir etiketle eşleştirilir.", NoteKind.INFO) }
            }
            else -> {
                val placed = pieces.filter { it.placement != null }
                item {
                    SectionCard("Teslimat Kontrolü", Icons.Default.FactCheck) {
                        placed.forEach { p ->
                            val pl = p.placement!!
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PhotoThumb(pl.photo, 64.dp)
                                Spacer(Modifier.width(8.dp))
                                Column { Text("${p.code} • ${pl.room}", fontWeight = FontWeight.SemiBold); Text(pl.direction, color = P.Muted, fontSize = 13.sp); if (pl.note.isNotBlank()) Text(pl.note, color = P.Muted, fontSize = 12.sp) }
                            }
                        }
                        if (placed.isEmpty() && cushions.isEmpty()) Empty("Alımda yerleşim kaydı yapılmamış.")
                        val verified = cushions.count { it.verifiedOnDelivery }
                        cushions.forEach { m ->
                            CheckRow("${m.partCode} • ${m.position}", m.verifiedOnDelivery, m.sofaLabel) { on -> s.update { it.copy(cushions = it.cushions.map { x -> if (x.id == m.id) x.copy(verifiedOnDelivery = on) else x }) } }
                        }
                        if (cushions.isNotEmpty()) Progress(verified, cushions.size, "$verified / ${cushions.size} minder doğru yerinde")
                        Note("Son kontrol personel tarafından yapılır.", NoteKind.INFO)
                    }
                }
            }
        }
    }
}

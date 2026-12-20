package com.proyika.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.proyika.app.data.Device
import com.proyika.app.ui.*
import com.proyika.app.ui.Badge
import com.proyika.core.*
import java.time.YearMonth

// ---------------------------------------------------------------------------
// Malzeme Stoğu
// ---------------------------------------------------------------------------

@Composable
fun StockScreen(onBack: () -> Unit) {
    val d = appData()
    val s = store()
    var moveFor by remember { mutableStateOf<Material?>(null) }
    var add by remember { mutableStateOf(false) }
    Screen("Malzeme Stoğu", onBack, bottomBar = { BottomActions { PrimaryButton("Yeni Malzeme", Icons.Default.Add) { add = true } } }) {
        val low = d.materials.filter { it.isLow }
        if (low.isNotEmpty()) item { Note(low.joinToString(", ") { it.name } + " alt sınırın altında.", NoteKind.WARN, "Eksik uyarısı") }
        d.materials.forEach { m ->
            item(key = m.id) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Science, null, tint = P.Orange, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontWeight = FontWeight.Bold)
                            Text("Kalan ${Format.number(m.current)} ${m.unit} • Alt sınır ${Format.number(m.minLevel)} ${m.unit}", color = P.Muted, fontSize = 13.sp)
                        }
                        if (m.isLow) Badge("Azaldı", P.Amber, P.AmberSoft, Icons.Default.Warning) else Badge("Yeterli", P.Green, P.GreenSoft, Icons.Default.Check)
                    }
                    ListRow("Giriş / Çıkış", m.movements.lastOrNull()?.let { "Son: ${Format.dateTime(it.at)} • ${if (it.quantity >= 0) "+" else "−"}${Format.number(kotlin.math.abs(it.quantity))} ${m.unit} ${it.note.lowercase()}" }, Icons.Default.SwapVert, onClick = { moveFor = m })
                }
            }
        }
        item { Note("Miktarlar girilen stok hareketlerinden hesaplanır.", NoteKind.INFO) }
    }
    moveFor?.let { m ->
        var qty by remember { mutableStateOf("") }
        var out by remember { mutableStateOf(true) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { moveFor = null },
            title = { Text("Stok Hareketi • ${m.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Segmented(listOf(false, true), out, { if (it) "Çıkış (kullanım)" else "Giriş (alım)" }) { out = it }
                    Field("Miktar (${m.unit})", qty, { qty = it }, keyboard = KeyboardType.Decimal)
                    Field("Not", note, { note = it })
                }
            },
            confirmButton = {
                TextButton(enabled = Format.parseDecimal(qty) != null, onClick = {
                    val v = Format.parseDecimal(qty) ?: 0.0
                    s.update { Actions.stockMove(it, m.id, if (out) -v else v, note.trim().ifBlank { if (out) "Kullanım" else "Alım" }, s.now) }
                    moveFor = null
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { moveFor = null }) { Text("Vazgeç") } },
        )
    }
    if (add) {
        var name by remember { mutableStateOf("") }
        var unit by remember { mutableStateOf("L") }
        var min by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { add = false },
            title = { Text("Yeni Malzeme") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Ad", name, { name = it })
                    Select("Birim", unit, listOf("L", "kg", "adet", "paket", "rulo"), { it }) { unit = it }
                    Field("Alt sınır", min, { min = it }, keyboard = KeyboardType.Decimal)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    s.update { it.copy(materials = it.materials + Material(Actions.newId(), name.trim(), unit, Format.parseDecimal(min) ?: 0.0)) }
                    add = false
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { add = false }) { Text("Vazgeç") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Makine ve Bakım
// ---------------------------------------------------------------------------

@Composable
fun MachinesScreen(onBack: () -> Unit) {
    val d = appData()
    val s = store()
    var recordFor by remember { mutableStateOf<Pair<Machine, Boolean>?>(null) }
    Screen("Makine ve Bakım", onBack) {
        d.machines.forEach { m ->
            item(key = m.id) {
                val overdue = m.nextCheck?.let { it < s.today.toString() } == true
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CleaningServices, null, tint = P.Orange, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontWeight = FontWeight.Bold)
                            m.holder?.let { Text("Kullanan: $it${m.expectedReturnMin?.let { r -> " • dönüş ${TimeSlot.hm(r)}" } ?: ""}", color = P.Muted, fontSize = 13.sp) }
                        }
                        Badge(m.status.label, when (m.status) { MachineStatus.DEPODA -> P.Green; MachineStatus.KULLANIMDA -> P.Blue; MachineStatus.BAKIMDA -> P.Amber; MachineStatus.ARIZALI -> P.Red },
                            when (m.status) { MachineStatus.DEPODA -> P.GreenSoft; MachineStatus.KULLANIMDA -> P.BlueSoft; MachineStatus.BAKIMDA -> P.AmberSoft; MachineStatus.ARIZALI -> P.RedSoft })
                    }
                    Row {
                        Column(Modifier.weight(1f)) { Text("Son Bakım", color = P.Muted, fontSize = 12.sp); Text(m.lastMaintenance?.let { Format.date(it) } ?: "—", fontWeight = FontWeight.SemiBold) }
                        Column(Modifier.weight(1f)) { Text("Sonraki Kontrol", color = P.Muted, fontSize = 12.sp); Text(m.nextCheck?.let { Format.date(it) } ?: "—", fontWeight = FontWeight.SemiBold, color = if (overdue) P.Red else P.Text) }
                    }
                    if (overdue) Note("Bakım kontrolü gecikti.", NoteKind.WARN)
                    Select("Durum", m.status, MachineStatus.entries, { it.label }) { st ->
                        s.update { it.copy(machines = it.machines.map { x -> if (x.id == m.id) x.copy(status = st, holder = if (st == MachineStatus.KULLANIMDA) x.holder ?: s.user else null, expectedReturnMin = if (st == MachineStatus.KULLANIMDA) x.expectedReturnMin else null) else x }) }
                    }
                    if (m.status == MachineStatus.KULLANIMDA) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Select("Kullanan", m.holder ?: s.user, d.settings.staff, { it }, Modifier.weight(1f)) { h -> s.update { it.copy(machines = it.machines.map { x -> if (x.id == m.id) x.copy(holder = h) else x }) } }
                        Select("Tahmini dönüş", m.expectedReturnMin ?: (17 * 60), (16..40).map { it * 30 }, { TimeSlot.hm(it) }, Modifier.weight(1f)) { r -> s.update { it.copy(machines = it.machines.map { x -> if (x.id == m.id) x.copy(expectedReturnMin = r) else x }) } }
                    }
                    Text("Bakım Kontrol Listesi", fontWeight = FontWeight.SemiBold)
                    m.checklist.forEach { Text("• $it", fontSize = 13.sp) }
                    Text("Bakım Geçmişi", fontWeight = FontWeight.SemiBold)
                    if (m.records.isEmpty()) Text("Kayıt yok.", color = P.Muted)
                    m.records.reversed().take(5).forEach { r -> Text("${Format.dateTime(r.at)} • ${if (r.isFault) "Arıza: " else ""}${r.text}", fontSize = 13.sp, color = if (r.isFault) P.Red else P.Text) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Bakım Kaydı", Icons.Default.Build, modifier = Modifier.weight(1f)) { recordFor = m to false }
                        SecondaryButton("Arıza Bildir", Icons.Default.ReportProblem, modifier = Modifier.weight(1f), color = P.Red) { recordFor = m to true }
                    }
                }
            }
        }
        item { Note("Üretici bakım talimatları esas alınır.", NoteKind.INFO) }
    }
    recordFor?.let { (m, fault) ->
        val checks = remember { mutableStateListOf<String>() }
        var text by remember { mutableStateOf(if (fault) "" else "Periyodik bakım tamamlandı") }
        var nextDays by remember { mutableIntStateOf(30) }
        AlertDialog(
            onDismissRequest = { recordFor = null },
            title = { Text(if (fault) "Arıza Bildir" else "Bakım Kaydı Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!fault) m.checklist.forEach { c -> CheckRow(c, c in checks) { on -> if (on) checks += c else checks -= c } }
                    Field(if (fault) "Arıza açıklaması" else "Not", text, { text = it }, singleLine = false)
                    if (!fault) Select("Sonraki kontrol", nextDays, listOf(7, 15, 30, 60, 90), { "$it gün sonra" }) { nextDays = it }
                }
            },
            confirmButton = {
                TextButton(enabled = text.isNotBlank() && (fault || checks.size == m.checklist.size), onClick = {
                    s.update { Actions.machineRecord(it, m.id, MaintenanceRecord(s.now, text.trim(), s.user, fault), if (fault) null else s.today.plusDays(nextDays.toLong()).toString()) }
                    recordFor = null
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { recordFor = null }) { Text("Vazgeç") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Yola Çıkmadan Hazır mı? — ekipman hazırlığı
// ---------------------------------------------------------------------------

@Composable
fun PrepScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val context = LocalContext.current
    val o = d.order(orderId) ?: return
    val c = d.customer(o.customerId)
    val prep = d.preps.firstOrNull { it.orderId == o.id } ?: JobPrep(o.id)
    val st = Operations.prepStatus(d, o)
    var editList by remember { mutableStateOf(false) }

    fun savePrep(p: JobPrep) = s.update { data ->
        data.copy(preps = if (data.preps.any { it.orderId == o.id }) data.preps.map { if (it.orderId == o.id) p else it } else data.preps + p)
    }

    Screen("Yola Çıkmadan Hazır mı?", onBack, subtitle = "${o.pickup?.let { TimeSlot.hm(it.startMin) } ?: ""} • ${c?.name ?: ""} • ${orderSummary(o)}", bottomBar = {
        BottomActions {
            PrimaryButton("Ekipmanları Tara", Icons.Default.QrCodeScanner) {
                Device.scan(context) { code -> st.required.firstOrNull { it.id.equals(code, true) || it.name.equals(code, true) }?.let { e -> savePrep(prep.copy(loaded = prep.loaded + e.id)) } }
            }
            SecondaryButton("Hazırlığı Tamamla", Icons.Default.Check, enabled = st.canComplete, color = P.Green) {
                s.update { Actions.updateOrder(it, o, s.now, "Ekipman hazırlığı tamamlandı") }
                onBack()
            }
        }
    }) {
        item {
            SectionCard("İşe Özel Hazırlık", Icons.Default.Handyman) {
                Badge("İşletmenin hizmet şablonundan", P.Orange, P.OrangeSoft, Icons.Default.Description)
                Progress(st.readyCount, st.required.size, "Gerekli Ekipmanlar • ${st.readyCount}/${st.required.size} kalem hazır")
                st.required.forEach { e ->
                    CheckRow(e.name, e.id in prep.loaded, listOf(e.location.takeIf { it.isNotBlank() && it != "—" }, "Stokta yok".takeIf { !e.inStock }).filterNotNull().joinToString(" • ").ifBlank { null }) { on ->
                        savePrep(prep.copy(loaded = if (on) prep.loaded + e.id else prep.loaded - e.id))
                    }
                }
                Select("Çıkış saati", prep.departureMin ?: ((o.pickup?.startMin ?: (10 * 60)) - 45), (14..40).map { it * 30 + 15 }.sorted(), { TimeSlot.hm(it) }) { savePrep(prep.copy(departureMin = it)) }
                SmallAction("Listeyi Düzenle", Icons.Default.Edit) { editList = true }
                Note("Listeyi kendi ekipmanınıza göre düzenleyin.", NoteKind.INFO)
            }
        }
        st.machineIssue?.let { issue ->
            item {
                SectionCard("Ortak Cihaz Kontrolü", Icons.Default.CleaningServices, container = P.AmberSoft) {
                    Text(issue.machine.name, fontWeight = FontWeight.Bold)
                    KeyValue("Kullanan", issue.machine.holder ?: issue.machine.status.label)
                    KeyValue("Tahmini dönüş", issue.machine.expectedReturnMin?.let { TimeSlot.hm(it) } ?: "—")
                    KeyValue("Senin çıkışın", (prep.departureMin ?: o.pickup?.startMin?.minus(45))?.let { TimeSlot.hm(it) } ?: "—")
                    Note("Bu cihaz çıkış saatine yetişmiyor.", NoteKind.ERROR)
                    issue.alternative?.let { alt ->
                        Text("${alt.name} • ${alt.status.label} • Kullanıma uygun", color = P.Green)
                        PrimaryButton("${alt.name.substringAfterLast("Makinesi ").let { "Makine $it" }} için ayır", Icons.Default.EventAvailable) { savePrep(prep.copy(reservedMachineId = alt.id)) }
                    } ?: Text("Uygun alternatif cihaz yok.", color = P.Red)
                }
            }
        }
        if (prep.reservedMachineId != null && st.machineIssue == null) item {
            Note("${d.machines.firstOrNull { it.id == prep.reservedMachineId }?.name} sana ayrıldı.", NoteKind.OK, "Cihaz Rezervasyonu")
        }
        if (st.missing.isNotEmpty()) item {
            SectionCard("Çıkış Kontrolü • Eksik Ekipman", Icons.Default.Warning, container = P.RedSoft) {
                Text("Aşağıdaki ekipmanlar henüz yüklenmedi.", color = P.Muted)
                st.missing.forEach { e ->
                    ListRow(e.name, e.location, Icons.Default.Inventory2, trailing = {
                        TextButton(onClick = { savePrep(prep.copy(loaded = prep.loaded + e.id)) }) { Text("Yüklendi", color = P.Orange) }
                    })
                }
                Note("Eksik kalemler giderilmeden hazırlık tamamlanmaz.", NoteKind.WARN)
            }
        }
    }

    if (editList) {
        val kinds = o.items.map { it.kind }.distinct()
        AlertDialog(
            onDismissRequest = { editList = false },
            title = { Text("Hizmet Şablonu") },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    kinds.forEach { k ->
                        val tpl = d.templates.firstOrNull { it.kind == k } ?: EquipmentTemplate(k, emptyList())
                        Text(k.label, fontWeight = FontWeight.Bold)
                        d.equipment.forEach { e ->
                            CheckRow(e.name, e.id in tpl.equipmentIds, e.location) { on ->
                                val nt = tpl.copy(equipmentIds = if (on) tpl.equipmentIds + e.id else tpl.equipmentIds - e.id)
                                s.update { data -> data.copy(templates = data.templates.filter { it.kind != k } + nt) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editList = false }) { Text("Tamam", color = P.Orange) } },
        )
    }
}

// ---------------------------------------------------------------------------
// Evcil Hayvan Bilgisi ve Malzeme Hazırlığı
// ---------------------------------------------------------------------------

@Composable
fun PetScreen(orderId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val o = d.order(orderId) ?: return
    val pet = o.pet ?: PetInfo()
    var tab by remember { mutableStateOf("Evcil Hayvan") }
    val prep = d.preps.firstOrNull { it.orderId == o.id } ?: JobPrep(o.id)
    fun savePet(p: PetInfo) = s.update { Actions.updateOrder(it, o.copy(pet = p), s.now, "Evcil hayvan bilgisi") }
    fun savePrep(p: JobPrep) = s.update { data -> data.copy(preps = if (data.preps.any { it.orderId == o.id }) data.preps.map { if (it.orderId == o.id) p else it } else data.preps + p) }

    val tpl = d.templates.filter { t -> o.items.any { it.kind == t.kind } }
    val petEquip = tpl.flatMap { it.petExtraIds }.distinct().mapNotNull { id -> d.equipment.firstOrNull { it.id == id } }

    Screen("Evcil Hayvan ve Malzeme", onBack, subtitle = "${o.code} • ${orderSummary(o)}") {
        item { Segmented(listOf("Evcil Hayvan", "Malzeme Hazırlığı", "Satın Alma"), tab, { it }) { tab = it } }
        when (tab) {
            "Evcil Hayvan" -> item {
                SectionCard("Evde evcil hayvan var mı?", Icons.Default.Pets) {
                    Segmented(PetPresence.entries, pet.presence, { it.label }) { savePet(pet.copy(presence = it)) }
                    if (pet.presence == PetPresence.VAR) {
                        Text("Hayvan Türü", fontWeight = FontWeight.SemiBold)
                        MultiSegmented(PetSpecies.entries, pet.species, { it.label }) { sp -> savePet(pet.copy(species = if (sp in pet.species) pet.species - sp else pet.species + sp)) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Select("Hayvan sayısı", pet.count.coerceAtLeast(1), (1..6).toList(), { "$it" }, Modifier.weight(1f)) { savePet(pet.copy(count = it)) }
                            Select("Tüy yoğunluğu", pet.furDensity ?: FurDensity.ORTA, FurDensity.entries, { it.label }, Modifier.weight(1f)) { savePet(pet.copy(furDensity = it)) }
                        }
                        Text("Bildirilen Durum", fontWeight = FontWeight.SemiBold)
                        PetCondition.entries.forEach { pc -> CheckRow(pc.label, pc in pet.conditions) { on -> savePet(pet.copy(conditions = if (on) pet.conditions + pc else pet.conditions - pc)) } }
                        Select("Etkilenen bölge", pet.affectedArea.ifBlank { "Bilinmiyor" }, listOf("Bilinmiyor", "Sol oturum", "Orta oturum", "Sağ oturum", "Sırt minderleri", "Kolçaklar", "Halının tamamı", "Halı kenarı"), { it }) { savePet(pet.copy(affectedArea = it)) }
                        Select("Önceki müdahale", pet.previousTreatment, listOf("Bilinmiyor", "Yok", "Evde ürün uygulandı", "Profesyonel temizlik yapıldı"), { it }) { savePet(pet.copy(previousTreatment = it)) }
                    }
                    Text("Fotoğraflar", color = P.Muted, fontSize = 13.sp)
                    val photos = o.quality.beforePhotos
                    PhotoStrip(photos, 4, onAdd = { ph -> s.update { Actions.updateOrder(it, o.copy(quality = o.quality.copy(beforePhotos = photos + ph)), s.now, "Evcil hayvan fotoğrafı") } })
                }
            }
            "Malzeme Hazırlığı" -> item {
                SectionCard("Kontrol önerisi", Icons.Default.Lightbulb) {
                    Text("Evcil hayvan kaydına göre", color = P.Muted)
                    Text("Temel Ekipman Kontrolü", fontWeight = FontWeight.SemiBold)
                    if (pet.presence != PetPresence.VAR) Text("Evcil hayvan kaydı yok; ek ekipman önerisi yok.", color = P.Muted)
                    else petEquip.forEach { e ->
                        CheckRow(e.name, e.id in prep.loaded, trailing = { if (e.inStock) Badge("Stokta", P.Green, P.GreenSoft) else Badge("Eksik", P.Amber, P.AmberSoft, Icons.Default.Warning) }) { on ->
                            savePrep(prep.copy(loaded = if (on) prep.loaded + e.id else prep.loaded - e.id))
                        }
                    }
                    Text("Ürün Değerlendirmesi", fontWeight = FontWeight.SemiBold)
                    ListRow("Kumaşa uygun leke / koku ürünü", "Ürün seçimi bekliyor", Icons.Default.Science)
                    Text("Uygulama Öncesi Gerekli Kontroller", fontWeight = FontWeight.SemiBold)
                    CheckRow("Kumaş ve bakım etiketi", o.quality.careLabel) { v -> s.update { Actions.updateOrder(it, o.copy(quality = o.quality.copy(careLabel = v)), s.now, "Bakım etiketi") } }
                    CheckRow("Üretici kullanım talimatı", o.quality.applicationSuitable) { v -> s.update { Actions.updateOrder(it, o.copy(quality = o.quality.copy(applicationSuitable = v)), s.now, "Üretici talimatı") } }
                    CheckRow("Gizli alanda uyumluluk testi", o.quality.hiddenAreaTest) { v -> s.update { Actions.updateOrder(it, o.copy(quality = o.quality.copy(hiddenAreaTest = v)), s.now, "Gizli alan testi") } }
                    Note("Evcil hayvan bilgisi tek başına ürün veya doz seçtirmez.", NoteKind.INFO)
                    PrimaryButton("Eksikleri Listeye Ekle", Icons.Default.PlaylistAdd, enabled = pet.presence == PetPresence.VAR) {
                        val missing = petEquip.filter { !it.inStock && it.id !in prep.loaded }.map { PurchaseItem(it.name, "0", "1 set") }
                        val product = if (PetCondition.IDRAR in pet.conditions || PetCondition.KUSMUK in pet.conditions) listOf(PurchaseItem("Leke / koku ürünü", "Henüz seçilmedi", "Seçim sonrası", pendingReview = true)) else emptyList()
                        val existing = prep.purchaseList.map { it.name }.toSet()
                        savePrep(prep.copy(
                            purchaseList = prep.purchaseList + (missing + product).filter { it.name !in existing },
                            customerQuestions = prep.customerQuestions.ifEmpty { listOf("Daha önce hangi ürün uygulandı?", "Parfümsüz ürün tercihi var mı?") },
                        ))
                        tab = "Satın Alma"
                    }
                }
            }
            else -> item {
                SectionCard("Temin Edilecek Ürün ve Malzemeler", Icons.Default.ShoppingCart) {
                    if (prep.purchaseList.isEmpty()) Empty("Liste boş.")
                    prep.purchaseList.forEach { pi ->
                        ListRow(pi.name, "Mevcut: ${pi.have} • İhtiyaç: ${pi.need}", Icons.Default.Inventory2, trailing = {
                            if (pi.pendingReview) Badge("İnceleme bekliyor", P.Amber, P.AmberSoft) else Badge("Alınacak: ${pi.need}", P.Text, P.GreySoft)
                        })
                    }
                }
                Spacer(Modifier.height(12.dp))
                SectionCard("Müşteriye Sorulacak", Icons.Default.QuestionAnswer) {
                    prep.customerQuestions.forEach { Text("• $it") }
                }
                Spacer(Modifier.height(12.dp))
                SectionCard("İş Günü Notu", Icons.Default.StickyNote2) {
                    var note by remember { mutableStateOf(pet.workdayNote) }
                    Field("Not", note, { note = it }, singleLine = false, placeholder = "Hayvanlar çalışma alanından ayrı tutulacak; yeniden giriş ürün talimatına göre bildirilecek.")
                    PrimaryButton("Listeyi Kaydet", Icons.Default.Save) { savePet(pet.copy(workdayNote = note.trim())) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Yeniden Yıkama Kaydı
// ---------------------------------------------------------------------------

@Composable
fun ReworkScreen(orderId: String, onBack: () -> Unit, onCreated: (String) -> Unit) {
    val d = appData()
    val s = store()
    val o = d.order(orderId) ?: return
    val c = d.customer(o.customerId)
    val pieces = d.pieces.filter { it.orderId == o.id }
    var piece by remember { mutableStateOf(pieces.firstOrNull()?.code) }
    var reason by remember { mutableStateOf("Leke şikâyeti") }
    var desc by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf(listOf<String>()) }
    var cost by remember { mutableStateOf("") }
    var charge by remember { mutableStateOf("0") }
    var responsible by remember { mutableStateOf(d.settings.userName) }

    Screen("Yeniden Yıkama Kaydı", onBack, bottomBar = {
        BottomActions {
            PrimaryButton("Tekrar İşlem Aç", Icons.Default.Replay, enabled = desc.isNotBlank()) {
                val r = Rework(Actions.newId(), o.id, piece, reason, desc.trim(), photos, Format.parseMoney(cost) ?: 0, Format.parseMoney(charge) ?: 0, responsible, s.now)
                var newId: String? = null
                s.update { data -> val d2 = Actions.openRework(data, r, s.now, s.user); newId = d2.reworks.lastOrNull()?.newOrderId; d2 }
                newId?.let(onCreated)
            }
        }
    }) {
        item {
            SectionCard {
                ListRow("İlk Sipariş: ${o.code}", "${c?.name ?: ""} • ${orderSummary(o)}", Icons.Default.Description)
                if (pieces.isNotEmpty()) Select("Parça", piece, listOf<String?>(null) + pieces.map { it.code }, { it ?: "Tüm sipariş" }) { piece = it }
                Select("Neden *", reason, listOf("Leke şikâyeti", "Koku şikâyeti", "Kuruma sorunu", "Renk akması", "Teslimat hasarı", "Diğer"), { it }) { reason = it }
                Text("Fotoğraf", color = P.Muted, fontSize = 13.sp)
                PhotoStrip(photos, 4, onAdd = { photos = photos + it }, onRemove = { photos = photos - it })
                Field("Açıklama *", desc, { desc = it }, singleLine = false, placeholder = "Müşteri aynı bölgede iz kaldığını bildirdi.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Ek iş maliyeti", cost, { cost = it }, Modifier.weight(1f), KeyboardType.Decimal, suffix = "₺")
                    Field("Müşteriden alınacak", charge, { charge = it }, Modifier.weight(1f), KeyboardType.Decimal, suffix = "₺")
                }
                Select("Sorumlu *", responsible, d.settings.staff, { it }) { responsible = it }
                Note("İlk sipariş ve işlem geçmişi korunur. Ücretsiz tekrar işlemler vefa damgası kazandırmaz.", NoteKind.INFO)
            }
        }
        val prev = d.reworks.filter { it.originalOrderId == o.id }
        if (prev.isNotEmpty()) item {
            SectionCard("Önceki tekrar işlemler", Icons.Default.History) {
                prev.forEach { r -> Text("${Format.dateTime(r.createdAt)} • ${r.reason} • ${d.order(r.newOrderId)?.code ?: ""}", fontSize = 13.sp) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Fason Yıkama Takibi
// ---------------------------------------------------------------------------

@Composable
fun FasonScreen(go: (String) -> Unit, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    var month by remember { mutableStateOf(YearMonth.from(s.today)) }
    val accounts = Fason.accounts(d, month)
    var ship by remember { mutableStateOf(false) }
    var addFactory by remember { mutableStateOf(false) }

    Screen("Fason Takip", onBack, subtitle = Format.monthYear(month.atDay(1)), actions = {
        IconButton(onClick = { addFactory = true }) { Icon(Icons.Default.AddBusiness, "Fabrika ekle") }
    }, bottomBar = { BottomActions { PrimaryButton("Sevkiyat Oluştur", Icons.Default.Add, enabled = d.factories.isNotEmpty()) { ship = true } } }) {
        item { Select("Dönem", month, (0..11).map { YearMonth.from(s.today).minusMonths(it.toLong()) }, { Format.monthYear(it.atDay(1)) }) { month = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Gönderilen", Format.m2(accounts.sumOf { it.sentM2 }), Icons.Default.LocalShipping, modifier = Modifier.weight(1f))
                StatTile("Fabrikada", Format.m2(Fason.accounts(d).sumOf { it.atFactoryM2 }), Icons.Default.Factory, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            StatTile("Toplam borç", Format.money(accounts.sumOf { it.debt }), Icons.Default.AccountBalanceWallet, modifier = Modifier.fillMaxWidth(), highlight = true)
        }
        item { Text("Fabrikalar", style = MaterialTheme.typography.titleMedium) }
        accounts.forEach { a ->
            item(key = a.factory.id) {
                SectionCard(a.factory.name, Icons.Default.Factory, onClick = { go(com.proyika.app.Routes.factory(a.factory.id)) }) {
                    Row {
                        Column(Modifier.weight(1f)) { Text("Gönderilen", color = P.Muted, fontSize = 12.sp); Text(Format.m2(a.sentM2), fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                        Column(Modifier.weight(1f)) { Text("Fabrikada", color = P.Muted, fontSize = 12.sp); Text(Format.m2(Fason.account(d, a.factory).atFactoryM2), fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                        Column(Modifier.weight(1f)) { Text("Kalan borç", color = P.Orange, fontSize = 12.sp); Text(Format.money(a.debt), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = P.Orange) }
                    }
                }
            }
        }
    }

    if (ship) ShipmentDialog(d, null, onDismiss = { ship = false }) { sh -> s.update { Actions.addShipment(it, sh, s.now) }; ship = false }
    if (addFactory) {
        var name by remember { mutableStateOf("") }
        val prices = remember { mutableStateMapOf(CarpetType.MAKINE to "40", CarpetType.SHAGGY to "60", CarpetType.BAMBU to "80") }
        AlertDialog(
            onDismissRequest = { addFactory = false },
            title = { Text("Fabrika Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Fabrika adı", name, { name = it })
                    Text("Halı türüne göre yıkama fiyatı (₺/m²)", color = P.Muted, fontSize = 13.sp)
                    listOf(CarpetType.MAKINE, CarpetType.SHAGGY, CarpetType.BAMBU, CarpetType.EL_DOKUMA, CarpetType.YUN).forEach { t ->
                        Field(t.label, prices[t] ?: "", { prices[t] = it }, keyboard = KeyboardType.Decimal, suffix = "₺/m²")
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val map = prices.mapNotNull { (k, v) -> Format.parseMoney(v)?.let { k to it } }.toMap()
                    s.update { it.copy(factories = it.factories + Factory(Actions.newId(), name.trim(), map)) }
                    addFactory = false
                }) { Text("Kaydet", color = P.Orange) }
            },
            dismissButton = { TextButton(onClick = { addFactory = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun ShipmentDialog(d: AppData, factoryId: String?, onDismiss: () -> Unit, onSave: (FactoryShipment) -> Unit) {
    var fid by remember { mutableStateOf(factoryId ?: d.factories.first().id) }
    val factory = d.factories.first { it.id == fid }
    val lines = remember { mutableStateMapOf<CarpetType, Pair<String, String>>() }
    val eligible = d.pieces.filter { p -> p.kind == ItemKind.HALI && p.factoryShipmentId == null && d.order(p.orderId)?.status?.let { it in setOf(OrderStatus.TESLIM_ALINDI, OrderStatus.KONTROL_EDILDI, OrderStatus.YIKAMADA) } == true }
    val picked = remember { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sevkiyat Oluştur") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Select("Fabrika", fid, d.factories.map { it.id }, { id -> d.factories.first { it.id == id }.name }) { fid = it }
                if (eligible.isNotEmpty()) {
                    Text("Parça seç (m² otomatik toplanır)", fontWeight = FontWeight.SemiBold)
                    eligible.forEach { p ->
                        CheckRow("${p.code} • ${Format.m2(p.areaM2)}", p.code in picked, p.carpetType?.label) { on -> if (on) picked += p.code else picked -= p.code }
                    }
                }
                Text("veya elle girin", fontWeight = FontWeight.SemiBold)
                factory.prices.keys.forEach { t ->
                    val (m2, cnt) = lines[t] ?: ("" to "")
                    Text("${t.label} • ${Format.money(factory.prices[t] ?: 0)}/m²", fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field("m²", m2, { lines[t] = it to cnt }, Modifier.weight(1f), KeyboardType.Decimal)
                        Field("Adet", cnt, { lines[t] = m2 to it }, Modifier.weight(1f), KeyboardType.Number)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val fromPieces = eligible.filter { it.code in picked }.groupBy { it.carpetType ?: CarpetType.MAKINE }
                    .map { (t, ps) -> Fason.line(factory, t, ps.sumOf { it.areaM2 }, ps.size) }
                val manual = lines.mapNotNull { (t, v) -> Format.parseDecimal(v.first)?.takeIf { it > 0 }?.let { Fason.line(factory, t, it, v.second.toIntOrNull() ?: 0) } }
                val all = fromPieces + manual
                if (all.isNotEmpty()) onSave(FactoryShipment(Actions.newId(), "", factory.id, System.currentTimeMillis(), all, picked.toList()))
            }) { Text("Kaydet", color = P.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
fun FactoryScreen(factoryId: String, onBack: () -> Unit) {
    val d = appData()
    val s = store()
    val f = d.factories.firstOrNull { it.id == factoryId } ?: return
    var month by remember { mutableStateOf(YearMonth.from(s.today)) }
    val acc = Fason.account(d, f, month)
    val all = Fason.account(d, f)
    var dialog by remember { mutableStateOf<String?>(null) }
    val shipments = d.shipments.filter { it.factoryId == f.id }.sortedByDescending { it.at }

    Screen(f.name, onBack, subtitle = Format.monthYear(month.atDay(1)), bottomBar = {
        BottomActions {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Geri alım kaydet", Icons.Default.Undo, modifier = Modifier.weight(1f)) { dialog = "return" }
                PrimaryButton("Ödeme kaydet", Icons.Default.Payments, modifier = Modifier.weight(1f)) { dialog = "pay" }
            }
            SecondaryButton("Gönderim ekle", Icons.Default.Add, color = P.Text) { dialog = "ship" }
        }
    }) {
        item { Select("Dönem", month, (0..11).map { YearMonth.from(s.today).minusMonths(it.toLong()) }, { Format.monthYear(it.atDay(1)) }) { month = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Gönderilen", Format.m2(acc.sentM2), Icons.Default.LocalShipping, modifier = Modifier.weight(1f))
                StatTile("Geri alınan", Format.m2(acc.returnedM2), Icons.Default.Undo, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            StatTile("Fabrikada (toplam)", Format.m2(all.atFactoryM2), Icons.Default.Factory, modifier = Modifier.fillMaxWidth())
        }
        item {
            SectionCard("Fabrika hesabı", Icons.Default.Calculate) {
                KeyValue("Yıkama bedeli (toplam)", Format.money(all.washingFee))
                KeyValue("Ödenen", Format.money(all.paid))
                TotalBar("Kalan borç", Format.money(all.debt))
            }
        }
        item {
            SectionCard("Fabrika fiyatları", Icons.Default.PriceChange) {
                f.prices.forEach { (t, p) -> KeyValue(t.label, "${Format.money(p)}/m²") }
            }
        }
        item {
            SectionCard("Sevkiyatlar", Icons.Default.LocalShipping) {
                if (shipments.isEmpty()) Empty("Sevkiyat yok.")
                shipments.forEach { sh ->
                    val atFactory = Fason.shipmentAtFactory(d, sh)
                    ListRow("${sh.code} • ${Format.date(Format.localDate(sh.at))}", "${sh.pieceCount} halı • ${Format.m2(sh.areaM2)} • ${Format.money(sh.total)}", Icons.Default.Inventory2,
                        trailing = { if (atFactory) Badge("Fabrikada", P.Orange, P.OrangeSoft) else Badge("Geri alındı", P.Green, P.GreenSoft) })
                    sh.lines.filter { it.areaM2 > 0 }.forEach { l -> Text("   ${l.carpetType.label}: ${Format.m2(l.areaM2)} × ${Format.money(l.unitPrice)} = ${Format.money(l.total)}", fontSize = 12.sp, color = P.Muted) }
                }
            }
        }
    }

    when (dialog) {
        "ship" -> ShipmentDialog(d, f.id, onDismiss = { dialog = null }) { sh -> s.update { Actions.addShipment(it, sh, s.now) }; dialog = null }
        "return", "pay" -> {
            var amount by remember { mutableStateOf("") }
            var count by remember { mutableStateOf("") }
            val open = shipments.filter { Fason.shipmentAtFactory(d, it) }
            var sid by remember { mutableStateOf(open.firstOrNull()?.id) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(if (dialog == "pay") "Ödeme Kaydet" else "Geri Alım Kaydet") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (dialog == "pay") Field("Tutar", amount, { amount = it }, keyboard = KeyboardType.Decimal, suffix = "₺")
                        else {
                            if (open.isNotEmpty()) Select("Sevkiyat", sid, listOf<String?>(null) + open.map { it.id }, { id -> open.firstOrNull { it.id == id }?.let { "${it.code} • ${Format.m2(it.areaM2 - Fason.shipmentReturned(d, it))} kaldı" } ?: "Genel" }) { sid = it }
                            Field("Geri alınan m²", amount, { amount = it }, keyboard = KeyboardType.Decimal)
                            Field("Adet", count, { count = it }, keyboard = KeyboardType.Number)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (dialog == "pay") Format.parseMoney(amount)?.let { v -> s.update { Actions.addFactoryPayment(it, FactoryPayment(Actions.newId(), f.id, v, s.now), s.now) } }
                        else Format.parseDecimal(amount)?.let { v -> s.update { Actions.addFactoryReturn(it, FactoryReturn(Actions.newId(), f.id, sid, v, count.toIntOrNull() ?: 0, s.now), s.now) } }
                        dialog = null
                    }) { Text("Kaydet", color = P.Orange) }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Vazgeç") } },
            )
        }
        else -> {}
    }
}

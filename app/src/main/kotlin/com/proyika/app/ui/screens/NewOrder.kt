package com.proyika.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.proyika.app.ui.*
import com.proyika.app.ui.Badge
import com.proyika.app.ui.Divider
import com.proyika.core.*

private val sofaModels = listOf("3+3+1+1", "3+3+1", "3+2+1", "3+3", "3+1+1", "3+2", "2+1", "3", "2", "1", "5+1 (köşe)", "6+1 (köşe)")

/** Yeni Sipariş: 1 Müşteri • 2 Hizmet • 3 Özet */
@Composable
fun NewOrderScreen(presetCustomerId: String?, onBack: () -> Unit, onCreated: (String) -> Unit) {
    val d = appData()
    val s = store()
    val draft = remember { s.pendingDraft.also { s.pendingDraft = null } }
    val tariff = d.settings.tariff

    var step by rememberSaveable { mutableIntStateOf(0) }
    var customerId by remember { mutableStateOf(draft?.customerId?.takeIf { id -> d.customers.any { it.id == id } } ?: presetCustomerId) }
    val draftName = draft?.notes?.lineSequence()?.firstOrNull { it.startsWith("Müşteri: ") }?.removePrefix("Müşteri: ")
    var newName by remember { mutableStateOf(draftName ?: "") }
    var newPhone by remember { mutableStateOf("") }
    var hood by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var line by remember { mutableStateOf("") }
    var pickup by remember { mutableStateOf(draft?.pickup) }
    var mode by remember { mutableStateOf(draft?.deliveryMode ?: DeliveryMode.ADRESTEN_ALIM) }
    var note by remember { mutableStateOf(draft?.notes?.lineSequence()?.filterNot { it.startsWith("Müşteri: ") }?.joinToString("\n") ?: "") }
    var pet by remember { mutableStateOf(draft?.pet?.presence ?: PetPresence.BILINMIYOR) }
    val items: SnapshotStateList<OrderItem> = remember { mutableStateListOf<OrderItem>().apply { draft?.items?.let { addAll(it) } } }
    var discountText by remember { mutableStateOf(draft?.discount?.takeIf { it > 0 }?.let { Format.moneyInput(it) } ?: "") }
    var assignee by remember { mutableStateOf(d.settings.userName) }
    var couponId by remember { mutableStateOf<String?>(null) }

    val customer = d.customer(customerId)
    val isNewCustomer = customer == null
    val discount = Format.parseMoney(discountText) ?: 0
    val coupons = customer?.let { c -> d.coupons.filter { it.customerId == c.id && Loyalty.couponValid(it, s.now) } } ?: emptyList()
    val subtotal = Pricing.itemsSubtotal(items)
    val coupon = coupons.firstOrNull { it.id == couponId }?.takeIf { subtotal >= it.minOrder }
    val total = (subtotal - discount - (coupon?.amount ?: 0)).coerceAtLeast(0)
    val conflict = pickup?.let { Operations.slotConflictsWith(d, it) }
    val canStep1 = !isNewCustomer || newName.isNotBlank()

    fun save() {
        var createdId: String? = null
        var cid = customerId
        var addressId = customer?.addresses?.firstOrNull()?.id
        s.update { data ->
            var dd = data
            if (cid == null) {
                val addr = Address(Actions.newId(), "Ev", district.trim(), hood.trim(), line.trim())
                val c = Customer(Actions.newId(), newName.trim(), newPhone.trim(), listOf(addr))
                cid = c.id; addressId = addr.id
                dd = Actions.upsertCustomer(dd, c, s.now)
            }
            val order = Order(
                id = Actions.newId(), code = "", customerId = cid!!, addressId = addressId,
                items = items.toList(), pickup = pickup, deliveryMode = mode,
                discount = discount, couponId = coupon?.id, assignee = assignee, notes = note.trim(),
                pet = if (pet == PetPresence.BILINMIYOR && draft?.pet == null) null else (draft?.pet ?: PetInfo()).copy(presence = pet),
                costs = draft?.costs ?: DirectCosts(), quoteId = draft?.quoteId,
            )
            val (d2, created) = Actions.createOrder(dd, order, s.now, s.user)
            val d3 = if (coupon != null) d2.copy(coupons = d2.coupons.map { if (it.id == coupon.id) it.copy(usedOrderId = created.id) else it }) else d2
            createdId = created.id
            d3
        }
        createdId?.let(onCreated)
    }

    Screen(
        title = "Yeni Sipariş",
        onBack = { if (step > 0) step-- else onBack() },
        bottomBar = {
            BottomActions {
                when (step) {
                    0 -> PrimaryButton("Hizmet Ekle", Icons.Default.ChevronRight, enabled = canStep1) { step = 1 }
                    1 -> PrimaryButton("Özete Geç", Icons.Default.ChevronRight, enabled = items.isNotEmpty()) { step = 2 }
                    else -> PrimaryButton("Siparişi Kaydet", Icons.Default.Check, enabled = items.isNotEmpty() && canStep1) { save() }
                }
            }
        },
    ) {
        item { Stepper(step) { if (it < step || (it == 1 && canStep1) || (it == 2 && items.isNotEmpty())) step = it } }

        when (step) {
            0 -> {
                item {
                    SectionCard("Müşteri", Icons.Default.Person) {
                        Select("Müşteri seç", customerId, listOf<String?>(null) + d.customers.sortedBy { it.name }.map { it.id }, { id ->
                            d.customer(id)?.let { "${it.name} • ${it.addresses.firstOrNull()?.short ?: ""}" } ?: "+ Yeni müşteri"
                        }) { customerId = it }
                        if (isNewCustomer) {
                            Field("Müşteri adı", newName, { newName = it })
                            Field("Telefon", newPhone, { newPhone = it }, keyboard = KeyboardType.Phone, placeholder = "05xx xxx xx xx")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Field("Mahalle", hood, { hood = it }, Modifier.weight(1f))
                                Field("İlçe", district, { district = it }, Modifier.weight(1f))
                            }
                            Field("Adres", line, { line = it }, singleLine = false)
                        } else {
                            KeyValue("Telefon", customer!!.phone.ifBlank { "—" }, icon = Icons.Default.Phone)
                            KeyValue("Adres", customer.addresses.firstOrNull()?.short ?: "—", icon = Icons.Default.Place)
                            if (customer.notes.isNotBlank()) Note(customer.notes, NoteKind.WARN, "Müşteri Notu")
                            if (Loyalty.isMember(d, customer.id)) Badge("Vefa Üyesi", P.Orange, P.OrangeSoft, Icons.Default.WorkspacePremium)
                        }
                    }
                }
                item {
                    SectionCard("Randevu", Icons.Default.Event) {
                        SlotPicker("Alım tarihi ve saati", pickup, s.today) { pickup = it }
                        conflict?.let {
                            Note("${it.slot.label} • ${orderLine(d, it.order)} ile çakışıyor (yol süresi dahil). Başka saat seçin.", NoteKind.WARN, "Randevu çakışması")
                        }
                        Select("Teslimat", mode, DeliveryMode.entries, { it.label }) { mode = it }
                        Select("Sorumlu personel", assignee, d.settings.staff, { it }) { assignee = it }
                        Field("Not (zil, kat, tarif...)", note, { note = it }, singleLine = false, maxLength = 500)
                    }
                }
                item {
                    SectionCard("Evde evcil hayvan var mı?", Icons.Default.Pets) {
                        Segmented(PetPresence.entries, pet, { it.label }) { pet = it }
                        if (pet == PetPresence.VAR) Text("Tür, tüy yoğunluğu ve leke bilgisi sipariş detayındaki Evcil Hayvan bölümünden girilir.", color = P.Muted, fontSize = 13.sp)
                    }
                }
            }
            1 -> {
                item {
                    Text("Hizmet Seçimi", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ServiceTile("Halı Yıkama", "Tüm halı türleri", Icons.Default.Texture, Modifier.weight(1f)) {
                            val (u, p) = Pricing.tariffPrice(tariff, ItemKind.HALI, CarpetType.MAKINE)
                            items += OrderItem(Actions.newId(), ItemKind.HALI, CarpetType.MAKINE.label, CarpetType.MAKINE, 2.0, 3.0, 1, u, p)
                        }
                        ServiceTile("Koltuk Yıkama", "Koltuk, çekyat", Icons.Default.Chair, Modifier.weight(1f)) {
                            items += OrderItem(Actions.newId(), ItemKind.KOLTUK, "Koltuk takımı", quantity = 1, unit = PricingUnit.OTURUM, unitPrice = tariff.sofaPerSeat, sofa = SofaDetail())
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ServiceTile("Sandalye", "Adet", Icons.Default.EventSeat, Modifier.weight(1f)) {
                            items += OrderItem(Actions.newId(), ItemKind.SANDALYE, "Sandalye", quantity = 4, unit = PricingUnit.ADET, unitPrice = tariff.chairEach)
                        }
                        ServiceTile("Yatak / Diğer", "Yatak, perde...", Icons.Default.Bed, Modifier.weight(1f)) {
                            items += OrderItem(Actions.newId(), ItemKind.YATAK, "Çift kişilik yatak", quantity = 1, unit = PricingUnit.ADET, unitPrice = tariff.mattressDouble)
                        }
                    }
                }
                items.forEachIndexed { index, it ->
                    item(key = it.id) {
                        ItemEditor(it, tariff, onChange = { new -> items[index] = new }, onRemove = { items.removeAt(index) })
                    }
                }
                if (items.isNotEmpty()) item { TotalBar("Ara Toplam", Format.money(subtotal)) }
            }
            else -> {
                item {
                    SectionCard("Özet", Icons.AutoMirrored.Filled.ReceiptLong) {
                        KeyValue("Müşteri", customer?.name ?: newName)
                        KeyValue("Randevu", pickup?.let { "${Format.date(it.date)} • ${it.label}" } ?: "Planlanmadı")
                        KeyValue("Teslimat", mode.label)
                        KeyValue("Sorumlu", assignee)
                        Divider()
                        items.forEach { KeyValue(itemTitle(it), Format.money(Pricing.itemTotal(it))) }
                        Divider()
                        KeyValue("Ara Toplam", Format.money(subtotal))
                        Field("İndirim (₺)", discountText, { discountText = it }, keyboard = KeyboardType.Decimal)
                        if (coupons.isNotEmpty()) {
                            Select("Vefa kuponu", couponId, listOf<String?>(null) + coupons.map { it.id }, { id ->
                                coupons.firstOrNull { it.id == id }?.let { "${Format.money(it.amount)} kupon (en az ${Format.money(it.minOrder)})" } ?: "Kullanma"
                            }) { couponId = it }
                            if (couponId != null && coupon == null) Note("Kupon için en az hizmet tutarı karşılanmıyor.", NoteKind.WARN)
                            Text("Diğer indirimlerle birleşmez.", color = P.Muted, fontSize = 12.sp)
                        }
                        TotalBar("Sipariş Tutarı", Format.money(total))
                        Note("Ölçüler teslim alırken kontrol edilir; nihai ücret teslim alımdaki ölçüme göre değişebilir.", NoteKind.INFO)
                    }
                }
                if (conflict != null) item { Note("Seçilen randevu başka bir işle çakışıyor.", NoteKind.WARN) }
                if (pickup == null && mode != DeliveryMode.SUBEYE_GETIRIR) item {
                    Note("Alım randevusu seçilmedi. Sipariş kaydedilir ama gün planında görünmez; 1. adımdan tarih ve saat seçebilirsiniz.", NoteKind.WARN, "Randevu yok")
                }
            }
        }
    }
}

@Composable
private fun Stepper(step: Int, onClick: (Int) -> Unit) {
    val labels = listOf("Müşteri", "Hizmet", "Özet")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { i, l ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick(i) }) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(if (i <= step) P.Orange else P.GreySoft), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = if (i <= step) Color.White else P.Muted, fontWeight = FontWeight.Bold)
                }
                Text(l, fontSize = 12.sp, color = if (i == step) P.Text else P.Muted)
            }
            if (i < labels.lastIndex) Box(Modifier.weight(1f).height(2.dp).background(if (i < step) P.Orange else P.Line))
        }
    }
}

@Composable
private fun ServiceTile(title: String, sub: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(P.Card).border(1.dp, P.Line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = P.Orange, modifier = Modifier.size(32.dp))
        Text(title, fontWeight = FontWeight.Bold)
        Text(sub, color = P.Muted, fontSize = 12.sp)
        Text("+ Ekle", color = P.Orange, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

fun itemTitle(it: OrderItem): String = when (it.kind) {
    ItemKind.HALI -> "${it.carpetType?.label ?: "Halı"} ${Format.dims(it.widthM, it.lengthM)} × ${it.quantity}"
    ItemKind.KOLTUK -> "Koltuk ${it.sofa?.model ?: ""} (${it.sofa?.seats ?: 0} oturum)"
    else -> "${it.description} × ${it.quantity}"
}

/** Tür'e göre kalem düzenleyici (halı / koltuk / sandalye / yatak / diğer). */
@Composable
fun ItemEditor(item: OrderItem, tariff: Tariff, onChange: (OrderItem) -> Unit, onRemove: () -> Unit) {
    var w by remember(item.id) { mutableStateOf(item.widthM?.let { Format.number(it) } ?: "") }
    var l by remember(item.id) { mutableStateOf(item.lengthM?.let { Format.number(it) } ?: "") }
    var qty by remember(item.id) { mutableStateOf(item.quantity.toString()) }
    var price by remember(item.id) { mutableStateOf(Format.moneyInput(item.unitPrice)) }

    SectionCard(
        title = when (item.kind) { ItemKind.HALI -> "Halı Bilgileri"; ItemKind.KOLTUK -> "Koltuk Bilgileri"; else -> item.kind.label },
        icon = when (item.kind) { ItemKind.HALI -> Icons.Default.Texture; ItemKind.KOLTUK -> Icons.Default.Chair; ItemKind.SANDALYE -> Icons.Default.EventSeat; else -> Icons.Default.Bed },
        trailing = { IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, "Sil", tint = P.Red) } },
    ) {
        when (item.kind) {
            ItemKind.HALI -> {
                Select("Halı türü", item.carpetType ?: CarpetType.MAKINE, CarpetType.entries, { it.label }) { t ->
                    val p = tariff.carpetPerM2[t] ?: item.unitPrice
                    price = Format.moneyInput(p)
                    onChange(item.copy(carpetType = t, description = t.label, unitPrice = p))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("En (m)", w, { w = it; Format.parseDecimal(it)?.let { v -> onChange(item.copy(widthM = v)) } }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("Boy (m)", l, { l = it; Format.parseDecimal(it)?.let { v -> onChange(item.copy(lengthM = v)) } }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("Adet", qty, { qty = it; it.toIntOrNull()?.takeIf { n -> n > 0 }?.let { n -> onChange(item.copy(quantity = n)) } }, Modifier.weight(0.8f), KeyboardType.Number)
                }
                Field("Renk", item.color, { onChange(item.copy(color = it)) }, placeholder = "Krem / Turuncu")
                KeyValue("Toplam alan", Format.m2(Pricing.billableQuantity(item)))
                Field("Birim fiyat", price, { price = it; Format.parseMoney(it)?.let { p -> onChange(item.copy(unitPrice = p)) } }, keyboard = KeyboardType.Decimal, suffix = "₺ / m²")
            }
            ItemKind.KOLTUK -> {
                val sofa = item.sofa ?: SofaDetail()
                Select("Model", sofa.model, sofaModels, { it }) { onChange(item.copy(sofa = sofa.copy(model = it))) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Select("Kumaş", sofa.fabric, FabricType.entries, { it.label }, Modifier.weight(1f)) { onChange(item.copy(sofa = sofa.copy(fabric = it))) }
                    Select("Minder", sofa.fixedCushions, listOf(true, false), { if (it) "Sabit" else "Çıkarılabilir" }, Modifier.weight(1f)) { onChange(item.copy(sofa = sofa.copy(fixedCushions = it))) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Takım adedi", qty, { qty = it; it.toIntOrNull()?.takeIf { n -> n > 0 }?.let { n -> onChange(item.copy(quantity = n)) } }, Modifier.weight(1f), KeyboardType.Number)
                    Field("Oturum başı", price, { price = it; Format.parseMoney(it)?.let { p -> onChange(item.copy(unitPrice = p)) } }, Modifier.weight(1f), KeyboardType.Decimal, suffix = "₺")
                }
                KeyValue("Kişi / oturum sayısı", "${sofa.seats * item.quantity}")
                Note("Bakım etiketi teslim almada kontrol edilir; kumaş türü fotoğraftan kesin belirlenmez.", NoteKind.INFO)
            }
            ItemKind.YATAK -> {
                Select("Yatak", item.description, listOf("Çift kişilik yatak", "Tek kişilik yatak", "Baza"), { it }) { desc ->
                    val p = if (desc.startsWith("Tek")) tariff.mattressSingle else tariff.mattressDouble
                    price = Format.moneyInput(p)
                    onChange(item.copy(description = desc, unitPrice = p))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Adet", qty, { qty = it; it.toIntOrNull()?.takeIf { n -> n > 0 }?.let { n -> onChange(item.copy(quantity = n)) } }, Modifier.weight(1f), KeyboardType.Number)
                    Field("Birim fiyat", price, { price = it; Format.parseMoney(it)?.let { p -> onChange(item.copy(unitPrice = p)) } }, Modifier.weight(1f), KeyboardType.Decimal, suffix = "₺")
                }
            }
            else -> {
                if (item.kind == ItemKind.DIGER) Field("Açıklama", item.description, { onChange(item.copy(description = it)) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Adet", qty, { qty = it; it.toIntOrNull()?.takeIf { n -> n > 0 }?.let { n -> onChange(item.copy(quantity = n)) } }, Modifier.weight(1f), KeyboardType.Number)
                    Field("Birim fiyat", price, { price = it; Format.parseMoney(it)?.let { p -> onChange(item.copy(unitPrice = p)) } }, Modifier.weight(1f), KeyboardType.Decimal, suffix = "₺")
                }
            }
        }
        Field("Leke notu", item.stainNote, { onChange(item.copy(stainNote = it)) }, singleLine = false, maxLength = 500, placeholder = "Ör. bir halıda çay lekesi")
        Text("Fotoğraflar (en fazla 5)", fontSize = 13.sp, color = P.Muted)
        PhotoStrip(item.photos, 5, onAdd = { onChange(item.copy(photos = item.photos + it)) }, onRemove = { p -> onChange(item.copy(photos = item.photos - p)) })
        TotalBar("Kalem Tutarı", Format.money(Pricing.itemTotal(item)))
    }
}

package com.proyika.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Texture
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.proyika.core.ItemKind
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proyika.app.LocalStore
import com.proyika.app.data.Store
import com.proyika.core.AppData
import com.proyika.core.Customer
import com.proyika.core.Format
import com.proyika.core.Order
import com.proyika.core.Pricing

@Composable
fun appData(): AppData {
    val store = LocalStore.current
    val d by store.data.collectAsStateWithLifecycle()
    return d
}

@Composable
fun store(): Store = LocalStore.current

fun AppData.customer(id: String?): Customer? = customers.firstOrNull { it.id == id }
fun AppData.order(id: String?): Order? = orders.firstOrNull { it.id == id }
fun AppData.addressOf(o: Order): String {
    val c = customer(o.customerId) ?: return ""
    val a = c.addresses.firstOrNull { it.id == o.addressId } ?: c.addresses.firstOrNull() ?: return ""
    return a.short
}
fun AppData.fullAddressOf(o: Order): String {
    val c = customer(o.customerId) ?: return ""
    val a = c.addresses.firstOrNull { it.id == o.addressId } ?: c.addresses.firstOrNull() ?: return ""
    return listOf(a.line, a.neighborhood, a.district).filter { it.isNotBlank() }.joinToString(", ")
}

fun orderLine(d: AppData, o: Order): String = "${o.code} • ${d.customer(o.customerId)?.name ?: "—"}"

fun orderSummary(o: Order): String = Pricing.summary(o.items)

fun trackingMessage(d: AppData, o: Order): String {
    val c = d.customer(o.customerId)
    val name = c?.name?.split(" ")?.firstOrNull().orEmpty()
    val delivery = o.delivery?.let { "\nPlanlanan teslimat: ${Format.date(it.date)} ${it.label}" } ?: ""
    return "Merhaba $name, ${o.code} numaralı siparişinizin durumu: ${o.status.label}.$delivery\n" +
        "Takip: ${d.settings.trackingBaseUrl}${o.code}\n— ${d.settings.businessName}"
}

/** Fotoğrafı olmayan sipariş için kalem türüne göre ikon. */
fun kindIcon(o: Order): ImageVector =
    if (o.items.any { it.kind == ItemKind.HALI }) Icons.Default.Texture else Icons.Default.Chair

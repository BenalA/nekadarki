package com.proyika.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.proyika.app.ui.P
import com.proyika.app.ui.screens.*

/** Uygulama içi rotalar. (Android'in üretilen R sınıfıyla çakışmaması için "Routes".) */
object Routes {
    const val HOME = "home"
    const val ORDERS = "orders"
    const val SCAN = "scan"
    const val CUSTOMERS = "customers"
    const val MORE = "more"

    fun order(id: String) = "order/$id"
    fun piece(code: String) = "piece/$code"
    fun customer(id: String) = "customer/$id"
    fun pay(orderId: String) = "pay/$orderId"
    fun newOrder(customerId: String? = null) = "newOrder?customerId=${customerId ?: ""}"
    fun deliver(orderId: String) = "deliver/$orderId"
    fun quality(orderId: String) = "quality/$orderId"
    fun placement(orderId: String) = "placement/$orderId"
    fun pet(orderId: String) = "pet/$orderId"
    fun prep(orderId: String) = "prep/$orderId"
    fun extras(orderId: String) = "extras/$orderId"
    fun costs(orderId: String) = "costs/$orderId"
    fun rework(orderId: String) = "rework/$orderId"
    fun track(orderId: String) = "track/$orderId"
    fun feedback(orderId: String) = "feedback/$orderId"
    fun quote(id: String) = "quote/$id"
    fun factory(id: String) = "factory/$id"
    fun loyalty(customerId: String) = "loyalty/$customerId"
    fun wallet(customerId: String) = "wallet/$customerId"
    fun building(id: String) = "building/$id"

    const val QUOTES = "quotes"
    const val NEW_QUOTE = "quoteNew"
    const val REMINDER_RULES = "reminderRules"
    const val FINANCE = "finance"
    const val DAY_PLAN = "dayPlan"
    const val VOICE = "voice"
    const val SYNC = "sync"
    const val PROMISES = "promises"
    const val BUILDINGS = "buildings"
    const val LOADING = "loading"
    const val STORAGE = "storage"
    const val ALARMS = "alarms"
    const val STOCK = "stock"
    const val MACHINES = "machines"
    const val FASON = "fason"
    const val MEASURE = "measure"
    const val GIFTS = "gifts"
    const val SETTINGS = "settings"
    const val TICKETS = "tickets"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Bugün", Icons.Default.Home),
    Tab(Routes.ORDERS, "Siparişler", Icons.AutoMirrored.Filled.ReceiptLong),
    Tab(Routes.SCAN, "Tara", Icons.Default.QrCodeScanner),
    Tab(Routes.CUSTOMERS, "Müşteriler", Icons.Default.Groups),
    Tab(Routes.MORE, "Diğer", Icons.Default.MoreHoriz),
)

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val showTabs = tabs.any { it.route == current }
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.navigate(it) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = { if (showTabs) TabBar(current) { nav.goTab(it) } },
    ) { inner ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(bottom = inner.calculateBottomPadding())) {
            composable(Routes.HOME) { HomeScreen(go) }
            composable(Routes.ORDERS) { OrdersScreen(go) }
            composable(Routes.SCAN) { ScanScreen(go) }
            composable(Routes.CUSTOMERS) { CustomersScreen(go) }
            composable(Routes.MORE) { MoreScreen(go) }

            composable("order/{id}") { OrderDetailScreen(it.arguments?.getString("id").orEmpty(), go, back) }
            composable("piece/{code}") { PieceScreen(it.arguments?.getString("code").orEmpty(), go, back) }
            composable("customer/{id}") { CustomerDetailScreen(it.arguments?.getString("id").orEmpty(), go, back) }
            composable("pay/{orderId}") { PaymentScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("newOrder?customerId={customerId}") {
                NewOrderScreen(it.arguments?.getString("customerId")?.ifBlank { null }, back) { id ->
                    nav.popBackStack(); nav.navigate(Routes.order(id))
                }
            }
            composable("deliver/{orderId}") { DeliveryVerifyScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("quality/{orderId}") { QualityScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("placement/{orderId}") { PlacementScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("pet/{orderId}") { PetScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("prep/{orderId}") { PrepScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("extras/{orderId}") { ExtrasScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("costs/{orderId}") { CostsScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("rework/{orderId}") { ReworkScreen(it.arguments?.getString("orderId").orEmpty(), back) { id -> nav.popBackStack(); nav.navigate(Routes.order(id)) } }
            composable("track/{orderId}") { TrackingPreviewScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable("feedback/{orderId}") { FeedbackScreen(it.arguments?.getString("orderId").orEmpty(), back) }
            composable(Routes.QUOTES) { QuotesScreen(go, back) }
            composable(Routes.NEW_QUOTE) { QuoteEditScreen(null, go, back) }
            composable("quote/{id}") { QuoteEditScreen(it.arguments?.getString("id"), go, back) }
            composable(Routes.REMINDER_RULES) { ReminderRulesScreen(back) }
            composable(Routes.FINANCE) { FinanceScreen(go, back) }
            composable(Routes.DAY_PLAN) { DayPlanScreen(go, back) }
            composable(Routes.VOICE) { VoiceOrderScreen(back) { nav.popBackStack(); nav.navigate(Routes.newOrder()) } }
            composable(Routes.SYNC) { SyncScreen(go, back) }
            composable(Routes.PROMISES) { PromisesScreen(go, back) }
            composable(Routes.BUILDINGS) { BuildingsScreen(go, back) }
            composable("building/{id}") { BuildingScreen(it.arguments?.getString("id").orEmpty(), go, back) }
            composable(Routes.LOADING) { LoadingScreen(go, back) }
            composable(Routes.STORAGE) { StorageScreen(go, back) }
            composable(Routes.ALARMS) { AlarmsScreen(go, back) }
            composable(Routes.STOCK) { StockScreen(back) }
            composable(Routes.MACHINES) { MachinesScreen(back) }
            composable(Routes.FASON) { FasonScreen(go, back) }
            composable("factory/{id}") { FactoryScreen(it.arguments?.getString("id").orEmpty(), back) }
            composable(Routes.MEASURE) { MeasureScreen(back) { nav.popBackStack(); nav.navigate(Routes.newOrder()) } }
            composable("loyalty/{customerId}") { LoyaltyScreen(it.arguments?.getString("customerId").orEmpty(), back) { nav.popBackStack(); nav.navigate(Routes.newOrder()) } }
            composable("wallet/{customerId}") { WalletScreen(it.arguments?.getString("customerId").orEmpty(), back) { nav.popBackStack(); nav.navigate(Routes.newOrder()) } }
            composable(Routes.GIFTS) { GiftsScreen(back) }
            composable(Routes.TICKETS) { TicketsScreen(go, back) }
            composable(Routes.SETTINGS) { SettingsScreen(back) }
        }
    }
}

/** Alt menü: dört sekme + ortada yükseltilmiş turuncu "Tara" düğmesi. */
@Composable
private fun TabBar(current: String?, onSelect: (String) -> Unit) {
    Surface(color = Color.White, shadowElevation = 16.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { t ->
                val on = current == t.route
                if (t.route == Routes.SCAN) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(52.dp).shadow(8.dp, CircleShape, spotColor = P.Orange).clip(CircleShape).background(P.Orange)
                                .clickable { onSelect(t.route) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(t.icon, t.label, tint = Color.White, modifier = Modifier.size(26.dp)) }
                    }
                } else {
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onSelect(t.route) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(t.icon, t.label, tint = if (on) P.Orange else P.Grey, modifier = Modifier.size(24.dp))
                        Text(t.label, fontSize = 11.sp, color = if (on) P.Orange else P.Muted, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

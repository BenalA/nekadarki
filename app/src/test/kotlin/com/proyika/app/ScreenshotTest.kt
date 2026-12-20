package com.proyika.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.proyika.app.ui.ProyikaTheme
import com.proyika.app.ui.screens.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Her ekranı örnek veriyle çizip `app/build/outputs/roborazzi/` altına PNG olarak kaydeder.
 * Çalıştırma: ./gradlew :app:recordRoborazziDebug
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h1600dp-xxhdpi")
class ScreenshotTest(private val case: Case) {

    class Case(
        val name: String,
        val action: (ComposeContentTestRule.() -> Unit)? = null,
        val content: @Composable () -> Unit,
    ) {
        override fun toString() = name
    }

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun screen() {
        val store = (RuntimeEnvironment.getApplication() as ProyikaApp).store
        compose.setContent {
            CompositionLocalProvider(LocalStore provides store) {
                ProyikaTheme { case.content() }
            }
        }
        case.action?.invoke(compose)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/${case.name}.png")
    }

    companion object {
        private val go: (String) -> Unit = {}
        private val back: () -> Unit = {}
        private fun tab(label: String): ComposeContentTestRule.() -> Unit = { onAllNodesWithText(label)[0].performClick() }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = listOf(
            Case("00-uygulama") { AppNav() },
            Case("01-bugun") { HomeScreen(go) },
            Case("02-siparisler") { OrdersScreen(go) },
            Case("03-tara") { ScanScreen(go) },
            Case("04-musteriler") { CustomersScreen(go) },
            Case("05-diger") { MoreScreen(go) },
            Case("06-yeni-siparis-1") { NewOrderScreen("c-ayse", back) {} },
            Case("07-yeni-siparis-2", { onNodeWithText("Hizmet Ekle").performClick(); onNodeWithText("Halı Yıkama").performClick() }) { NewOrderScreen("c-ayse", back) {} },
            Case("08-yeni-siparis-3", {
                onNodeWithText("Hizmet Ekle").performClick(); onNodeWithText("Halı Yıkama").performClick()
                onNodeWithText("Özete Geç").performClick()
            }) { NewOrderScreen("c-ayse", back) {} },
            Case("09-siparis-detay") { OrderDetailScreen("o-1024", go, back) },
            Case("10-tahsilat") { PaymentScreen("o-1024", back) },
            Case("11-ek-islem") { ExtrasScreen("o-1024", back) },
            Case("12-kazanc") { CostsScreen("o-1024", back) },
            Case("13-teslimat-dogrulama") { DeliveryVerifyScreen("o-1024", back) },
            Case("14-musteri-profili") { CustomerDetailScreen("c-ayse", go, back) },
            Case("15-hali-pasaportu") { PieceScreen("HALI-024-01", go, back) },
            Case("16-teslim-alma", tab("Teslim Alma")) { PieceScreen("HALI-024-01", go, back) },
            Case("17-konum", tab("Konum")) { PieceScreen("HALI-024-01", go, back) },
            Case("18-kuruma", tab("Kuruma")) { PieceScreen("HALI-024-01", go, back) },
            Case("19-raf-aski") { StorageScreen(go, back) },
            Case("20-arac-yukleme") { LoadingScreen(go, back) },
            Case("21-kalite") { QualityScreen("o-1025", back) },
            Case("22-yerlesim") { PlacementScreen("o-1024", back) },
            Case("23-teklifler") { QuotesScreen(go, back) },
            Case("24-teklif") { QuoteEditScreen("q1042", go, back) },
            Case("25-hatirlatma") { ReminderRulesScreen(back) },
            Case("26-finans") { FinanceScreen(go, back) },
            Case("27-gun-plani") { DayPlanScreen(go, back) },
            Case("28-sesle-siparis") { VoiceOrderScreen(back) {} },
            Case("29-cevrimdisi") { SyncScreen(go, back) },
            Case("30-sozler") { PromisesScreen(go, back) },
            Case("31-apartmanlar") { BuildingsScreen(go, back) },
            Case("32-apartman") { BuildingScreen("b-zirve", go, back) },
            Case("33-alarmlar") { AlarmsScreen(go, back) },
            Case("34-olcum") { MeasureScreen(back) {} },
            Case("35-stok") { StockScreen(back) },
            Case("36-makine") { MachinesScreen(back) },
            Case("37-hazirlik") { PrepScreen("o-1025", back) },
            Case("38-evcil-hayvan") { PetScreen("o-1025", back) },
            Case("39-malzeme", tab("Malzeme Hazırlığı")) { PetScreen("o-1025", back) },
            Case("40-tekrar-islem") { ReworkScreen("o-1024", back) {} },
            Case("41-fason") { FasonScreen(go, back) },
            Case("42-fabrika") { FactoryScreen("f-dikmen", back) },
            Case("43-takip-sayfasi") { TrackingPreviewScreen("o-1024", back) },
            Case("44-hizmet-sonrasi") { FeedbackScreen("o-1024", back) },
            Case("45-vefa") { LoyaltyScreen("c-ayse", back) {} },
            Case("46-cuzdan") { WalletScreen("c-ayse", back) {} },
            Case("47-hediye") { GiftsScreen(back) },
            Case("48-ayarlar") { SettingsScreen(back) },
        ).map { arrayOf<Any>(it) }
    }
}

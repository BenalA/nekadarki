package com.proyika.app

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.proyika.app.data.Store
import com.proyika.app.ui.ProyikaTheme
import com.proyika.core.Format
import java.time.ZoneId

class ProyikaApp : Application() {
    lateinit var store: Store
        private set

    override fun onCreate() {
        super.onCreate()
        Format.zone = ZoneId.of("Europe/Istanbul")
        store = Store(this)
    }
}

val LocalStore = staticCompositionLocalOf<Store> { error("Store sağlanmadı") }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Açık tema: durum ve gezinme çubuğunda koyu ikonlar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
        )
        val store = (application as ProyikaApp).store
        setContent {
            CompositionLocalProvider(LocalStore provides store) {
                ProyikaTheme { AppNav() }
            }
        }
    }
}

package com.proyika.app.data

import android.content.Context
import android.graphics.Bitmap
import com.proyika.core.AppData
import com.proyika.core.Format
import com.proyika.core.Order
import com.proyika.core.SampleData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.UUID

/**
 * Çevrimdışı öncelikli yerel veri deposu.
 * Tüm veri telefonda JSON olarak saklanır; her değişiklik AppData.changes içinde
 * "senkron bekliyor" olarak işaretlenir. Sunucu bağlantısı eklendiğinde bu kayıtlar eşitlenecek.
 */
@OptIn(FlowPreview::class)
class Store(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        allowStructuredMapKeys = true
    }
    private val file = File(context.filesDir, "proyika.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    /** Sesle sipariş / teklif / tekrar sipariş gibi ekranlardan Yeni Sipariş ekranına taslak aktarımı. */
    var pendingDraft: Order? = null

    init {
        scope.launch {
            _data.drop(1).debounce(300).collect { save(it) }
        }
    }

    val now: Long get() = System.currentTimeMillis()
    val today: LocalDate get() = LocalDate.now(Format.zone)
    val user: String get() = _data.value.settings.userName

    fun update(block: (AppData) -> AppData) = _data.update(block)

    fun resetToSample() = _data.update { SampleData.build(today) }

    fun clearAll() = _data.update { AppData(settings = it.settings) }

    private fun load(): AppData = try {
        if (file.exists()) json.decodeFromString(AppData.serializer(), file.readText()) else SampleData.build(LocalDate.now(Format.zone))
    } catch (e: Exception) {
        // Bozuk dosya: yedeğini al, örnek veriyle başla.
        file.copyTo(File(context.filesDir, "proyika-bozuk-${System.currentTimeMillis()}.json"), overwrite = true)
        SampleData.build(LocalDate.now(Format.zone))
    }

    private fun save(d: AppData) {
        val tmp = File(context.filesDir, "proyika.json.tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), d))
        tmp.renameTo(file)
    }

    fun exportJson(): String = json.encodeToString(AppData.serializer(), _data.value)

    // ---------------- Fotoğraflar ----------------

    private val photoDir: File get() = File(context.filesDir, "photos").apply { mkdirs() }

    fun savePhoto(bitmap: Bitmap): String {
        val f = File(photoDir, "${UUID.randomUUID()}.jpg")
        f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return f.absolutePath
    }
}

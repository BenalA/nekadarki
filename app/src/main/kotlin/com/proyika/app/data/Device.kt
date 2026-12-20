package com.proyika.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File

/** Telefon özellikleri: arama, mesaj, harita, paylaşım, QR etiket, kod tarama. */
object Device {

    private fun start(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Bu işlem için uygun uygulama bulunamadı", Toast.LENGTH_SHORT).show()
        }
    }

    private fun digits(phone: String) = phone.filter { it.isDigit() || it == '+' }

    fun call(context: Context, phone: String) = start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${digits(phone)}")))

    fun sms(context: Context, phone: String, text: String) =
        start(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${digits(phone)}")).putExtra("sms_body", text))

    /** WhatsApp (yüklüyse), değilse SMS. */
    fun whatsapp(context: Context, phone: String, text: String) {
        var p = phone.filter { it.isDigit() }
        if (p.startsWith("0")) p = "9$p"
        if (p.length == 10) p = "90$p"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$p?text=${Uri.encode(text)}"))
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            sms(context, phone, text)
        }
    }

    fun navigate(context: Context, address: String) =
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(address)}")))

    /** Birden çok durağı Google Haritalar rota olarak açar. */
    fun route(context: Context, stops: List<String>) {
        if (stops.isEmpty()) return
        val dest = Uri.encode(stops.last())
        val way = stops.dropLast(1).joinToString("|") { Uri.encode(it) }
        val url = "https://www.google.com/maps/dir/?api=1&destination=$dest" + if (way.isNotEmpty()) "&waypoints=$way" else ""
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    fun shareText(context: Context, text: String, title: String = "Paylaş") =
        start(context, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), title))

    fun shareFile(context: Context, name: String, content: String, mime: String) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, name)
        // Excel'in Türkçe karakterleri doğru açması için UTF-8 BOM.
        f.writeText((if (mime == "text/csv") "﻿" else "") + content)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        start(context, Intent.createChooser(send, "Dışa aktar"))
    }

    fun qr(text: String, size: Int = 512): Bitmap {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) for (y in 0 until size) bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        return bmp
    }

    /** Parça etiketini (QR + kod) yazdırma diyaloğuyla yazdırır. */
    fun printLabel(context: Context, code: String, subtitle: String) {
        val qr = qr(code, 400)
        val label = Bitmap.createBitmap(400, 520, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(label)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(qr, 0f, 0f, null)
        val paint = android.graphics.Paint().apply { color = Color.BLACK; textSize = 40f; isAntiAlias = true; isFakeBoldText = true }
        canvas.drawText(code, 20f, 450f, paint)
        paint.textSize = 26f; paint.isFakeBoldText = false
        canvas.drawText(subtitle.take(28), 20f, 495f, paint)
        PrintHelper(context).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap("Etiket $code", label)
    }

    /** Google Play Hizmetleri kod tarayıcısı (kamera izni gerektirmez). */
    fun scan(context: Context, onResult: (String) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39)
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { b -> b.rawValue?.let(onResult) }
            .addOnFailureListener {
                Toast.makeText(context, "Tarayıcı açılamadı. Kodu elle girebilirsiniz.", Toast.LENGTH_SHORT).show()
            }
    }
}

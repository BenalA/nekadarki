package com.proyika.core

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Fotoğraftan halı ölçüsü tahmini (referans kartıyla).
 *
 * Kullanıcı fotoğrafta önce bilinen boyuttaki referans kartın (ör. 20×20 cm) dört köşesini,
 * sonra halının dört köşesini işaretler. Kart köşelerinden zemin düzlemine bir homografi
 * hesaplanır; halı köşeleri bu düzleme taşınıp kenar uzunlukları metre cinsinden bulunur.
 * Sonuç bir tahmindir: kullanıcı doğrular, nihai ölçü teslim alımda kontrol edilir.
 */
object Measurement {

    data class Pt(val x: Double, val y: Double)

    data class Result(val widthM: Double, val lengthM: Double) {
        val areaM2: Double get() = Math.round(widthM * lengthM * 100) / 100.0
    }

    /**
     * @param card kart köşeleri, sırayla sol-üst, sağ-üst, sağ-alt, sol-alt (görüntü pikseli)
     * @param carpet halı köşeleri, aynı sırayla
     */
    fun estimate(card: List<Pt>, cardWidthM: Double, cardHeightM: Double, carpet: List<Pt>): Result? {
        require(card.size == 4 && carpet.size == 4) { "Dört köşe gerekli" }
        val world = listOf(Pt(0.0, 0.0), Pt(cardWidthM, 0.0), Pt(cardWidthM, cardHeightM), Pt(0.0, cardHeightM))
        val h = homography(card, world) ?: return null
        val p = carpet.map { apply(h, it) ?: return null }
        val top = dist(p[0], p[1])
        val bottom = dist(p[3], p[2])
        val left = dist(p[0], p[3])
        val right = dist(p[1], p[2])
        val a = (top + bottom) / 2
        val b = (left + right) / 2
        val w = round2(minOf(a, b))
        val l = round2(maxOf(a, b))
        if (w <= 0 || l <= 0 || w.isNaN() || l.isNaN()) return null
        return Result(w, l)
    }

    /** Dört nokta eşlemesinden 3×3 homografi (h33 = 1). */
    fun homography(src: List<Pt>, dst: List<Pt>): DoubleArray? {
        val a = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val (x, y) = src[i]
            val (u, v) = dst[i]
            a[2 * i] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            a[2 * i + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }
        val sol = solve(a) ?: return null
        return doubleArrayOf(sol[0], sol[1], sol[2], sol[3], sol[4], sol[5], sol[6], sol[7], 1.0)
    }

    fun apply(h: DoubleArray, p: Pt): Pt? {
        val w = h[6] * p.x + h[7] * p.y + h[8]
        if (abs(w) < 1e-12) return null
        return Pt((h[0] * p.x + h[1] * p.y + h[2]) / w, (h[3] * p.x + h[4] * p.y + h[5]) / w)
    }

    /** Kısmi pivotlu Gauss eliminasyonu; a: n×(n+1) genişletilmiş matris. */
    private fun solve(a: Array<DoubleArray>): DoubleArray? {
        val n = a.size
        for (col in 0 until n) {
            var piv = col
            for (r in col + 1 until n) if (abs(a[r][col]) > abs(a[piv][col])) piv = r
            if (abs(a[piv][col]) < 1e-12) return null
            val tmp = a[col]; a[col] = a[piv]; a[piv] = tmp
            for (r in 0 until n) {
                if (r == col) continue
                val f = a[r][col] / a[col][col]
                for (c in col..n) a[r][c] -= f * a[col][c]
            }
        }
        return DoubleArray(n) { a[it][n] / a[it][it] }
    }

    private fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)
    private fun round2(v: Double) = Math.round(v * 100.0) / 100.0
}

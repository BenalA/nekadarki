package com.proyika.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.proyika.app.ui.P
import com.proyika.app.ui.Select
import com.proyika.core.Format
import com.proyika.core.TimeSlot
import java.time.LocalDate

val standardSlots: List<Pair<Int, Int>> = listOf(
    9 * 60 to 10 * 60, 9 * 60 to 11 * 60, 10 * 60 to 12 * 60, 11 * 60 to 13 * 60, 12 * 60 + 30 to 14 * 60,
    13 * 60 to 15 * 60, 14 * 60 + 30 to 16 * 60, 15 * 60 to 17 * 60, 16 * 60 to 18 * 60, 17 * 60 to 18 * 60,
    18 * 60 to 19 * 60, 18 * 60 to 20 * 60,
)

/** Önümüzdeki günlerden tarih seçimi. */
@Composable
fun DateChips(
    selected: LocalDate?,
    from: LocalDate,
    days: Int = 14,
    backwards: Boolean = false,
    onSelect: (LocalDate) -> Unit,
) {
    // "Bugün/Yarın/Dün" her zaman gerçek bugüne göre yazılır (listenin ilk gününe göre değil).
    val today = LocalDate.now(Format.zone)
    val dates = (0 until days).map { if (backwards) from.minusDays(it.toLong()) else from.plusDays(it.toLong()) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(dates) { d ->
            val on = d == selected
            Column(
                Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) P.Orange else P.Card)
                    .border(1.dp, if (on) P.Orange else P.Line, RoundedCornerShape(12.dp))
                    .clickable { onSelect(d) }.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    when (d) { today -> "Bugün"; today.plusDays(1) -> "Yarın"; today.minusDays(1) -> "Dün"; else -> Format.shortDay(d) },
                    fontSize = 12.sp, color = if (on) Color.White else P.Muted,
                )
                Text("${d.dayOfMonth}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (on) Color.White else P.Text)
            }
        }
    }
}

/** Randevu (tarih + saat aralığı) seçici. */
@Composable
fun SlotPicker(label: String, slot: TimeSlot?, today: LocalDate, onChange: (TimeSlot?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold)
        val date = slot?.let { LocalDate.parse(it.date) }
        DateChips(date, today) { d ->
            val (s, e) = slot?.let { it.startMin to it.endMin } ?: standardSlots[2]
            onChange(TimeSlot(d.toString(), s, e))
        }
        if (slot != null) {
            Select("Saat aralığı", slot.startMin to slot.endMin, standardSlots, { "${TimeSlot.hm(it.first)} – ${TimeSlot.hm(it.second)}" }) {
                onChange(slot.copy(startMin = it.first, endMin = it.second))
            }
            Text("Seçili: ${Format.date(slot.date)} • ${slot.label}", color = P.Muted, fontSize = 13.sp)
        }
    }
}

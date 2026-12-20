package com.proyika.app.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.proyika.app.LocalStore
import com.proyika.core.ApprovalStatus
import com.proyika.core.OrderStatus

// ---------------------------------------------------------------------------
// Ekran iskeleti
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    snackbar: SnackbarHostState? = null,
    bottomBar: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Scaffold(
        containerColor = P.Bg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = P.Dark,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        bottomBar = bottomBar,
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
    }
}

/** Ekran altına sabitlenen eylem düğmeleri alanı. */
@Composable
fun BottomActions(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = P.Card, shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

// ---------------------------------------------------------------------------
// Kartlar ve satırlar
// ---------------------------------------------------------------------------

@Composable
fun SectionCard(
    title: String? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    container: Color = P.Card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, P.Line),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        Icon(icon, null, tint = P.Orange, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    trailing?.invoke()
                }
            }
            content()
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color = P.Orange,
    soft: Color = P.OrangeSoft,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Card(
        modifier = modifier.let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (highlight) P.Orange else P.Card),
        border = BorderStroke(1.dp, if (highlight) P.Orange else P.Line),
    ) {
        if (compact) {
            // Dar alanlar (üçlü satır) için: ikon üstte, yazı kesilmeden alta.
            Column(Modifier.padding(10.dp)) {
                Icon(icon, null, tint = if (highlight) Color.White else tint, modifier = Modifier.size(22.dp))
                Text(label, fontSize = 12.sp, color = if (highlight) Color.White else P.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (highlight) Color.White else P.Text, maxLines = 1)
            }
            return@Card
        }
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(if (highlight) Color.White.copy(alpha = 0.2f) else soft), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (highlight) Color.White else tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, fontSize = 12.sp, color = if (highlight) Color.White else P.Muted, maxLines = 1)
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (highlight) Color.White else P.Text, maxLines = 1)
            }
        }
    }
}

@Composable
fun KeyValue(label: String, value: String, valueColor: Color = P.Text, bold: Boolean = false, icon: ImageVector? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, tint = P.Muted, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
        }
        Text(label, color = P.Muted, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, fontSize = if (bold) 18.sp else 14.sp)
    }
}

@Composable
fun TotalBar(label: String, value: String, color: Color = P.Orange) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(P.OrangeSoft).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = color)
    }
}

@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    leading: ImageVector? = null,
    leadingText: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(P.OrangeSoft), contentAlignment = Alignment.Center) {
                Icon(leading, null, tint = P.Orange, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
        } else if (leadingText != null) {
            Avatar(leadingText, 40.dp); Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = P.Muted, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) trailing() else if (onClick != null) Icon(Icons.Default.ChevronRight, null, tint = P.Grey)
    }
}

@Composable
fun Avatar(text: String, size: Dp = 48.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(P.OrangeSoft), contentAlignment = Alignment.Center) {
        Text(text, color = P.Orange, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
    }
}

// ---------------------------------------------------------------------------
// Rozetler
// ---------------------------------------------------------------------------

@Composable
fun Badge(text: String, fg: Color, bg: Color, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp))
        }
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

fun statusColors(s: OrderStatus): Pair<Color, Color> = when (s) {
    OrderStatus.RANDEVU -> P.Blue to P.BlueSoft
    OrderStatus.TESLIM_ALINDI, OrderStatus.KONTROL_EDILDI -> P.Amber to P.AmberSoft
    OrderStatus.YIKAMADA -> P.Orange to P.OrangeSoft
    OrderStatus.KURUTMADA -> P.Purple to P.PurpleSoft
    OrderStatus.KALITE_KONTROL -> P.Amber to P.AmberSoft
    OrderStatus.TESLIMATA_HAZIR -> P.Green to P.GreenSoft
    OrderStatus.TESLIM_EDILDI -> P.Green to P.GreenSoft
    OrderStatus.IPTAL -> P.Grey to P.GreySoft
}

@Composable
fun StatusBadge(s: OrderStatus) {
    val (fg, bg) = statusColors(s)
    Badge(if (s == OrderStatus.TESLIM_EDILDI) "Tamamlandı" else s.label, fg, bg)
}

@Composable
fun ApprovalBadge(s: ApprovalStatus) {
    val (fg, bg) = when (s) {
        ApprovalStatus.ONAYLANDI -> P.Green to P.GreenSoft
        ApprovalStatus.REDDEDILDI, ApprovalStatus.IPTAL -> P.Red to P.RedSoft
        ApprovalStatus.ONAY_BEKLIYOR -> P.Amber to P.AmberSoft
        ApprovalStatus.TASLAK -> P.Grey to P.GreySoft
    }
    Badge(s.label, fg, bg)
}

// ---------------------------------------------------------------------------
// Notlar
// ---------------------------------------------------------------------------

enum class NoteKind { INFO, WARN, ERROR, OK }

@Composable
fun Note(text: String, kind: NoteKind = NoteKind.INFO, title: String? = null) {
    val (fg, bg, icon) = when (kind) {
        NoteKind.INFO -> Triple(P.Blue, P.BlueSoft, Icons.Default.Info)
        NoteKind.WARN -> Triple(P.Amber, P.AmberSoft, Icons.Default.Warning)
        NoteKind.ERROR -> Triple(P.Red, P.RedSoft, Icons.Default.Warning)
        NoteKind.OK -> Triple(P.Green, P.GreenSoft, Icons.Default.CheckCircle)
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg).padding(12.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            if (title != null) Text(title, color = fg, fontWeight = FontWeight.Bold)
            Text(text, color = if (title != null) P.Text else fg, fontSize = 13.sp)
        }
    }
}

// ---------------------------------------------------------------------------
// Düğmeler
// ---------------------------------------------------------------------------

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(50.dp), shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = P.Orange, disabledContainerColor = P.GreySoft),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
fun SecondaryButton(text: String, icon: ImageVector? = null, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), color: Color = P.Orange, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.height(50.dp), shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (enabled) color else P.Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SmallAction(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, P.Line), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
        if (icon != null) {
            Icon(icon, null, tint = P.Text, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
        }
        Text(text, color = P.Text, fontSize = 13.sp, maxLines = 1)
    }
}

// ---------------------------------------------------------------------------
// Form alanları
// ---------------------------------------------------------------------------

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    placeholder: String? = null,
    suffix: String? = null,
    maxLength: Int? = null,
) {
    val ph: (@Composable () -> Unit)? = placeholder?.let { p -> @Composable { Text(p) } }
    val sx: (@Composable () -> Unit)? = suffix?.let { p -> @Composable { Text(p) } }
    val counter: (@Composable () -> Unit)? =
        if (maxLength != null && !singleLine) {
            { Text("${value.length}/$maxLength") }
        } else {
            null
        }
    OutlinedTextField(
        value = value,
        onValueChange = { if (maxLength == null || it.length <= maxLength) onChange(it) },
        label = { Text(label) },
        placeholder = ph,
        suffix = sx,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        supportingText = counter,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    )
}

/** Açılır seçim alanı. */
@Composable
fun <T> Select(
    label: String,
    selected: T,
    options: List<T>,
    text: (T) -> String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, P.Line, RoundedCornerShape(12.dp))
                .background(P.Card).clickable { open = true }.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(label, fontSize = 12.sp, color = P.Muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text(selected), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, null, tint = P.Muted)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(text(o)) }, onClick = { onSelect(o); open = false })
            }
        }
    }
}

@Composable
fun CheckRow(text: String, checked: Boolean, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange, colors = CheckboxDefaults.colors(checkedColor = P.Orange))
        Column(Modifier.weight(1f)) {
            Text(text)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = P.Muted)
        }
        trailing?.invoke()
    }
}

/** Seçenek düğmeleri (ör. Nakit / Kart / Havale). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Segmented(options: List<T>, selected: T?, text: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (on) P.Orange else P.Card)
                    .border(1.dp, if (on) P.Orange else P.Line, RoundedCornerShape(12.dp))
                    .clickable { onSelect(o) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(text(o), color = if (on) Color.White else P.Text, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Çoklu seçim düğmeleri (ör. hayvan türü). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> MultiSegmented(options: List<T>, selected: Set<T>, text: (T) -> String, onToggle: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = o in selected
            Row(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (on) P.OrangeSoft else P.Card)
                    .border(1.dp, if (on) P.Orange else P.Line, RoundedCornerShape(12.dp))
                    .clickable { onToggle(o) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (on) {
                    Icon(Icons.Default.CheckCircle, null, tint = P.Orange, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                }
                Text(text(o), color = P.Text, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun Progress(done: Int, total: Int, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (total == 0) "—" else "%${done * 100 / total}", color = P.Muted)
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = P.Orange,
            trackColor = P.GreySoft,
        )
    }
}

@Composable
fun Divider() = HorizontalDivider(color = P.Line)

@Composable
fun Empty(text: String) {
    Text(text, color = P.Muted, modifier = Modifier.fillMaxWidth().padding(24.dp))
}

// ---------------------------------------------------------------------------
// Fotoğraf
// ---------------------------------------------------------------------------

@Composable
fun PhotoThumb(path: String?, size: Dp = 72.dp, placeholder: ImageVector = Icons.Default.Image, onClick: (() -> Unit)? = null) {
    val bmp = remember(path) { path?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() } }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(P.GreySoft).let { if (onClick != null) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        // "Fotoğraf ekle" ikonu yalnızca dokunulabilen alanlarda gösterilir; diğerlerinde nötr ikon.
        else Icon(if (onClick != null) Icons.Default.AddAPhoto else placeholder, null, tint = P.Grey, modifier = Modifier.size(size * 0.42f))
    }
}

/** Kameradan fotoğraf çekip yerel depoya kaydeder. */
@Composable
fun rememberPhotoTaker(onSaved: (String) -> Unit): () -> Unit {
    val store = LocalStore.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) onSaved(store.savePhoto(bmp))
    }
    return { launcher.launch(null) }
}

@Composable
fun PhotoStrip(photos: List<String>, max: Int = 5, onAdd: (String) -> Unit, onRemove: ((String) -> Unit)? = null) {
    val take = rememberPhotoTaker(onAdd)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(photos) { p ->
            Box {
                PhotoThumb(p)
                if (onRemove != null) {
                    Box(Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable { onRemove(p) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, "Kaldır", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        if (photos.size < max) item { PhotoThumb(null, onClick = take) }
    }
}

@Composable
fun SpacerH(h: Dp = 8.dp) = Spacer(Modifier.height(h))

@Composable
fun RowScope.Weight(content: @Composable () -> Unit) = Box(Modifier.weight(1f)) { content() }

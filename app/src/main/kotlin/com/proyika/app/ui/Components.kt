package com.proyika.app.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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

private val CardShape = RoundedCornerShape(20.dp)
private val FieldShape = RoundedCornerShape(14.dp)

/** Yumuşak gölgeli beyaz kart yüzeyi (kenarlık yok). */
fun Modifier.softCard(color: Color = P.Card, shape: RoundedCornerShape = CardShape): Modifier =
    this.shadow(6.dp, shape, ambientColor = P.Shadow, spotColor = P.Shadow).clip(shape).background(color)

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
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = P.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(P.GreySoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", modifier = Modifier.size(20.dp))
                        }
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = P.Bg,
                    scrolledContainerColor = P.Bg,
                    titleContentColor = P.Text,
                    navigationIconContentColor = P.Text,
                    actionIconContentColor = P.Text,
                ),
            )
        },
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        bottomBar = bottomBar,
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
        }
    }
}

/** Ekran altına sabitlenen eylem düğmeleri alanı. */
@Composable
fun BottomActions(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = P.Card, shadowElevation = 12.dp) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

// ---------------------------------------------------------------------------
// Kartlar ve satırlar
// ---------------------------------------------------------------------------

@Composable
fun IconBubble(icon: ImageVector, tint: Color = P.Orange, soft: Color = P.OrangeSoft, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(soft), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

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
    val dark = container == P.Dark
    Column(
        modifier.fillMaxWidth().softCard(container).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, tint = P.Orange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (dark) Color.White else P.Text, modifier = Modifier.weight(1f))
                trailing?.invoke()
            }
        }
        content()
    }
}

/** Özet kutusu: yumuşak renkli ikon, küçük etiket, büyük değer. */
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
    val bg = if (highlight) P.Orange else P.Card
    Column(
        modifier.softCard(bg).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = if (highlight) Color.White else tint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, fontSize = 12.sp, color = if (highlight) Color.White else P.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(if (highlight) Color.White.copy(alpha = 0.22f) else soft), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = if (highlight) Color.White else tint, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(label, fontSize = 12.sp, color = if (highlight) Color.White else P.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (highlight) Color.White else P.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun KeyValue(label: String, value: String, valueColor: Color = P.Text, bold: Boolean = false, icon: ImageVector? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, tint = P.Grey, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(8.dp))
        }
        Text(label, color = P.Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, fontSize = if (bold) 16.sp else 14.sp)
    }
}

@Composable
fun TotalBar(label: String, value: String, color: Color = P.Orange) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.OrangeSoft).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = color)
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            IconBubble(leading, size = 38.dp); Spacer(Modifier.width(12.dp))
        } else if (leadingText != null) {
            Avatar(leadingText, 38.dp); Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = P.Muted, fontSize = 12.5.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp)); trailing()
        } else if (onClick != null) Icon(Icons.Default.ChevronRight, null, tint = P.Grey, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun Avatar(text: String, size: Dp = 48.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(P.OrangeSoft), contentAlignment = Alignment.Center) {
        Text(text, color = P.OrangeDark, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
    }
}

// ---------------------------------------------------------------------------
// Rozetler
// ---------------------------------------------------------------------------

@Composable
fun Badge(text: String, fg: Color, bg: Color, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp))
        }
        Text(text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            if (title != null) Text(title, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(text, color = if (title != null) P.Text else fg, fontSize = 12.5.sp)
        }
    }
}

// ---------------------------------------------------------------------------
// Düğmeler
// ---------------------------------------------------------------------------

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(48.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = P.Orange, disabledContainerColor = P.GreySoft, disabledContentColor = P.Grey),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SecondaryButton(text: String, icon: ImageVector? = null, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), color: Color = P.Orange, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.height(48.dp), shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) color.copy(alpha = 0.45f) else P.Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color, containerColor = P.Card, disabledContentColor = P.Grey),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SmallAction(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(P.GreySoft).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = P.Text, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp))
        }
        Text(text, color = P.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val ph: (@Composable () -> Unit)? = placeholder?.let { p -> @Composable { Text(p, color = P.Grey) } }
    val sx: (@Composable () -> Unit)? = suffix?.let { p -> @Composable { Text(p, color = P.Muted) } }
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
        shape = FieldShape,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = P.GreySoft,
            focusedContainerColor = P.Card,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = P.Orange,
            focusedLabelColor = P.Orange,
            cursorColor = P.Orange,
        ),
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
        Row(
            Modifier.fillMaxWidth().clip(FieldShape).background(P.GreySoft).clickable { open = true }.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 11.5.sp, color = P.Muted)
                Text(text(selected), fontWeight = FontWeight.Medium, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.ExpandMore, null, tint = P.Muted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = P.Card) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(text(o)) }, onClick = { onSelect(o); open = false })
            }
        }
    }
}

@Composable
fun CheckRow(text: String, checked: Boolean, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onChange(!checked) }.padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Satır zaten tıklanabilir; kutunun 48dp dokunma alanı satırları gereksiz yere uzatmasın.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Checkbox(checked = checked, onCheckedChange = onChange, colors = CheckboxDefaults.colors(checkedColor = P.Orange, uncheckedColor = P.Grey))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(text, fontSize = 14.sp)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = P.Muted)
        }
        trailing?.invoke()
    }
}

@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit, leading: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (on) P.Orange else P.Card)
            .border(1.dp, if (on) P.Orange else P.Line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Text(label, color = if (on) Color.White else P.Text, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, maxLines = 1)
    }
}

/** Tek seçim: kaydırılabilir yatay "hap" düğmeler (sekme ve seçenekler için). */
@Composable
fun <T> Segmented(options: List<T>, selected: T?, text: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> Pill(text(o), o == selected, { onSelect(o) }) }
    }
}

/** Çoklu seçim (ör. hayvan türü). */
@Composable
fun <T> MultiSegmented(options: List<T>, selected: Set<T>, text: (T) -> String, onToggle: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = o in selected
            Pill(text(o), on, { onToggle(o) }, leading = if (on) {
                { Icon(Icons.Default.CheckCircle, null, tint = Color.White, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
            } else null)
        }
    }
}

@Composable
fun Progress(done: Int, total: Int, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(if (total == 0) "—" else "%${done * 100 / total}", color = P.Muted, fontSize = 13.sp)
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = P.Orange,
            trackColor = P.GreySoft,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
fun Divider() = HorizontalDivider(color = P.Line)

@Composable
fun Empty(text: String) {
    Text(text, color = P.Muted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp))
}

// ---------------------------------------------------------------------------
// Fotoğraf
// ---------------------------------------------------------------------------

@Composable
fun PhotoThumb(path: String?, size: Dp = 72.dp, placeholder: ImageVector = Icons.Default.Image, onClick: (() -> Unit)? = null) {
    val bmp = remember(path) { path?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() } }
    val clickable = onClick != null
    Box(
        Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(if (clickable) P.GreySoft else P.OrangeSoft)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        // "Fotoğraf ekle" ikonu yalnızca dokunulabilen alanlarda; diğerlerinde türe göre turuncu ikon.
        else Icon(if (clickable) Icons.Default.AddAPhoto else placeholder, null, tint = if (clickable) P.Grey else P.Orange, modifier = Modifier.size(size * 0.42f))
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
                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable { onRemove(p) }, contentAlignment = Alignment.Center) {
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

/** Bölüm başlığı (kart dışı). */
@Composable
fun SectionTitle(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) Text(
            action, color = P.Orange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(4.dp),
        )
    }
}

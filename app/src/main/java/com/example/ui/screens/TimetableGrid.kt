package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.model.ScheduleItemEntity
import com.example.ui.viewmodel.GroupSummaryUi
import com.example.util.AppPrefs
import com.example.util.DayDate
import com.example.util.Reminders
import com.example.util.TimetableLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Clearly different colours, all dark enough for white text. */
private val PALETTE = listOf(
    Color(0xFFC62828), Color(0xFF1565C0), Color(0xFF2E7D32), Color(0xFF6A1B9A), Color(0xFFB45309), Color(0xFF00796B),
    Color(0xFFAD1457), Color(0xFF4E342E), Color(0xFF283593), Color(0xFF546E7A), Color(0xFF827717), Color(0xFF0277BD)
)
private val PERSONAL = Color(0xFF424242)

private val COLOR_BY = listOf("STAGE" to "الصف", "GROUP" to "المجموعة", "CENTER" to "السنتر")

private class Paint(val colorOf: (ScheduleItemEntity) -> Color, val legend: List<Pair<String, Color>>)

/** Colours follow the order of all groups, so they don't jump from week to week. */
private fun paint(groups: List<GroupSummaryUi>, shown: List<ScheduleItemEntity>, by: String): Paint {
    fun keyOf(g: GroupSummaryUi): Long = when (by) { "GROUP" -> g.group.id; "CENTER" -> g.group.centerId; else -> g.group.gradeStageId }
    fun nameOf(g: GroupSummaryUi): String = when (by) { "GROUP" -> g.group.groupName; "CENTER" -> g.centerName; else -> g.stageName }
    val byId = groups.associateBy { it.group.id }
    val keys = groups.map(::keyOf).distinct().sorted()
    val colors = keys.mapIndexed { i, k -> k to PALETTE[i % PALETTE.size] }.toMap()
    val used = shown.mapNotNull { byId[it.groupId] }.map(::keyOf).toSet()
    val legend = groups.distinctBy(::keyOf).filter { keyOf(it) in used }.sortedBy(::keyOf).map { nameOf(it) to colors.getValue(keyOf(it)) } +
        if (shown.any { byId[it.groupId] == null }) listOf("مواعيد خاصة" to PERSONAL) else emptyList()
    return Paint({ item -> byId[item.groupId]?.let { colors[keyOf(it)] } ?: PERSONAL }, legend)
}

/** The week as a real table: days across (Saturday first), hours down, one colour per grade. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableGrid(
    items: List<ScheduleItemEntity>,
    groups: List<GroupSummaryUi>,
    weekStart: DayDate,
    weekOrder: List<Int>,
    teacher: String,
    onClick: (ScheduleItemEntity) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context) }
    var from by remember { mutableIntStateOf(prefs.tableFrom) }
    var to by remember { mutableIntStateOf(prefs.tableTo) }
    var by by remember { mutableStateOf(prefs.tableColorBy) }
    var fit by remember { mutableStateOf(prefs.tableFit) }
    var settings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    /** The drawing is recorded only while a picture is being made. */
    var capturing by remember { mutableStateOf(false) }

    val days = weekOrder.mapIndexed { i, dow -> dow to weekStart.plusDays(i) }
    val perDay = days.map { (_, d) -> items.filter { Reminders.occursOn(it, d) } }
    val week = perDay.flatten().distinctBy { it.id }
    val (h1, h2) = TimetableLayout.hours(week, from, to)
    val paint = remember(groups, week, by) { paint(groups, week, by) }
    val groupsById = remember(groups) { groups.associateBy { it.group.id } }
    val today = DayDate.today()
    val line = MaterialTheme.colorScheme.outlineVariant
    val bg = MaterialTheme.colorScheme.surface

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { settings = true }) { Text("الساعات والألوان") }
            OutlinedButton(onClick = {
                scope.launch {
                    capturing = true
                    runCatching {
                        withFrameNanos { }
                        withFrameNanos { } // the frame that records has been drawn
                        val bmp = layer.toImageBitmap().asAndroidBitmap()
                        shareImage(context, bmp)
                    }.onFailure { onMessage("مقدرتش أجهز صورة الجدول") }
                    capturing = false
                }
            }) { Text("ابعت الجدول صورة") }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val hourCol = if (fit) 30.dp else 44.dp
            val colW = if (fit) (maxWidth - hourCol - 2.dp) / 7 else 104.dp
            val hourH = if (fit) 62.dp else 58.dp
            val tableW = hourCol + colW * 7
            val small = if (fit) 9.sp else 12.sp
            Box(if (fit) Modifier else Modifier.horizontalScroll(rememberScrollState())) {
                Column(
                    Modifier
                        .drawWithContent {
                            if (capturing) {
                                layer.record { this@drawWithContent.drawContent() }
                                drawLayer(layer)
                            } else drawContent()
                        }
                        .background(bg)
                        .width(tableW)
                ) {
                    if (teacher.isNotBlank()) Text("جدول $teacher", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(4.dp))
                    // --- days ---
                    Row {
                        Box(Modifier.width(hourCol).height(40.dp))
                        days.forEach { (dow, d) ->
                            val isToday = d == today
                            Column(
                                Modifier.width(colW).height(40.dp)
                                    .background(if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .border(0.5.dp, line),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                            ) {
                                val c = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                Text(Reminders.dayName(dow), fontSize = small, lineHeight = small * 1.4f, fontWeight = FontWeight.Bold, color = c, maxLines = 1)
                                Text(d.shortLabel(), fontSize = small, lineHeight = small * 1.4f, color = c, maxLines = 1)
                            }
                        }
                    }
                    // --- hours and lessons ---
                    Row {
                        Column(Modifier.width(hourCol)) {
                            for (h in h1 until h2) Box(Modifier.width(hourCol).height(hourH).border(0.5.dp, line), contentAlignment = Alignment.TopCenter) {
                                Text(TimetableLayout.hourLabel(h), fontSize = small, lineHeight = small * 1.4f, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1)
                            }
                        }
                        perDay.forEach { dayItems ->
                            Box(Modifier.width(colW).height(hourH * (h2 - h1))) {
                                Column { for (h in h1 until h2) Box(Modifier.width(colW).height(hourH).border(0.5.dp, line)) }
                                TimetableLayout.placeDay(dayItems).forEach { b ->
                                    val i = b.item
                                    val g = groupsById[i.groupId]
                                    val w = colW / b.lanes
                                    val tall = hourH * (i.durationMinutes.coerceAtLeast(15) / 60f)
                                    Column(
                                        Modifier.offset(x = w * b.lane, y = hourH * ((i.startMinute - h1 * 60) / 60f))
                                            .size(w, tall).padding(1.dp).clip(RoundedCornerShape(5.dp))
                                            .background(paint.colorOf(i)).clickable { onClick(i) }.padding(horizontal = 2.dp, vertical = 1.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        @Composable fun line(t: String, bold: Boolean, max: Int) = Text(t, color = Color.White, fontSize = small,
                                            lineHeight = small * 1.25f, fontWeight = if (bold) FontWeight.Bold else null, textAlign = TextAlign.Center,
                                            maxLines = max, overflow = TextOverflow.Ellipsis)
                                        val big = i.durationMinutes >= 60
                                        line(g?.group?.groupName ?: i.title, true, if (big) 2 else 1)
                                        if (big) (g?.centerName ?: i.place).takeIf { it.isNotBlank() }?.let { line(it, false, 1) }
                                        if (i.durationMinutes >= 45) line(Reminders.timeLabel(i.startMinute), false, 1)
                                    }
                                }
                            }
                        }
                    }
                    // --- what each colour means ---
                    FlowRow(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        paint.legend.forEach { (name, color) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
                                Text(name, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (settings) AlertDialog(
        onDismissRequest = { settings = false },
        title = { Text("شكل الجدول") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("كل لون يدل على:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    COLOR_BY.forEach { (k, l) -> FilterChip(selected = by == k, onClick = { by = k; prefs.tableColorBy = k }, label = { Text(l) }) }
                }
                HorizontalDivider()
                HourStepper("يبدأ الساعة", from, h1, 0, h2 - 1) { from = it; prefs.tableFrom = it }
                HourStepper("يخلص الساعة", to, h2, h1 + 1, 24) { to = it; prefs.tableTo = it }
                Text("لو فيه حصة برّه الساعات دي، الجدول بيكبر لوحده علشان تبان.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("الأسبوع كله على الشاشة", modifier = Modifier.weight(1f))
                    Switch(checked = fit, onCheckedChange = { fit = it; prefs.tableFit = it })
                }
                Text("لو قفلتها الخط بيكبر، وتحرّك الجدول بصباعك.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { settings = false }) { Text("تمام") } }
    )
}

@Composable
private fun HourStepper(label: String, value: Int, shown: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    val now = if (value >= 0) value else shown
    Column {
        Text(label + if (value < 0) " (تلقائي)" else "")
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = now > min, onClick = { onChange(now - 1) }) { Text("بدري ساعة") }
            Text(TimetableLayout.hourLabel(now), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            TextButton(enabled = now < max, onClick = { onChange(now + 1) }) { Text("متأخر ساعة") }
        }
        if (value >= 0) TextButton(onClick = { onChange(-1) }) { Text("رجّعها تلقائي") }
    }
}

private suspend fun shareImage(context: Context, bitmap: Bitmap) {
    val uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "timetable.png")
        file.outputStream().use { bitmap.copy(Bitmap.Config.ARGB_8888, false).compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
    context.startActivity(Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        "ابعت الجدول"
    ))
}

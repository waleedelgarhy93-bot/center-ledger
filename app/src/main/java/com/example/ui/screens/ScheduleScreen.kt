package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.ScheduleItemEntity
import com.example.ui.viewmodel.GroupSummaryUi
import com.example.util.DayDate
import com.example.util.Reminders
import java.util.Calendar

private val KIND_LABELS = linkedMapOf("CLASS" to "حصة", "REVIEW" to "مراجعة", "OTHER" to "موعد")
private val KIND_COLORS = mapOf("CLASS" to Color(0xFF1E6FD9), "REVIEW" to Color(0xFF7B3FC6), "OTHER" to Color(0xFF00897B))

/** Saturday first, like the Egyptian school week. Calendar.DAY_OF_WEEK values. */
private val WEEK_ORDER = listOf(Calendar.SATURDAY, Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
    Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)

private fun dowOf(d: DayDate) = Calendar.getInstance().apply { clear(); set(d.year, d.month - 1, d.day) }.get(Calendar.DAY_OF_WEEK)

private fun saturdayOf(d: DayDate): DayDate {
    val back = (dowOf(d) - Calendar.SATURDAY + 7) % 7
    return d.plusDays(-back)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    items: List<ScheduleItemEntity>,
    groups: List<GroupSummaryUi>,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onSave: (List<ScheduleItemEntity>) -> Unit,
    onDelete: (ScheduleItemEntity) -> Unit,
    onOpenGroup: (Long) -> Unit,
    teacher: String = "",
    onMessage: (String) -> Unit = {}
) {
    var asTable by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    /** Group chosen from "groups without a time", to fill the editor. */
    var presetGroup by remember { mutableStateOf<GroupSummaryUi?>(null) }
    val context = LocalContext.current
    var showSound by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) } // 0 all, 1 personal, 2 groups
    var weekStart by remember { mutableStateOf(saturdayOf(DayDate.today())) }
    var editing by remember { mutableStateOf<ScheduleItemEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ScheduleItemEntity?>(null) }
    var confirmDelete by remember { mutableStateOf<ScheduleItemEntity?>(null) }
    val groupNames = remember(groups) { groups.associate { it.group.id to "${it.group.groupName} • ${it.centerName}" } }

    var notifGranted by remember {
        mutableStateOf(Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    val shown = items.filter {
        when (tab) {
            1 -> it.groupId == null
            2 -> it.groupId != null
            else -> true
        }
    }
    val today = DayDate.today()
    val nowMinute = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } },
                title = { Text("جدول المواعيد") },
                actions = {
                    IconButton(onClick = { showSound = true }) { Icon(Icons.Default.MusicNote, contentDescription = "صوت التنبيه") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = null; presetGroup = null; showEditor = true; if (!notifGranted && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("موعد جديد") }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = asTable, onClick = { asTable = true }, label = { Text("جدول ملوّن") })
                        FilterChip(selected = !asTable, onClick = { asTable = false }, label = { Text("قايمة بالأيام") })
                    }
                }
                item {
                    TabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("الكل") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("مواعيدي الخاصة") })
                        Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("حصص المجموعات") })
                    }
                }
                if (!notifGranted) {
                    item {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                                if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }) {
                            Text("التنبيهات مقفولة، فمش هيوصلك تنبيه قبل المواعيد. دوس هنا وافتحها.",
                                color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { weekStart = weekStart.plusDays(-7) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "الأسبوع اللي فات")
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("أسبوع ${weekStart.shortLabel()} - ${weekStart.plusDays(6).shortLabel()}",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (weekStart != saturdayOf(today)) {
                                TextButton(onClick = { weekStart = saturdayOf(today) }) { Text("الأسبوع ده") }
                            }
                        }
                        IconButton(onClick = { weekStart = weekStart.plusDays(7) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "الأسبوع الجاي")
                        }
                    }
                }
                if (asTable) {
                    item(key = "table") {
                        TimetableGrid(shown, groups, weekStart, WEEK_ORDER, teacher, onClick = { selected = it }, onMessage = onMessage)
                    }
                    val noTime = groups.filter { g -> items.none { it.groupId == g.group.id } }
                    if (noTime.isNotEmpty() && tab != 1) item(key = "no_time") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("مجموعات لسه مش في الجدول. دوس عليها وحدد معادها:", style = MaterialTheme.typography.titleSmall)
                            noTime.forEach { g ->
                                OutlinedButton(onClick = { editing = null; presetGroup = g; showEditor = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text("${g.group.groupName} • ${g.centerName}" +
                                        (g.group.scheduleDaysAndTime.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""),
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                } else WEEK_ORDER.forEachIndexed { i, dow ->
                    val day = weekStart.plusDays(i)
                    val dayItems = shown.filter { Reminders.occursOn(it, day) }.sortedBy { it.startMinute }
                    item(key = "day_${day.toKey()}") {
                        DayCard(
                            title = "${Reminders.dayName(dow)} ${day.shortLabel()}",
                            isToday = day == today,
                            items = dayItems,
                            groupNames = groupNames,
                            isPastNow = { it.startMinute + it.durationMinutes < nowMinute && day == today },
                            onClick = { selected = it }
                        )
                    }
                }
                if (items.isEmpty()) {
                    item {
                        Text("لسه مفيش مواعيد. دوس \"موعد جديد\" وضيف حصصك ومواعيد المراجعات، والتطبيق هينبهك قبلها.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                    }
                }
            }
        }
    }

    selected?.let { item ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(item.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${KIND_LABELS[item.kind] ?: ""} • ${Reminders.rangeLabel(item)}")
                    Text(if (item.dateKey != null) "مرة واحدة: ${DayDate.fromKey(item.dateKey)?.toArabicDisplay() ?: item.dateKey}"
                        else "كل أسبوع: " + WEEK_ORDER.filter { item.daysMask and (1 shl (it - 1)) != 0 }.joinToString("، ") { Reminders.dayName(it) })
                    item.groupId?.let { Text("مربوط بمجموعة: ${groupNames[it] ?: "اتمسحت"}") }
                    if (item.place.isNotBlank()) Text("المكان: ${item.place}")
                    Text(if (item.remindBefore > 0) "التنبيه: قبلها بـ ${item.remindBefore} دقيقة" else "من غير تنبيه")
                    if (item.notes.isNotBlank()) Text(item.notes, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Row {
                    if (item.groupId != null && groupNames.containsKey(item.groupId)) {
                        TextButton(onClick = { selected = null; onOpenGroup(item.groupId) }) { Text("افتح المجموعة") }
                    }
                    TextButton(onClick = { selected = null; editing = item; showEditor = true }) { Text("تعديل") }
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null; confirmDelete = item }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            }
        )
    }

    confirmDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("حذف \"${item.title}\"؟") },
            text = { Text(if (item.dateKey == null) "هيتشال من كل الأسابيع." else "هيتشال الموعد ده.") },
            confirmButton = {
                Button(onClick = { onDelete(item); confirmDelete = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("إلغاء") } }
        )
    }

    if (showSound) ReminderSoundDialog(onDismiss = { showSound = false })

    if (showEditor) {
        ScheduleEditor(
            initial = editing,
            groups = groups,
            preset = presetGroup,
            defaultDay = weekStart,
            onDismiss = { showEditor = false },
            onSave = { onSave(it); showEditor = false }
        )
    }
}

@Composable
private fun DayCard(
    title: String,
    isToday: Boolean,
    items: List<ScheduleItemEntity>,
    groupNames: Map<Long, String>,
    isPastNow: (ScheduleItemEntity) -> Boolean,
    onClick: (ScheduleItemEntity) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isToday) 2.dp else 1.dp, if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (isToday) "$title (النهاردة)" else title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            if (items.isEmpty()) {
                Text("مفيش مواعيد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items.forEach { item ->
                val color = KIND_COLORS[item.kind] ?: MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = color.copy(alpha = if (isPastNow(item)) 0.04f else 0.10f),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick(item) }
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Reminders.rangeLabel(item) + (if (item.place.isNotBlank()) " • ${item.place}" else ""),
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            item.groupId?.let { gid ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(end = 4.dp).height(14.dp))
                                    Text(groupNames[gid] ?: "مجموعة اتمسحت", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Text(KIND_LABELS[item.kind] ?: "", style = MaterialTheme.typography.labelMedium, color = color)
                        if (item.remindBefore > 0) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = "فيه تنبيه", tint = color,
                                modifier = Modifier.padding(start = 6.dp).height(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditor(
    initial: ScheduleItemEntity?,
    groups: List<GroupSummaryUi>,
    preset: GroupSummaryUi?,
    defaultDay: DayDate,
    onDismiss: () -> Unit,
    onSave: (List<ScheduleItemEntity>) -> Unit
) {
    // the days and hour typed by hand in the group, as a first guess
    val guess = remember { if (initial == null && preset != null) com.example.util.TimetableLayout.parseText(preset.group.scheduleDaysAndTime) else null }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: "CLASS") }
    var groupId by remember { mutableStateOf(initial?.groupId ?: preset?.takeIf { initial == null }?.group?.id) }
    var weekly by remember { mutableStateOf(initial?.dateKey == null) }
    var daysMask by remember { mutableIntStateOf(initial?.daysMask ?: guess?.first ?: 0) }
    var dateKey by remember { mutableStateOf(initial?.dateKey ?: DayDate.today().toKey()) }
    var start by remember { mutableIntStateOf(initial?.startMinute ?: guess?.second ?: (17 * 60)) }
    var duration by remember { mutableIntStateOf(initial?.durationMinutes ?: 90) }
    var place by remember { mutableStateOf(initial?.place ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var remind by remember { mutableIntStateOf(initial?.remindBefore ?: 30) }
    var showTime by remember { mutableStateOf(false) }
    // a different hour for each weekday (Calendar.DAY_OF_WEEK -> minute of day)
    var perDay by remember { mutableStateOf(false) }
    val dayStart = remember { mutableStateMapOf<Int, Int>() }
    var timeFor by remember { mutableStateOf<Int?>(null) } // null = the shared hour
    val selectedDays = WEEK_ORDER.filter { daysMask and (1 shl (it - 1)) != 0 }
    fun startOf(dow: Int) = if (perDay) dayStart[dow] ?: start else start
    var showDate by remember { mutableStateOf(false) }
    val groupLabel = groups.firstOrNull { it.group.id == groupId }?.let { "${it.group.groupName} • ${it.centerName}" }
    val valid = (title.isNotBlank() || groupLabel != null) && (!weekly || daysMask != 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "موعد جديد" else "تعديل الموعد") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true,
                    label = { Text("الاسم") }, placeholder = { Text(groupLabel ?: "مثلاً: مراجعة تالتة إعدادي") },
                    modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KIND_LABELS.forEach { (k, label) -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(label) }) }
                }

                Text("مربوط بمجموعة؟ (اختياري)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = groupId == null, onClick = { groupId = null }, label = { Text("من غير ربط") })
                    groups.forEach { g ->
                        FilterChip(selected = groupId == g.group.id, onClick = { groupId = g.group.id },
                            label = { Text(g.group.groupName, maxLines = 1) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = weekly, onClick = { weekly = true }, label = { Text("كل أسبوع") })
                    FilterChip(selected = !weekly, onClick = { weekly = false }, label = { Text("مرة واحدة") })
                }
                if (weekly) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WEEK_ORDER.forEach { dow ->
                            val bit = 1 shl (dow - 1)
                            FilterChip(selected = daysMask and bit != 0, onClick = { daysMask = daysMask xor bit },
                                label = { Text(Reminders.dayName(dow)) })
                        }
                    }
                } else {
                    OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("اليوم: " + (DayDate.fromKey(dateKey)?.toArabicDisplay() ?: dateKey))
                    }
                }

                if (weekly && selectedDays.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = !perDay, onClick = { perDay = false }, label = { Text("نفس الساعة كل الأيام") })
                        FilterChip(selected = perDay, onClick = { perDay = true }, label = { Text("ساعة مختلفة لكل يوم") })
                    }
                }
                if (weekly && perDay && selectedDays.size > 1) {
                    selectedDays.forEach { dow ->
                        OutlinedButton(onClick = { timeFor = dow; showTime = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("${Reminders.dayName(dow)}: ${Reminders.timeLabel(startOf(dow))} لحد ${Reminders.timeLabel(startOf(dow) + duration)}")
                        }
                    }
                } else {
                    OutlinedButton(onClick = { timeFor = null; showTime = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("الساعة: ${Reminders.timeLabel(start)} لحد ${Reminders.timeLabel(start + duration)}")
                    }
                }
                Text("المدة", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(45, 60, 90, 120, 150, 180).forEach { d ->
                        FilterChip(selected = duration == d, onClick = { duration = d },
                            label = { Text(if (d % 60 == 0) "${d / 60} ساعة" else "${d / 60}:${(d % 60).toString().padStart(2, '0')}") })
                    }
                }
                OutlinedTextField(value = place, onValueChange = { place = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Place, contentDescription = null) },
                    label = { Text("المكان (اختياري)") }, modifier = Modifier.fillMaxWidth())
                Text("نبهني قبلها", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "من غير", 10 to "10 د", 15 to "15 د", 30 to "30 د", 60 to "ساعة", 120 to "ساعتين").forEach { (m, l) ->
                        FilterChip(selected = remind == m, onClick = { remind = m }, label = { Text(l) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات (اختياري)") },
                    minLines = 2, modifier = Modifier.fillMaxWidth())
                if (weekly && daysMask == 0) Text("اختار يوم واحد على الأقل", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = {
                val base = ScheduleItemEntity(
                    id = initial?.id ?: 0L,
                    title = title.trim().ifEmpty { groupLabel.orEmpty() },
                    groupId = groupId,
                    daysMask = if (weekly) daysMask else 0,
                    dateKey = if (weekly) null else dateKey,
                    startMinute = start,
                    durationMinutes = duration,
                    place = place.trim(),
                    notes = notes.trim(),
                    remindBefore = remind,
                    kind = kind
                )
                if (weekly && perDay && selectedDays.size > 1) {
                    // one entry per distinct hour; the first keeps the edited entry's id
                    val byTime = selectedDays.groupBy { startOf(it) }.entries.sortedBy { it.key }
                    onSave(byTime.mapIndexed { i, (minute, days) ->
                        base.copy(
                            id = if (i == 0) base.id else 0L,
                            daysMask = days.fold(0) { acc, d -> acc or (1 shl (d - 1)) },
                            startMinute = minute
                        )
                    })
                } else onSave(listOf(base))
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )

    if (showTime) {
        val cur = timeFor?.let { startOf(it) } ?: start
        val state = rememberTimePickerState(initialHour = cur / 60, initialMinute = cur % 60, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text(timeFor?.let { "الساعة كام يوم ${Reminders.dayName(it)}؟" } ?: "الساعة كام؟") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val v = state.hour * 60 + state.minute
                    val d = timeFor
                    if (d == null) start = v else dayStart[d] = v
                    showTime = false
                }) { Text("تمام") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("إلغاء") } }
        )
    }
    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (DayDate.fromKey(dateKey) ?: defaultDay).toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateKey = DayDate.fromUtcMillis(it).toKey() }
                    showDate = false
                }) { Text("تمام") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state) }
    }
}

/** Tone for reminders, and whether it keeps ringing like an alarm until opened. */
@Composable
private fun ReminderSoundDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { com.example.util.AppPrefs(context) }
    var tone by remember { mutableStateOf(prefs.reminderTone) }
    var alarm by remember { mutableStateOf(prefs.reminderAlarm) }
    val toneName = remember(tone) { Reminders.toneName(context, tone) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == android.app.Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = res.data?.getParcelableExtra<android.net.Uri>(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            tone = uri?.toString().orEmpty()
            prefs.reminderTone = tone
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("صوت التنبيه") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    picker.launch(android.content.Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_ALL)
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, "اختار نغمة التنبيه")
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        if (tone.isNotEmpty()) putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, android.net.Uri.parse(tone))
                    })
                }, modifier = Modifier.fillMaxWidth()) { Text("النغمة: $toneName") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("يرن زي المنبه")
                        Text("يفضل يرن لحد ما تفتح التنبيه، وبصوت المنبه حتى لو الموبايل صامت",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Switch(checked = alarm, onCheckedChange = { alarm = it; prefs.reminderAlarm = it })
                }
                OutlinedButton(onClick = { Reminders.showTest(context) }, modifier = Modifier.fillMaxWidth()) { Text("جرّب التنبيه دلوقتي") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تمام") } }
    )
}

package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GradeStageEntity
import com.example.data.model.MonthlyRecordEntity
import com.example.data.model.StudentEntity
import com.example.data.model.StudyGroupEntity
import com.example.ui.theme.LedgerStatusColors
import com.example.ui.viewmodel.GroupSummaryUi
import com.example.util.Formatters
import com.example.util.MonthYear
import com.example.util.WhatsApp

/** WhatsApp reminders for students who haven't paid a month (default: the month before the one shown). */
@Composable
fun LatePaymentsDialog(
    students: List<StudentEntity>,
    startMonth: MonthYear,
    teacher: String,
    loadUnpaid: suspend (MonthYear) -> List<MonthlyRecordEntity>,
    onEditStudent: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var month by remember { mutableStateOf(startMonth) }
    var rows by remember { mutableStateOf<List<Pair<StudentEntity, MonthlyRecordEntity>>?>(null) }
    var template by remember { mutableStateOf(WhatsApp.LATE_TEMPLATE) }
    var editTemplate by remember { mutableStateOf(false) }
    val sent = remember { mutableStateListOf<Long>() }
    var badPhone by remember { mutableStateOf<String?>(null) }
    val byId = remember(students) { students.associateBy { it.id } }

    LaunchedEffect(month, students) {
        rows = null
        rows = loadUnpaid(month).mapNotNull { r -> byId[r.studentId]?.let { it to r } }.sortedBy { it.first.fullName }
    }

    fun message(st: StudentEntity, r: MonthlyRecordEntity) =
        WhatsApp.fill(template, st.fullName, month.toArabicDisplay(), Formatters.formatEgp(r.expectedAmount - r.paidAmount), teacher)

    fun open(phone: String, st: StudentEntity, r: MonthlyRecordEntity) {
        if (WhatsApp.send(context, phone, message(st, r))) sent += st.id
        else badPhone = "الرقم \"$phone\" مش مظبوط. عدّل رقم ${st.fullName} من بيانات الطالب."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تنبيه المتأخرين في الدفع") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { month = month.previous() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "الشهر اللي فات") }
                    Text("شهر ${month.toArabicDisplay()}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { month = month.next() }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "الشهر اللي بعده") }
                }
                TextButton(onClick = { editTemplate = !editTemplate }) {
                    Icon(Icons.Default.Edit, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                    Text(if (editTemplate) "خلاص" else "عدّل نص الرسالة")
                }
                if (editTemplate) {
                    OutlinedTextField(template, { template = it }, minLines = 5, modifier = Modifier.fillMaxWidth())
                    Text("الكلمات دي بتتغير لوحدها: {الاسم} {الشهر} {المبلغ} {المدرس}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { template = WhatsApp.LATE_TEMPLATE }) { Text("رجّع الرسالة الأصلية") }
                }
                badPhone?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                HorizontalDivider()
                val list = rows
                when {
                    list == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    list.isEmpty() -> Text("كل الطلبة دفعوا شهر ${month.toArabicDisplay()} ✓", color = LedgerStatusColors.PaidText)
                    else -> {
                        Text("${list.size} طالب لسه مادفعوش. دوس على الزرار يفتح واتساب والرسالة جاهزة، وانت تدوس إرسال.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        list.forEach { (st, r) ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (st.id in sent) Icon(Icons.Default.CheckCircle, "اتبعت", tint = LedgerStatusColors.PaidText, modifier = Modifier.size(18.dp).padding(end = 4.dp))
                                    Text(st.fullName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(Formatters.formatEgp(r.expectedAmount - r.paidAmount), style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (st.parentPhone.isNotBlank()) Button(onClick = { open(st.parentPhone, st, r) },
                                        colors = ButtonDefaults.buttonColors(containerColor = WhatsGreen)) { Text("واتساب ولي الأمر") }
                                    if (st.studentPhone.isNotBlank()) OutlinedButton(onClick = { open(st.studentPhone, st, r) }) { Text("الطالب") }
                                    if (st.parentPhone.isBlank() && st.studentPhone.isBlank())
                                        OutlinedButton(onClick = { onEditStudent(st.id) }) { Text("مفيش رقم – ضيف رقم") }
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("قفل") } }
    )
}

private val WhatsGreen = androidx.compose.ui.graphics.Color(0xFF1FAF5A)

/** تصفير: wipes attendance / payments / exams of a group, for one month or all. */
@Composable
fun ResetGroupDialog(groupName: String, month: MonthYear, onDismiss: () -> Unit, onReset: (allMonths: Boolean, attendance: Boolean, payments: Boolean, exams: Boolean) -> Unit) {
    var all by remember { mutableStateOf(false) }
    var attendance by remember { mutableStateOf(true) }
    var payments by remember { mutableStateOf(true) }
    var exams by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("متأكد؟") },
            text = { Text("اللي هيتمسح مش هيرجع تاني. لو مش متأكد، اعمل نسخة احتياطية الأول من الإعدادات.") },
            confirmButton = {
                Button(onClick = { onReset(all, attendance, payments, exams && all) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("أيوه صفّر") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("لا") } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصفير \"$groupName\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("الطلبة نفسهم مش هيتمسحوا، بس بياناتهم:", style = MaterialTheme.typography.bodySmall)
                CheckRow("الحضور والغياب", attendance) { attendance = it }
                CheckRow("الدفع", payments) { payments = it }
                CheckRow("الامتحانات (مع كل الشهور بس)", exams && all, enabled = all) { exams = it }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                RadioRow("شهر ${month.toArabicDisplay()} بس", !all) { all = false }
                RadioRow("كل الشهور (بداية سنة جديدة)", all) { all = true }
            }
        },
        confirmButton = {
            Button(enabled = attendance || payments || (exams && all), onClick = { confirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("صفّر") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

/** نقل للسنة الجاية: rename/upgrade this group, or move its students into another group. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextYearDialog(
    group: StudyGroupEntity,
    stages: List<GradeStageEntity>,
    otherGroups: List<GroupSummaryUi>,
    students: List<StudentEntity>,
    onDismiss: () -> Unit,
    onPromote: (newName: String, newStageId: Long, wipe: Boolean) -> Unit,
    onMove: (studentIds: List<Long>, target: GroupSummaryUi) -> Unit
) {
    var moveMode by remember { mutableStateOf(false) }
    val sorted = remember(stages) { stages.sortedWith(compareBy({ it.sortOrder }, { it.id })) }
    val current = sorted.firstOrNull { it.id == group.gradeStageId }
    val nextStage = current?.let { c -> sorted.getOrNull(sorted.indexOf(c) + 1) } ?: current
    var stageId by remember { mutableStateOf(nextStage?.id ?: group.gradeStageId) }
    var name by remember {
        mutableStateOf(if (current != null && nextStage != null && group.groupName.contains(current.name))
            group.groupName.replace(current.name, nextStage.name) else group.groupName)
    }
    var wipe by remember { mutableStateOf(true) }
    var target by remember { mutableStateOf<GroupSummaryUi?>(null) }
    val chosen = remember { mutableStateListOf<Long>().apply { addAll(students.map { it.id }) } }
    var stageOpen by remember { mutableStateOf(false) }
    var groupOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("نقل للسنة الجاية") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RadioRow("المجموعة نفسها تترقّى (اسم وصف جديد)", !moveMode) { moveMode = false }
                RadioRow("انقل الطلبة لمجموعة تانية موجودة", moveMode) { moveMode = true }
                HorizontalDivider()
                if (!moveMode) {
                    ExposedDropdownMenuBox(expanded = stageOpen, onExpandedChange = { stageOpen = it }) {
                        OutlinedTextField(
                            value = sorted.firstOrNull { it.id == stageId }?.name.orEmpty(), onValueChange = {}, readOnly = true,
                            label = { Text("الصف الجديد") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(stageOpen) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = stageOpen, onDismissRequest = { stageOpen = false }) {
                            sorted.forEach { s ->
                                DropdownMenuItem(text = { Text(s.name) }, onClick = {
                                    val old = sorted.firstOrNull { it.id == stageId }
                                    if (old != null && name.contains(old.name)) name = name.replace(old.name, s.name)
                                    stageId = s.id; stageOpen = false
                                })
                            }
                        }
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("اسم المجموعة الجديد") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    CheckRow("امسح حضور ودفع وامتحانات السنة اللي فاتت", wipe) { wipe = it }
                    Text("الطلبة هيفضلوا زي ما هم في المجموعة.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    if (otherGroups.isEmpty()) {
                        Text("مفيش مجموعة تانية. اعمل مجموعة الصف الجديد الأول من الشاشة الرئيسية.", color = MaterialTheme.colorScheme.error)
                    } else {
                        ExposedDropdownMenuBox(expanded = groupOpen, onExpandedChange = { groupOpen = it }) {
                            OutlinedTextField(
                                value = target?.let { "${it.group.groupName} • ${it.stageName}" } ?: "", onValueChange = {}, readOnly = true,
                                label = { Text("المجموعة اللي هيروحوها") }, placeholder = { Text("اختار") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(groupOpen) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(expanded = groupOpen, onDismissRequest = { groupOpen = false }) {
                                otherGroups.forEach { g ->
                                    DropdownMenuItem(text = { Text("${g.group.groupName} • ${g.stageName} • ${g.centerName}") },
                                        onClick = { target = g; groupOpen = false })
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("الطلبة (${chosen.size} من ${students.size})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { if (chosen.size == students.size) chosen.clear() else { chosen.clear(); chosen.addAll(students.map { it.id }) } }) {
                            Text(if (chosen.size == students.size) "شيل الكل" else "اختار الكل")
                        }
                    }
                    Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                        students.forEach { st ->
                            CheckRow(st.fullName, st.id in chosen) { if (it) chosen += st.id else chosen -= st.id }
                        }
                    }
                    Text("حضورهم ودفعهم القديم بيتنقل معاهم، ومصاريف الشهر ده بتتحسب على المجموعة الجديدة لو لسه ماتدفعتش.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (!moveMode) Button(enabled = name.isNotBlank(), onClick = { onPromote(name.trim(), stageId, wipe) }) { Text("رقّي المجموعة") }
            else Button(enabled = target != null && chosen.isNotEmpty(), onClick = { target?.let { onMove(chosen.toList(), it) } }) { Text("انقل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
internal fun CheckRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

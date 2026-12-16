package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamEntity
import com.example.data.model.ExamResultEntity
import com.example.data.model.StudentEntity
import com.example.ui.theme.LedgerStatusColors
import com.example.util.Formatters
import com.example.util.WhatsApp
import java.util.Locale

private fun num(d: Double) = if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.US, "%.1f", d)

/** الامتحانات: exams of one group (no dates needed), who was absent, and marks if wanted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsScreen(
    groupName: String,
    students: List<StudentEntity>,
    exams: List<ExamEntity>,
    results: List<ExamResultEntity>,
    teacher: String,
    onBack: () -> Unit,
    onSaveExam: (ExamEntity, (Long) -> Unit) -> Unit,
    onDeleteExam: (ExamEntity) -> Unit,
    onSetResult: (examId: Long, studentId: Long, state: String?, score: Double?) -> Unit,
    groupId: Long
) {
    var openExamId by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<ExamEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ExamEntity?>(null) }
    var tab by remember { mutableStateOf(0) }
    val open = exams.firstOrNull { it.id == openExamId }
    BackHandler(enabled = open != null) { openExamId = null }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { if (open != null) openExamId = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع")
                    }
                },
                title = {
                    Column {
                        Text(open?.title ?: "الامتحانات", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(groupName + (open?.takeIf { it.fullMark > 0 }?.let { " • من ${num(it.fullMark)}" } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    if (open != null) {
                        IconButton(onClick = { editing = open }) { Icon(Icons.Default.Edit, "تعديل الامتحان") }
                        IconButton(onClick = { deleting = open }) { Icon(Icons.Default.Delete, "حذف الامتحان", tint = MaterialTheme.colorScheme.error) }
                    }
                }
            )
        },
        floatingActionButton = {
            if (open == null && tab == 0) ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Default.Add, null) }, text = { Text("امتحان جديد") }
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            if (open != null) {
                ExamSheet(open, students, results.filter { it.examId == open.id }, teacher, onSetResult)
            } else {
                Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                    TabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("الامتحانات (${exams.size})") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("ملخص الطلبة") })
                    }
                    if (tab == 0) ExamList(exams, results, students, onOpen = { openExamId = it.id })
                    else StudentSummary(exams, results, students)
                }
            }
        }
    }

    if (adding || editing != null) {
        ExamDialog(
            initial = editing,
            suggestion = "الامتحان ${ordinal(exams.size + 1)}",
            onDismiss = { adding = false; editing = null },
            onSave = { title, full ->
                val base = editing
                val exam = base?.copy(title = title, fullMark = full) ?: ExamEntity(groupId = groupId, title = title, fullMark = full, dateMillis = System.currentTimeMillis())
                onSaveExam(exam) { id -> if (base == null) openExamId = id }
                adding = false; editing = null
            }
        )
    }
    deleting?.let { ex ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف \"${ex.title}\"؟") },
            text = { Text("هيتمسح الامتحان ودرجاته والغياب بتاعه.") },
            confirmButton = { TextButton(onClick = { onDeleteExam(ex); deleting = null; openExamId = null }) { Text("احذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("إلغاء") } }
        )
    }
}

private fun ordinal(n: Int) = listOf("الأول", "التاني", "التالت", "الرابع", "الخامس", "السادس", "السابع", "التامن", "التاسع", "العاشر")
    .getOrNull(n - 1) ?: "رقم $n"

@Composable
private fun ExamList(exams: List<ExamEntity>, results: List<ExamResultEntity>, students: List<StudentEntity>, onOpen: (ExamEntity) -> Unit) {
    if (exams.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Quiz, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text("مفيش امتحانات لسه", style = MaterialTheme.typography.titleMedium)
            Text("دوس \"امتحان جديد\" وسمّيه زي ما تحب: الامتحان الأول، امتحان الوحدة الأولى…",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val ids = students.map { it.id }.toSet()
    LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(exams, key = { it.id }) { ex ->
            val rs = results.filter { it.examId == ex.id && it.studentId in ids }
            val present = rs.count { it.state == "PRESENT" }
            val absent = rs.count { it.state == "ABSENT" }
            val scores = rs.mapNotNull { it.score }
            Card(Modifier.fillMaxWidth().clickable { onOpen(ex) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ex.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (ex.dateMillis > 0) Text(Formatters.formatShortDate(ex.dateMillis), style = MaterialTheme.typography.bodySmall)
                    }
                    Text("حضر $present • غاب $absent • لسه ${students.size - present - absent}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (absent > 0) LedgerStatusColors.AbsentFill else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ex.fullMark > 0 && scores.isNotEmpty())
                        Text("المتوسط ${num(scores.average())} من ${num(ex.fullMark)} • أعلى درجة ${num(scores.max())}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun StudentSummary(exams: List<ExamEntity>, results: List<ExamResultEntity>, students: List<StudentEntity>) {
    LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text("كل طالب حضر كام امتحان وغاب كام، والامتحانات اللي غاب فيها.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        itemsIndexed(students, key = { _, s -> s.id }) { i, st ->
            val mine = results.filter { it.studentId == st.id }
            val missed = exams.filter { e -> mine.any { it.examId == e.id && it.state == "ABSENT" } }
            val sat = mine.count { it.state == "PRESENT" }
            val marked = exams.filter { it.fullMark > 0 }.mapNotNull { e -> mine.firstOrNull { it.examId == e.id }?.score?.let { it / e.fullMark } }
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (missed.isNotEmpty()) LedgerStatusColors.AbsentFill.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row {
                        Text("${i + 1}. ${st.fullName}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("حضر $sat • غاب ${missed.size}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (marked.isNotEmpty()) Text("متوسط درجاته ${num(marked.average() * 100)}%", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (missed.isNotEmpty()) Text("غاب في: " + missed.joinToString("، ") { it.title }, style = MaterialTheme.typography.bodySmall,
                        color = LedgerStatusColors.AbsentFill)
                }
            }
        }
    }
}

@Composable
private fun ExamSheet(
    exam: ExamEntity, students: List<StudentEntity>, results: List<ExamResultEntity>, teacher: String,
    onSetResult: (Long, Long, String?, Double?) -> Unit
) {
    val context = LocalContext.current
    val byStudent = results.associateBy { it.studentId }
    val hasMarks = exam.fullMark > 0
    var scoreFor by remember { mutableStateOf<StudentEntity?>(null) }
    var filter by remember { mutableStateOf(0) }
    val shown = when (filter) {
        1 -> students.filter { byStudent[it.id]?.state == "ABSENT" }
        2 -> students.filter { byStudent[it.id] == null }
        else -> students
    }
    LazyColumn(Modifier.widthIn(max = 680.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            val present = students.count { byStudent[it.id]?.state == "PRESENT" }
            val absent = students.count { byStudent[it.id]?.state == "ABSENT" }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("حضر $present • غاب $absent • لسه ${students.size - present - absent}", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(filter == 0, { filter = 0 }, { Text("الكل") })
                    FilterChip(filter == 1, { filter = 1 }, { Text("الغايبين") })
                    FilterChip(filter == 2, { filter = 2 }, { Text("لسه") })
                }
                TextButton(onClick = {
                    students.filter { byStudent[it.id] == null }.forEach { onSetResult(exam.id, it.id, "PRESENT", null) }
                }) { Icon(Icons.Default.DoneAll, null); Spacer(Modifier.width(6.dp)); Text("الباقيين كلهم حضروا") }
            }
        }
        items(shown, key = { it.id }) { st ->
            val r = byStudent[st.id]
            var menu by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, when (r?.state) {
                    "PRESENT" -> LedgerStatusColors.PaidBorder
                    "ABSENT" -> LedgerStatusColors.AbsentFill.copy(alpha = 0.6f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                })) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(st.fullName, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (hasMarks && r?.score != null) Text("${num(r.score)} / ${num(exam.fullMark)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "خيارات") }
                            DropdownMenu(menu, { menu = false }) {
                                val phone = st.parentPhone.ifBlank { st.studentPhone }
                                if (phone.isNotBlank() && r != null) DropdownMenuItem(
                                    text = { Text("ابعت النتيجة لولي الأمر") }, leadingIcon = { Icon(Icons.Default.Send, null) },
                                    onClick = {
                                        menu = false
                                        val line = when {
                                            r.state == "ABSENT" -> "للأسف الطالب/ة ${st.fullName} غاب عن ${exam.title}."
                                            hasMarks && r.score != null -> "درجة الطالب/ة ${st.fullName} في ${exam.title}: ${num(r.score)} من ${num(exam.fullMark)}."
                                            else -> "الطالب/ة ${st.fullName} حضر ${exam.title}."
                                        }
                                        WhatsApp.send(context, phone, "السلام عليكم ورحمة الله 🌷\n$line\n$teacher")
                                    })
                                if (r != null) DropdownMenuItem(text = { Text("امسح العلامة") }, onClick = { menu = false; onSetResult(exam.id, st.id, null, null) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StateButton("حضر", Icons.Default.Check, r?.state == "PRESENT", LedgerStatusColors.PaidText, Modifier.weight(1f)) {
                            if (hasMarks) scoreFor = st else onSetResult(exam.id, st.id, "PRESENT", r?.score)
                        }
                        StateButton("غاب", Icons.Default.Close, r?.state == "ABSENT", LedgerStatusColors.AbsentFill, Modifier.weight(1f)) {
                            onSetResult(exam.id, st.id, "ABSENT", null)
                        }
                    }
                }
            }
        }
    }
    scoreFor?.let { st ->
        ScoreDialog(st.fullName, exam.fullMark, byStudent[st.id]?.score, onDismiss = { scoreFor = null }) { score ->
            onSetResult(exam.id, st.id, "PRESENT", score); scoreFor = null
        }
    }
}

@Composable
private fun StateButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium,
        color = if (selected) tint else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant) {
        Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(label, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ScoreDialog(name: String, full: Double, initial: Double?, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var text by remember { mutableStateOf(initial?.let { num(it) } ?: "") }
    val value = text.replace('٫', '.').replace(',', '.').map { c -> "٠١٢٣٤٥٦٧٨٩".indexOf(c).let { if (it >= 0) ('0' + it) else c } }
        .joinToString("").toDoubleOrNull()
    val bad = text.isNotBlank() && (value == null || value < 0 || value > full)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            OutlinedTextField(text, { text = it }, label = { Text("الدرجة من ${num(full)}") }, singleLine = true, isError = bad,
                supportingText = { Text(if (bad) "الدرجة لازم تكون من 0 لـ ${num(full)}" else "سيبها فاضية لو لسه ماصححتش") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { Button(enabled = !bad, onClick = { onSave(value) }) { Text("حضر") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ExamDialog(initial: ExamEntity?, suggestion: String, onDismiss: () -> Unit, onSave: (String, Double) -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: suggestion) }
    var withMarks by remember { mutableStateOf((initial?.fullMark ?: 0.0) > 0) }
    var full by remember { mutableStateOf(initial?.fullMark?.takeIf { it > 0 }?.let { num(it) } ?: "20") }
    val fullValue = full.toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "امتحان جديد" else "تعديل الامتحان") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("اسم الامتحان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("امتحان الوحدة الأولى", "امتحان الشهر", "مراجعة").forEach { s ->
                        FilterChip(title == s, { title = s }, { Text(s, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                CheckRow("فيه درجات", withMarks) { withMarks = it }
                if (withMarks) OutlinedTextField(full, { full = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("الدرجة النهائية") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = title.isNotBlank() && (!withMarks || (fullValue != null && fullValue > 0)),
                onClick = { onSave(title.trim(), if (withMarks) fullValue ?: 0.0 else 0.0) }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

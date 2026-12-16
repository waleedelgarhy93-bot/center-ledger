package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BankQuestionEntity
import com.example.data.model.CustomFormulaEntity
import com.example.math.ExamBuilder
import com.example.math.ExamSpec
import com.example.math.Formula
import com.example.math.FormulaLibrary
import com.example.math.Grade
import com.example.math.QuestionGenerators
import com.example.util.ArabicSearch
import kotlin.random.Random

/** Built-in formulas of a unit with the teacher's corrections applied, plus his own additions. */
fun mergedFormulas(grade: Grade, unitId: String, customs: List<CustomFormulaEntity>): List<Pair<Formula, CustomFormulaEntity?>> {
    val unit = grade.units.firstOrNull { it.id == unitId } ?: return emptyList()
    val mine = customs.filter { it.gradeId == grade.id && it.unitId == unitId }
    val byKey = mine.filter { it.replacesKey.isNotEmpty() }.associateBy { it.replacesKey }
    val builtIn = unit.formulas.mapNotNull { f ->
        val c = byKey[f.key]
        when {
            c == null -> f to null
            c.hidden -> null
            else -> Formula(f.key, c.title, c.body, c.note) to c
        }
    }
    val added = mine.filter { it.replacesKey.isEmpty() && !it.hidden }.map { Formula("custom.${it.id}", it.title, it.body, it.note) to it }
    return builtIn + added
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    customFormulas: List<CustomFormulaEntity>,
    bankQuestions: List<BankQuestionEntity>,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onSaveFormula: (CustomFormulaEntity) -> Unit,
    onDeleteFormula: (CustomFormulaEntity) -> Unit,
    onSaveQuestion: (BankQuestionEntity) -> Unit,
    onDeleteQuestion: (BankQuestionEntity) -> Unit,
    onExportFormulas: (Uri, String, String?) -> Unit,
    onExportExam: (Uri, ExamSpec) -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var gradeId by rememberSaveable { mutableStateOf("g9") }
    var term by rememberSaveable { mutableIntStateOf(0) } // 0 = الكل
    val fullGrade = FormulaLibrary.grade(gradeId) ?: FormulaLibrary.grades.first()
    val country = fullGrade.country
    val hasTerms = fullGrade.units.any { it.term == 2 }
    val grade = remember(fullGrade, term) {
        if (term == 0 || !hasTerms) fullGrade
        else fullGrade.copy(units = fullGrade.units.filter { it.term == term || it.term == 0 }).let { if (it.units.isEmpty()) fullGrade else it }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } },
                title = { Text("مكتبة الرياضيات") }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("القوانين") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("بنك الأسئلة") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("عمل امتحان") })
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                item {
                    FilterChip(selected = country == "eg", onClick = { if (country != "eg") gradeId = "g9" }, label = { Text("منهج مصر") })
                }
                item {
                    FilterChip(selected = country == "qa", onClick = { if (country != "qa") gradeId = "q9" }, label = { Text("منهج قطر") })
                }
                item { Spacer(Modifier.width(8.dp)) }
                items(FormulaLibrary.grades.filter { it.country == country }, key = { it.id }) { g ->
                    FilterChip(selected = g.id == grade.id, onClick = { gradeId = g.id }, label = { Text(g.short) })
                }
            }
            if (hasTerms) {
                Row(
                    Modifier.padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "السنة كلها", 1 to "الترم الأول", 2 to "الترم التاني").forEach { (k, l) ->
                        FilterChip(selected = term == k, onClick = { term = k }, label = { Text(l) })
                    }
                }
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                    when (tab) {
                        0 -> FormulasTab(grade, customFormulas, onSaveFormula, onDeleteFormula, onExportFormulas)
                        1 -> BankTab(grade, bankQuestions, onSaveQuestion, onDeleteQuestion)
                        else -> ExamTab(grade, bankQuestions, onExportExam)
                    }
                }
            }
        }
    }
}

// ============================================================ Formulas

@Composable
private fun FormulasTab(
    grade: Grade,
    customs: List<CustomFormulaEntity>,
    onSave: (CustomFormulaEntity) -> Unit,
    onDelete: (CustomFormulaEntity) -> Unit,
    onExport: (Uri, String, String?) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Triple<String, Formula?, CustomFormulaEntity?>?>(null) } // unitId, formula, custom
    var exportUnit by remember { mutableStateOf<String?>(null) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri?.let { onExport(it, grade.id, exportUnit) }
    }

    val context = LocalContext.current
    val units = remember(grade, customs, query) {
        grade.units.mapNotNull { unit ->
            val list = mergedFormulas(grade, unit.id, customs).filter { (f, _) ->
                query.isBlank() || ArabicSearch.matches("${f.title} ${f.note} ${unit.name}", query) || f.body.contains(query.trim())
            }
            if (list.isEmpty() && query.isNotBlank()) null
            else com.example.ui.components.MathUnitView(unit.id, unit.name, list.map { (f, c) -> f to (c != null) })
        }
    }
    fun printUnits(only: String?) {
        val chosen = units.filter { only == null || it.id == only }
        val title = if (only == null) "قوانين ${grade.name}" else "${grade.short} – ${chosen.firstOrNull()?.name.orEmpty()}"
        com.example.ui.components.MathPrinter.print(context, title, title, com.example.util.AppPrefs(context).teacherName, chosen)
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("دوّر على قانون…") },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            OutlinedButton(onClick = { printUnits(null) }) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp)); Text("الصف كله")
            }
        }
        val lookup = remember(grade, customs) {
            grade.units.associate { u -> u.id to mergedFormulas(grade, u.id, customs).associateBy { it.first.key } }
        }
        com.example.ui.components.MathFormulasView(
            units = units,
            footer = "القوانين دي متكتبة على ترتيب مذكراتك. لو فيه قانون محتاج تعديل دوس عليه وعدّله، ولو ناقص حاجة دوس + جنب الوحدة. " +
                "وعلشان تطلع PDF دوس ⎙ واختار \"حفظ بتنسيق PDF\".",
            emptyText = "مفيش قانون بالكلمة دي",
            onEdit = { unitId, key -> lookup[unitId]?.get(key)?.let { (f, c) -> editing = Triple(unitId, f, c) } },
            onAdd = { unitId -> editing = Triple(unitId, null, null) },
            onPdf = { unitId -> printUnits(unitId) },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
    }

    editing?.let { (unitId, f, c) ->
        FormulaEditor(
            initial = f, isMine = c != null,
            onDismiss = { editing = null },
            onSave = { title, body, note ->
                onSave(
                    CustomFormulaEntity(
                        id = c?.id ?: 0L, gradeId = grade.id, unitId = unitId, title = title, body = body, note = note,
                        replacesKey = when {
                            c != null -> c.replacesKey
                            f != null && !f.key.startsWith("custom.") -> f.key
                            else -> ""
                        }
                    )
                )
                editing = null
            },
            onDelete = if (f == null) null else {
                {
                    when {
                        c != null && c.replacesKey.isEmpty() -> onDelete(c)                      // my own formula: delete
                        c != null -> onSave(c.copy(hidden = true))                                 // edited built-in: hide
                        else -> onSave(CustomFormulaEntity(gradeId = grade.id, unitId = unitId, title = f.title, body = f.body,
                            replacesKey = f.key, hidden = true))                                   // built-in: hide
                    }
                    editing = null
                }
            },
            onRestore = if (c != null && c.replacesKey.isNotEmpty()) { { onDelete(c); editing = null } } else null
        )
    }
}

@Composable
private fun FormulaCard(n: Int, f: Formula, edited: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$n. ${f.title}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (edited) Text("معدّل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(f.body, fontSize = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(10.dp).fillMaxWidth())
                }
            }
            if (f.note.isNotBlank()) Text(f.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FormulaEditor(
    initial: Formula?,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onDelete: (() -> Unit)?,
    onRestore: (() -> Unit)?
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "قانون جديد" else "تعديل القانون") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") }, modifier = Modifier.fillMaxWidth())
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("القانون") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                Text("رموز تنسخها: ² ³ √ ∛ π θ ≤ ≥ ≠ ± × ÷ ∞ Σ ∫ ⇒ ⇔ ∈ ∪ ∩ ∅ ‖ ′ ₁ ₂ ⁿ",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("وتقدر تكتب بلاتكس كمان، مثلاً: \\frac{a}{b}  أو  \\sqrt{x}  أو  x^{2}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (body.isNotBlank()) {
                    Text("شكله هيبقى كده:", style = MaterialTheme.typography.labelMedium)
                    com.example.ui.components.MathFormulasView(
                        units = listOf(com.example.ui.components.MathUnitView("", "", listOf(Formula("preview", title.ifBlank { "…" }, body, note) to false))),
                        footer = "", emptyText = "", onEdit = { _, _ -> }, onAdd = {}, onPdf = {}, bare = true,
                        modifier = Modifier.fillMaxWidth().height(150.dp)
                    )
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظة (اختياري)") }, modifier = Modifier.fillMaxWidth())
                if (onRestore != null) TextButton(onClick = onRestore) { Text("رجّع القانون الأصلي") }
                if (onDelete != null) TextButton(onClick = onDelete) {
                    Text(if (isMine && onRestore == null) "حذف القانون" else "إخفاء القانون ده", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { Button(enabled = title.isNotBlank() && body.isNotBlank(), onClick = { onSave(title.trim(), body.trim(), note.trim()) }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

// ============================================================ Question bank

private val TYPE_LABELS = linkedMapOf("MCQ" to "اختيار من متعدد", "COMPLETE" to "أكمل", "ESSAY" to "مقالي / مسألة")
private val DIFF_LABELS = listOf("سهل", "متوسط", "صعب")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BankTab(
    grade: Grade,
    bank: List<BankQuestionEntity>,
    onSave: (BankQuestionEntity) -> Unit,
    onDelete: (BankQuestionEntity) -> Unit
) {
    var unitId by remember(grade.id, grade.units) { mutableStateOf(grade.units.first().id) }
    var seed by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var editing by remember { mutableStateOf<BankQuestionEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val samples = remember(grade.id, unitId, seed) { QuestionGenerators.samples(grade.id, unitId, Random(seed)) }
    val mine = bank.filter { it.gradeId == grade.id && it.unitId == unitId }

    LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                grade.units.forEach { u -> FilterChip(selected = u.id == unitId, onClick = { unitId = u.id }, label = { Text(u.name) }) }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("أسئلة المولّد (${samples.size} نوع)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("الأرقام بتتغير كل مرة، والإجابة بتتحسب بالقانون فمش بتغلط", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { seed = System.nanoTime() }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("أرقام تانية")
                }
            }
        }
        items(samples) { q ->
            QuestionCard(q.text, q.choices, q.answer, q.solution, DIFF_LABELS.getOrElse(q.difficulty - 1) { "" })
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text("أسئلتي (${mine.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Button(onClick = { editing = null; showEditor = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("إضافة سؤال")
                }
            }
        }
        if (mine.isEmpty()) {
            item { Text("ضيف أسئلتك الخاصة هنا، وهتدخل في الامتحانات مع أسئلة المولّد.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(mine, key = { it.id }) { q ->
            Box {
                QuestionCard(q.text, q.choices.lines().filter { it.isNotBlank() }.let { if (q.type == "MCQ") (it + q.answer).distinct() else emptyList() },
                    q.answer, "", "${TYPE_LABELS[q.type]} • ${DIFF_LABELS.getOrElse(q.difficulty - 1) { "" }}")
                Row(Modifier.align(Alignment.TopStart)) {
                    IconButton(onClick = { editing = q; showEditor = true }) { Icon(Icons.Default.Edit, contentDescription = "تعديل") }
                    IconButton(onClick = { onDelete(q) }) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    if (showEditor) {
        QuestionEditor(editing, grade.id, unitId, onDismiss = { showEditor = false }, onSave = { onSave(it); showEditor = false })
    }
}

@Composable
private fun QuestionCard(text: String, choices: List<String>, answer: String, solution: String, tag: String) {
    Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (tag.isNotBlank()) Text(tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            Text(text, fontWeight = FontWeight.Medium)
            choices.forEachIndexed { k, c ->
                val right = c == answer
                Text("(${ExamBuilder.CHOICE_LETTERS.getOrElse(k) { "" }}) $c" + if (right) "  ✓" else "",
                    color = if (right) Color(0xFF146C38) else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (right) FontWeight.Bold else FontWeight.Normal)
            }
            if (choices.isEmpty()) Text("الإجابة: $answer", color = Color(0xFF146C38), fontWeight = FontWeight.Bold)
            if (solution.isNotBlank()) Text("الحل: $solution", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionEditor(initial: BankQuestionEntity?, gradeId: String, unitId: String, onDismiss: () -> Unit, onSave: (BankQuestionEntity) -> Unit) {
    var type by remember { mutableStateOf(initial?.type ?: "MCQ") }
    var text by remember { mutableStateOf(initial?.text ?: "") }
    var answer by remember { mutableStateOf(initial?.answer ?: "") }
    val wrongInit = initial?.choices?.lines()?.filter { it.isNotBlank() && it != initial.answer }.orEmpty()
    var w1 by remember { mutableStateOf(wrongInit.getOrElse(0) { "" }) }
    var w2 by remember { mutableStateOf(wrongInit.getOrElse(1) { "" }) }
    var w3 by remember { mutableStateOf(wrongInit.getOrElse(2) { "" }) }
    var diff by remember { mutableIntStateOf(initial?.difficulty ?: 2) }
    val ok = text.isNotBlank() && answer.isNotBlank() && (type != "MCQ" || listOf(w1, w2, w3).count { it.isNotBlank() } >= 1)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "سؤال جديد" else "تعديل السؤال") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TYPE_LABELS.forEach { (k, l) -> FilterChip(selected = type == k, onClick = { type = k }, label = { Text(l) }) }
                }
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("نص السؤال") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = answer, onValueChange = { answer = it }, label = { Text("الإجابة الصحيحة") }, modifier = Modifier.fillMaxWidth())
                if (type == "MCQ") {
                    OutlinedTextField(value = w1, onValueChange = { w1 = it }, label = { Text("اختيار غلط 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = w2, onValueChange = { w2 = it }, label = { Text("اختيار غلط 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = w3, onValueChange = { w3 = it }, label = { Text("اختيار غلط 3") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DIFF_LABELS.forEachIndexed { i, l -> FilterChip(selected = diff == i + 1, onClick = { diff = i + 1 }, label = { Text(l) }) }
                }
            }
        },
        confirmButton = {
            Button(enabled = ok, onClick = {
                onSave(
                    BankQuestionEntity(
                        id = initial?.id ?: 0L, gradeId = initial?.gradeId ?: gradeId, unitId = initial?.unitId ?: unitId, type = type,
                        text = text.trim(), answer = answer.trim(),
                        choices = if (type == "MCQ") listOf(w1, w2, w3).map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n") else "",
                        difficulty = diff
                    )
                )
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

// ============================================================ Exam builder

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamTab(grade: Grade, bank: List<BankQuestionEntity>, onExport: (Uri, ExamSpec) -> Unit) {
    var units by remember(grade.id, grade.units) { mutableStateOf(grade.units.map { it.id }.toSet()) }
    var mcq by remember { mutableIntStateOf(10) }
    var written by remember { mutableIntStateOf(4) }
    var versions by remember { mutableIntStateOf(1) }
    var maxDiff by remember { mutableIntStateOf(3) }
    var duration by remember { mutableIntStateOf(60) }
    var useMine by remember { mutableStateOf(true) }
    var title by remember(grade.id, grade.units) { mutableStateOf("امتحان رياضيات - ${grade.short}") }
    var seed by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val spec = ExamSpec(grade.id, grade.units.map { it.id }.filter { it in units }, mcq, written, versions, title.trim().ifEmpty { "امتحان" },
        duration, maxDiff, useMine, seed)
    val preview = remember(spec, bank) { if (spec.unitIds.isEmpty()) emptyList() else ExamBuilder.build(spec, bank) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { onExport(it, spec) } }

    LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الامتحان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item {
            Text("الوحدات", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                grade.units.forEach { u ->
                    FilterChip(selected = u.id in units, onClick = { units = if (u.id in units) units - u.id else units + u.id }, label = { Text(u.name) })
                }
            }
        }
        item { Stepper("أسئلة اختيار من متعدد", mcq, 0, 40) { mcq = it } }
        item { Stepper("أسئلة مقالية / مسائل", written, 0, 20) { written = it } }
        item { Stepper("عدد النماذج (أ، ب، …)", versions, 1, 4) { versions = it } }
        item {
            Text("أقصى صعوبة", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DIFF_LABELS.forEachIndexed { i, l -> FilterChip(selected = maxDiff == i + 1, onClick = { maxDiff = i + 1 }, label = { Text(l) }) }
            }
        }
        item {
            Text("الزمن", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(20, 30, 45, 60, 90, 120).forEach { d -> FilterChip(selected = duration == d, onClick = { duration = d }, label = { Text("$d د") }) }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { useMine = !useMine }) {
                Text("استخدم أسئلتي من البنك كمان", modifier = Modifier.weight(1f))
                Switch(checked = useMine, onCheckedChange = { useMine = it })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { seed = System.nanoTime() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("أسئلة تانية")
                }
                Button(enabled = preview.isNotEmpty(), onClick = { pdf.launch("${spec.title}.pdf") }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("حفظ PDF")
                }
            }
            Text("الملف فيه الامتحان، وبعده نموذج الإجابة في صفحة لوحده.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val v = preview.firstOrNull()
        if (v != null) {
            item { Text("معاينة${if (v.label.isNotEmpty()) " (${v.label})" else ""}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            itemsIndexed(v.mcq) { i, q -> QuestionCard("${i + 1}) ${q.text}", q.choices, q.answer, q.solution, "") }
            itemsIndexed(v.written) { i, q -> QuestionCard("مسألة ${i + 1}) ${q.text}", emptyList(), q.answer, q.solution, "") }
            if (v.mcq.size < mcq || v.written.size < written) {
                item { Text("الوحدات المختارة مطلّعتش العدد المطلوب كله من غير تكرار. زوّد وحدات أو ضيف أسئلة في البنك.", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }) { Text("−") }
        Text("$value", fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
        OutlinedButton(onClick = { onChange((value + 1).coerceAtMost(max)) }) { Text("+") }
    }
}

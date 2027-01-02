package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.LedgerStatusColors
import com.example.ui.viewmodel.PaymentRowUi
import com.example.ui.viewmodel.PaymentStatusFilter
import com.example.ui.viewmodel.PaymentsUiState
import com.example.util.Formatters
import com.example.data.model.ExpenseEntity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.ui.text.input.KeyboardType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsScreen(
    state: PaymentsUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetCurrentMonth: () -> Unit,
    onSelectCenter: (Long?) -> Unit,
    onSelectGroup: (Long?) -> Unit,
    onSelectStatus: (PaymentStatusFilter) -> Unit,
    onSetPaid: (Long, Boolean, String) -> Unit,
    onExport: (Uri, Boolean) -> Unit,
    onSearch: (String) -> Unit,
    onAddExpense: (String, Double, Long?) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    initialTab: Int = 0,
    teacher: String = "",
    onOpenMonth: (com.example.util.MonthYear) -> Unit = {},
    onMessage: (String) -> Unit = {},
    /** The student's months window. */
    monthsDialog: @Composable (com.example.data.model.StudentEntity, () -> Unit) -> Unit = { _, _ -> },
    /** Past months not recorded on some students. */
    missingDialog: @Composable (() -> Unit) -> Unit = {}
) {
    var showMissing by remember { mutableStateOf(false) }
    var monthsOf by remember { mutableStateOf<com.example.data.model.StudentEntity?>(null) }
    var undoRow by remember { mutableStateOf<PaymentRowUi?>(null) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialTab) }
    var showAddExpense by remember { mutableStateOf(false) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    val name = "المدفوعات - ${state.selectedMonth.toArabicDisplay()}"
    val excelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri -> uri?.let { onExport(it, false) } }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri?.let { onExport(it, true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = { Text("الحسابات والمدفوعات", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = { excelLauncher.launch("$name.xlsx") }) {
                        Icon(Icons.Default.TableChart, contentDescription = "تصدير Excel", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { pdfLauncher.launch("$name.pdf") }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "تصدير PDF", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    MonthSelectorBar(
                        selectedMonth = state.selectedMonth,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onResetCurrent = onResetCurrentMonth
                    )
                }
                item { PaymentsSummary(state) }
                item { MonthsStatsCard(state.history, onOpenMonth) }
                item {
                    TabRow(selectedTabIndex = when (tab) { 0 -> 0; 2 -> 1; else -> 2 }) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("الداخل") })
                        Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("متأخرات (${state.debtors.size})") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("المصروفات") })
                    }
                }

                item { SectionLabel("السنتر") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Chip("كل السناتر", state.selectedCenterId == null) { onSelectCenter(null) } }
                        items(state.centers, key = { it.id }) { c ->
                            Chip(c.name, state.selectedCenterId == c.id) { onSelectCenter(c.id) }
                        }
                    }
                }
                if (tab == 1) {
                    item {
                        Button(onClick = { showAddExpense = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("إضافة مصروف")
                        }
                    }
                    if (state.expenses.isEmpty()) {
                        item {
                            Text("مافيش مصروفات متسجلة في الشهر ده", color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(24.dp))
                        }
                    } else {
                        items(state.expenses, key = { it.id }) { e ->
                            ExpenseCard(e, state.centers.firstOrNull { it.id == e.centerId }?.name ?: "عام") { deletingExpense = e }
                        }
                    }
                } else {
                item { SectionLabel("المجموعة") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Chip("كل المجموعات", state.selectedGroupId == null) { onSelectGroup(null) } }
                        items(state.groups, key = { it.id }) { g ->
                            Chip(g.groupName, state.selectedGroupId == g.id) { onSelectGroup(g.id) }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onSearch,
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("بحث بالاسم أو الرقم") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (tab == 2) {
                    item {
                        androidx.compose.material3.OutlinedButton(onClick = { showMissing = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("فيه شهر قديم مش ظاهر على طالب؟ راجع الشهور الناقصة")
                        }
                    }
                    if (state.debtors.isEmpty()) {
                        item {
                            Text("مافيش حد عليه فلوس من شهور قبل ${state.selectedMonth.toArabicDisplay()} ✓", color = LedgerStatusColors.PaidText,
                                modifier = Modifier.fillMaxWidth().padding(24.dp))
                        }
                    } else {
                        item {
                            Text("${state.debtors.size} طالب عليهم ${Formatters.formatEgp(state.debtors.sumOf { it.total })} من شهور قبل ${state.selectedMonth.toArabicDisplay()}",
                                color = LedgerStatusColors.UnpaidText, fontWeight = FontWeight.Bold)
                        }
                        itemsIndexed(state.debtors, key = { _, d -> "debt_${d.student.id}" }) { i, d ->
                            DebtorCard(i + 1, d, state.selectedMonth, teacher, onOpen = { monthsOf = d.student }, onBadPhone = onMessage)
                        }
                    }
                } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Chip("الكل (${state.paidCount + state.unpaidCount})", state.status == PaymentStatusFilter.ALL) {
                                onSelectStatus(PaymentStatusFilter.ALL)
                            }
                        }
                        item {
                            Chip("دفعوا (${state.paidCount})", state.status == PaymentStatusFilter.PAID, LedgerStatusColors.PaidText) {
                                onSelectStatus(PaymentStatusFilter.PAID)
                            }
                        }
                        item {
                            Chip("لسه ما دفعوش (${state.unpaidCount})", state.status == PaymentStatusFilter.UNPAID, LedgerStatusColors.UnpaidText) {
                                onSelectStatus(PaymentStatusFilter.UNPAID)
                            }
                        }
                    }
                }

                if (state.rows.isEmpty()) {
                    item {
                        Text(
                            "مافيش طلاب هنا",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(24.dp)
                        )
                    }
                } else {
                    itemsIndexed(state.rows, key = { _, r -> r.student.id }) { i, r ->
                        PaymentRowCard(i + 1, r, state.selectedMonth, onMonths = { monthsOf = r.student }) {
                            when {
                                r.isPaid -> undoRow = r
                                // he owes older months: choose which month this money is for
                                r.debts.isNotEmpty() -> monthsOf = r.student
                                else -> onSetPaid(r.student.id, true, r.student.fullName)
                            }
                        }
                    }
                }
                }
                }
            }
        }
    }

    monthsOf?.let { st -> monthsDialog(st) { monthsOf = null } }
    if (showMissing) missingDialog { showMissing = false }

    if (showAddExpense) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var centerId by remember { mutableStateOf(state.selectedCenterId) }
        AlertDialog(
            onDismissRequest = { showAddExpense = false },
            title = { Text("مصروف جديد • ${state.selectedMonth.toArabicDisplay()}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true,
                        label = { Text("البند (إيجار، طباعة، مساعد…)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' } },
                        singleLine = true, label = { Text("المبلغ (ج.م)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    Text("تبع سنتر:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Chip("عام", centerId == null) { centerId = null } }
                        items(state.centers, key = { it.id }) { c -> Chip(c.name, centerId == c.id) { centerId = c.id } }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = { onAddExpense(title, amount.toDouble(), centerId); showAddExpense = false }
                ) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddExpense = false }) { Text("إلغاء") } }
        )
    }

    deletingExpense?.let { e ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text("مسح المصروف؟") },
            text = { Text("${e.title} • ${Formatters.formatEgp(e.amount)}") },
            confirmButton = {
                Button(
                    onClick = { onDeleteExpense(e); deletingExpense = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("مسح") }
            },
            dismissButton = { TextButton(onClick = { deletingExpense = null }) { Text("إلغاء") } }
        )
    }

    undoRow?.let { r ->
        AlertDialog(
            onDismissRequest = { undoRow = null },
            title = { Text("إلغاء تسجيل الدفع؟") },
            text = { Text("\"${r.student.fullName}\" هيرجع لم يدفع لشهر ${state.selectedMonth.toArabicDisplay()}.") },
            confirmButton = {
                Button(
                    onClick = { onSetPaid(r.student.id, false, r.student.fullName); undoRow = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("نعم، إلغاء الدفع") }
            },
            dismissButton = { TextButton(onClick = { undoRow = null }) { Text("تراجع") } }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Chip(label: String, selected: Boolean, color: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color ?: MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}

@Composable
private fun PaymentsSummary(state: PaymentsUiState) {
    val remaining = (state.totalExpected - state.totalCollected).coerceAtLeast(0.0)
    val progress = if (state.totalExpected <= 0.0) 0f else (state.totalCollected / state.totalExpected).toFloat().coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Metric("داخل", Formatters.formatEgp(state.totalCollected), LedgerStatusColors.PaidText)
                Metric("طالع", Formatters.formatEgp(state.totalExpenses), LedgerStatusColors.UnpaidText)
                Metric("الصافي", Formatters.formatEgp(state.net),
                    if (state.net >= 0) LedgerStatusColors.PaidText else LedgerStatusColors.UnpaidText)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Metric("المطلوب تحصيله", Formatters.formatEgp(state.totalExpected), MaterialTheme.colorScheme.onSurface)
                Metric("لسه متبقي", Formatters.formatEgp(remaining), if (remaining > 0) LedgerStatusColors.UnpaidText else LedgerStatusColors.PaidText)
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            if (state.oldMoneyReceived > 0) Text(
                "وكمان وصلك الشهر ده ${Formatters.formatEgp(state.oldMoneyReceived)} من شهور قديمة (محسوبة على شهورها)",
                style = MaterialTheme.typography.labelMedium, color = LedgerStatusColors.PaidText
            )
            Text(
                "دفع ${state.paidCount} • لسه ${state.unpaidCount} • نسبة التحصيل ${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun PaymentRowCard(number: Int, r: PaymentRowUi, shown: com.example.util.MonthYear, onMonths: () -> Unit, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (r.isPaid) LedgerStatusColors.PaidBorder else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = onMonths)) {
                Text("$number. ${r.student.fullName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${r.centerName} • ${r.groupName}" + (r.paymentDate?.let { " • ${Formatters.formatShortDate(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (r.isPaid) LedgerStatusColors.PaidContainer else LedgerStatusColors.UnpaidContainer,
                border = BorderStroke(1.dp, if (r.isPaid) LedgerStatusColors.PaidBorder else LedgerStatusColors.UnpaidBorder),
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle)
            ) {
                Text(
                    if (r.isPaid && r.expected == 0.0 && r.paymentDate == null) "معفي" else if (r.isPaid) "دفع ✓ ${Formatters.formatAmount(r.paid)}" else "لم يدفع ${Formatters.formatAmount(r.expected)}",
                    color = if (r.isPaid) LedgerStatusColors.PaidText else LedgerStatusColors.UnpaidText,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        DebtNote(r.debts, shown, onMonths)
        }
    }
}

@Composable
private fun ExpenseCard(e: ExpenseEntity, centerName: String, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$centerName • ${Formatters.formatShortDate(e.dateMillis)}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("- ${Formatters.formatEgp(e.amount)}", color = LedgerStatusColors.UnpaidText,
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "مسح", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

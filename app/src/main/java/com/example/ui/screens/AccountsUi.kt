package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Accounts
import com.example.data.model.Debt
import com.example.data.model.MissingMonth
import com.example.data.model.MonthMoney
import com.example.data.model.MonthTotals
import com.example.data.model.StudentEntity
import com.example.data.model.StudentStatus
import com.example.ui.theme.LedgerStatusColors
import com.example.ui.viewmodel.DebtorUi
import com.example.util.Formatters
import com.example.util.MonthYear
import com.example.util.WhatsApp

/** "لم يدفع شهر 10 و 11 (400 ج.م)" — tap to open the student's months. */
@Composable
fun DebtNote(debts: List<Debt>, shown: MonthYear, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (debts.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LedgerStatusColors.UnpaidContainer,
        border = BorderStroke(1.dp, LedgerStatusColors.UnpaidBorder),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
    ) {
        Text(
            "⚠ لم يدفع شهر ${Accounts.monthsLabel(debts.map { it.month }, shown)} (${Formatters.formatEgp(debts.sumOf { it.amount })})",
            color = LedgerStatusColors.UnpaidText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

/** Required / collected / remaining for the shown month and the ones before it, with a total. */
@Composable
fun MonthsStatsCard(history: List<MonthTotals>, onOpenMonth: (MonthYear) -> Unit) {
    if (history.size < 2) return
    var count by rememberSaveable { mutableIntStateOf(3) }
    val rows = history.take(count)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("حساب الشهور", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                listOf(2 to "شهرين", 3 to "3", 6 to "6").forEach { (n, label) ->
                    FilterChip(selected = count == n, onClick = { count = n }, label = { Text(label) })
                }
            }
            StatsRow("الشهر", "المطلوب", "اتحصّل", "لسه باقي", header = true)
            HorizontalDivider()
            rows.forEach { t ->
                StatsRow(
                    t.month.toArabicDisplay(), Formatters.formatAmount(t.expected), Formatters.formatAmount(t.collected),
                    Formatters.formatAmount(t.remaining), hasRemaining = t.remaining > 0,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpenMonth(t.month) }
                )
            }
            if (rows.size > 1) {
                HorizontalDivider()
                StatsRow(
                    "المجموع", Formatters.formatAmount(rows.sumOf { it.expected }), Formatters.formatAmount(rows.sumOf { it.collected }),
                    Formatters.formatAmount(rows.sumOf { it.remaining }), hasRemaining = rows.any { it.remaining > 0 }, bold = true
                )
            }
            Text("بالجنيه • دوس على أي شهر تفتحه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatsRow(
    month: String, expected: String, collected: String, remaining: String,
    modifier: Modifier = Modifier, header: Boolean = false, bold: Boolean = false, hasRemaining: Boolean = false
) {
    val style = if (header) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium
    val weight = if (bold) FontWeight.Bold else null
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth().padding(vertical = if (header) 2.dp else 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(month, style = style, fontWeight = weight, color = if (header) muted else MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.4f))
        Text(expected, style = style, fontWeight = weight, color = if (header) muted else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text(collected, style = style, fontWeight = weight, color = if (header) muted else LedgerStatusColors.PaidText,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text(remaining, style = style, fontWeight = weight,
            color = if (header) muted else if (hasRemaining) LedgerStatusColors.UnpaidText else LedgerStatusColors.PaidText,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
    }
}

/** Every month of one student: pay an old month without leaving the current one. */
@Composable
fun StudentMonthsDialog(
    student: StudentEntity,
    records: List<MonthMoney>,
    shown: MonthYear,
    onPaid: (MonthYear, Boolean) -> Unit,
    onPayAll: (List<MonthYear>) -> Unit,
    onWaive: (MonthYear) -> Unit,
    onDismiss: () -> Unit
) {
    val current = MonthYear.current()
    val last = if (shown.toStorageKey() > current.toStorageKey()) shown else current
    val byKey = records.associateBy { it.monthYear }
    // from the first recorded month (at least the last 4 months), newest first, 24 at most
    val firstKey = records.minOfOrNull { it.monthYear }
    val months = generateSequence(last) { it.previous() }.take(24)
        .filterIndexed { i, m -> i < 4 || (firstKey != null && m.toStorageKey() >= firstKey) }.toList()
    val debts = Accounts.debtsBefore(records, last)[student.id].orEmpty()
    var undo by remember { mutableStateOf<MonthYear?>(null) }

    undo?.let { m ->
        AlertDialog(
            onDismissRequest = { undo = null },
            title = { Text("إلغاء الدفع؟") },
            text = { Text("شهر ${m.toArabicDisplay()} هيرجع \"لم يدفع\" على ${student.fullName}.") },
            confirmButton = { TextButton(onClick = { onPaid(m, false); undo = null }) { Text("أيوه", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { undo = null }) { Text("لا") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("شهور ${student.fullName}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (debts.isNotEmpty()) {
                    Text("عليه من شهور فاتت: ${Formatters.formatEgp(debts.sumOf { it.amount })}",
                        color = LedgerStatusColors.UnpaidText, fontWeight = FontWeight.Bold)
                    if (debts.size > 1) Button(
                        onClick = { onPayAll(debts.map { it.month }) },
                        colors = ButtonDefaults.buttonColors(containerColor = LedgerStatusColors.PaidText),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("دفع كل المتأخر (${debts.size} شهور)") }
                }
                months.forEach { m ->
                    val r = byKey[m.toStorageKey()]
                    HorizontalDivider()
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(m.toArabicDisplay(), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            val (text, color) = when {
                                r == null -> "مش محسوب عليه" to MaterialTheme.colorScheme.onSurfaceVariant
                                r.isWaived -> "معفي" to MaterialTheme.colorScheme.onSurfaceVariant
                                r.isPaid -> ("دفع ${Formatters.formatAmount(r.paidAmount)}" +
                                    (r.paymentDate?.let { " يوم ${Formatters.formatShortDate(it)}" } ?: "")) to LedgerStatusColors.PaidText
                                else -> "لم يدفع ${Formatters.formatAmount(r.expectedAmount)}" to LedgerStatusColors.UnpaidText
                            }
                            Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (r == null || !r.isPaid) Button(
                                onClick = { onPaid(m, true) },
                                colors = ButtonDefaults.buttonColors(containerColor = LedgerStatusColors.PaidText)
                            ) { Text("دفع") }
                            when {
                                r == null || r.isWaived -> OutlinedButton(onClick = { onPaid(m, false) }) { Text("احسبه عليه") }
                                r.isPaid -> TextButton(onClick = { undo = m }) { Text("إلغاء الدفع") }
                                else -> OutlinedButton(onClick = { onWaive(m) }) { Text("مش عليه") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تمام") } }
    )
}

/**
 * Students with no record for a past month (not paid, not owed, not excused): the teacher ticks
 * who owes it. Those who were surely here are ticked from the start.
 */
@Composable
fun MissingMonthsDialog(
    months: List<MissingMonth>?,
    centerId: Long?,
    groupId: Long?,
    onFill: (Set<Long>, MonthYear, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val lists = remember(months, centerId, groupId) {
        months?.map { m ->
            m.copy(students = m.students.filter {
                (groupId == null || it.student.groupId == groupId) && (centerId == null || it.centerId == centerId)
            }.sortedWith(compareBy({ it.student.status == StudentStatus.SUSPENDED }, { it.centerName }, { it.groupName }, { it.student.fullName })))
        }
    }
    var picked by remember { mutableStateOf<MonthYear?>(null) }
    val open = lists?.firstOrNull { it.month == picked } ?: lists?.firstOrNull { it.students.isNotEmpty() } ?: lists?.firstOrNull()
    var chosen by remember(open?.month, open?.students) {
        mutableStateOf(open?.students.orEmpty().filter { it.wasHere && it.student.status == StudentStatus.ACTIVE }.map { it.student.id }.toSet())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الشهور الناقصة") },
        text = {
            if (lists == null || open == null) {
                Text("لحظة واحدة...")
                return@AlertDialog
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(lists, key = { it.month.toStorageKey() }) { m ->
                        FilterChip(selected = m.month == open.month, onClick = { picked = m.month },
                            label = { Text("${m.month.toArabicDisplay()} (${m.students.size})") })
                    }
                }
                if (open.students.isEmpty()) {
                    Text("كل الطلاب متسجل لهم شهر ${open.month.toArabicDisplay()} ✓", color = LedgerStatusColors.PaidText)
                } else {
                    Text("دول مش متسجل عليهم شهر ${open.month.toArabicDisplay()} خالص، لا دفعوا ولا عليهم. علّم على اللي عليه واختار تحت.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val all = open.students.map { it.student.id }.toSet()
                    TextButton(onClick = { chosen = if (chosen == all) emptySet() else all }) {
                        Text(if (chosen == all) "شيل العلامة من الكل" else "علّم على الكل (${all.size})")
                    }
                    LazyColumn(Modifier.weight(1f, fill = false)) {
                        items(open.students, key = { it.student.id }) { s ->
                            val id = s.student.id
                            val toggle = { chosen = if (id in chosen) chosen - id else chosen + id }
                            Row(Modifier.fillMaxWidth().clickable(onClick = toggle), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = id in chosen, onCheckedChange = { toggle() })
                                Column(Modifier.weight(1f)) {
                                    Text(s.student.fullName + if (s.student.status == StudentStatus.SUSPENDED) " (مُعلّق)" else "",
                                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${s.centerName} • ${s.groupName}", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(Formatters.formatAmount(s.fee), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    Button(
                        enabled = chosen.isNotEmpty(),
                        onClick = { picked = open.month; onFill(chosen, open.month, true) },
                        colors = ButtonDefaults.buttonColors(containerColor = LedgerStatusColors.UnpaidText),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("عليهم الشهر ده (${chosen.size})") }
                    OutlinedButton(
                        enabled = chosen.isNotEmpty(),
                        onClick = { picked = open.month; onFill(chosen, open.month, false) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("مش عليهم، ما تسألنيش تاني (${chosen.size})") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تمام") } }
    )
}

/** One late student in the "متأخرات" tab. */
@Composable
fun DebtorCard(number: Int, d: DebtorUi, shown: MonthYear, teacher: String, onOpen: () -> Unit, onBadPhone: (String) -> Unit) {
    val context = LocalContext.current
    fun send(phone: String) {
        val text = WhatsApp.fill(WhatsApp.LATE_TEMPLATE, d.student.fullName, Accounts.monthsLabel(d.debts.map { it.month }, shown),
            Formatters.formatEgp(d.total), teacher)
        if (!WhatsApp.send(context, phone, text)) onBadPhone("الرقم \"$phone\" مش مظبوط. عدّله من بيانات الطالب")
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LedgerStatusColors.UnpaidBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$number. ${d.student.fullName}" + if (d.student.status == StudentStatus.SUSPENDED) " (مُعلّق)" else "",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${d.centerName} • ${d.groupName}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            DebtNote(d.debts, shown, onOpen)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onOpen, colors = ButtonDefaults.buttonColors(containerColor = LedgerStatusColors.PaidText)) { Text("سجّل دفع") }
                val phone = d.student.parentPhone.ifBlank { d.student.studentPhone }
                if (phone.isNotBlank()) OutlinedButton(onClick = { send(phone) }) {
                    Text(if (d.student.parentPhone.isNotBlank()) "واتساب ولي الأمر" else "واتساب الطالب", color = Color(0xFF1FAF5A))
                }
            }
        }
    }
}

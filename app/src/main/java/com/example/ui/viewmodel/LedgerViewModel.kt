package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.AttendanceEntity
import com.example.data.model.BackupPayload
import com.example.data.model.ClassSessionEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.ScheduleItemEntity
import com.example.data.model.BankQuestionEntity
import com.example.data.model.CustomFormulaEntity
import com.example.data.model.ExamEntity
import com.example.data.model.ExamResultEntity
import com.example.math.ExamBuilder
import com.example.math.ExamSpec
import com.example.math.FormulaLibrary
import com.example.math.MathPdf
import com.example.ui.screens.mergedFormulas
import com.example.util.Reminders
import com.example.util.AppPrefs
import com.example.util.ArabicSearch
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.flowOf
import java.io.File
import com.example.data.model.CenterEntity
import com.example.data.model.GradeStageEntity
import com.example.data.model.MonthlyRecordEntity
import com.example.data.model.Accounts
import com.example.data.model.Debt
import com.example.data.model.MonthMoney
import com.example.data.model.MonthTotals
import com.example.data.model.SessionEntry
import com.example.data.model.SessionState
import com.example.data.model.StudentEntity
import com.example.data.model.StudentStatus
import com.example.data.model.StudyGroupEntity
import com.example.data.repository.LedgerRepository
import com.example.data.repository.ImportedStudent
import com.example.util.DayDate
import com.example.util.ExportTable
import com.example.util.Formatters
import com.example.util.MonthYear
import com.example.util.OldExcelFormatException
import com.example.util.SheetIO
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class GroupStudentFilter {
    ACTIVE_ALL,
    PAID,
    UNPAID,
    /** Owes one or more months before the one shown. */
    DEBTS,
    SUSPENDED
}

data class FinancialSummaryUi(
    val totalExpected: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalRemaining: Double = 0.0,
    val activeStudentCount: Int = 0,
    val paidStudentCount: Int = 0,
    val unpaidStudentCount: Int = 0,
    val suspendedStudentCount: Int = 0,
    val scopeLabel: String = "كل السناتر"
) {
    val collectionProgress: Float
        get() = if (totalExpected <= 0.0) 0f else (totalCollected / totalExpected).toFloat().coerceIn(0f, 1f)
}

data class GroupSummaryUi(
    val group: StudyGroupEntity,
    val centerName: String,
    val stageName: String,
    val activeStudentCount: Int,
    val suspendedStudentCount: Int,
    val paidStudentCount: Int,
    val unpaidStudentCount: Int,
    val expectedRevenue: Double,
    val collectedRevenue: Double
)

data class StudentWithContextUi(
    val student: StudentEntity,
    val groupName: String,
    val centerName: String,
    val stageName: String,
    val groupMonthlyFee: Double
)

data class LinkedSiblingPreview(
    val student: StudentEntity,
    val groupName: String,
    val stageName: String,
    val expectedAmount: Double,
    val isPaid: Boolean
)

data class StudentAttendanceRowUi(
    val student: StudentEntity,
    val record: MonthlyRecordEntity?,
    val expectedAmount: Double,
    val paidAmount: Double,
    val isPaid: Boolean,
    val paymentDate: Long?,
    val sessionStatuses: List<SessionEntry>,
    val linkedActiveSiblings: List<LinkedSiblingPreview>,
    /** PRESENT / ABSENT on the selected day, null if not marked. */
    val dayState: String? = null,
    val monthPresent: Int = 0,
    val monthAbsent: Int = 0,
    /** dateKey -> PRESENT / ABSENT for the selected month. */
    val monthMarks: Map<String, String> = emptyMap(),
    /** Unpaid months before the selected one, oldest first. */
    val debts: List<Debt> = emptyList(),
    /** False when a past month is open and this student was not charged for it (joined later). */
    val isCharged: Boolean = true
) {
    val hasSiblings: Boolean get() = student.siblingGroupId != null
    val presentCount: Int get() = sessionStatuses.count { it.state == SessionState.PRESENT }
    val absentCount: Int get() = sessionStatuses.count { it.state == SessionState.ABSENT }
}

data class GroupFilterCounts(
    val activeAll: Int = 0,
    val paid: Int = 0,
    val unpaid: Int = 0,
    val debts: Int = 0,
    val suspended: Int = 0
)

data class DashboardUiState(
    val selectedMonth: MonthYear = MonthYear.current(),
    val centers: List<CenterEntity> = emptyList(),
    val stages: List<GradeStageEntity> = emptyList(),
    val selectedCenterId: Long? = null,
    val selectedStageId: Long? = null,
    val selectedGroupFilterId: Long? = null,
    val filteredGroups: List<GroupSummaryUi> = emptyList(),
    val allGroups: List<GroupSummaryUi> = emptyList(),
    val allStudentsWithContext: List<StudentWithContextUi> = emptyList(),
    val financialSummary: FinancialSummaryUi = FinancialSummaryUi(),
    val monthlyRecordsCount: Int = 0,
    /** Selected month first, then the months before it (up to 6). */
    val history: List<MonthTotals> = emptyList(),
    val oldDebtsTotal: Double = 0.0,
    val oldDebtorsCount: Int = 0
)

data class GroupDetailUiState(
    val group: StudyGroupEntity? = null,
    val centerName: String = "",
    val stageName: String = "",
    val selectedMonth: MonthYear = MonthYear.current(),
    val selectedDate: DayDate = DayDate.today(),
    val dayPresent: Int = 0,
    val dayAbsent: Int = 0,
    /** Session number on the selected day (1, 2, ...). */
    val sessionNo: Int = 1,
    val sessionKey: String = "",
    /** Numbers of the sessions already saved on the selected day. */
    val savedSessionNos: List<Int> = emptyList(),
    val isSaved: Boolean = false,
    /** Saved and not opened for editing: buttons are disabled. */
    val isLocked: Boolean = false,
    /** Saved sessions of this group in the selected month (newest first). */
    val monthSessions: List<ClassSessionEntity> = emptyList(),
    /** All active students (ignores search and filter), for export. */
    val exportRows: List<StudentAttendanceRowUi> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: GroupStudentFilter = GroupStudentFilter.ACTIVE_ALL,
    val financialSummary: FinancialSummaryUi = FinancialSummaryUi(),
    val filterCounts: GroupFilterCounts = GroupFilterCounts(),
    val students: List<StudentAttendanceRowUi> = emptyList(),
    /** Active students not charged for the (past) month shown. */
    val notChargedCount: Int = 0
)

enum class PaymentStatusFilter { ALL, PAID, UNPAID }

data class PaymentRowUi(
    val student: StudentEntity,
    val groupName: String,
    val centerName: String,
    val expected: Double,
    val paid: Double,
    val isPaid: Boolean,
    val paymentDate: Long?,
    val debts: List<Debt> = emptyList()
)

/** A student with unpaid months before the selected one. */
data class DebtorUi(
    val student: StudentEntity,
    val groupName: String,
    val centerName: String,
    val debts: List<Debt>
) {
    val total: Double get() = debts.sumOf { it.amount }
}

data class PaymentsUiState(
    val selectedMonth: MonthYear = MonthYear.current(),
    val centers: List<CenterEntity> = emptyList(),
    /** Groups of the selected center (or all). */
    val groups: List<StudyGroupEntity> = emptyList(),
    val selectedCenterId: Long? = null,
    val selectedGroupId: Long? = null,
    val status: PaymentStatusFilter = PaymentStatusFilter.ALL,
    val rows: List<PaymentRowUi> = emptyList(),
    val totalExpected: Double = 0.0,
    val totalCollected: Double = 0.0,
    val paidCount: Int = 0,
    val unpaidCount: Int = 0,
    val query: String = "",
    /** Money going out this month (filtered by the selected center). */
    val expenses: List<ExpenseEntity> = emptyList(),
    val totalExpenses: Double = 0.0,
    val debtors: List<DebtorUi> = emptyList(),
    /** Selected month first, then the months before it (up to 6). */
    val history: List<MonthTotals> = emptyList(),
    /** Received during this month for older months. */
    val oldMoneyReceived: Double = 0.0
) {
    val net: Double get() = totalCollected - totalExpenses
}

private class AttendanceContext(
    val month: MonthYear,
    val date: DayDate,
    val entries: List<AttendanceEntity>,
    val requestedSessionNo: Int?,
    val sessions: List<ClassSessionEntity>,
    val unlockedKey: String?
)

private class PayFilters(val centerId: Long?, val groupId: Long?, val status: PaymentStatusFilter, val query: String)

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LedgerRepository(AppDatabase.getInstance(application))

    private val _selectedMonth = MutableStateFlow(MonthYear.current())
    val selectedMonth: StateFlow<MonthYear> = _selectedMonth.asStateFlow()

    private val _selectedCenterId = MutableStateFlow<Long?>(null)
    private val _selectedStageId = MutableStateFlow<Long?>(null)
    private val _selectedGroupFilterId = MutableStateFlow<Long?>(null)

    private val _activeGroupId = MutableStateFlow<Long?>(null)
    private val _groupSearchQuery = MutableStateFlow("")
    private val _groupStudentFilter = MutableStateFlow(GroupStudentFilter.ACTIVE_ALL)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _selectedDate = MutableStateFlow(DayDate.today())

    private val _payCenterId = MutableStateFlow<Long?>(null)
    private val _payGroupId = MutableStateFlow<Long?>(null)
    private val _payStatus = MutableStateFlow(PaymentStatusFilter.ALL)
    private val _paySearch = MutableStateFlow("")

    /** null = choose automatically (today: the next new session, other days: session 1). */
    private val _sessionNo = MutableStateFlow<Int?>(null)
    private val _unlockedKey = MutableStateFlow<String?>(null)

    private val prefs = AppPrefs(application)
    private val _teacherName = MutableStateFlow(prefs.teacherName)
    val teacherName: StateFlow<String> = _teacherName.asStateFlow()
    private val _lockEnabled = MutableStateFlow(prefs.lockEnabled)
    val lockEnabled: StateFlow<Boolean> = _lockEnabled.asStateFlow()

    private val _pendingImport = MutableStateFlow<List<ImportedStudent>?>(null)
    val pendingImport: StateFlow<List<ImportedStudent>?> = _pendingImport.asStateFlow()

    private val collator: Collator = Collator.getInstance(Locale("ar"))

    private val _pendingRestorePayload = MutableStateFlow<BackupPayload?>(null)
    val pendingRestorePayload: StateFlow<BackupPayload?> = _pendingRestorePayload.asStateFlow()

    private val currentMonthRecordsFlow = _selectedMonth.flatMapLatest { monthYear ->
        repository.observeMonthlyRecordsByMonth(monthYear.toStorageKey())
    }

    private val monthAttendanceFlow = _selectedMonth.flatMapLatest { m ->
        val (from, to) = DayDate.monthRange(m)
        repository.observeAttendanceBetween(from, to)
    }

    private val groupSessionsFlow = _activeGroupId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeSessions(id)
    }

    private val sessionsAndUnlockFlow = combine(groupSessionsFlow, _unlockedKey) { s, u -> s to u }

    private val attendanceContextFlow = combine(
        _selectedMonth, _selectedDate, monthAttendanceFlow, _sessionNo, sessionsAndUnlockFlow
    ) { m, d, list, no, su ->
        AttendanceContext(m, d, list, no, su.first, su.second)
    }

    private val monthExpensesFlow = _selectedMonth.flatMapLatest { repository.observeExpenses(it.toStorageKey()) }

    private val payFiltersFlow = combine(_payCenterId, _payGroupId, _payStatus, _paySearch) { c, g, s, q ->
        PayFilters(c, g, s, q)
    }

    init {
        // Alarms are cleared when the app is updated; set them again
        viewModelScope.launch(Dispatchers.IO) { runCatching { Reminders.rescheduleAll(getApplication()) } }
        viewModelScope.launch {
            if (!prefs.phantomsCleaned) {
                runCatching { repository.removePhantomRecords() }.onSuccess { prefs.phantomsCleaned = true }
            }
            _selectedMonth.collect { month ->
                repository.ensureMonthlyRecordsForActiveStudents(month.toStorageKey())
            }
        }
    }

    private data class CoreSnapshot(
        val centers: List<CenterEntity>,
        val stages: List<GradeStageEntity>,
        val groups: List<StudyGroupEntity>,
        val students: List<StudentEntity>,
        val records: List<MonthlyRecordEntity>,
        /** Money of every month. */
        val money: List<MonthMoney> = emptyList()
    )

    /**
     * The money rows that count in [month] for these groups. Past month: whoever has a record for it.
     * Current or future month: active students (a missing record counts as unpaid).
     */
    private fun monthRows(snapshot: CoreSnapshot, groupIds: Set<Long>, month: MonthYear): List<MonthMoney> {
        val key = month.toStorageKey()
        val byStudent = snapshot.money.filter { it.monthYear == key }.associateBy { it.studentId }
        val past = key < MonthYear.current().toStorageKey()
        val groups = snapshot.groups.associateBy { it.id }
        return snapshot.students.filter { it.groupId in groupIds }.mapNotNull { st ->
            val rec = byStudent[st.id]
            when {
                past -> rec
                st.status != StudentStatus.ACTIVE -> null
                else -> rec ?: MonthMoney(0L, st.id, key, false,
                    ((groups[st.groupId]?.monthlyFee ?: 0.0) - st.siblingDiscountAmount).coerceAtLeast(0.0), 0.0, null)
            }
        }
    }

    /** Selected month and up to 5 before it; months before the first record are left out. */
    private fun monthHistory(snapshot: CoreSnapshot, groupIds: Set<Long>, month: MonthYear): List<MonthTotals> {
        val first = snapshot.money.minOfOrNull { it.monthYear } ?: month.toStorageKey()
        return generateSequence(month) { it.previous() }.take(6)
            .filterIndexed { i, m -> i == 0 || m.toStorageKey() >= first }
            .map { Accounts.totals(it, monthRows(snapshot, groupIds, it)) }.toList()
    }

    private val baseSnapshotFlow = combine(
        repository.centersFlow,
        repository.gradeStagesFlow,
        repository.studyGroupsFlow,
        repository.allStudentsFlow,
        currentMonthRecordsFlow
    ) { centers, stages, groups, students, records ->
        CoreSnapshot(centers, stages, groups, students, records)
    }

    private val coreSnapshotFlow = combine(baseSnapshotFlow, repository.monthMoneyFlow) { base, money -> base.copy(money = money) }

    val dashboardState: StateFlow<DashboardUiState> = combine(
        coreSnapshotFlow,
        _selectedMonth,
        _selectedCenterId,
        _selectedStageId,
        _selectedGroupFilterId
    ) { snapshot, month, centerId, stageId, groupFilterId ->
        val centersById = snapshot.centers.associateBy { it.id }
        val stagesById = snapshot.stages.associateBy { it.id }
        val studentsByGroupId = snapshot.students.groupBy { it.groupId }

        val rowsByGroup = snapshot.students.associate { it.id to it.groupId }.let { groupOf ->
            monthRows(snapshot, snapshot.groups.map { it.id }.toSet(), month).groupBy { groupOf[it.studentId] }
        }
        val allGroupSummaries = snapshot.groups.map { group ->
            val groupStudents = studentsByGroupId[group.id].orEmpty()
            val activeStudents = groupStudents.filter { it.status == StudentStatus.ACTIVE }
            val suspendedCount = groupStudents.count { it.status == StudentStatus.SUSPENDED }

            val totals = Accounts.totals(month, rowsByGroup[group.id].orEmpty())

            GroupSummaryUi(
                group = group,
                centerName = centersById[group.centerId]?.name ?: "سنتر",
                stageName = stagesById[group.gradeStageId]?.name ?: "مرحلة",
                activeStudentCount = activeStudents.size,
                suspendedStudentCount = suspendedCount,
                paidStudentCount = totals.paidCount,
                unpaidStudentCount = totals.unpaidCount,
                expectedRevenue = totals.expected,
                collectedRevenue = totals.collected
            )
        }

        val filteredGroups = allGroupSummaries.filter { item ->
            (centerId == null || item.group.centerId == centerId) &&
                (stageId == null || item.group.gradeStageId == stageId)
        }

        val effectiveGroupFilterId = groupFilterId?.takeIf { id ->
            filteredGroups.any { it.group.id == id }
        }

        val financeTargetGroups = if (effectiveGroupFilterId != null) {
            filteredGroups.filter { it.group.id == effectiveGroupFilterId }
        } else {
            filteredGroups
        }

        val totalExpected = financeTargetGroups.sumOf { it.expectedRevenue }
        val totalCollected = financeTargetGroups.sumOf { it.collectedRevenue }
        val totalRemaining = (totalExpected - totalCollected).coerceAtLeast(0.0)
        val activeCount = financeTargetGroups.sumOf { it.activeStudentCount }
        val paidCount = financeTargetGroups.sumOf { it.paidStudentCount }
        val unpaidCount = financeTargetGroups.sumOf { it.unpaidStudentCount }
        val suspendedCount = financeTargetGroups.sumOf { it.suspendedStudentCount }

        val financeGroupIds = financeTargetGroups.map { it.group.id }.toSet()
        val financeStudentIds = snapshot.students.filter { it.groupId in financeGroupIds }.map { it.id }.toSet()
        val oldDebts = Accounts.debtsBefore(snapshot.money, month).filterKeys { it in financeStudentIds }

        val scopeParts = buildList {
            if (centerId != null) centersById[centerId]?.name?.let { add(it) }
            if (stageId != null) stagesById[stageId]?.name?.let { add(it) }
            if (effectiveGroupFilterId != null) {
                filteredGroups.firstOrNull { it.group.id == effectiveGroupFilterId }
                    ?.group?.groupName?.let { add(it) }
            }
        }
        val scopeLabel = if (scopeParts.isEmpty()) "كل السناتر" else scopeParts.joinToString(" • ")

        val groupsById = snapshot.groups.associateBy { it.id }
        val studentsWithContext = snapshot.students.mapNotNull { st ->
            val grp = groupsById[st.groupId] ?: return@mapNotNull null
            StudentWithContextUi(
                student = st,
                groupName = grp.groupName,
                centerName = centersById[grp.centerId]?.name ?: "",
                stageName = stagesById[grp.gradeStageId]?.name ?: "",
                groupMonthlyFee = grp.monthlyFee
            )
        }

        DashboardUiState(
            selectedMonth = month,
            centers = snapshot.centers,
            stages = snapshot.stages,
            selectedCenterId = centerId,
            selectedStageId = stageId,
            selectedGroupFilterId = effectiveGroupFilterId,
            filteredGroups = filteredGroups,
            allGroups = allGroupSummaries,
            allStudentsWithContext = studentsWithContext,
            financialSummary = FinancialSummaryUi(
                totalExpected = totalExpected,
                totalCollected = totalCollected,
                totalRemaining = totalRemaining,
                activeStudentCount = activeCount,
                paidStudentCount = paidCount,
                unpaidStudentCount = unpaidCount,
                suspendedStudentCount = suspendedCount,
                scopeLabel = scopeLabel
            ),
            monthlyRecordsCount = snapshot.records.size,
            history = monthHistory(snapshot, financeGroupIds, month),
            oldDebtsTotal = oldDebts.values.sumOf { l -> l.sumOf { it.amount } },
            oldDebtorsCount = oldDebts.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    val groupDetailState: StateFlow<GroupDetailUiState> = combine(
        coreSnapshotFlow,
        attendanceContextFlow,
        _activeGroupId,
        _groupSearchQuery,
        _groupStudentFilter
    ) { snapshot, att, groupId, query, filter ->
        val month = att.month
        val savedForDay = att.sessions.filter { DayDate.fromKey(it.sessionKey) == att.date }
            .map { DayDate.sessionNo(it.sessionKey) }.sorted()
        val sessionNo = att.requestedSessionNo
            ?: if (att.date == DayDate.today()) (savedForDay.maxOrNull() ?: 0) + 1 else 1
        val dayKey = DayDate.sessionKey(att.date, sessionNo)
        val isSaved = sessionNo in savedForDay
        val group = snapshot.groups.firstOrNull { it.id == groupId }
            ?: return@combine GroupDetailUiState(selectedMonth = month, selectedDate = att.date)
        val attendanceByStudent = att.entries.groupBy { it.studentId }

        val centersById = snapshot.centers.associateBy { it.id }
        val stagesById = snapshot.stages.associateBy { it.id }
        val groupsById = snapshot.groups.associateBy { it.id }
        val recordsByStudentId = snapshot.records.associateBy { it.studentId }
        val debtsByStudent = Accounts.debtsBefore(snapshot.money, month)
        val isPast = month.toStorageKey() < MonthYear.current().toStorageKey()
        val siblingsByGroupKey = snapshot.students
            .filter { it.siblingGroupId != null }
            .groupBy { it.siblingGroupId!! }

        val groupStudents = snapshot.students.filter { it.groupId == group.id }
            .sortedWith(compareBy(collator) { it.fullName })
        val allRows = groupStudents.map { student ->
            val rec = recordsByStudentId[student.id]
            val expected = rec?.expectedAmount
                ?: (group.monthlyFee - student.siblingDiscountAmount).coerceAtLeast(0.0)
            val sessions = rec?.sessionStatuses
                ?.let { list ->
                    val target = group.sessionsPerMonth.coerceAtLeast(1)
                    when {
                        list.size == target -> list
                        list.size < target -> list + List(target - list.size) { SessionEntry() }
                        else -> list.take(target)
                    }
                }
                ?: List(group.sessionsPerMonth.coerceAtLeast(1)) { SessionEntry() }

            val marks = attendanceByStudent[student.id].orEmpty().associate { it.dateKey to it.state }
            val linkedActiveSiblings = student.siblingGroupId?.let { key ->
                siblingsByGroupKey[key].orEmpty()
                    .filter { it.id != student.id && it.status == StudentStatus.ACTIVE }
                    .map { sib ->
                        val sibGroup = groupsById[sib.groupId]
                        val sibRec = recordsByStudentId[sib.id]
                        val sibExpected = sibRec?.expectedAmount
                            ?: ((sibGroup?.monthlyFee ?: 0.0) - sib.siblingDiscountAmount).coerceAtLeast(0.0)
                        LinkedSiblingPreview(
                            student = sib,
                            groupName = sibGroup?.groupName ?: "",
                            stageName = stagesById[sibGroup?.gradeStageId]?.name ?: "",
                            expectedAmount = sibExpected,
                            isPaid = sibRec?.isPaid == true
                        )
                    }
            }.orEmpty()

            StudentAttendanceRowUi(
                student = student,
                record = rec,
                expectedAmount = expected,
                paidAmount = rec?.paidAmount ?: 0.0,
                isPaid = rec?.isPaid == true,
                paymentDate = rec?.paymentDate,
                sessionStatuses = sessions,
                linkedActiveSiblings = linkedActiveSiblings,
                dayState = marks[dayKey],
                monthPresent = marks.values.count { it == "PRESENT" },
                monthAbsent = marks.values.count { it == "ABSENT" },
                monthMarks = marks,
                debts = debtsByStudent[student.id].orEmpty(),
                isCharged = !isPast || rec != null
            )
        }

        val activeRows = allRows.filter { it.student.status == StudentStatus.ACTIVE }
        val suspendedRows = allRows.filter { it.student.status == StudentStatus.SUSPENDED }
        // Past month: everyone who was charged for it, even if suspended since
        val moneyRows = if (isPast) allRows.filter { it.isCharged } else activeRows
        val paidActiveRows = moneyRows.filter { it.isPaid }
        val unpaidActiveRows = moneyRows.filter { !it.isPaid }
        val debtRows = allRows.filter { it.debts.isNotEmpty() }

        val expectedTotal = moneyRows.sumOf { it.expectedAmount }
        val collectedTotal = paidActiveRows.sumOf { it.paidAmount }
        val remainingTotal = (expectedTotal - collectedTotal).coerceAtLeast(0.0)

        val tabFiltered = when (filter) {
            GroupStudentFilter.ACTIVE_ALL -> activeRows
            GroupStudentFilter.PAID -> paidActiveRows
            GroupStudentFilter.UNPAID -> unpaidActiveRows
            GroupStudentFilter.DEBTS -> debtRows
            GroupStudentFilter.SUSPENDED -> suspendedRows
        }

        val normalizedQuery = query.trim()
        val searchFiltered = if (normalizedQuery.isEmpty()) {
            tabFiltered
        } else {
            tabFiltered.filter { row ->
                ArabicSearch.matches(row.student.fullName, normalizedQuery) ||
                    row.student.studentPhone.contains(normalizedQuery) ||
                    row.student.parentPhone.contains(normalizedQuery)
            }
        }

        GroupDetailUiState(
            group = group,
            centerName = centersById[group.centerId]?.name ?: "",
            stageName = stagesById[group.gradeStageId]?.name ?: "",
            selectedMonth = month,
            selectedDate = att.date,
            dayPresent = activeRows.count { it.dayState == "PRESENT" },
            dayAbsent = activeRows.count { it.dayState == "ABSENT" },
            sessionNo = sessionNo,
            sessionKey = dayKey,
            savedSessionNos = savedForDay,
            isSaved = isSaved,
            isLocked = isSaved && att.unlockedKey != dayKey,
            monthSessions = att.sessions.filter { DayDate.fromKey(it.sessionKey)?.monthYear() == month },
            exportRows = activeRows,
            searchQuery = query,
            selectedFilter = filter,
            financialSummary = FinancialSummaryUi(
                totalExpected = expectedTotal,
                totalCollected = collectedTotal,
                totalRemaining = remainingTotal,
                activeStudentCount = activeRows.size,
                paidStudentCount = paidActiveRows.size,
                unpaidStudentCount = unpaidActiveRows.size,
                suspendedStudentCount = suspendedRows.size,
                scopeLabel = group.groupName
            ),
            filterCounts = GroupFilterCounts(
                activeAll = activeRows.size,
                paid = paidActiveRows.size,
                unpaid = unpaidActiveRows.size,
                debts = debtRows.size,
                suspended = suspendedRows.size
            ),
            students = searchFiltered,
            notChargedCount = activeRows.count { !it.isCharged }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GroupDetailUiState()
    )

    val paymentsState: StateFlow<PaymentsUiState> = combine(
        coreSnapshotFlow,
        _selectedMonth,
        payFiltersFlow,
        monthExpensesFlow
    ) { snapshot, month, f, expensesAll ->
        val centerId = f.centerId
        val groupId = f.groupId
        val status = f.status
        val centersById = snapshot.centers.associateBy { it.id }
        val centerGroups = snapshot.groups.filter { centerId == null || it.centerId == centerId }
        val effectiveGroupId = groupId?.takeIf { id -> centerGroups.any { it.id == id } }
        val targetGroups = centerGroups.filter { effectiveGroupId == null || it.id == effectiveGroupId }
        val groupsById = targetGroups.associateBy { it.id }
        val records = monthRows(snapshot, groupsById.keys, month).associateBy { it.studentId }
        val debts = Accounts.debtsBefore(snapshot.money, month)
        val all = snapshot.students
            .filter { groupsById.containsKey(it.groupId) && it.id in records }
            .map { st ->
                val g = groupsById.getValue(st.groupId)
                val rec = records.getValue(st.id)
                PaymentRowUi(
                    student = st,
                    groupName = g.groupName,
                    centerName = centersById[g.centerId]?.name.orEmpty(),
                    expected = rec.expectedAmount,
                    paid = if (rec.isPaid) rec.paidAmount else 0.0,
                    isPaid = rec.isPaid,
                    paymentDate = rec.paymentDate,
                    debts = debts[st.id].orEmpty()
                )
            }
            .sortedWith(compareBy<PaymentRowUi, String>(collator) { it.centerName }
                .thenBy(collator) { it.groupName }
                .thenBy(collator) { it.student.fullName })
        val q = f.query.trim()
        val shown = when (status) {
            PaymentStatusFilter.ALL -> all
            PaymentStatusFilter.PAID -> all.filter { it.isPaid }
            PaymentStatusFilter.UNPAID -> all.filter { !it.isPaid }
        }.filter { r ->
            q.isEmpty() || ArabicSearch.matches(r.student.fullName, q) ||
                r.student.parentPhone.contains(q) || r.student.studentPhone.contains(q)
        }
        val scopeStudents = snapshot.students.filter { groupsById.containsKey(it.groupId) }
        val scopeIds = scopeStudents.map { it.id }.toSet()
        val debtors = scopeStudents.mapNotNull { st ->
            val d = debts[st.id] ?: return@mapNotNull null
            if (q.isNotEmpty() && !ArabicSearch.matches(st.fullName, q) && !st.parentPhone.contains(q) && !st.studentPhone.contains(q))
                return@mapNotNull null
            val g = groupsById.getValue(st.groupId)
            DebtorUi(st, g.groupName, centersById[g.centerId]?.name.orEmpty(), d)
        }.sortedWith(compareByDescending<DebtorUi> { it.debts.size }.thenBy(collator) { it.student.fullName })
        val expenses = if (centerId == null) expensesAll else expensesAll.filter { it.centerId == centerId }
        PaymentsUiState(
            selectedMonth = month,
            centers = snapshot.centers,
            groups = centerGroups,
            selectedCenterId = centerId,
            selectedGroupId = effectiveGroupId,
            status = status,
            rows = shown,
            totalExpected = all.sumOf { it.expected },
            totalCollected = all.sumOf { it.paid },
            paidCount = all.count { it.isPaid },
            unpaidCount = all.count { !it.isPaid },
            query = f.query,
            expenses = expenses,
            totalExpenses = expenses.sumOf { it.amount },
            debtors = debtors,
            history = monthHistory(snapshot, groupsById.keys, month),
            oldMoneyReceived = Accounts.oldMoneyReceivedIn(month, snapshot.money.filter { it.studentId in scopeIds })
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PaymentsUiState()
    )

    // --- Month & Filter Controls ---
    private fun setMonth(m: MonthYear) {
        _selectedMonth.value = m
        if (_selectedDate.value.monthYear() != m) _selectedDate.value = DayDate.defaultFor(m)
    }

    fun openMonth(m: MonthYear) = setMonth(m)

    // --- One student's months (old debts) ---
    fun studentMonths(studentId: Long): kotlinx.coroutines.flow.Flow<List<MonthMoney>> =
        repository.monthMoneyFlow.map { l -> l.filter { it.studentId == studentId } }

    fun setMonthPaid(studentId: Long, month: MonthYear, isPaid: Boolean) {
        viewModelScope.launch {
            repository.setStudentPaid(studentId, month.toStorageKey(), isPaid)
            _snackbarMessages.tryEmit(if (isPaid) "اتسجل دفع شهر ${month.toArabicDisplay()}" else "شهر ${month.toArabicDisplay()} بقى لسه ما اتدفعش")
        }
    }

    fun payMonths(studentId: Long, months: List<MonthYear>) {
        viewModelScope.launch {
            months.forEach { repository.setStudentPaid(studentId, it.toStorageKey(), true) }
            _snackbarMessages.tryEmit("اتسجل دفع ${months.size} شهور")
        }
    }

    fun waiveMonth(studentId: Long, month: MonthYear) {
        viewModelScope.launch {
            repository.waiveMonth(studentId, month.toStorageKey())
            _snackbarMessages.tryEmit("شهر ${month.toArabicDisplay()} مش محسوب عليه")
        }
    }

    /** Past months with no record; null until loaded. */
    private val _missingMonths = MutableStateFlow<List<com.example.data.model.MissingMonth>?>(null)
    val missingMonths: StateFlow<List<com.example.data.model.MissingMonth>?> = _missingMonths.asStateFlow()

    fun loadMissingMonths() {
        viewModelScope.launch { _missingMonths.value = repository.missingMonths() }
    }

    fun fillMissingMonth(studentIds: Set<Long>, month: MonthYear, owed: Boolean) {
        viewModelScope.launch {
            val n = repository.fillMissingMonth(studentIds, month.toStorageKey(), owed)
            _missingMonths.value = repository.missingMonths()
            _snackbarMessages.tryEmit(
                if (owed) "شهر ${month.toArabicDisplay()} بقى على $n طالب" else "شهر ${month.toArabicDisplay()} مش محسوب على $n طالب"
            )
        }
    }

    /** Charges the open past month to the group's students who have no record for it. */
    fun chargeOpenMonth(groupId: Long) {
        val m = _selectedMonth.value
        viewModelScope.launch {
            val n = repository.chargeMonth(groupId, m.toStorageKey())
            _snackbarMessages.tryEmit("اتحسب شهر ${m.toArabicDisplay()} على $n طالب")
        }
    }

    fun previousMonth() = setMonth(_selectedMonth.value.previous())

    fun nextMonth() = setMonth(_selectedMonth.value.next())

    fun resetToCurrentMonth() = setMonth(MonthYear.current())

    // --- Day (attendance) ---
    fun selectDate(date: DayDate) {
        _sessionNo.value = null
        _unlockedKey.value = null
        _selectedDate.value = date
        if (_selectedMonth.value != date.monthYear()) _selectedMonth.value = date.monthYear()
    }

    fun shiftDay(days: Int) = selectDate(_selectedDate.value.plusDays(days))

    fun goToToday() = selectDate(DayDate.today())

    /** state = "PRESENT" or "ABSENT"; pressing the same one again clears it. */
    fun markAttendance(studentId: Long, state: String) {
        val s = groupDetailState.value
        if (s.isLocked) {
            _snackbarMessages.tryEmit("الحصة دي محفوظة. دوس \"تعديل\" لو عايز تغيّر فيها")
            return
        }
        val key = s.sessionKey.ifEmpty { _selectedDate.value.toKey() }
        viewModelScope.launch { repository.toggleAttendance(studentId, key, state) }
    }

    // --- Saved sessions ---
    /** Saves the session (unmarked = absent) and opens a fresh one. */
    fun saveSession() {
        val s = groupDetailState.value
        val groupId = s.group?.id ?: return
        val key = s.sessionKey
        if (key.isEmpty()) return
        viewModelScope.launch {
            val saved = repository.saveSession(groupId, key)
            _unlockedKey.value = null
            _sessionNo.value = s.sessionNo + 1
            _snackbarMessages.tryEmit(
                "اتحفظت الحصة ${s.sessionNo}: حضر ${saved.presentCount} • غاب ${saved.absentCount}. الحصة الجديدة فاضية"
            )
        }
    }

    fun selectSession(no: Int) {
        _unlockedKey.value = null
        _sessionNo.value = no
    }

    fun newSession() = selectSession((groupDetailState.value.savedSessionNos.maxOrNull() ?: 0) + 1)

    fun unlockSession() {
        _unlockedKey.value = groupDetailState.value.sessionKey
    }

    /** Opens a saved session from the history list. */
    fun openSession(key: String) {
        val d = DayDate.fromKey(key) ?: return
        selectDate(d)
        _sessionNo.value = DayDate.sessionNo(key)
    }

    fun deleteSession(key: String) {
        val groupId = groupDetailState.value.group?.id ?: return
        viewModelScope.launch {
            repository.deleteSession(groupId, key)
            _snackbarMessages.tryEmit("اتمسحت الحصة ${DayDate.sessionLabel(key)}")
        }
    }

    // --- Expenses ---
    fun addExpense(title: String, amount: Double, centerId: Long?) {
        if (title.isBlank() || amount <= 0.0) return
        val month = _selectedMonth.value
        val now = DayDate.today()
        val millis = if (now.monthYear() == month) System.currentTimeMillis()
            else java.util.Calendar.getInstance().apply { clear(); set(month.year, month.month - 1, 1, 12, 0) }.timeInMillis
        viewModelScope.launch {
            repository.saveExpense(ExpenseEntity(monthYear = month.toStorageKey(), dateMillis = millis,
                title = title.trim(), amount = amount, centerId = centerId))
            _snackbarMessages.tryEmit("اتسجل المصروف")
        }
    }

    fun deleteExpense(e: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(e)
            _snackbarMessages.tryEmit("اتمسح المصروف")
        }
    }

    fun updatePaymentsSearch(q: String) {
        _paySearch.value = q
    }

    private fun teacherPrefix() = _teacherName.value.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()

    // --- Timetable ---
    val scheduleItems: StateFlow<List<ScheduleItemEntity>> = repository.observeSchedule()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveSchedule(items: List<ScheduleItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach { item ->
                val id = repository.saveSchedule(item)
                val saved = if (item.id == 0L) item.copy(id = id) else item
                withContext(Dispatchers.IO) { Reminders.schedule(getApplication(), saved) }
            }
            val first = items.first()
            val what = if (items.size > 1) "اتحفظت ${items.size} مواعيد (كل ساعة لوحدها)" else "اتحفظ الموعد"
            _snackbarMessages.tryEmit(if (first.remindBefore > 0) "$what، وهينبهك قبلها بـ ${first.remindBefore} دقيقة" else what)
        }
    }

    fun deleteSchedule(item: ScheduleItemEntity) {
        viewModelScope.launch {
            Reminders.cancel(getApplication(), item.id)
            repository.deleteSchedule(item)
            _snackbarMessages.tryEmit("اتمسح الموعد")
        }
    }

    // --- Math library / question bank / exams ---
    val customFormulas: StateFlow<List<CustomFormulaEntity>> = repository.observeCustomFormulas()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val bankQuestions: StateFlow<List<BankQuestionEntity>> = repository.observeBankQuestions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveCustomFormula(f: CustomFormulaEntity) {
        viewModelScope.launch { repository.saveCustomFormula(f); _snackbarMessages.tryEmit(if (f.hidden) "اتشال القانون" else "اتحفظ القانون") }
    }

    fun deleteCustomFormula(f: CustomFormulaEntity) {
        viewModelScope.launch { repository.deleteCustomFormula(f); _snackbarMessages.tryEmit(if (f.replacesKey.isNotEmpty()) "رجع القانون الأصلي" else "اتمسح القانون") }
    }

    fun saveBankQuestion(q: BankQuestionEntity) {
        viewModelScope.launch { repository.saveBankQuestion(q); _snackbarMessages.tryEmit("اتحفظ السؤال") }
    }

    fun deleteBankQuestion(q: BankQuestionEntity) {
        viewModelScope.launch { repository.deleteBankQuestion(q); _snackbarMessages.tryEmit("اتمسح السؤال") }
    }

    fun exportExam(uri: Uri, spec: ExamSpec) {
        val grade = FormulaLibrary.grade(spec.gradeId) ?: return
        val mine = bankQuestions.value
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val versions = ExamBuilder.build(spec, mine)
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                        MathPdf.writeExam(getApplication(), spec, grade.name, _teacherName.value, versions, it)
                    } ?: error("cannot open")
                }.isSuccess
            }
            _snackbarMessages.tryEmit(if (ok) "اتحفظ الامتحان ونموذج الإجابة" else "فشل حفظ الملف")
        }
    }

    fun exportFormulas(uri: Uri, gradeId: String, unitId: String?) {
        val grade = FormulaLibrary.grade(gradeId) ?: return
        val customs = customFormulas.value
        val units = grade.units.filter { unitId == null || it.id == unitId }
            .map { u -> u.name to mergedFormulas(grade, u.id, customs).map { it.first } }
        val title = if (unitId == null) "قوانين ${grade.name}" else "قوانين ${grade.short}: ${units.firstOrNull()?.first.orEmpty()}"
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                        MathPdf.writeFormulas(getApplication(), title, _teacherName.value, units, it)
                    } ?: error("cannot open")
                }.isSuccess
            }
            _snackbarMessages.tryEmit(if (ok) "اتحفظت ورقة القوانين" else "فشل حفظ الملف")
        }
    }

    // --- Settings ---
    fun setTeacherName(name: String) {
        val v = name.trim().ifEmpty { AppPrefs.DEFAULT_TEACHER }
        prefs.teacherName = v
        _teacherName.value = v
    }

    fun setLockEnabled(on: Boolean) {
        prefs.lockEnabled = on
        _lockEnabled.value = on
    }

    // --- Google Drive backup (share sheet) ---
    fun prepareBackupShare(onReady: (Uri) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val dir = File(app.cacheDir, "shared").apply { mkdirs() }
                    dir.listFiles()?.filter { it.name.startsWith("backup") }?.forEach { it.delete() }
                    val file = File(dir, "backup-center-${DayDate.today().toKey()}.json")
                    file.writeText(repository.exportBackupJson(), Charsets.UTF_8)
                    FileProvider.getUriForFile(app, "${app.packageName}.files", file)
                }
            }
            result.onSuccess(onReady).onFailure { _snackbarMessages.tryEmit("تعذّر تجهيز النسخة الاحتياطية") }
        }
    }

    fun markAllPresent() {
        val s = groupDetailState.value
        val groupId = _activeGroupId.value ?: return
        if (s.isLocked) {
            _snackbarMessages.tryEmit("الحصة دي محفوظة. دوس \"تعديل\" الأول")
            return
        }
        val key = s.sessionKey.ifEmpty { _selectedDate.value.toKey() }
        viewModelScope.launch {
            val n = repository.markAllPresent(groupId, key)
            _snackbarMessages.tryEmit(if (n == 0) "كل الطلاب متسجلين بالفعل" else "تم تحضير $n طالب")
        }
    }

    // --- Payments screen filters ---
    fun selectPaymentsCenter(centerId: Long?) {
        _payCenterId.value = centerId
        _payGroupId.value = null
    }

    fun selectPaymentsGroup(groupId: Long?) {
        _payGroupId.value = groupId
    }

    fun selectPaymentsStatus(status: PaymentStatusFilter) {
        _payStatus.value = status
    }

    // --- Excel import ---
    fun inspectImport(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { SheetIO.parseStudents(SheetIO.readRows(getApplication(), uri)) }
            }
            result.onSuccess { list ->
                if (list.isEmpty()) _snackbarMessages.tryEmit("مالقيتش أسماء في الملف")
                else _pendingImport.value = list
            }.onFailure { e ->
                _snackbarMessages.tryEmit(
                    if (e is OldExcelFormatException) "الملف ده Excel قديم (xls). افتحه واحفظه بصيغة xlsx أو CSV وجرّب تاني"
                    else "تعذّر قراءة الملف"
                )
            }
        }
    }

    fun dismissImport() {
        _pendingImport.value = null
    }

    fun confirmImport() {
        val list = _pendingImport.value ?: return
        val groupId = _activeGroupId.value ?: return
        _pendingImport.value = null
        viewModelScope.launch {
            val added = repository.importStudents(groupId, list, _selectedMonth.value.toStorageKey())
            val skipped = list.size - added
            _snackbarMessages.tryEmit(
                if (skipped > 0) "تم إضافة $added طالب (و$skipped موجودين قبل كده)" else "تم إضافة $added طالب"
            )
        }
    }

    // --- Export (Excel / PDF) ---
    private fun writeTable(uri: Uri, table: ExportTable, pdf: Boolean) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        if (pdf) SheetIO.writePdf(getApplication(), table, out) else SheetIO.writeXlsx(table, out)
                    } ?: error("cannot open")
                }
            }
            _snackbarMessages.tryEmit(if (result.isSuccess) "تم حفظ الملف" else "فشل حفظ الملف")
        }
    }

    fun exportGroup(uri: Uri, pdf: Boolean) {
        val s = groupDetailState.value
        val group = s.group ?: return
        val rows = s.exportRows
        var dates = rows.flatMap { it.monthMarks.keys }.toSortedSet().toList()
        if (pdf && dates.size > 16) dates = emptyList() // too many to fit on paper; counts are still shown
        val headers = listOf("م", "الاسم", "ولي الأمر", "الدفع", "المبلغ", "حضور", "غياب") +
            dates.map { DayDate.sessionLabel(it) }
        val weights = listOf(0.6f, 3.4f, 1.8f, 1.1f, 1.1f, 0.8f, 0.8f) + dates.map { 0.7f }
        val body = rows.mapIndexed { i, r ->
            listOf<Any>(
                i + 1,
                r.student.fullName,
                r.student.parentPhone.ifBlank { r.student.studentPhone },
                if (r.isPaid) "دفع" else "لم يدفع",
                if (r.isPaid) r.paidAmount else r.expectedAmount,
                r.monthPresent,
                r.monthAbsent
            ) + dates.map { d ->
                when (r.monthMarks[d]) { "PRESENT" -> "ح"; "ABSENT" -> "غ"; else -> "" }
            }
        }
        val table = ExportTable(
            title = "${group.groupName} — ${s.centerName} • ${s.stageName}",
            subtitle = "${teacherPrefix()}${s.selectedMonth.toArabicDisplay()} • عدد الطلاب ${rows.size} • المواعيد: ${group.scheduleDaysAndTime}",
            headers = headers,
            rows = body,
            weights = weights,
            footer = "المُحصَّل ${Formatters.formatEgp(s.financialSummary.totalCollected)} من ${Formatters.formatEgp(s.financialSummary.totalExpected)} • " +
                "دفع ${s.financialSummary.paidStudentCount} • لم يدفع ${s.financialSummary.unpaidStudentCount}"
        )
        writeTable(uri, table, pdf)
    }

    fun exportPayments(uri: Uri, pdf: Boolean) {
        val s = paymentsState.value
        val scope = buildList {
            s.selectedCenterId?.let { id -> s.centers.firstOrNull { it.id == id }?.name?.let { add(it) } }
            s.selectedGroupId?.let { id -> s.groups.firstOrNull { it.id == id }?.groupName?.let { add(it) } }
        }.ifEmpty { listOf("كل السناتر") }.joinToString(" • ")
        val statusLabel = when (s.status) {
            PaymentStatusFilter.ALL -> ""
            PaymentStatusFilter.PAID -> " • اللي دفعوا بس"
            PaymentStatusFilter.UNPAID -> " • اللي لسه ما دفعوش"
        }
        val table = ExportTable(
            title = "المدفوعات — ${s.selectedMonth.toArabicDisplay()}",
            subtitle = teacherPrefix() + scope + statusLabel,
            headers = listOf("م", "الاسم", "السنتر", "المجموعة", "المطلوب", "المدفوع", "الحالة", "تاريخ الدفع", "شهور متأخرة"),
            rows = s.rows.mapIndexed { i, r ->
                listOf<Any>(
                    i + 1, r.student.fullName, r.centerName, r.groupName, r.expected, r.paid,
                    if (r.isPaid) "دفع" else "لم يدفع",
                    r.paymentDate?.let { Formatters.formatFullDateTime(it).substringBefore(' ') }.orEmpty(),
                    Accounts.monthsLabel(r.debts.map { it.month }, s.selectedMonth)
                )
            },
            weights = listOf(0.6f, 3.2f, 1.7f, 1.9f, 1.1f, 1.1f, 1f, 1.4f, 1.2f),
            footer = "المُحصَّل ${Formatters.formatEgp(s.totalCollected)} من ${Formatters.formatEgp(s.totalExpected)} • " +
                "دفع ${s.paidCount} • لم يدفع ${s.unpaidCount} • المصروفات ${Formatters.formatEgp(s.totalExpenses)} • الصافي ${Formatters.formatEgp(s.net)}"
        )
        writeTable(uri, table, pdf)
    }

    fun selectCenterFilter(centerId: Long?) {
        _selectedCenterId.value = centerId
        _selectedGroupFilterId.value = null
    }

    fun selectStageFilter(stageId: Long?) {
        _selectedStageId.value = stageId
        _selectedGroupFilterId.value = null
    }

    fun selectGroupFinanceFilter(groupId: Long?) {
        _selectedGroupFilterId.value = if (_selectedGroupFilterId.value == groupId) null else groupId
    }

    fun openGroup(groupId: Long) {
        if (_selectedDate.value.monthYear() != _selectedMonth.value) {
            _selectedDate.value = DayDate.defaultFor(_selectedMonth.value)
        }
        if (_activeGroupId.value != groupId) {
            _activeGroupId.value = groupId
            _groupSearchQuery.value = ""
            _groupStudentFilter.value = GroupStudentFilter.ACTIVE_ALL
        }
        viewModelScope.launch {
            repository.ensureMonthlyRecordsForActiveStudents(_selectedMonth.value.toStorageKey())
        }
    }

    fun updateGroupSearchQuery(query: String) {
        _groupSearchQuery.value = query
    }

    fun selectGroupStudentFilter(filter: GroupStudentFilter) {
        _groupStudentFilter.value = filter
    }

    // --- Centers & Grade Stages Actions ---
    fun addCenter(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCenter(name)
            _snackbarMessages.tryEmit("تم إضافة السنتر بنجاح")
        }
    }

    fun updateCenter(center: CenterEntity) {
        if (center.name.isBlank()) return
        viewModelScope.launch {
            repository.updateCenter(center)
            _snackbarMessages.tryEmit("تم تعديل اسم السنتر")
        }
    }

    fun deleteCenter(center: CenterEntity) {
        viewModelScope.launch {
            repository.deleteCenter(center)
            if (_selectedCenterId.value == center.id) _selectedCenterId.value = null
            _snackbarMessages.tryEmit("تم حذف السنتر")
        }
    }

    fun addGradeStage(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addGradeStage(name)
            _snackbarMessages.tryEmit("تم إضافة المرحلة الدراسية")
        }
    }

    fun updateGradeStage(stage: GradeStageEntity) {
        if (stage.name.isBlank()) return
        viewModelScope.launch {
            repository.updateGradeStage(stage)
            _snackbarMessages.tryEmit("تم تعديل المرحلة الدراسية")
        }
    }

    fun deleteGradeStage(stage: GradeStageEntity) {
        viewModelScope.launch {
            repository.deleteGradeStage(stage)
            if (_selectedStageId.value == stage.id) _selectedStageId.value = null
            _snackbarMessages.tryEmit("تم حذف المرحلة الدراسية")
        }
    }

    // --- Study Groups Actions ---
    fun saveStudyGroup(group: StudyGroupEntity) {
        viewModelScope.launch {
            repository.saveStudyGroup(group, _selectedMonth.value.toStorageKey())
            _snackbarMessages.tryEmit(
                if (group.id == 0L) "تم إنشاء المجموعة بنجاح" else "تم تحديث بيانات المجموعة"
            )
        }
    }

    fun deleteStudyGroup(group: StudyGroupEntity) {
        viewModelScope.launch {
            repository.deleteStudyGroup(group)
            _snackbarMessages.tryEmit("تم حذف المجموعة")
        }
    }

    // --- Exams ---
    fun exams(groupId: Long): kotlinx.coroutines.flow.Flow<List<ExamEntity>> = repository.observeExams(groupId)
    fun examResults(groupId: Long): kotlinx.coroutines.flow.Flow<List<ExamResultEntity>> = repository.observeExamResults(groupId)

    fun saveExam(exam: ExamEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveExam(exam)
            onSaved(if (exam.id != 0L) exam.id else id)
        }
    }

    fun deleteExam(exam: ExamEntity) {
        viewModelScope.launch {
            repository.deleteExam(exam)
            _snackbarMessages.tryEmit("اتمسح \"${exam.title}\"")
        }
    }

    fun setExamResult(examId: Long, studentId: Long, state: String?, score: Double?) {
        viewModelScope.launch { repository.setExamResult(examId, studentId, state, score) }
    }

    /** Unpaid students of [groupId] in [month]. */
    suspend fun unpaidInMonth(groupId: Long, month: MonthYear): List<MonthlyRecordEntity> =
        repository.unpaidInMonth(groupId, month.toStorageKey())

    fun resetGroup(groupId: Long, month: MonthYear?, attendance: Boolean, payments: Boolean, exams: Boolean) {
        viewModelScope.launch {
            repository.resetGroup(groupId, month?.toStorageKey(), attendance, payments, exams)
            repository.ensureMonthlyRecordsForActiveStudents(_selectedMonth.value.toStorageKey())
            _snackbarMessages.tryEmit(if (month == null) "اتصفّرت المجموعة" else "اتصفّر شهر ${month.toArabicDisplay()}")
        }
    }

    fun promoteGroup(group: StudyGroupEntity, newName: String, newStageId: Long, wipeHistory: Boolean) {
        viewModelScope.launch {
            repository.promoteGroup(group, newName, newStageId, wipeHistory)
            repository.ensureMonthlyRecordsForActiveStudents(_selectedMonth.value.toStorageKey())
            _snackbarMessages.tryEmit("المجموعة بقت \"$newName\"")
        }
    }

    fun moveStudents(studentIds: List<Long>, fromGroupId: Long, toGroupId: Long, toName: String) {
        viewModelScope.launch {
            val n = repository.moveStudents(studentIds, fromGroupId, toGroupId, _selectedMonth.value.toStorageKey())
            _snackbarMessages.tryEmit("اتنقل $n طالب لمجموعة \"$toName\"")
        }
    }

    // --- Students & Siblings Actions ---
    suspend fun loadStudentForEdit(studentId: Long): Pair<StudentEntity?, List<StudentEntity>> {
        val student = repository.getStudentById(studentId) ?: return null to emptyList()
        val siblings = repository.getLinkedSiblings(student)
        return student to siblings
    }

    fun saveStudent(
        existingStudentId: Long?,
        groupId: Long,
        fullName: String,
        studentPhone: String,
        parentPhone: String,
        notes: String,
        status: StudentStatus,
        selectedSiblingId: Long?,
        siblingDiscountAmount: Double,
        applyDiscountToSelectedSibling: Boolean,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            repository.saveStudentWithSibling(
                existingStudentId = existingStudentId,
                groupId = groupId,
                fullName = fullName,
                studentPhone = studentPhone,
                parentPhone = parentPhone,
                notes = notes,
                status = status,
                selectedSiblingId = selectedSiblingId,
                siblingDiscountAmount = siblingDiscountAmount,
                applyDiscountToSelectedSibling = applyDiscountToSelectedSibling,
                currentMonthYear = _selectedMonth.value.toStorageKey()
            )
            _snackbarMessages.tryEmit(
                if (existingStudentId == null) "تم إضافة الطالب بنجاح" else "تم حفظ تعديلات الطالب"
            )
            onSaved()
        }
    }

    fun toggleStudentSuspension(student: StudentEntity) {
        viewModelScope.launch {
            val wasActive = student.status == StudentStatus.ACTIVE
            repository.toggleStudentStatus(student, _selectedMonth.value.toStorageKey())
            _snackbarMessages.tryEmit(
                if (wasActive) "تم تعليق الطالب ${student.fullName}"
                else "تم إعادة تفعيل الطالب ${student.fullName}"
            )
        }
    }

    fun deleteStudent(student: StudentEntity) {
        viewModelScope.launch {
            repository.deleteStudent(student)
            _snackbarMessages.tryEmit("تم حذف الطالب")
        }
    }

    // --- Payment & Attendance Actions ---
    fun setSingleStudentPaid(studentId: Long, isPaid: Boolean, studentName: String) {
        viewModelScope.launch {
            repository.setStudentPaid(studentId, _selectedMonth.value.toStorageKey(), isPaid)
            _snackbarMessages.tryEmit(
                if (isPaid) "تم تسجيل الدفع للطالب $studentName"
                else "تم إلغاء حالة الدفع للطالب $studentName"
            )
        }
    }

    fun markAllSiblingsPaid(siblingGroupId: String) {
        viewModelScope.launch {
            val count = repository.markAllLinkedSiblingsPaid(
                siblingGroupId = siblingGroupId,
                monthYear = _selectedMonth.value.toStorageKey()
            )
            _snackbarMessages.tryEmit("تم تسجيل الدفع للأخوات معاً ($count طلاب)")
        }
    }

    fun cycleSession(studentId: Long, sessionIndex: Int) {
        viewModelScope.launch {
            repository.cycleSessionState(studentId, _selectedMonth.value.toStorageKey(), sessionIndex)
        }
    }

    // --- Local JSON Backup & Restore (SAF) ---
    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = repository.exportBackupJson()
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("تعذّر فتح ملف التصدير")
                }
            }
            if (result.isSuccess) {
                _snackbarMessages.tryEmit("تم تصدير النسخة الاحتياطية بنجاح")
            } else {
                _snackbarMessages.tryEmit("فشل تصدير النسخة الاحتياطية")
            }
        }
    }

    fun inspectBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val json = getApplication<Application>().contentResolver
                        .openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("تعذّر قراءة الملف")
                    repository.parseBackupJson(json).getOrThrow()
                }
            }
            parsed.onSuccess { payload ->
                _pendingRestorePayload.value = payload
            }.onFailure {
                _snackbarMessages.tryEmit("ملف النسخة الاحتياطية غير صالح")
            }
        }
    }

    fun dismissPendingRestore() {
        _pendingRestorePayload.value = null
    }

    fun confirmRestoreBackup() {
        val payload = _pendingRestorePayload.value ?: return
        _pendingRestorePayload.value = null
        viewModelScope.launch {
            val result = runCatching {
                repository.restoreBackup(payload)
                repository.ensureMonthlyRecordsForActiveStudents(_selectedMonth.value.toStorageKey())
            }
            if (result.isSuccess) {
                _selectedCenterId.value = null
                _selectedStageId.value = null
                _selectedGroupFilterId.value = null
                _snackbarMessages.tryEmit("تمت استعادة البيانات بنجاح")
            } else {
                _snackbarMessages.tryEmit("حدث خطأ أثناء استعادة النسخة الاحتياطية")
            }
        }
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LedgerViewModel(application) as T
        }
    }
}

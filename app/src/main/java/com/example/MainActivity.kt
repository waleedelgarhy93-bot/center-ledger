package com.example

import android.os.Bundle
import android.app.KeyguardManager
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.util.AppPrefs
import com.example.util.License
import com.example.util.LicenseState
import com.example.ui.screens.ActivationScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.LibraryScreen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GroupDetailScreen
import com.example.ui.screens.ManageTaxonomyScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.StudentFormScreen
import com.example.ui.theme.CenterLedgerTheme
import com.example.ui.viewmodel.LedgerViewModel

private object Routes {
    const val DASHBOARD = "dashboard"
    const val GROUP_DETAIL = "group/{groupId}"
    const val STUDENT_FORM = "student_form/{groupId}?studentId={studentId}"
    const val MANAGE_TAXONOMY = "manage_taxonomy"
    const val BACKUP_RESTORE = "backup_restore"
    const val PAYMENTS = "payments"
    const val ACTIVATION = "activation"
    const val SCHEDULE = "schedule"
    const val LIBRARY = "library"
    const val EXAMS = "exams/{groupId}"
    fun exams(groupId: Long) = "exams/$groupId"

    fun groupDetail(groupId: Long) = "group/$groupId"
    fun studentForm(groupId: Long, studentId: Long? = null): String =
        if (studentId != null) "student_form/$groupId?studentId=$studentId"
        else "student_form/$groupId?studentId=-1"
}

class MainActivity : FragmentActivity() {

    private var unlocked by mutableStateOf(false)
    private var lockRequired by mutableStateOf(true)
    private var deviceHasNoLock by mutableStateOf(false)
    private var backgroundAt = 0L
    private var license by mutableStateOf<LicenseState>(LicenseState.NotNeeded)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        unlocked = savedInstanceState?.getBoolean(KEY_UNLOCKED) ?: false
        lockRequired = AppPrefs(this).lockEnabled
        license = License.state(this)
        setContent {
            CenterLedgerTheme {
                if (!lockRequired || unlocked) {
                    if (!License.canUse(license)) {
                        ActivationScreen(state = license, onActivated = { license = License.state(this) }, onBack = null)
                    } else {
                        CenterLedgerApp(
                            onLockSettingChanged = { lockRequired = it; if (!it) unlocked = true },
                            license = license,
                            onLicenseChanged = { license = License.state(this) }
                        )
                    }
                } else {
                    LockScreen(noDeviceLock = deviceHasNoLock, onUnlock = ::authenticate, onOpenAnyway = { unlocked = true })
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_UNLOCKED, unlocked)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) backgroundAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        lockRequired = AppPrefs(this).lockEnabled
        license = License.state(this)
        // Lock again after a minute in the background
        if (backgroundAt > 0 && SystemClock.elapsedRealtime() - backgroundAt > 60_000) unlocked = false
        backgroundAt = 0
    }

    private fun authenticate() {
        val keyguard = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        if (!keyguard.isDeviceSecure) {
            deviceHasNoLock = true
            return
        }
        deviceHasNoLock = false
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlocked = true
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.app_name))
            .setSubtitle("افتح بالبصمة أو رمز قفل الموبايل")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }

    private companion object {
        const val KEY_UNLOCKED = "unlocked"
    }
}

@Composable
private fun LockScreen(noDeviceLock: Boolean, onUnlock: () -> Unit, onOpenAnyway: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            val teacher = AppPrefs(LocalContext.current).teacherName
            if (teacher.isNotBlank()) {
                Text(teacher, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (noDeviceLock) {
                Text(
                    "الموبايل مالوش بصمة ولا رمز قفل، فالتطبيق مش هيقدر يتقفل.\nاعمل قفل للموبايل من إعدادات الموبايل ← الأمان.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(onClick = onOpenAnyway) { Text("افتح دلوقتي") }
            } else {
                Button(onClick = onUnlock, modifier = Modifier.height(52.dp)) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("افتح التطبيق")
                }
            }
        }
    }
}

@Composable
private fun CenterLedgerApp(
    onLockSettingChanged: (Boolean) -> Unit,
    license: LicenseState,
    onLicenseChanged: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: LedgerViewModel = viewModel(
        factory = LedgerViewModel.Factory(context.applicationContext as android.app.Application)
    )
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val voiceUnavailableText = stringResource(R.string.voice_unavailable)

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val groupDetailState by viewModel.groupDetailState.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestorePayload.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
    val teacherName by viewModel.teacherName.collectAsStateWithLifecycle()
    val scheduleItems by viewModel.scheduleItems.collectAsStateWithLifecycle()
    val nextAppointment = remember(scheduleItems) {
        val now = System.currentTimeMillis()
        scheduleItems.mapNotNull { item -> com.example.util.Reminders.nextStart(item, now - item.durationMinutes * 60_000L)?.let { it to item } }
            .filter { (start, item) -> start + item.durationMinutes * 60_000L > now }
            .minByOrNull { it.first }
            ?.let { (start, item) ->
                val day = com.example.util.DayDate.from(java.util.Calendar.getInstance().apply { timeInMillis = start })
                val today = com.example.util.DayDate.today()
                val dayLabel = when (day) {
                    today -> "النهاردة"
                    today.plusDays(1) -> "بكرة"
                    else -> day.toArabicDisplay().substringBefore(' ')
                }
                "${item.title} — $dayLabel ${com.example.util.Reminders.timeLabel(item.startMinute)}"
            }
    }
    var paymentsTab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    val monthsDialog: @Composable (com.example.data.model.StudentEntity, () -> Unit) -> Unit = { st, close ->
        val months by remember(st.id) { viewModel.studentMonths(st.id) }.collectAsStateWithLifecycle(null)
        val shown by viewModel.selectedMonth.collectAsStateWithLifecycle()
        months?.let { list ->
            com.example.ui.screens.StudentMonthsDialog(
                student = st, records = list, shown = shown,
                onPaid = { m, paid -> viewModel.setMonthPaid(st.id, m, paid) },
                onPayAll = { viewModel.payMonths(st.id, it) },
                onWaive = { viewModel.waiveMonth(st.id, it) },
                onDismiss = close
            )
        }
    }
    val lockEnabled by viewModel.lockEnabled.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.DASHBOARD
    ) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                state = dashboardState,
                snackbarHostState = snackbarHostState,
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth,
                onResetCurrentMonth = viewModel::resetToCurrentMonth,
                onSelectCenter = viewModel::selectCenterFilter,
                onSelectStage = viewModel::selectStageFilter,
                onSelectGroupFinanceFilter = viewModel::selectGroupFinanceFilter,
                onOpenGroup = { groupId ->
                    viewModel.openGroup(groupId)
                    navController.navigate(Routes.groupDetail(groupId))
                },
                onSaveGroup = viewModel::saveStudyGroup,
                onDeleteGroup = viewModel::deleteStudyGroup,
                onOpenManageTaxonomy = { navController.navigate(Routes.MANAGE_TAXONOMY) },
                onOpenBackupRestore = { navController.navigate(Routes.BACKUP_RESTORE) },
                onOpenPayments = { paymentsTab = 0; navController.navigate(Routes.PAYMENTS) },
                onOpenDebts = {
                    // same center / group as the dashboard
                    viewModel.selectPaymentsCenter(dashboardState.selectedCenterId)
                    viewModel.selectPaymentsGroup(dashboardState.selectedGroupFilterId)
                    viewModel.updatePaymentsSearch("")
                    paymentsTab = 2
                    navController.navigate(Routes.PAYMENTS)
                },
                onOpenMonth = viewModel::openMonth,
                teacherName = teacherName,
                lockEnabled = lockEnabled,
                licenseBanner = when (license) {
                    is LicenseState.Trial -> "نسخة تجريبية: باقي ${license.daysLeft} يوم"
                    is LicenseState.Active -> if (license.daysLeft <= 7) "الاشتراك هيخلص بعد ${license.daysLeft} يوم" else null
                    else -> null
                },
                onOpenActivation = if (com.example.BuildConfig.LICENSED) {
                    { navController.navigate(Routes.ACTIVATION) }
                } else null,
                onOpenSchedule = { navController.navigate(Routes.SCHEDULE) },
                onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
                nextAppointment = nextAppointment,
                onSaveSettings = { name, lock ->
                    viewModel.setTeacherName(name)
                    viewModel.setLockEnabled(lock)
                    onLockSettingChanged(lock)
                }
            )
        }

        composable(Routes.SCHEDULE) {
            ScheduleScreen(
                items = scheduleItems,
                groups = dashboardState.allGroups,
                snackbarHostState = snackbarHostState,
                onNavigateBack = { navController.popBackStack() },
                onSave = viewModel::saveSchedule,
                onDelete = viewModel::deleteSchedule,
                teacher = teacherName,
                onMessage = viewModel::emitMessage,
                onOpenGroup = { gid ->
                    viewModel.openGroup(gid)
                    navController.navigate(Routes.groupDetail(gid))
                }
            )
        }

        composable(Routes.LIBRARY) {
            val customFormulas by viewModel.customFormulas.collectAsStateWithLifecycle()
            val bankQuestions by viewModel.bankQuestions.collectAsStateWithLifecycle()
            LibraryScreen(
                customFormulas = customFormulas,
                bankQuestions = bankQuestions,
                snackbarHostState = snackbarHostState,
                onNavigateBack = { navController.popBackStack() },
                onSaveFormula = viewModel::saveCustomFormula,
                onDeleteFormula = viewModel::deleteCustomFormula,
                onSaveQuestion = viewModel::saveBankQuestion,
                onDeleteQuestion = viewModel::deleteBankQuestion,
                onExportFormulas = viewModel::exportFormulas,
                onExportExam = viewModel::exportExam
            )
        }

        composable(Routes.ACTIVATION) {
            ActivationScreen(state = license, onActivated = onLicenseChanged, onBack = { navController.popBackStack() })
        }

        composable(Routes.PAYMENTS) {
            val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
            PaymentsScreen(
                state = paymentsState,
                snackbarHostState = snackbarHostState,
                onNavigateBack = { navController.popBackStack() },
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth,
                onResetCurrentMonth = viewModel::resetToCurrentMonth,
                onSelectCenter = viewModel::selectPaymentsCenter,
                onSelectGroup = viewModel::selectPaymentsGroup,
                onSelectStatus = viewModel::selectPaymentsStatus,
                onSetPaid = viewModel::setSingleStudentPaid,
                onExport = viewModel::exportPayments,
                onSearch = viewModel::updatePaymentsSearch,
                onAddExpense = viewModel::addExpense,
                onDeleteExpense = viewModel::deleteExpense,
                initialTab = paymentsTab,
                teacher = teacherName,
                onOpenMonth = viewModel::openMonth,
                onMessage = viewModel::emitMessage,
                monthsDialog = monthsDialog,
                missingDialog = { close ->
                    val missing by viewModel.missingMonths.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { viewModel.loadMissingMonths() }
                    com.example.ui.screens.MissingMonthsDialog(
                        months = missing,
                        centerId = paymentsState.selectedCenterId,
                        groupId = paymentsState.selectedGroupId,
                        onFill = viewModel::fillMissingMonth,
                        onDismiss = close
                    )
                }
            )
        }

        composable(
            route = Routes.GROUP_DETAIL,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType })
        ) { backStackEntry ->
            val groupId = backStackEntry.arguments?.getLong("groupId") ?: 0L
            LaunchedEffect(groupId) {
                viewModel.openGroup(groupId)
            }

            GroupDetailScreen(
                state = groupDetailState,
                centers = dashboardState.centers,
                stages = dashboardState.stages,
                snackbarHostState = snackbarHostState,
                onNavigateBack = { navController.popBackStack() },
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth,
                onResetCurrentMonth = viewModel::resetToCurrentMonth,
                onSearchQueryChange = viewModel::updateGroupSearchQuery,
                onSelectFilter = viewModel::selectGroupStudentFilter,
                onAddStudent = {
                    navController.navigate(Routes.studentForm(groupId))
                },
                onEditStudent = { studentId ->
                    navController.navigate(Routes.studentForm(groupId, studentId))
                },
                onSaveGroup = viewModel::saveStudyGroup,
                onToggleStudentSuspension = viewModel::toggleStudentSuspension,
                onDeleteStudent = viewModel::deleteStudent,
                onSetSingleStudentPaid = viewModel::setSingleStudentPaid,
                onMarkAllSiblingsPaid = viewModel::markAllSiblingsPaid,
                onShiftDay = viewModel::shiftDay,
                onPickDate = viewModel::selectDate,
                onToday = viewModel::goToToday,
                onMarkAttendance = viewModel::markAttendance,
                onMarkAllPresent = viewModel::markAllPresent,
                onDeleteGroup = viewModel::deleteStudyGroup,
                pendingImport = pendingImport,
                onImportUri = viewModel::inspectImport,
                onConfirmImport = viewModel::confirmImport,
                onDismissImport = viewModel::dismissImport,
                onExport = viewModel::exportGroup,
                onSaveSession = viewModel::saveSession,
                onSelectSession = viewModel::selectSession,
                onNewSession = viewModel::newSession,
                onUnlockSession = viewModel::unlockSession,
                onOpenSession = viewModel::openSession,
                onDeleteSession = viewModel::deleteSession,
                onVoiceUnavailable = { viewModel.emitMessage(voiceUnavailableText) },
                allGroups = dashboardState.allGroups,
                teacher = teacherName,
                onOpenExams = { navController.navigate(Routes.exams(groupId)) },
                loadUnpaid = { m -> viewModel.unpaidInMonth(groupId, m) },
                onResetGroup = { all, att, pay, ex ->
                    viewModel.resetGroup(groupId, if (all) null else groupDetailState.selectedMonth, att, pay, ex)
                },
                onPromoteGroup = { name, stage, wipe -> groupDetailState.group?.let { viewModel.promoteGroup(it, name, stage, wipe) } },
                onMoveStudents = { ids, target -> viewModel.moveStudents(ids, groupId, target.group.id, target.group.groupName) },
                onChargeOpenMonth = { viewModel.chargeOpenMonth(groupId) },
                monthsDialog = monthsDialog
            )
        }

        composable(
            route = Routes.EXAMS,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType })
        ) { backStackEntry ->
            val groupId = backStackEntry.arguments?.getLong("groupId") ?: 0L
            val exams by remember(groupId) { viewModel.exams(groupId) }.collectAsStateWithLifecycle(emptyList())
            val results by remember(groupId) { viewModel.examResults(groupId) }.collectAsStateWithLifecycle(emptyList())
            com.example.ui.screens.ExamsScreen(
                groupName = groupDetailState.group?.groupName.orEmpty(),
                students = groupDetailState.exportRows.map { it.student },
                exams = exams,
                results = results,
                teacher = teacherName,
                onBack = { navController.popBackStack() },
                onSaveExam = { e, done -> viewModel.saveExam(e, done) },
                onDeleteExam = viewModel::deleteExam,
                onSetResult = viewModel::setExamResult,
                groupId = groupId
            )
        }

        composable(
            route = Routes.STUDENT_FORM,
            arguments = listOf(
                navArgument("groupId") { type = NavType.LongType },
                navArgument("studentId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { backStackEntry ->
            val groupId = backStackEntry.arguments?.getLong("groupId") ?: 0L
            val rawStudentId = backStackEntry.arguments?.getLong("studentId") ?: -1L
            val editingStudentId = rawStudentId.takeIf { it > 0L }

            StudentFormScreen(
                initialGroupId = groupId,
                editingStudentId = editingStudentId,
                allGroups = dashboardState.allGroups,
                allStudentsWithContext = dashboardState.allStudentsWithContext,
                loadStudent = viewModel::loadStudentForEdit,
                onNavigateBack = { navController.popBackStack() },
                onSave = { existingId, targetGroupId, name, stPhone, pPhone, notes, status, siblingId, discount, applyToSibling ->
                    viewModel.saveStudent(
                        existingStudentId = existingId,
                        groupId = targetGroupId,
                        fullName = name,
                        studentPhone = stPhone,
                        parentPhone = pPhone,
                        notes = notes,
                        status = status,
                        selectedSiblingId = siblingId,
                        siblingDiscountAmount = discount,
                        applyDiscountToSelectedSibling = applyToSibling,
                        onSaved = { navController.popBackStack() }
                    )
                },
                onVoiceUnavailable = { viewModel.emitMessage(voiceUnavailableText) }
            )
        }

        composable(Routes.MANAGE_TAXONOMY) {
            ManageTaxonomyScreen(
                centers = dashboardState.centers,
                stages = dashboardState.stages,
                allGroups = dashboardState.allGroups,
                snackbarHostState = snackbarHostState,
                onNavigateBack = { navController.popBackStack() },
                onAddCenter = viewModel::addCenter,
                onUpdateCenter = viewModel::updateCenter,
                onDeleteCenter = viewModel::deleteCenter,
                onAddStage = viewModel::addGradeStage,
                onUpdateStage = viewModel::updateGradeStage,
                onDeleteStage = viewModel::deleteGradeStage,
                onVoiceUnavailable = { viewModel.emitMessage(voiceUnavailableText) }
            )
        }

        composable(Routes.BACKUP_RESTORE) {
            BackupRestoreScreen(
                dashboardState = dashboardState,
                pendingRestore = pendingRestore,
                snackbarHostState = snackbarHostState,
                onNavigateBack = { navController.popBackStack() },
                onExportUri = viewModel::exportBackupToUri,
                onInspectImportUri = viewModel::inspectBackupFromUri,
                onConfirmRestore = viewModel::confirmRestoreBackup,
                onDismissRestore = viewModel::dismissPendingRestore,
                onShareToDrive = {
                    viewModel.prepareBackupShare { uri ->
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            putExtra(android.content.Intent.EXTRA_SUBJECT, uri.lastPathSegment)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(android.content.Intent.createChooser(send, "ارفع النسخة على Google Drive"))
                    }
                }
            )
        }
    }
}

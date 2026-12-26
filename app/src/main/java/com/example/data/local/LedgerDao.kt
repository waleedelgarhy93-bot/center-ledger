package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AttendanceEntity
import com.example.data.model.CenterEntity
import com.example.data.model.ClassSessionEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.ScheduleItemEntity
import com.example.data.model.BankQuestionEntity
import com.example.data.model.CustomFormulaEntity
import com.example.data.model.ExamEntity
import com.example.data.model.ExamResultEntity
import com.example.data.model.GradeStageEntity
import com.example.data.model.MonthlyRecordEntity
import com.example.data.model.MonthMoney
import com.example.data.model.StudentEntity
import com.example.data.model.StudentStatus
import com.example.data.model.StudyGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {

    // --- Centers ---
    @Query("SELECT * FROM centers ORDER BY id ASC")
    fun observeCenters(): Flow<List<CenterEntity>>

    @Query("SELECT * FROM centers ORDER BY id ASC")
    suspend fun getAllCenters(): List<CenterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCenter(center: CenterEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCenters(centers: List<CenterEntity>)

    @Update
    suspend fun updateCenter(center: CenterEntity)

    @Delete
    suspend fun deleteCenter(center: CenterEntity)

    @Query("DELETE FROM centers")
    suspend fun clearCenters()

    // --- Grade Stages ---
    @Query("SELECT * FROM grade_stages ORDER BY sortOrder ASC, id ASC")
    fun observeGradeStages(): Flow<List<GradeStageEntity>>

    @Query("SELECT * FROM grade_stages ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllGradeStages(): List<GradeStageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGradeStage(stage: GradeStageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGradeStages(stages: List<GradeStageEntity>)

    @Update
    suspend fun updateGradeStage(stage: GradeStageEntity)

    @Delete
    suspend fun deleteGradeStage(stage: GradeStageEntity)

    @Query("DELETE FROM grade_stages")
    suspend fun clearGradeStages()

    // --- Study Groups ---
    @Query("SELECT * FROM study_groups ORDER BY centerId ASC, gradeStageId ASC, id ASC")
    fun observeStudyGroups(): Flow<List<StudyGroupEntity>>

    @Query("SELECT * FROM study_groups WHERE id = :groupId LIMIT 1")
    fun observeStudyGroupById(groupId: Long): Flow<StudyGroupEntity?>

    @Query("SELECT * FROM study_groups WHERE id = :groupId LIMIT 1")
    suspend fun getStudyGroupById(groupId: Long): StudyGroupEntity?

    @Query("SELECT * FROM study_groups ORDER BY id ASC")
    suspend fun getAllStudyGroups(): List<StudyGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyGroup(group: StudyGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyGroups(groups: List<StudyGroupEntity>)

    @Update
    suspend fun updateStudyGroup(group: StudyGroupEntity)

    @Delete
    suspend fun deleteStudyGroup(group: StudyGroupEntity)

    @Query("DELETE FROM study_groups")
    suspend fun clearStudyGroups()

    // --- Students ---
    @Query("SELECT * FROM students ORDER BY fullName ASC")
    fun observeAllStudents(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE groupId = :groupId ORDER BY fullName ASC")
    fun observeStudentsByGroup(groupId: Long): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE id = :studentId LIMIT 1")
    suspend fun getStudentById(studentId: Long): StudentEntity?

    @Query("SELECT * FROM students WHERE status = :status")
    suspend fun getStudentsByStatus(status: StudentStatus): List<StudentEntity>

    @Query("SELECT * FROM students WHERE siblingGroupId = :siblingGroupId ORDER BY fullName ASC")
    suspend fun getStudentsBySiblingGroup(siblingGroupId: String): List<StudentEntity>

    @Query("SELECT * FROM students ORDER BY id ASC")
    suspend fun getAllStudents(): List<StudentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<StudentEntity>)

    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Delete
    suspend fun deleteStudent(student: StudentEntity)

    @Query("DELETE FROM students")
    suspend fun clearStudents()

    // --- Monthly Records ---
    @Query("SELECT * FROM monthly_records WHERE monthYear = :monthYear")
    fun observeMonthlyRecordsByMonth(monthYear: String): Flow<List<MonthlyRecordEntity>>

    @Query("SELECT * FROM monthly_records WHERE groupId = :groupId AND monthYear = :monthYear")
    fun observeMonthlyRecordsByGroupAndMonth(groupId: Long, monthYear: String): Flow<List<MonthlyRecordEntity>>

    @Query("SELECT * FROM monthly_records WHERE studentId = :studentId AND monthYear = :monthYear LIMIT 1")
    suspend fun getMonthlyRecord(studentId: Long, monthYear: String): MonthlyRecordEntity?

    @Query("SELECT * FROM monthly_records WHERE monthYear = :monthYear")
    suspend fun getMonthlyRecordsForMonth(monthYear: String): List<MonthlyRecordEntity>

    /** Every month of every student, money only. */
    @Query("SELECT id, studentId, monthYear, isPaid, expectedAmount, paidAmount, paymentDate FROM monthly_records")
    fun observeMonthMoney(): Flow<List<MonthMoney>>

    @Query("SELECT id, studentId, monthYear, isPaid, expectedAmount, paidAmount, paymentDate FROM monthly_records")
    suspend fun getMonthMoney(): List<MonthMoney>

    @Query("DELETE FROM monthly_records WHERE id IN (:ids)")
    suspend fun deleteMonthlyRecords(ids: List<Long>)

    @Query("SELECT * FROM monthly_records ORDER BY id ASC")
    suspend fun getAllMonthlyRecords(): List<MonthlyRecordEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMonthlyRecordIgnore(record: MonthlyRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMonthlyRecordsReplace(records: List<MonthlyRecordEntity>)

    @Update
    suspend fun updateMonthlyRecord(record: MonthlyRecordEntity)

    @Query("DELETE FROM monthly_records")
    suspend fun clearMonthlyRecords()

    // --- Daily attendance ---
    @Query("SELECT * FROM attendance WHERE dateKey BETWEEN :fromKey AND :toKey")
    fun observeAttendanceBetween(fromKey: String, toKey: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE studentId = :studentId AND dateKey = :dateKey LIMIT 1")
    suspend fun getAttendance(studentId: Long, dateKey: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(entry: AttendanceEntity)

    @Query("DELETE FROM attendance WHERE studentId = :studentId AND dateKey = :dateKey")
    suspend fun deleteAttendance(studentId: Long, dateKey: String)

    @Query("SELECT * FROM attendance ORDER BY id ASC")
    suspend fun getAllAttendance(): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendanceList(entries: List<AttendanceEntity>)

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    @Query("DELETE FROM attendance WHERE groupId = :groupId AND dateKey = :key")
    suspend fun deleteAttendanceForSession(groupId: Long, key: String)

    // --- Saved sessions ---
    @Query("SELECT * FROM class_sessions WHERE groupId = :groupId ORDER BY sessionKey DESC")
    fun observeSessions(groupId: Long): Flow<List<ClassSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: ClassSessionEntity)

    @Query("DELETE FROM class_sessions WHERE groupId = :groupId AND sessionKey = :key")
    suspend fun deleteSession(groupId: Long, key: String)

    @Query("SELECT * FROM class_sessions ORDER BY id ASC")
    suspend fun getAllSessions(): List<ClassSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(list: List<ClassSessionEntity>)

    @Query("DELETE FROM class_sessions")
    suspend fun clearSessions()

    // --- Expenses ---
    @Query("SELECT * FROM expenses WHERE monthYear = :monthYear ORDER BY dateMillis DESC")
    fun observeExpenses(monthYear: String): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM expenses ORDER BY id ASC")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(list: List<ExpenseEntity>)

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    // --- Timetable ---
    @Query("SELECT * FROM schedule_items ORDER BY startMinute ASC")
    fun observeSchedule(): Flow<List<ScheduleItemEntity>>

    @Query("SELECT * FROM schedule_items")
    suspend fun getAllSchedule(): List<ScheduleItemEntity>

    @Query("SELECT * FROM schedule_items WHERE id = :id LIMIT 1")
    suspend fun getScheduleItem(id: Long): ScheduleItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(item: ScheduleItemEntity): Long

    @Delete
    suspend fun deleteSchedule(item: ScheduleItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleList(list: List<ScheduleItemEntity>)

    @Query("DELETE FROM schedule_items")
    suspend fun clearSchedule()

    // --- Question bank (teacher's own questions) ---
    @Query("SELECT * FROM bank_questions ORDER BY id DESC")
    fun observeBankQuestions(): Flow<List<BankQuestionEntity>>

    @Query("SELECT * FROM bank_questions")
    suspend fun getAllBankQuestions(): List<BankQuestionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankQuestion(q: BankQuestionEntity): Long

    @Delete
    suspend fun deleteBankQuestion(q: BankQuestionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBankQuestions(list: List<BankQuestionEntity>)

    @Query("DELETE FROM bank_questions")
    suspend fun clearBankQuestions()

    // --- Teacher's own formulas ---
    @Query("SELECT * FROM custom_formulas")
    fun observeCustomFormulas(): Flow<List<CustomFormulaEntity>>

    @Query("SELECT * FROM custom_formulas")
    suspend fun getAllCustomFormulas(): List<CustomFormulaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomFormula(f: CustomFormulaEntity): Long

    @Delete
    suspend fun deleteCustomFormula(f: CustomFormulaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomFormulas(list: List<CustomFormulaEntity>)

    @Query("DELETE FROM custom_formulas")
    suspend fun clearCustomFormulas()

    // --- Exams ---
    @Query("SELECT * FROM exams WHERE groupId = :groupId ORDER BY createdAt DESC")
    fun observeExams(groupId: Long): Flow<List<ExamEntity>>

    @Query("SELECT r.* FROM exam_results r JOIN exams e ON e.id = r.examId WHERE e.groupId = :groupId")
    fun observeExamResultsForGroup(groupId: Long): Flow<List<ExamResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExam(exam: ExamEntity): Long

    @Delete
    suspend fun deleteExam(exam: ExamEntity)

    @Query("SELECT * FROM exam_results WHERE examId = :examId AND studentId = :studentId LIMIT 1")
    suspend fun getExamResult(examId: Long, studentId: Long): ExamResultEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExamResult(r: ExamResultEntity)

    @Query("DELETE FROM exam_results WHERE examId = :examId AND studentId = :studentId")
    suspend fun deleteExamResult(examId: Long, studentId: Long)

    @Query("SELECT * FROM exams ORDER BY id ASC")
    suspend fun getAllExams(): List<ExamEntity>

    @Query("SELECT * FROM exam_results ORDER BY id ASC")
    suspend fun getAllExamResults(): List<ExamResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(list: List<ExamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamResults(list: List<ExamResultEntity>)

    @Query("DELETE FROM exam_results")
    suspend fun clearExamResults()

    @Query("DELETE FROM exams")
    suspend fun clearExams()

    // --- Reset / move a group ---
    @Query("SELECT * FROM monthly_records WHERE groupId = :groupId AND isPaid = 0 AND monthYear = :monthYear")
    suspend fun getUnpaidRecords(groupId: Long, monthYear: String): List<MonthlyRecordEntity>

    @Query("DELETE FROM attendance WHERE groupId = :groupId AND dateKey LIKE :prefix || '%'")
    suspend fun deleteGroupAttendance(groupId: Long, prefix: String)

    @Query("DELETE FROM class_sessions WHERE groupId = :groupId AND sessionKey LIKE :prefix || '%'")
    suspend fun deleteGroupSessions(groupId: Long, prefix: String)

    @Query("UPDATE monthly_records SET isPaid = 0, paidAmount = 0, paymentDate = NULL WHERE groupId = :groupId AND monthYear = :monthYear")
    suspend fun unpayGroupMonth(groupId: Long, monthYear: String)

    @Query("DELETE FROM monthly_records WHERE groupId = :groupId AND monthYear LIKE :prefix || '%'")
    suspend fun deleteGroupRecords(groupId: Long, prefix: String)

    @Query("DELETE FROM exams WHERE groupId = :groupId")
    suspend fun deleteGroupExams(groupId: Long)

    @Query("UPDATE monthly_records SET groupId = :to WHERE studentId = :studentId")
    suspend fun moveStudentRecords(studentId: Long, to: Long)

    @Query("UPDATE attendance SET groupId = :to WHERE studentId = :studentId")
    suspend fun moveStudentAttendance(studentId: Long, to: Long)

    @Query("DELETE FROM exam_results WHERE studentId = :studentId AND examId IN (SELECT id FROM exams WHERE groupId = :groupId)")
    suspend fun deleteStudentExamResultsInGroup(studentId: Long, groupId: Long)
}

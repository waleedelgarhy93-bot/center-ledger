package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

enum class StudentStatus {
    ACTIVE,
    SUSPENDED
}

enum class SessionState {
    UNMARKED,
    PRESENT,
    ABSENT,
    EXCUSED;

    fun next(): SessionState = when (this) {
        UNMARKED -> PRESENT
        PRESENT -> ABSENT
        ABSENT -> EXCUSED
        EXCUSED -> UNMARKED
    }
}

@JsonClass(generateAdapter = true)
data class SessionEntry(
    val state: SessionState = SessionState.UNMARKED,
    val dateMillis: Long? = null
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "centers")
data class CenterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "grade_stages")
data class GradeStageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sortOrder: Int = 0
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "study_groups",
    foreignKeys = [
        ForeignKey(
            entity = CenterEntity::class,
            parentColumns = ["id"],
            childColumns = ["centerId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = GradeStageEntity::class,
            parentColumns = ["id"],
            childColumns = ["gradeStageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["centerId"]),
        Index(value = ["gradeStageId"])
    ]
)
data class StudyGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val centerId: Long,
    val gradeStageId: Long,
    val groupName: String,
    val scheduleDaysAndTime: String,
    val sessionsPerMonth: Int = 8,
    val monthlyFee: Double
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "students",
    foreignKeys = [
        ForeignKey(
            entity = StudyGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["siblingGroupId"])
    ]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val fullName: String,
    val studentPhone: String = "",
    val parentPhone: String = "",
    val notes: String = "",
    val status: StudentStatus = StudentStatus.ACTIVE,
    val siblingGroupId: String? = null,
    val siblingDiscountAmount: Double = 0.0
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "monthly_records",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId", "monthYear"], unique = true),
        Index(value = ["groupId"]),
        Index(value = ["monthYear"])
    ]
)
data class MonthlyRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val studentId: Long,
    val groupId: Long,
    val monthYear: String,
    val isPaid: Boolean = false,
    val expectedAmount: Double,
    val paidAmount: Double = 0.0,
    val paymentDate: Long? = null,
    val sessionStatuses: List<SessionEntry> = List(8) { SessionEntry() }
)

/** One student's attendance on one day. [state] is PRESENT or ABSENT (no row = not marked). */
@JsonClass(generateAdapter = true)
@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId", "dateKey"], unique = true),
        Index(value = ["groupId"]),
        Index(value = ["dateKey"])
    ]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val studentId: Long,
    val groupId: Long,
    /** yyyy-MM-dd */
    val dateKey: String,
    val state: String
)

/** A saved (locked) class session: its attendance can no longer change by mistake. */
@JsonClass(generateAdapter = true)
@Entity(
    tableName = "class_sessions",
    foreignKeys = [
        ForeignKey(
            entity = StudyGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["groupId", "sessionKey"], unique = true)]
)
data class ClassSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    /** yyyy-MM-dd for the first session of the day, yyyy-MM-dd#2 for the second, ... */
    val sessionKey: String,
    val savedAt: Long,
    val presentCount: Int,
    val absentCount: Int
)

/** Money going out (rent, printing, assistant...). */
@JsonClass(generateAdapter = true)
@Entity(tableName = "expenses", indices = [Index(value = ["monthYear"])])
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val monthYear: String,
    val dateMillis: Long,
    val title: String,
    val amount: Double,
    /** null = general expense, not tied to a center */
    val centerId: Long? = null
)

/**
 * One entry of the teacher's timetable. [groupId] = null means a personal appointment
 * not tied to a group. Weekly items use [daysMask] (bit 0 = Sunday ... bit 6 = Saturday);
 * one-time items use [dateKey] (yyyy-MM-dd) and daysMask = 0.
 */
@JsonClass(generateAdapter = true)
@Entity(tableName = "schedule_items", indices = [Index(value = ["groupId"])])
data class ScheduleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val groupId: Long? = null,
    val daysMask: Int = 0,
    val dateKey: String? = null,
    /** Minutes after midnight. */
    val startMinute: Int,
    val durationMinutes: Int = 60,
    val place: String = "",
    val notes: String = "",
    /** Minutes before the start to remind; 0 = no reminder. */
    val remindBefore: Int = 30,
    /** CLASS, REVIEW or OTHER */
    val kind: String = "CLASS"
)

/** A question the teacher typed into the question bank. */
@JsonClass(generateAdapter = true)
@Entity(tableName = "bank_questions", indices = [Index(value = ["gradeId"])])
data class BankQuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gradeId: String,
    val unitId: String,
    /** MCQ, COMPLETE or ESSAY */
    val type: String,
    val text: String,
    /** MCQ choices, one per line (the first line is NOT necessarily the answer). */
    val choices: String = "",
    val answer: String,
    /** 1 easy, 2 medium, 3 hard */
    val difficulty: Int = 2
)

/** A formula the teacher added or corrected (overrides / extends the built-in library). */
@JsonClass(generateAdapter = true)
@Entity(tableName = "custom_formulas", indices = [Index(value = ["gradeId"])])
data class CustomFormulaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gradeId: String,
    val unitId: String,
    val title: String,
    val body: String,
    val note: String = "",
    /** Key of the built-in formula this replaces, or "" for a new one. */
    val replacesKey: String = "",
    val hidden: Boolean = false
)

/** An exam the teacher gives a group (no fixed date needed): "الامتحان الأول", "امتحان الوحدة الأولى"... */
@JsonClass(generateAdapter = true)
@Entity(
    tableName = "exams",
    foreignKeys = [ForeignKey(entity = StudyGroupEntity::class, parentColumns = ["id"], childColumns = ["groupId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["groupId"])]
)
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val title: String,
    /** When it was given (optional, 0 = not set). */
    val dateMillis: Long = 0L,
    /** Full mark; 0 = attendance only, no marks. */
    val fullMark: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)

/** One student in one exam. [state] PRESENT or ABSENT; [score] only when the exam has marks. */
@JsonClass(generateAdapter = true)
@Entity(
    tableName = "exam_results",
    foreignKeys = [
        ForeignKey(entity = ExamEntity::class, parentColumns = ["id"], childColumns = ["examId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = StudentEntity::class, parentColumns = ["id"], childColumns = ["studentId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index(value = ["examId", "studentId"], unique = true), Index(value = ["studentId"])]
)
data class ExamResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val examId: Long,
    val studentId: Long,
    val state: String,
    val score: Double? = null
)

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val version: Int = 5,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val centers: List<CenterEntity>,
    val gradeStages: List<GradeStageEntity>,
    val studyGroups: List<StudyGroupEntity>,
    val students: List<StudentEntity>,
    val monthlyRecords: List<MonthlyRecordEntity>,
    val attendance: List<AttendanceEntity> = emptyList(),
    val sessions: List<ClassSessionEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val schedule: List<ScheduleItemEntity> = emptyList(),
    val bankQuestions: List<BankQuestionEntity> = emptyList(),
    val customFormulas: List<CustomFormulaEntity> = emptyList(),
    val exams: List<ExamEntity> = emptyList(),
    val examResults: List<ExamResultEntity> = emptyList()
)

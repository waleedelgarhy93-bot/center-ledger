package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration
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
import com.example.data.model.StudentEntity
import com.example.data.model.StudyGroupEntity

@Database(
    entities = [
        CenterEntity::class,
        GradeStageEntity::class,
        StudyGroupEntity::class,
        StudentEntity::class,
        MonthlyRecordEntity::class,
        AttendanceEntity::class,
        ClassSessionEntity::class,
        ExpenseEntity::class,
        ScheduleItemEntity::class,
        BankQuestionEntity::class,
        CustomFormulaEntity::class,
        ExamEntity::class,
        ExamResultEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun ledgerDao(): LedgerDao

    companion object {
        private const val DB_NAME = "center_ledger.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                DB_NAME
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        prepopulateDefaults(db)
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
        }

        /** v5: exams and their results (old data is kept as is). */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exams` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `groupId` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, `dateMillis` INTEGER NOT NULL, `fullMark` REAL NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`groupId`) REFERENCES `study_groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exams_groupId` ON `exams` (`groupId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exam_results` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `examId` INTEGER NOT NULL, " +
                        "`studentId` INTEGER NOT NULL, `state` TEXT NOT NULL, `score` REAL, " +
                        "FOREIGN KEY(`examId`) REFERENCES `exams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`studentId`) REFERENCES `students`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exam_results_examId_studentId` ON `exam_results` (`examId`, `studentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exam_results_studentId` ON `exam_results` (`studentId`)")
            }
        }

        /** v4: timetable, question bank, teacher's own formulas (old data is kept as is). */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `schedule_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `groupId` INTEGER, `daysMask` INTEGER NOT NULL, `dateKey` TEXT, " +
                        "`startMinute` INTEGER NOT NULL, `durationMinutes` INTEGER NOT NULL, `place` TEXT NOT NULL, " +
                        "`notes` TEXT NOT NULL, `remindBefore` INTEGER NOT NULL, `kind` TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_schedule_items_groupId` ON `schedule_items` (`groupId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bank_questions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`gradeId` TEXT NOT NULL, `unitId` TEXT NOT NULL, `type` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                        "`choices` TEXT NOT NULL, `answer` TEXT NOT NULL, `difficulty` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_questions_gradeId` ON `bank_questions` (`gradeId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_formulas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`gradeId` TEXT NOT NULL, `unitId` TEXT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, `replacesKey` TEXT NOT NULL, `hidden` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_formulas_gradeId` ON `custom_formulas` (`gradeId`)")
            }
        }

        /** v3: saved sessions and expenses (old data is kept as is). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `class_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`groupId` INTEGER NOT NULL, `sessionKey` TEXT NOT NULL, `savedAt` INTEGER NOT NULL, " +
                        "`presentCount` INTEGER NOT NULL, `absentCount` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`groupId`) REFERENCES `study_groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_class_sessions_groupId_sessionKey` ON `class_sessions` (`groupId`, `sessionKey`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`monthYear` TEXT NOT NULL, `dateMillis` INTEGER NOT NULL, `title` TEXT NOT NULL, " +
                        "`amount` REAL NOT NULL, `centerId` INTEGER)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_monthYear` ON `expenses` (`monthYear`)")
            }
        }

        /** v2: daily attendance table (old data is kept as is). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `attendance` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`studentId` INTEGER NOT NULL, `groupId` INTEGER NOT NULL, `dateKey` TEXT NOT NULL, " +
                        "`state` TEXT NOT NULL, FOREIGN KEY(`studentId`) REFERENCES `students`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_attendance_studentId_dateKey` ON `attendance` (`studentId`, `dateKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_groupId` ON `attendance` (`groupId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_dateKey` ON `attendance` (`dateKey`)")
            }
        }

        private fun prepopulateDefaults(db: SupportSQLiteDatabase) {
            val defaultCenters = listOf(
                "سنتر لوبيتال",
                "سنتر الروبي",
                "سنتر سمارو"
            )
            defaultCenters.forEach { name ->
                db.execSQL("INSERT INTO centers (name) VALUES (?)", arrayOf(name))
            }

            val defaultStages = listOf(
                "أولى إعدادي" to 1,
                "تانية إعدادي" to 2,
                "تالتة إعدادي" to 3,
                "أولى ثانوي" to 4,
                "تانية ثانوي" to 5,
                "تالتة ثانوي" to 6
            )
            defaultStages.forEach { (name, order) ->
                db.execSQL(
                    "INSERT INTO grade_stages (name, sortOrder) VALUES (?, ?)",
                    arrayOf<Any>(name, order)
                )
            }
        }
    }
}

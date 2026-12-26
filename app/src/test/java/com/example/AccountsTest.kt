package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.*
import com.example.data.repository.LedgerRepository
import com.example.util.MonthYear
import com.example.util.TimetableLayout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountsTest {
    private fun money(id: Long, st: Long, m: String, paid: Boolean = false, exp: Double = 100.0) =
        MonthMoney(id, st, m, paid, exp, if (paid) exp else 0.0, if (paid) 1L else null)

    @Test
    fun debtsAndLabels() {
        val dec = MonthYear(2026, 12)
        val d = Accounts.debtsBefore(listOf(money(1, 1, "2026-11"), money(2, 1, "2026-10"), money(3, 1, "2026-12"),
            money(4, 2, "2026-11", paid = true), money(5, 3, "2026-11", exp = 0.0)), dec)
        assertEquals(setOf(1L), d.keys)
        assertEquals("10 و 11", Accounts.monthsLabel(d.getValue(1).map { it.month }, dec))
        assertEquals("9، 10 و 11", Accounts.monthsLabel(listOf(9, 10, 11).map { MonthYear(2026, it) }, dec))
        assertEquals("12", Accounts.monthsLabel(listOf(dec), MonthYear(2027, 1)))
        assertEquals("5/2025", Accounts.monthsLabel(listOf(MonthYear(2025, 5)), dec))
    }

    @Test
    fun phantoms() {
        val cur = "2026-12"
        // joined in December (id 10), November opened later (id 20)
        assertEquals(listOf(20L), Accounts.phantomRecords(listOf(money(10, 1, "2026-12"), money(20, 1, "2026-11")), cur, emptyMap()))
        // here in November: normal order, or attendance, or an earlier payment -> kept
        assertTrue(Accounts.phantomRecords(listOf(money(5, 1, "2026-11"), money(10, 1, "2026-12")), cur, emptyMap()).isEmpty())
        assertTrue(Accounts.phantomRecords(listOf(money(10, 1, "2026-12"), money(20, 1, "2026-11")), cur, mapOf(1L to "2026-11-09")).isEmpty())
        assertTrue(Accounts.phantomRecords(listOf(money(10, 1, "2026-12"), money(20, 1, "2026-11"), money(3, 1, "2026-10", true)), cur, emptyMap()).isEmpty())
        // paid records are never touched
        assertTrue(Accounts.phantomRecords(listOf(money(10, 1, "2026-12"), money(20, 1, "2026-11", true)), cur, emptyMap()).isEmpty())
    }

    @Test
    fun repositoryPaysOldMonths() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.ledgerDao()
        val repo = LedgerRepository(db)
        val now = MonthYear.current()
        val old = now.previous().toStorageKey()
        val c = dao.insertCenter(CenterEntity(name = "c"))
        val s = dao.insertGradeStage(GradeStageEntity(name = "s"))
        val g = dao.insertStudyGroup(StudyGroupEntity(centerId = c, gradeStageId = s, groupName = "g", scheduleDaysAndTime = "", monthlyFee = 200.0))
        val st = dao.insertStudent(StudentEntity(groupId = g, fullName = "x"))

        // opening an old month charges nobody, but the current month is always there
        repo.ensureMonthlyRecordsForActiveStudents(old)
        assertNull(dao.getMonthlyRecord(st, old))
        assertNotNull(dao.getMonthlyRecord(st, now.toStorageKey()))

        // charged on purpose, then the price goes up: the old month keeps its price
        assertEquals(1, repo.chargeMonth(g, old))
        assertEquals(200.0, Accounts.debtsBefore(repo.monthMoneyFlow.first(), now).getValue(st).single().amount, 0.0)
        dao.updateStudyGroup(dao.getStudyGroupById(g)!!.copy(monthlyFee = 300.0))
        repo.setStudentPaid(st, old, true)
        assertEquals(200.0, dao.getMonthlyRecord(st, old)!!.paidAmount, 0.0)
        assertTrue(Accounts.debtsBefore(repo.monthMoneyFlow.first(), now).isEmpty())
        assertEquals(200.0, Accounts.oldMoneyReceivedIn(now, repo.monthMoneyFlow.first()), 0.0)
        repo.setStudentPaid(st, old, false)
        assertEquals(1, Accounts.debtsBefore(repo.monthMoneyFlow.first(), now).size)

        // let off
        repo.waiveMonth(st, old)
        assertTrue(repo.monthMoneyFlow.first().first { it.monthYear == old }.isWaived)
        assertTrue(Accounts.debtsBefore(repo.monthMoneyFlow.first(), now).isEmpty())
        db.close()
    }

    private fun item(id: Long, start: Int, dur: Int = 60) = ScheduleItemEntity(id = id, title = "t", startMinute = start, durationMinutes = dur)

    @Test
    fun timetable() {
        val b = TimetableLayout.placeDay(listOf(item(1, 600, 120), item(2, 660), item(3, 720), item(4, 900)))
        assertEquals(listOf(0 to 2, 1 to 2, 0 to 1, 0 to 1), b.sortedBy { it.item.id }.map { it.lane to it.lanes })
        assertEquals(7 to 16, TimetableLayout.hours(emptyList(), -1, -1))
        assertEquals(10 to 12, TimetableLayout.hours(listOf(item(1, 630, 90)), -1, -1))
        assertEquals(7 to 18, TimetableLayout.hours(listOf(item(1, 1020)), 7, 16))
        assertEquals((1 shl 6) + (1 shl 2) to 17 * 60, TimetableLayout.parseText("السبت والثلاثاء 5 م"))
        assertEquals((1 shl 1) + (1 shl 3) to 16 * 60 + 30, TimetableLayout.parseText("الاتنين و الأربعاء ٤:٣٠"))
        assertEquals((1 shl 0) to null, TimetableLayout.parseText("الأحد"))
        assertEquals((1 shl 5) to 9 * 60, TimetableLayout.parseText("الجمعة 9 صباحا"))
    }
}

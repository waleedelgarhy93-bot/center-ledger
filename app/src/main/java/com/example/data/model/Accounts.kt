package com.example.data.model

import com.example.util.MonthYear
import java.util.Calendar

/** The money part of a monthly record (light: read for every month at once). */
data class MonthMoney(
    val id: Long,
    val studentId: Long,
    /** yyyy-MM, so plain text comparison = date comparison. */
    val monthYear: String,
    val isPaid: Boolean,
    val expectedAmount: Double,
    val paidAmount: Double,
    val paymentDate: Long?
) {
    /** The teacher let him off this month ("معفي"). */
    val isWaived: Boolean get() = isPaid && expectedAmount == 0.0 && paidAmount == 0.0 && paymentDate == null
    val isDebt: Boolean get() = !isPaid && expectedAmount > 0.0
}

/** A student with no record at all for a past month: nobody asks him for it until the teacher decides. */
data class MissingStudent(
    val student: StudentEntity,
    val groupName: String,
    val centerId: Long,
    val centerName: String,
    /** What the month would cost him. */
    val fee: Double,
    /** Attendance in that month or any earlier trace: he was surely (or most likely) here. */
    val wasHere: Boolean
)

data class MissingMonth(val month: MonthYear, val students: List<MissingStudent>)

data class Debt(val month: MonthYear, val amount: Double)

data class MonthTotals(
    val month: MonthYear,
    val expected: Double,
    val collected: Double,
    val paidCount: Int,
    val unpaidCount: Int
) {
    val remaining: Double get() = (expected - collected).coerceAtLeast(0.0)
}

/** Maths of unpaid months. No Android classes, so it is unit-tested. */
object Accounts {

    fun monthOf(key: String): MonthYear? {
        val p = key.split("-")
        return MonthYear(p.getOrNull(0)?.toIntOrNull() ?: return null, p.getOrNull(1)?.toIntOrNull() ?: return null)
    }

    /** studentId -> his unpaid months before [month], oldest first. */
    fun debtsBefore(records: List<MonthMoney>, month: MonthYear): Map<Long, List<Debt>> {
        val limit = month.toStorageKey()
        return records.filter { it.isDebt && it.monthYear < limit }
            .sortedBy { it.monthYear }
            .groupBy({ it.studentId }) { r -> monthOf(r.monthYear)?.let { Debt(it, r.expectedAmount) } }
            .mapValues { (_, v) -> v.filterNotNull() }
            .filterValues { it.isNotEmpty() }
    }

    /** "10 و 11"; the year is added only when the number alone could be misread ("5/2025"). */
    fun monthsLabel(months: List<MonthYear>, shown: MonthYear): String {
        val parts = months.map { m ->
            val back = (shown.year - m.year) * 12 + (shown.month - m.month)
            if (back in 0..11) m.month.toString() else "${m.month}/${m.year}"
        }
        return when {
            parts.size <= 1 -> parts.joinToString("")
            else -> parts.dropLast(1).joinToString("، ") + " و " + parts.last()
        }
    }

    fun totals(month: MonthYear, records: Collection<MonthMoney>) = MonthTotals(
        month = month,
        expected = records.sumOf { it.expectedAmount },
        collected = records.filter { it.isPaid }.sumOf { it.paidAmount },
        paidCount = records.count { it.isPaid },
        unpaidCount = records.count { !it.isPaid }
    )

    /** Money received during [month] that was for earlier months. */
    fun oldMoneyReceivedIn(month: MonthYear, records: Collection<MonthMoney>): Double {
        val key = month.toStorageKey()
        return records.filter { r ->
            r.isPaid && r.monthYear < key && r.paymentDate != null && Calendar.getInstance().let { c ->
                c.timeInMillis = r.paymentDate
                c.get(Calendar.YEAR) == month.year && c.get(Calendar.MONTH) + 1 == month.month
            }
        }.sumOf { it.paidAmount }
    }

    /**
     * Older versions wrote an "unpaid" record for every student whenever an old month was opened,
     * even for students who joined later. Such a record was created AFTER a later month's record
     * (bigger id) and nothing shows the student was here by then. Returns the ids to remove.
     */
    fun phantomRecords(
        records: List<MonthMoney>,
        currentKey: String,
        /** studentId -> first day (yyyy-MM-dd) he has any attendance. */
        firstAttendance: Map<Long, String>,
        /** True when his group really worked in that month (someone paid or attended): kept, the teacher decides. */
        groupWorkedIn: (studentId: Long, monthKey: String) -> Boolean = { _, _ -> false }
    ): List<Long> = records.groupBy { it.studentId }.flatMap { (studentId, list) ->
        list.filter { r ->
            !r.isPaid && r.monthYear < currentKey &&
                !groupWorkedIn(studentId, r.monthYear) &&
                list.any { it.monthYear > r.monthYear && it.id < r.id } &&
                list.none { it.isPaid && it.monthYear < r.monthYear } &&
                (firstAttendance[studentId]?.take(7)?.let { it > r.monthYear } ?: true)
        }.map { it.id }
    }

    /** The [count] months before [current], newest first, with the students who have no record for each. */
    fun missingMonths(
        current: MonthYear,
        students: List<StudentEntity>,
        groups: Map<Long, StudyGroupEntity>,
        centers: Map<Long, String>,
        records: List<MonthMoney>,
        /** studentId -> months (yyyy-MM) he has attendance in. */
        attendedMonths: Map<Long, Set<String>>,
        count: Int = 11
    ): List<MissingMonth> {
        val recorded = records.groupBy({ it.studentId }, { it.monthYear }).mapValues { it.value.toSet() }
        return generateSequence(current.previous()) { it.previous() }.take(count).map { m ->
            val key = m.toStorageKey()
            MissingMonth(m, students.mapNotNull { st ->
                val own = recorded[st.id].orEmpty()
                val group = groups[st.groupId]
                if (group == null || key in own) return@mapNotNull null
                MissingStudent(
                    student = st, groupName = group.groupName, centerId = group.centerId,
                    centerName = centers[group.centerId].orEmpty(),
                    fee = (group.monthlyFee - st.siblingDiscountAmount).coerceAtLeast(0.0),
                    wasHere = own.any { it < key } || attendedMonths[st.id].orEmpty().any { it <= key }
                )
            })
        }.toList()
    }
}

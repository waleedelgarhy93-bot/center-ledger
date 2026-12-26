package com.example.util

import com.example.data.model.ScheduleItemEntity

/** Placing lessons on the weekly table (pure maths, unit-tested). */
object TimetableLayout {

    /** [lane] of [lanes]: lessons that overlap stand side by side. */
    data class Block(val item: ScheduleItemEntity, val lane: Int, val lanes: Int)

    private fun end(i: ScheduleItemEntity) = i.startMinute + i.durationMinutes.coerceAtLeast(15)

    fun placeDay(items: List<ScheduleItemEntity>): List<Block> {
        val out = mutableListOf<Block>()
        var cluster = mutableListOf<Pair<ScheduleItemEntity, Int>>()
        var laneEnds = mutableListOf<Int>()
        fun flush() {
            cluster.forEach { (i, lane) -> out += Block(i, lane, laneEnds.size) }
            cluster = mutableListOf(); laneEnds = mutableListOf()
        }
        for (i in items.sortedWith(compareBy({ it.startMinute }, { it.id }))) {
            if (laneEnds.isNotEmpty() && i.startMinute >= laneEnds.max()) flush()
            var lane = laneEnds.indexOfFirst { it <= i.startMinute }
            if (lane < 0) { laneEnds += end(i); lane = laneEnds.lastIndex } else laneEnds[lane] = end(i)
            cluster += i to lane
        }
        flush()
        return out
    }

    /**
     * First and last hour to draw. [from] / [to] are the teacher's choice (-1 = automatic);
     * a lesson outside his choice still shows, the table just grows.
     */
    fun hours(items: List<ScheduleItemEntity>, from: Int, to: Int): Pair<Int, Int> {
        val first = items.minOfOrNull { it.startMinute / 60 }
        val last = items.maxOfOrNull { (end(it) + 59) / 60 }
        val a = listOfNotNull(from.takeIf { it >= 0 }, first).minOrNull() ?: 7
        val b = listOfNotNull(to.takeIf { it >= 0 }, last).maxOrNull() ?: 16
        return a to maxOf(b, a + 1)
    }

    /** "7 ص", "12 م", "4 م" */
    fun hourLabel(h: Int): String {
        val x = h % 24
        return "${if (x % 12 == 0) 12 else x % 12} ${if (x < 12) "ص" else "م"}"
    }

    /** Days written by hand in the group ("السبت والثلاثاء 5 م") -> daysMask, and the hour in minutes if it is there. */
    fun parseText(raw: String): Pair<Int, Int?> {
        val digits = "٠١٢٣٤٥٦٧٨٩"
        val t = raw.map { c -> digits.indexOf(c).let { if (it >= 0) ('0' + it) else c } }.joinToString("")
            .replace('أ', 'ا').replace('إ', 'ا').replace('ة', 'ه').replace('ى', 'ي')
        // bit 0 = Sunday ... bit 6 = Saturday
        val names = listOf(listOf("الاحد", "احد", "حد"), listOf("الاثنين", "الاتنين", "اثنين", "اتنين"), listOf("الثلاثاء", "التلات", "ثلاثاء", "تلات"),
            listOf("الاربعاء", "الاربع", "اربعاء", "اربع"), listOf("الخميس", "خميس"), listOf("الجمعه", "جمعه"), listOf("السبت", "سبت"))
        val words = t.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        var mask = 0
        names.forEachIndexed { bit, forms ->
            if (words.any { w -> w in forms || w.removePrefix("و") in forms }) mask = mask or (1 shl bit)
        }
        val m = Regex("""(\d{1,2})(?:[:.](\d{2}))?\s*(صباحا|ص|مساء|م)?""").find(t) ?: return mask to null
        var h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toIntOrNull() ?: 0
        if (h > 23 || min > 59) return mask to null
        val mark = m.groupValues[3]
        if (mark.startsWith("ص")) { if (h == 12) h = 0 }
        else if (h < 12 && (mark.startsWith("م") || h < 7)) h += 12
        return mask to h * 60 + min
    }
}

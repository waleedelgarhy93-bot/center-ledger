package com.example.math

import com.example.data.model.BankQuestionEntity
import kotlin.random.Random

/** What the teacher asked for. */
data class ExamSpec(
    val gradeId: String,
    val unitIds: List<String>,
    val mcqCount: Int,
    val writtenCount: Int,
    val versions: Int,
    val title: String,
    val durationMinutes: Int,
    val maxDifficulty: Int = 3,
    val useMyQuestions: Boolean = true,
    val seed: Long = System.currentTimeMillis()
)

/** One question in a finished exam. [choices] is empty for written questions. */
data class ExamItem(val text: String, val choices: List<String>, val answer: String, val solution: String)

data class ExamVersion(val label: String, val mcq: List<ExamItem>, val written: List<ExamItem>)

object ExamBuilder {

    private val LABELS = listOf("أ", "ب", "ج", "د")
    val CHOICE_LETTERS = LABELS

    fun build(spec: ExamSpec, myQuestions: List<BankQuestionEntity>): List<ExamVersion> {
        val mine = if (spec.useMyQuestions) myQuestions.filter {
            it.gradeId == spec.gradeId && it.unitId in spec.unitIds && it.difficulty <= spec.maxDifficulty
        } else emptyList()
        return (0 until spec.versions.coerceIn(1, 4)).map { v ->
            val rnd = Random(spec.seed + v * 7919L)
            val used = HashSet<String>()
            val myMcq = mine.filter { it.type == "MCQ" && it.choices.lines().count { l -> l.isNotBlank() } >= 2 }.shuffled(rnd)
            val myWritten = mine.filter { it.type != "MCQ" }.shuffled(rnd)

            // Up to half of each section comes from the teacher's own questions
            val mcq = ArrayList<ExamItem>()
            myMcq.take(spec.mcqCount / 2 + if (spec.mcqCount == 1) 1 else 0).forEach { q ->
                val opts = q.choices.lines().map { it.trim() }.filter { it.isNotEmpty() }.let { (it + q.answer).distinct() }.shuffled(rnd)
                if (used.add(q.text)) mcq += ExamItem(q.text, opts, q.answer, "")
            }
            fill(spec, rnd, used, spec.mcqCount - mcq.size).forEach { mcq += ExamItem(it.text, it.choices, it.answer, it.solution) }

            val written = ArrayList<ExamItem>()
            myWritten.take((spec.writtenCount + 1) / 2).forEach { q ->
                if (used.add(q.text)) written += ExamItem(q.text, emptyList(), q.answer, "")
            }
            fill(spec, rnd, used, spec.writtenCount - written.size).forEach {
                // written form: drop the choices, ask to find/calculate
                written += ExamItem(it.text.trimEnd().removeSuffix("=").trimEnd() + "؟ (وضّح خطوات الحل)", emptyList(), it.answer, it.solution)
            }
            ExamVersion(if (spec.versions > 1) "نموذج ${LABELS.getOrElse(v) { "${v + 1}" }}" else "", mcq.shuffled(rnd), written)
        }
    }

    private fun fill(spec: ExamSpec, rnd: Random, used: HashSet<String>, count: Int): List<GenQuestion> {
        val out = ArrayList<GenQuestion>()
        var tries = 0
        while (out.size < count && tries < count * 40) {
            tries++
            val q = QuestionGenerators.generate(spec.gradeId, spec.unitIds, rnd, spec.maxDifficulty) ?: break
            if (used.add(q.text)) out += q
        }
        return out
    }
}

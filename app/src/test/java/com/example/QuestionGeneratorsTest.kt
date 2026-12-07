package com.example

import com.example.math.ExamBuilder
import com.example.math.ExamSpec
import com.example.math.FormulaLibrary
import com.example.math.QuestionGenerators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class QuestionGeneratorsTest {

    @Test
    fun everyUnitHasValidQuestions() {
        val report = StringBuilder()
        FormulaLibrary.grades.forEach { g ->
            g.units.forEach { u ->
                assertTrue("no templates for ${g.id}/${u.id}", QuestionGenerators.hasTemplates(g.id, u.id))
                assertTrue("no formulas for ${g.id}/${u.id}", u.formulas.isNotEmpty())
                repeat(400) { i ->
                    val q = QuestionGenerators.generate(g.id, listOf(u.id), Random(i * 31L + g.id.hashCode()))!!
                    assertEquals("${g.id}/${u.id}: ${q.text} -> ${q.choices}", 4, q.choices.toSet().size)
                    assertTrue("${q.text}", q.answerIndex in 0..3)
                    assertTrue("blank choice in ${q.text}: ${q.choices}", q.choices.none { it.isBlank() })
                }
                QuestionGenerators.samples(g.id, u.id, Random(7)).forEach { q ->
                    report.append("[${g.short} / ${u.name}] ${q.text}\n   ${q.choices.joinToString("  |  ")}\n   ✓ ${q.answer}   ${q.solution}\n")
                }
            }
        }
        File("build/question-samples.txt").writeText(report.toString().replace("⁦", "").replace("⁩", ""))
    }

    @Test
    fun examHasRequestedCountsAndNoRepeats() {
        FormulaLibrary.grades.forEach { g ->
            val spec = ExamSpec(g.id, g.units.map { it.id }, mcqCount = 15, writtenCount = 5, versions = 2, title = "t", durationMinutes = 60, seed = 42)
            val versions = ExamBuilder.build(spec, emptyList())
            assertEquals(2, versions.size)
            versions.forEach { v ->
                assertEquals(g.id, 15, v.mcq.size)
                assertEquals(g.id, 5, v.written.size)
                val texts = (v.mcq + v.written).map { it.text }
                assertEquals("repeated question in ${g.id}", texts.size, texts.toSet().size)
                v.mcq.forEach { assertTrue(it.answer in it.choices) }
            }
        }
    }

    @Test
    fun knownMath() {
        assertEquals(10L, QuestionGenerators.nCr(5, 2))
        assertEquals(20L, QuestionGenerators.nPr(5, 2))
        assertEquals("¹²", QuestionGenerators.sup(12))
    }
}

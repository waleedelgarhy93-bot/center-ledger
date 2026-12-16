package com.example.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TexConvertTest {
    private fun tex(s: String) = TexConvert.lines(s).single().tex!!

    @Test
    fun basics() {
        assertEquals("a^{m}\\timesa^{n}=a^{m+n}", tex("aᵐ × aⁿ = aᵐ⁺ⁿ").replace(" ", ""))
        assertTrue(tex("x = (−b ± √(b² − 4ac)) / 2a").replace(" ", "").contains("\\frac{-b\\pm\\sqrt{b^{2}-4ac}}{2a}"))
        assertTrue(tex("a/b = c/d").replace(" ", "").startsWith("\\frac{a}{b}=\\frac{c}{d}"))
        assertTrue(tex("√2 × √8 = 4").contains("\\sqrt{2}"))
        assertTrue(tex("∛27 = 3").contains("\\sqrt[3]{27}"))
        assertTrue(TexConvert.lines("مقياس الرسم = الطول في الرسم ÷ الطول الحقيقي").single().text != null)
        assertTrue(tex("y = log_b x").contains("\\log _{b}") || tex("y = log_b x").contains("\\log_{b}"))
        assertTrue(tex("a/sin A = b").replace(" ", "").startsWith("\\frac{a}{\\sinA}"))
        assertEquals("\\frac{1}{2}", TexConvert.lines("\\frac{1}{2}").single().tex)
    }

    /** Writes every built-in formula converted, for the KaTeX check run with node. */
    @Test
    fun dumpAll() {
        val out = StringBuilder()
        for (g in FormulaLibrary.grades) for (u in g.units) for (f in u.formulas) for (l in TexConvert.lines(f.body)) {
            if (l.tex != null) out.append(f.key).append('\t').append(f.body.replace("\n", " ⏎ ")).append('\t').append(l.tex).append('\n')
        }
        File("build/tex-dump.tsv").writeText(out.toString())
    }
}

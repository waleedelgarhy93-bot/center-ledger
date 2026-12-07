package com.example.math

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.OutputStream

/** A4 portrait PDF writer for exams and formula sheets (Arabic, right-to-left). */
private class PdfPager(context: Context) {
    val pageW = 595
    val pageH = 842
    val margin = 40f
    val width = pageW - 2 * margin
    private val font: Typeface = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull() ?: Typeface.DEFAULT
    private val bold: Typeface = Typeface.create(font, Typeface.BOLD)
    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var pageNo = 0
    var y = 0f
    var footer = ""

    fun paint(size: Float, isBold: Boolean = false, color: Int = Color.rgb(25, 25, 25)) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = if (isBold) bold else font; textSize = size; this.color = color }

    fun layout(text: String, p: TextPaint, w: Float = width, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, rtl: Boolean = true): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, w.toInt())
            .setAlignment(align)
            .setTextDirection(if (rtl) TextDirectionHeuristics.FIRSTSTRONG_RTL else TextDirectionHeuristics.LTR)
            .setLineSpacing(2f, 1f)
            .setIncludePad(false)
            .build()

    fun newPage() {
        page?.let { finish(it) }
        pageNo++
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        y = margin
    }

    private fun finish(p: PdfDocument.Page) {
        val f = layout("$footer   •   $pageNo", paint(8f, color = Color.GRAY), align = Layout.Alignment.ALIGN_CENTER)
        p.canvas.save(); p.canvas.translate(margin, pageH - margin + 12f); f.draw(p.canvas); p.canvas.restore()
        doc.finishPage(p)
    }

    /** Draws a layout at the current line (right edge = right margin); breaks the page if needed. */
    fun draw(l: StaticLayout, x: Float = margin, gapAfter: Float = 6f, keepWith: Float = 0f) {
        if (page == null || y + l.height + keepWith > pageH - margin - 10f) newPage()
        val c = page!!.canvas
        c.save(); c.translate(x, y); l.draw(c); c.restore()
        y += l.height + gapAfter
    }

    fun line(color: Int = Color.rgb(200, 200, 200), gap: Float = 8f) {
        if (page == null) newPage()
        page!!.canvas.drawLine(margin, y, pageW - margin, y, Paint().apply { this.color = color; strokeWidth = 0.7f })
        y += gap
    }

    fun box(height: Float) {
        if (page == null) newPage()
        page!!.canvas.drawRect(margin, y, pageW - margin, y + height,
            Paint().apply { color = Color.rgb(120, 140, 170); style = Paint.Style.STROKE; strokeWidth = 1f })
    }

    fun space(h: Float) { y += h }
    fun remaining() = pageH - margin - 10f - y

    fun save(out: OutputStream) {
        page?.let { finish(it) }
        page = null
        doc.writeTo(out)
        doc.close()
    }
}

object MathPdf {

    fun writeExam(context: Context, spec: ExamSpec, gradeName: String, teacher: String, versions: List<ExamVersion>, out: OutputStream) {
        val pg = PdfPager(context)
        pg.footer = spec.title
        val title = pg.paint(17f, true, Color.rgb(20, 45, 90))
        val head = pg.paint(11f)
        val sec = pg.paint(12.5f, true, Color.rgb(20, 45, 90))
        val q = pg.paint(11.5f)
        val small = pg.paint(10f, color = Color.DKGRAY)
        val total = spec.mcqCount + spec.writtenCount * 2

        versions.forEach { v ->
            pg.newPage()
            // Header
            pg.box(92f)
            pg.space(6f)
            if (teacher.isNotBlank()) pg.draw(pg.layout(teacher, head, pg.width - 16f, Layout.Alignment.ALIGN_CENTER), pg.margin + 8f, 2f)
            pg.draw(pg.layout(spec.title + if (v.label.isNotEmpty()) " — ${v.label}" else "", title, pg.width - 16f, Layout.Alignment.ALIGN_CENTER), pg.margin + 8f, 2f)
            pg.draw(pg.layout("$gradeName   •   الزمن: ${spec.durationMinutes} دقيقة   •   الدرجة: ……… / $total", head, pg.width - 16f, Layout.Alignment.ALIGN_CENTER), pg.margin + 8f, 4f)
            pg.draw(pg.layout("الاسم: ……………………………………………   المجموعة: ………………………", head, pg.width - 16f, Layout.Alignment.ALIGN_CENTER), pg.margin + 8f, 4f)
            pg.space(14f)

            if (v.mcq.isNotEmpty()) {
                pg.draw(pg.layout("أولًا: اختر الإجابة الصحيحة من بين الإجابات المعطاة (${v.mcq.size} درجة)", sec), keepWith = 40f)
                v.mcq.forEachIndexed { i, item ->
                    val ql = pg.layout("${i + 1}) ${item.text}", q)
                    val choices = item.choices.mapIndexed { k, c -> "(${ExamBuilder.CHOICE_LETTERS.getOrElse(k) { "${k + 1}" }}) $c" }
                    val oneLine = choices.joinToString("          ")
                    val cl = pg.layout(oneLine, q)
                    val choiceLayout = if (cl.lineCount <= 1) cl else pg.layout(choices.chunked(2).joinToString("\n") { it.joinToString("          ") }, q)
                    pg.draw(ql, gapAfter = 3f, keepWith = choiceLayout.height.toFloat())
                    pg.draw(choiceLayout, pg.margin + 18f, gapAfter = 10f)
                }
                pg.space(6f)
            }
            if (v.written.isNotEmpty()) {
                pg.draw(pg.layout("ثانيًا: أجب عما يأتي (${v.written.size * 2} درجة)", sec), keepWith = 40f)
                v.written.forEachIndexed { i, item ->
                    pg.draw(pg.layout("${i + 1}) ${item.text}", q), gapAfter = 4f, keepWith = 70f)
                    repeat(3) { pg.space(18f); pg.line() }
                    pg.space(4f)
                }
            }
            pg.space(10f)
            pg.draw(pg.layout("مع تمنياتي بالتوفيق", small, align = Layout.Alignment.ALIGN_CENTER))
        }

        // Answer keys
        versions.forEach { v ->
            pg.newPage()
            pg.draw(pg.layout("نموذج الإجابة" + if (v.label.isNotEmpty()) " — ${v.label}" else "", title, align = Layout.Alignment.ALIGN_CENTER), gapAfter = 10f)
            if (v.mcq.isNotEmpty()) {
                pg.draw(pg.layout("أولًا: الاختيار من متعدد", sec))
                v.mcq.forEachIndexed { i, item ->
                    val k = item.choices.indexOf(item.answer)
                    val letter = ExamBuilder.CHOICE_LETTERS.getOrElse(k) { "" }
                    pg.draw(pg.layout("${i + 1}) ($letter) ${item.answer}" + if (item.solution.isNotBlank()) "      ← ${item.solution}" else "", small), gapAfter = 4f)
                }
                pg.space(8f)
            }
            if (v.written.isNotEmpty()) {
                pg.draw(pg.layout("ثانيًا: الأسئلة المقالية", sec))
                v.written.forEachIndexed { i, item ->
                    pg.draw(pg.layout("${i + 1}) الإجابة: ${item.answer}" + if (item.solution.isNotBlank()) "\n      الحل: ${item.solution}" else "", small), gapAfter = 6f)
                }
            }
        }
        pg.save(out)
    }

    fun writeFormulas(context: Context, title: String, teacher: String, units: List<Pair<String, List<Formula>>>, out: OutputStream) {
        val pg = PdfPager(context)
        pg.footer = title
        val t = pg.paint(18f, true, Color.rgb(20, 45, 90))
        val unitP = pg.paint(14f, true, Color.rgb(160, 40, 40))
        val ft = pg.paint(11.5f, true, Color.rgb(20, 45, 90))
        val body = pg.paint(12f)
        val note = pg.paint(9.5f, color = Color.DKGRAY)
        pg.newPage()
        pg.draw(pg.layout(title, t, align = Layout.Alignment.ALIGN_CENTER), gapAfter = 2f)
        if (teacher.isNotBlank()) pg.draw(pg.layout(teacher, note, align = Layout.Alignment.ALIGN_CENTER))
        pg.space(8f)
        units.forEach { (unitName, formulas) ->
            val ul = pg.layout(unitName, unitP)
            if (pg.remaining() < ul.height + 70f) pg.newPage()
            pg.draw(ul, gapAfter = 2f)
            pg.line(color = Color.rgb(160, 40, 40), gap = 8f)
            formulas.forEachIndexed { i, f ->
                val tl = pg.layout("${i + 1}. ${f.title}", ft)
                val bl = pg.layout(f.body, body, pg.width - 20f, Layout.Alignment.ALIGN_CENTER, rtl = false)
                val nl = if (f.note.isNotBlank()) pg.layout(f.note, note) else null
                pg.draw(tl, gapAfter = 2f, keepWith = (bl.height + (nl?.height ?: 0)).toFloat())
                pg.draw(bl, pg.margin + 10f, gapAfter = 2f)
                nl?.let { pg.draw(it, gapAfter = 2f) }
                pg.line(gap = 6f)
            }
            pg.space(6f)
        }
        pg.save(out)
    }
}

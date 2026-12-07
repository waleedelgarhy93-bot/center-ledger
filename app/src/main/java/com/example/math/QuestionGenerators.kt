package com.example.math

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/** A ready question. [choices] has 4 options; [answerIndex] points to the right one. */
data class GenQuestion(
    val gradeId: String,
    val unitId: String,
    val text: String,
    val choices: List<String>,
    val answerIndex: Int,
    val solution: String,
    val difficulty: Int
) {
    val answer: String get() = choices.getOrElse(answerIndex) { "" }
}

/** Keeps math left-to-right inside Arabic text. */
fun m(s: String) = "⁦$s⁩"

/** Exact fraction for clean answers. */
data class Frac(val n: Long, val d: Long) {
    companion object {
        private fun gcd(a: Long, b: Long): Long = if (b == 0L) abs(a) else gcd(b, a % b)
        fun of(n: Long, d: Long): Frac {
            require(d != 0L)
            val g = gcd(n, d).coerceAtLeast(1)
            val s = if (d < 0) -1 else 1
            return Frac(s * n / g, s * d / g)
        }
    }
    override fun toString() = if (d == 1L) "$n" else "$n/$d"
}

fun num(x: Double): String =
    if (abs(x - Math.round(x)) < 1e-9) Math.round(x).toString()
    else String.format(java.util.Locale.US, "%.2f", x).trimEnd('0').trimEnd('.')

/**
 * Template questions per grade/unit. Each template draws random numbers and computes the
 * correct answer itself, so the answer key is always right. Wrong choices are typical mistakes.
 */
object QuestionGenerators {

    class R(val rnd: Random) {
        fun i(a: Int, b: Int) = rnd.nextInt(a, b + 1)
        fun <T> p(vararg xs: T): T = xs[rnd.nextInt(xs.size)]
        fun <T> p(xs: List<T>): T = xs[rnd.nextInt(xs.size)]
        fun nz(a: Int, b: Int): Int { var v: Int; do { v = i(a, b) } while (v == 0); return v }
        fun sign() = if (rnd.nextBoolean()) 1 else -1
    }

    /** text, correct answer, wrong answers, worked solution */
    class Q(val text: String, val correct: String, val wrong: List<String>, val solution: String)

    private class Template(val gradeId: String, val unitId: String, val difficulty: Int, val make: R.() -> Q)

    private val templates = ArrayList<Template>()
    internal fun t(g: String, u: String, d: Int = 2, make: R.() -> Q) { templates += Template(g, u, d, make) }

    /** "q7/expr" -> ["g7/algebra"]: a unit can reuse the templates of another curriculum's unit. */
    private val aliases = HashMap<String, MutableList<String>>()
    internal fun alias(target: String, vararg sources: String) { aliases.getOrPut(target) { ArrayList() } += sources }

    private fun poolFor(gradeId: String, unitId: String): List<Template> {
        val keys = setOf("$gradeId/$unitId") + aliases["$gradeId/$unitId"].orEmpty()
        return templates.filter { "${it.gradeId}/${it.unitId}" in keys }
    }

    fun countFor(gradeId: String, unitId: String) = poolFor(gradeId, unitId).size

    fun hasTemplates(gradeId: String, unitId: String) = countFor(gradeId, unitId) > 0

    /** Builds one question from a random template of the given units. */
    fun generate(gradeId: String, unitIds: Collection<String>, rnd: Random, maxDifficulty: Int = 3): GenQuestion? {
        val pool = unitIds.flatMap { u -> poolFor(gradeId, u).filter { it.difficulty <= maxDifficulty }.map { u to it } }
        if (pool.isEmpty()) return null
        val (unitId, tp) = pool[rnd.nextInt(pool.size)]
        return build(tp, rnd, gradeId, unitId)
    }

    private fun build(tp: Template, rnd: Random, gradeId: String, unitId: String): GenQuestion {
        val q0 = tp.make(R(rnd))
        val q = if (gradeId.startsWith("q")) Q(q0.text.replace("جنيه", "ريال"), q0.correct.replace("جنيه", "ريال"), q0.wrong.map { it.replace("جنيه", "ريال") }, q0.solution.replace("جنيه", "ريال")) else q0
        val options = LinkedHashSet<String>()
        options += q.correct
        q.wrong.filter { it != q.correct }.forEach { if (options.size < 4) options += it }
        // fill with nearby numbers when there are not enough distinct wrong answers
        val numMatch = Regex("""-?\d+(\.\d+)?""").find(q.correct)
        var k = 1
        while (options.size < 4 && k < 40) {
            val delta = if (k % 2 == 1) (k + 1) / 2 else -(k / 2)
            val extra = if (numMatch != null) {
                val v = numMatch.value.toDouble() + delta * (if (abs(numMatch.value.toDouble()) >= 20) 5 else 1)
                q.correct.replaceRange(numMatch.range, num(v))
            } else "${q.correct}${"′".repeat(k)}"
            if (extra != q.correct) options += extra
            k++
        }
        val shuffled = options.toList().shuffled(rnd)
        return GenQuestion(gradeId, unitId, q.text, shuffled, shuffled.indexOf(q.correct), q.solution, tp.difficulty)
    }

    /** All templates of a unit, one sample each (for "show me examples"). */
    fun samples(gradeId: String, unitId: String, rnd: Random): List<GenQuestion> =
        poolFor(gradeId, unitId).map { build(it, rnd, gradeId, unitId) }

    init {
        // =================================================== أولى إعدادي
        t("g7", "ratio", 1) {
            val a = i(2, 9); val b = i(a + 1, 15); val k = i(2, 6)
            val x = b * k
            Q("إذا كان ${m("$a/$b = ${a * k}/x")} فإن x = ", "$x", listOf("${a * k * b}", "${a + k}", "${b + k}"),
                "${m("$a × x = $b × ${a * k}")} ⇐ ${m("x = ${b * a * k} ÷ $a = $x")}")
        }
        t("g7", "ratio") {
            val p = i(1, 5); val q = i(p + 1, 7); val s = p(10, 20, 25, 50, 100)
            val total = (p + q) * s
            Q("قُسِّم مبلغ ${m("$total")} جنيه بين شخصين بنسبة ${m("$p : $q")}. نصيب الأول = ", "${p * s}",
                listOf("${q * s}", "${total / 2}", "${p * total / q}"),
                "مجموع الأجزاء ${p + q} ⇐ الجزء = ${m("$total ÷ ${p + q} = $s")} ⇐ نصيب الأول = ${m("$p × $s = ${p * s}")}")
        }
        t("g7", "ratio", 1) {
            val pc = p(10, 20, 25, 50, 15, 30); val n = i(2, 20) * 20
            val ans = n * pc / 100
            Q("${m("$pc%")} من ${m("$n")} = ", "$ans", listOf("${n * pc}", "${ans * 2}", "${n - ans}"),
                m("$n × $pc ÷ 100 = $ans"))
        }
        t("g7", "ratio") {
            val price = i(2, 30) * 100; val d = p(10, 20, 25, 30, 40)
            val ans = price * (100 - d) / 100
            Q("سلعة ثمنها ${m("$price")} جنيه عليها خصم ${m("$d%")}. ثمنها بعد الخصم = ", "$ans",
                listOf("${price * d / 100}", "${price - d}", "${price * (100 + d) / 100}"),
                m("$price × (100% − $d%) = $price × ${100 - d}% = $ans"))
        }
        t("g7", "ratio") {
            val k = i(1, 9); val d = i(2, 15)
            Q("خريطة مقياس رسمها ${m("1 : ${k * 100000}")}. المسافة على الخريطة ${m("$d")} سم، فالمسافة الحقيقية = ", "${d * k} كم",
                listOf("${d * k * 10} كم", "${d * k * 100} كم", "${d + k} كم"),
                "${m("$d × ${k * 100000} = ${d * k * 100000}")} سم = ${d * k} كم")
        }
        t("g7", "algebra", 1) {
            val a = p("x", "a", "y"); val mm = i(2, 9); val n = i(2, 9)
            Q("${m("$a${sup(mm)} × $a${sup(n)}")} = ", m("$a${sup(mm + n)}"), listOf(m("$a${sup(mm * n)}"), m("$a${sup(abs(mm - n))}"), m("2$a${sup(mm + n)}")),
                "عند ضرب الأساسات المتساوية نجمع الأسس: ${m("$mm + $n = ${mm + n}")}")
        }
        t("g7", "algebra") {
            val x = nz(-9, 12); val a = nz(2, 9); val b = nz(-20, 20); val c = a * x + b
            Q("حل المعادلة ${m("${lead(a, "x")}${tm(b, "")} = $c")} : x = ", "$x", listOf("${-x}", "${c + b}", "${x + 1}"),
                "${m("${a}x = $c ${if (b >= 0) "− $b" else "+ ${-b}"} = ${a * x}")} ⇐ ${m("x = ${a * x} ÷ $a = $x")}")
        }
        t("g7", "algebra", 1) {
            val a = i(2, 9); val b = i(2, 9); val v = p("x²", "ab", "y³")
            Q("${m("$a$v + $b$v")} = ", m("${a + b}$v"), listOf(m("${a * b}$v"), m("${a + b}$v²"), m("${a + b}")),
                "حدود متشابهة: نجمع المعاملات فقط")
        }
        t("g7", "algebra") {
            val x = nz(-4, 5); val a = i(1, 4); val b = i(-6, 6); val c = i(-9, 9)
            val v = a * x * x + b * x + c
            Q("إذا كانت ${m("x = $x")} فإن قيمة ${m(quad(a, b, c))} = ", "$v",
                listOf("${a * 2 * x + b * x + c}", "${-v}", "${v + 2}"),
                m("$a($x)² + ($b)($x) + ($c) = $v"))
        }
        t("g7", "stats", 1) {
            val mean = i(5, 30); val d = listOf(-4, -2, 0, 1, 5).shuffled(rnd)
            val xs = d.map { mean + it * i(1, 2) }
            val s = xs.sum(); val avg = s / 5.0
            Q("الوسط الحسابي للقيم ${m(xs.joinToString(" ، "))} = ", num(avg), listOf(num(s / 4.0), "${xs.sorted()[2]}", "$s"),
                "${m("المجموع = $s")} ⇐ ${m("$s ÷ 5 = ${num(avg)}")}")
        }
        t("g7", "stats", 1) {
            val xs = List(7) { i(1, 40) }
            val sorted = xs.sorted()
            Q("الوسيط للقيم ${m(xs.joinToString(" ، "))} = ", "${sorted[3]}", listOf("${xs[3]}", num(xs.sum() / 7.0), "${sorted[2]}"),
                "نرتب: ${m(sorted.joinToString(" ، "))} ⇐ القيمة الرابعة = ${sorted[3]}")
        }
        t("g7", "stats", 1) {
            val xs = List(6) { i(3, 50) }
            Q("المدى للقيم ${m(xs.joinToString(" ، "))} = ", "${xs.max() - xs.min()}", listOf("${xs.max()}", "${xs.max() + xs.min()}", "${xs.last() - xs.first()}"),
                m("${xs.max()} − ${xs.min()} = ${xs.max() - xs.min()}"))
        }
        t("g7", "stats", 1) {
            val mode = i(2, 20); val others = generateSequence { i(1, 25) }.filter { it != mode }.distinct().take(4).toList()
            val xs = (others + listOf(mode, mode, mode)).shuffled(rnd)
            Q("المنوال للقيم ${m(xs.joinToString(" ، "))} = ", "$mode", listOf("${others[0]}", "${xs.max()}", "3"),
                "القيمة $mode تكررت 3 مرات")
        }
        t("g7", "geometry", 1) {
            val a = i(20, 100); val b = i(10, 150 - a)
            Q("مثلث قياسا زاويتين فيه ${m("$a°")} و ${m("$b°")}. قياس الزاوية الثالثة = ", "${180 - a - b}°",
                listOf("${360 - a - b}°", "${a + b}°", "${90 - b}°"), m("180° − ($a° + $b°) = ${180 - a - b}°"))
        }
        t("g7", "geometry") {
            val n = p(5, 6, 8, 9, 10, 12)
            Q("قياس زاوية المضلع المنتظم الذي عدد أضلاعه ${m("$n")} = ", "${(n - 2) * 180 / n}°",
                listOf("${(n - 2) * 180}°", "${360 / n}°", "${180 / n}°"), m("(${n} − 2) × 180° ÷ $n = ${(n - 2) * 180 / n}°"))
        }
        t("g7", "geometry", 1) {
            val n = i(4, 12)
            Q("مجموع قياسات زوايا مضلع له ${m("$n")} أضلاع = ", "${(n - 2) * 180}°", listOf("${n * 180}°", "${(n - 1) * 180}°", "360°"),
                m("($n − 2) × 180° = ${(n - 2) * 180}°"))
        }
        t("g7", "geometry") {
            val r = 7 * i(1, 4)
            Q("مساحة دائرة نصف قطرها ${m("$r")} سم ${m("(π = 22/7)")} = ", "${22 * r * r / 7} سم²",
                listOf("${2 * 22 * r / 7} سم²", "${22 * r / 7} سم²", "${22 * r * r * 2 / 7} سم²"), m("22/7 × $r² = ${22 * r * r / 7}"))
        }

        // =================================================== تانية إعدادي
        t("g8", "real", 1) {
            val a = i(2, 15)
            Q("مجموعة حل المعادلة ${m("x² = ${a * a}")} في R هي", m("{$a , −$a}"), listOf(m("{$a}"), m("{${a * a / 2}}"), "∅"),
                m("x = ±√${a * a} = ±$a"))
        }
        t("g8", "real", 1) {
            val a = i(2, 6) * p(1, -1)
            Q("${m("∛(${a * a * a})")} = ", "$a", listOf("${-a}", "${a * a}", "${a * 3}"), m("($a)³ = ${a * a * a}"))
        }
        t("g8", "real") {
            val k = i(2, 12); val n = k * k + i(1, 2 * k)
            Q("العدد ${m("√$n")} يقع بين العددين", m("$k و ${k + 1}"), listOf(m("${k - 1} و $k"), m("${k + 1} و ${k + 2}"), m("${n / 2} و ${n / 2 + 1}")),
                m("$k² = ${k * k} < $n < ${(k + 1) * (k + 1)} = ${k + 1}²"))
        }
        t("g8", "real", 1) {
            val sq = i(2, 12)
            val rational = rnd.nextBoolean()
            val v = if (rational) sq * sq else listOf(2, 3, 5, 6, 7, 10, 11, 13, 15).let { it[rnd.nextInt(it.size)] }
            Q("العدد ${m("√$v")} عدد", if (rational) "نسبي" else "غير نسبي", listOf(if (rational) "غير نسبي" else "نسبي", "طبيعي سالب", "غير حقيقي"),
                if (rational) m("√$v = $sq ∈ Q") else "$v ليس مربعًا كاملًا ⇐ ${m("√$v ∈ Q′")}")
        }
        t("g8", "algebra") {
            val a = i(2, 12)
            Q("معامل x في مفكوك ${m("(x + $a)²")} = ", "${2 * a}", listOf("$a", "${a * a}", "${a + 2}"), m("(x + $a)² = x² + ${2 * a}x + ${a * a}"))
        }
        t("g8", "algebra") {
            val a = i(51, 99); val b = i(1, a - 1)
            Q("باستخدام الفرق بين مربعين: ${m("$a² − $b²")} = ", "${(a - b) * (a + b)}", listOf("${(a - b) * (a - b)}", "${a * a - b}", "${(a + b) * (a + b)}"),
                m("($a − $b)($a + $b) = ${a - b} × ${a + b} = ${(a - b) * (a + b)}"))
        }
        t("g8", "algebra") {
            val mm = nz(-7, 7); val n = nz(-7, 7)
            Q("تحليل ${m(quad(1, mm + n, mm * n))} هو", m("(x ${sgnC(mm)})(x ${sgnC(n)})"),
                listOf(m("(x ${sgnC(-mm)})(x ${sgnC(-n)})"), m("(x ${sgnC(mm * n)})(x ${sgnC(1)})"), m("(x ${sgnC(mm + n)})²")),
                "عددان حاصل ضربهما ${mm * n} ومجموعهما ${mm + n} هما $mm و $n")
        }
        t("g8", "stats", 1) {
            val a = i(1, 9) * 10; val w = p(10, 20)
            Q("مركز الفئة ${m("$a −")} (طولها $w) = ", "${a + w / 2}", listOf("$a", "${a + w}", "${w / 2}"), m("($a + ${a + w}) ÷ 2 = ${a + w / 2}"))
        }
        t("g8", "geometry", 1) {
            val (a, b, c) = p(listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(8, 15, 17), Triple(7, 24, 25), Triple(6, 8, 10)))
            val k = i(1, 3)
            Q("مثلث قائم طولا ضلعي القائمة ${m("${a * k}")} سم و ${m("${b * k}")} سم. طول الوتر = ", "${c * k} سم",
                listOf("${(a + b) * k} سم", "${(b - a) * k} سم", "${c * k * 2} سم"), m("√(${a * k}² + ${b * k}²) = ${c * k}"))
        }
        t("g8", "geometry") {
            val (a, b, c) = p(listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(8, 15, 17), Triple(7, 24, 25)))
            Q("مثلث قائم طول وتره ${m("$c")} سم وأحد ضلعي القائمة ${m("$a")} سم. طول الضلع الآخر = ", "$b سم",
                listOf("${c - a} سم", "${c + a} سم", "${a * 2} سم"), m("√($c² − $a²) = √${c * c - a * a} = $b"))
        }
        t("g8", "geometry", 1) {
            val d1 = i(2, 20) * 2; val d2 = i(2, 20)
            Q("معين طولا قطريه ${m("$d1")} سم و ${m("$d2")} سم. مساحته = ", "${d1 * d2 / 2} سم²", listOf("${d1 * d2} سم²", "${d1 + d2} سم²", "${2 * (d1 + d2)} سم²"),
                m("½ × $d1 × $d2 = ${d1 * d2 / 2}"))
        }
        t("g8", "geometry") {
            val a = i(3, 15); val b = i(a + 1, 25); val h = i(2, 12) * 2
            Q("شبه منحرف طولا قاعدتيه المتوازيتين ${m("$a")} و ${m("$b")} سم وارتفاعه ${m("$h")} سم. مساحته = ", "${(a + b) * h / 2} سم²",
                listOf("${(a + b) * h} سم²", "${a * b * h / 2} سم²", "${(b - a) * h / 2} سم²"), m("½ ($a + $b) × $h = ${(a + b) * h / 2}"))
        }
        t("g8", "geometry", 3) {
            val r = 7 * i(1, 2); val h = i(2, 10)
            Q("حجم أسطوانة نصف قطر قاعدتها ${m("$r")} سم وارتفاعها ${m("$h")} سم ${m("(π = 22/7)")} = ", "${22 * r * r * h / 7} سم³",
                listOf("${2 * 22 * r * h / 7} سم³", "${22 * r * h / 7} سم³", "${r * r * h} سم³"), m("22/7 × $r² × $h = ${22 * r * r * h / 7}"))
        }

        // =================================================== تالتة إعدادي
        t("g9", "functions", 1) {
            val a = i(2, 6); val b = i(2, 6)
            Q("إذا كان ${m("n(X) = $a")} و ${m("n(Y) = $b")} فإن ${m("n(X × Y)")} = ", "${a * b}", listOf("${a + b}", "${a * a}", "${b * b}"), m("$a × $b = ${a * b}"))
        }
        t("g9", "functions", 1) {
            val a = nz(-5, 5); val b = i(-9, 9); val x = i(-4, 4)
            Q("إذا كانت ${m("f(x) = ${lead(a, "x")}${tm(b, "")}")} فإن ${m("f($x)")} = ", "${a * x + b}", listOf("${a * x - b}", "${a + x + b}", "${-(a * x + b)}"),
                m("$a × ($x) ${sgnC(b)} = ${a * x + b}"))
        }
        t("g9", "functions") {
            val a = nz(-3, 3); val h = nz(-5, 5); val b = -2 * a * h; val c = i(-9, 9)
            Q("محور تماثل منحنى الدالة ${m("f(x) = ${quad(a, b, c)}")} هو", m("x = $h"), listOf(m("x = ${-h}"), m("x = $b"), m("x = $c")),
                m("x = −b ÷ 2a = ${-b} ÷ ${2 * a} = $h"))
        }
        t("g9", "functions") {
            val k = i(2, 9); val x1 = i(2, 8); val x2 = i(2, 12)
            Q("إذا كانت y تتغير طرديًا مع x ، وكانت ${m("y = ${k * x1}")} عندما ${m("x = $x1")} فإن y عندما ${m("x = $x2")} = ", "${k * x2}",
                listOf("${k * x1 * x1 / x2}", "${k * x1 + x2}", "${x2}"), m("k = ${k * x1} ÷ $x1 = $k ⇒ y = $k × $x2 = ${k * x2}"))
        }
        t("g9", "algebra") {
            val x = nz(-6, 6); val y = nz(-6, 6)
            val a1 = nz(1, 4); val b1 = nz(-3, 3); val a2 = nz(-3, 3); var b2 = nz(1, 4)
            if (a1 * b2 - a2 * b1 == 0) b2 += 1
            Q("حل المعادلتين ${m("${lead(a1, "x")}${tm(b1, "y")} = ${a1 * x + b1 * y}")} ، ${m("${lead(a2, "x")}${tm(b2, "y")} = ${a2 * x + b2 * y}")} هو", m("($x , $y)"),
                listOf(m("($y , $x)"), m("(${-x} , $y)"), m("($x , ${-y})")), "بالتعويض في المعادلتين تتحقق ${m("x = $x ، y = $y")}")
        }
        t("g9", "algebra") {
            val r1 = nz(-8, 8); var r2 = nz(-8, 8); if (r2 == r1) r2 = -r1 + 1
            val b = -(r1 + r2); val c = r1 * r2
            Q("مجموعة حل المعادلة ${m("${quad(1, b, c)} = 0")} هي", m("{$r1 , $r2}"),
                listOf(m("{${-r1} , ${-r2}}"), m("{$r1 , ${-r2}}"), m("{${b} , $c}")), m("(x ${sgnC(-r1)})(x ${sgnC(-r2)}) = 0"))
        }
        t("g9", "algebra", 1) {
            val a = nz(1, 4); val b = i(-8, 8); val c = i(-6, 6)
            val d = b * b - 4 * a * c
            val kind = when { d > 0 -> "جذران حقيقيان مختلفان"; d == 0 -> "جذر حقيقي مكرر"; else -> "لا يوجد جذور حقيقية" }
            Q("المعادلة ${m("${quad(a, b, c)} = 0")} لها", kind,
                listOf("جذران حقيقيان مختلفان", "جذر حقيقي مكرر", "لا يوجد جذور حقيقية", "ثلاثة جذور").filter { it != kind },
                m("Δ = b² − 4ac = ${par(b)}² − 4(${a})(${c}) = $d"))
        }
        t("g9", "stats") {
            val mu = i(5, 40); val d = i(1, 9)
            val xs = listOf(mu - d, mu - d, mu + d, mu + d).shuffled(rnd)
            Q("الانحراف المعياري للقيم ${m(xs.joinToString(" ، "))} = ", "$d", listOf("${d * d}", "${2 * d}", "$mu"),
                "x̄ = $mu ، كل انحراف = ±$d ⇐ ${m("σ = √(4 × $d² ÷ 4) = $d")}")
        }
        t("g9", "stats", 1) {
            val xs = List(5) { i(2, 60) }
            Q("أبسط مقاييس التشتت للقيم ${m(xs.joinToString(" ، "))} (المدى) = ", "${xs.max() - xs.min()}",
                listOf("${xs.max()}", "${(xs.max() + xs.min()) / 2}", "${xs.sum() / 5}"), m("${xs.max()} − ${xs.min()} = ${xs.max() - xs.min()}"))
        }
        t("g9", "trig", 1) {
            val (e, ans, w) = p(
                listOf(
                    Triple("sin 30° + cos 60°", "1", listOf("½", "√3", "0")),
                    Triple("sin²45° + cos²45°", "1", listOf("½", "2", "√2")),
                    Triple("tan 45° × sin 30°", "½", listOf("1", "√3/2", "2")),
                    Triple("2 sin 30° cos 30°", "√3/2", listOf("½", "1", "√3")),
                    Triple("tan 60° × tan 30°", "1", listOf("√3", "3", "1/√3")),
                    Triple("cos²30° − sin²30°", "½", listOf("1", "0", "√3/2")),
                    Triple("4 sin 30° cos 60°", "1", listOf("2", "½", "4"))
                )
            )
            Q("${m(e)} = ", ans, w, "عوّض بقيم النسب المثلثية للزوايا الخاصة")
        }
        t("g9", "trig") {
            val hyp = i(2, 20) * 2
            Q("مثلث قائم فيه زاوية قياسها ${m("30°")} وطول الوتر ${m("$hyp")} سم. طول الضلع المقابل للزاوية 30° = ", "${hyp / 2} سم",
                listOf("$hyp سم", "${hyp * 2} سم", "${hyp / 2}√3 سم"), m("sin 30° = x ÷ $hyp ⇒ x = $hyp × ½ = ${hyp / 2}"))
        }
        t("g9", "analytic", 1) {
            val (a, b, c) = p(listOf(Triple(3, 4, 5), Triple(6, 8, 10), Triple(5, 12, 13), Triple(8, 15, 17)))
            val x1 = i(-5, 5); val y1 = i(-5, 5); val sx = sign(); val sy = sign()
            Q("البعد بين النقطتين ${m("($x1 , $y1)")} و ${m("(${x1 + sx * a} , ${y1 + sy * b})")} = ", "$c",
                listOf("${a + b}", "${c * c}", "${abs(b - a)}"), m("√($a² + $b²) = $c"))
        }
        t("g9", "analytic", 1) {
            val x1 = i(-8, 8); val y1 = i(-8, 8); val x2 = x1 + 2 * i(-4, 4); val y2 = y1 + 2 * i(-4, 4)
            Q("منتصف القطعة المستقيمة بين ${m("($x1 , $y1)")} و ${m("($x2 , $y2)")} هو", m("(${(x1 + x2) / 2} , ${(y1 + y2) / 2})"),
                listOf(m("(${x2 - x1} , ${y2 - y1})"), m("(${x1 + x2} , ${y1 + y2})"), m("(${(y1 + y2) / 2} , ${(x1 + x2) / 2})")),
                m("((${x1} + ${par(x2)})/2 , (${y1} + ${par(y2)})/2)"))
        }
        t("g9", "analytic") {
            val mm = nz(-4, 4); val x1 = i(-5, 5); val y1 = i(-5, 5); val dx = nz(1, 4)
            Q("ميل المستقيم المار بالنقطتين ${m("($x1 , $y1)")} و ${m("(${x1 + dx} , ${y1 + mm * dx})")} = ", "$mm",
                listOf("${-mm}", Frac.of(1, mm.toLong()).toString(), "${mm * dx}"), m("(${y1 + mm * dx} − ${par(y1)}) ÷ (${x1 + dx} − ${par(x1)}) = $mm"))
        }
        t("g9", "analytic") {
            val mm = nz(-5, 5)
            Q("ميل المستقيم العمودي على مستقيم ميله ${m("$mm")} = ", Frac.of(-1, mm.toLong()).toString(),
                listOf("${-mm}", "$mm", Frac.of(1, mm.toLong()).toString()), m("m₁ × m₂ = −1"))
        }
        t("g9", "geometry") {
            val k = i(2, 5); val area = i(3, 20)
            Q("مثلثان متشابهان نسبة التشابه بينهما ${m("$k : 1")} ومساحة الأصغر ${m("$area")} سم². مساحة الأكبر = ", "${area * k * k} سم²",
                listOf("${area * k} سم²", "${area * k * 2} سم²", "${area + k} سم²"), m("$area × $k² = ${area * k * k}"))
        }
        t("g9", "geometry", 1) {
            val k = i(2, 4); val x = i(-6, 6); val y = i(-6, 6)
            Q("صورة النقطة ${m("($x , $y)")} بالتمدد ${m("(O , $k)")} هي", m("(${k * x} , ${k * y})"),
                listOf(m("(${x + k} , ${y + k})"), m("($x , ${k * y})"), m("(${k * y} , ${k * x})")), m("(${k}x , ${k}y)"))
        }
        t("g9", "geometry", 1) {
            val c = 2 * i(20, 85)
            Q("زاوية مركزية قياسها ${m("$c°")} ، فقياس الزاوية المحيطية المشتركة معها في القوس = ", "${c / 2}°",
                listOf("$c°", "${180 - c / 2}°", "${2 * c}°"), "المحيطية = ½ المركزية = ${c / 2}°")
        }

        // =================================================== أولى ثانوي
        t("g10", "algebra", 1) {
            val a = nz(1, 4); val b = i(-12, 12); val c = nz(-12, 12)
            Q("مجموع جذري المعادلة ${m("${quad(a, b, c)} = 0")} = ", Frac.of(-b.toLong(), a.toLong()).toString(),
                listOf(Frac.of(b.toLong(), a.toLong()).toString(), Frac.of(c.toLong(), a.toLong()).toString(), "$b"), m("−b ÷ a = ${-b} ÷ $a"))
        }
        t("g10", "algebra", 1) {
            val n = i(5, 99)
            val r = n % 4
            val ans = listOf("1", "i", "−1", "−i")[r]
            Q("${m("i${sup(n)}")} = ", ans, listOf("1", "i", "−1", "−i").filter { it != ans }, "باقي قسمة $n على 4 = $r")
        }
        t("g10", "algebra") {
            val a = i(1, 9); val b = nz(-9, 9)
            Q("حاصل ضرب العدد ${m("$a ${sgnC(b)}i")} في مرافقه = ", "${a * a + b * b}", listOf("${a * a - b * b}", "${a * a}", "${2 * a}"),
                m("$a² + ${abs(b)}² = ${a * a + b * b}"))
        }
        t("g10", "algebra") {
            val r1 = nz(-6, 6); val r2 = nz(-6, 6)
            Q("المعادلة التي جذراها ${m("$r1")} و ${m("$r2")} هي", m("${quad(1, -(r1 + r2), r1 * r2)} = 0"),
                listOf(m("${quad(1, r1 + r2, r1 * r2)} = 0"), m("${quad(1, -(r1 + r2), -r1 * r2)} = 0"), m("${quad(1, r1 * r2, -(r1 + r2))} = 0")),
                "x² − (مجموع الجذرين)x + حاصل ضربهما = 0")
        }
        t("g10", "trig", 1) {
            val (deg, rad) = p(listOf(30 to "π/6", 45 to "π/4", 60 to "π/3", 90 to "π/2", 120 to "2π/3", 135 to "3π/4", 150 to "5π/6", 180 to "π", 270 to "3π/2"))
            Q("الزاوية ${m("$deg°")} بالقياس الدائري = ", m(rad), listOf("π/12", "2π", "π/8", "4π/3").map { m(it) }.filter { it != m(rad) },
                m("$deg × π ÷ 180 = $rad"))
        }
        t("g10", "trig") {
            val r = i(2, 20); val th = p(1, 2, 3)
            Q("طول القوس الذي يقابل زاوية مركزية قياسها ${m("$th")} راديان في دائرة نصف قطرها ${m("$r")} سم = ", "${th * r} سم",
                listOf("${r / th} سم", "${th * r * r} سم", "${th + r} سم"), m("l = θ × r = $th × $r"))
        }
        t("g10", "vectors", 1) {
            val (a, b, c) = p(listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(6, 8, 10), Triple(8, 15, 17)))
            Q("معيار المتجه ${m("(${sign() * a} , ${sign() * b})")} = ", "$c", listOf("${a + b}", "${c * c}", "${abs(a - b)}"), m("√($a² + $b²) = $c"))
        }
        t("g10", "vectors") {
            val a = nz(-6, 6); val b = nz(-6, 6); val k = p(-3, -2, 2, 3)
            val perp = rnd.nextBoolean()
            val v2 = if (perp) "(${-b * k} , ${a * k})" else "(${a * k} , ${b * k})"
            Q("المتجهان ${m("($a , $b)")} و ${m(v2)}", if (perp) "متعامدان" else "متوازيان", listOf(if (perp) "متوازيان" else "متعامدان", "متساويان", "لا متوازيان ولا متعامدان"),
                if (perp) "حاصل الضرب القياسي = 0" else "المركبات متناسبة")
        }
        t("g10", "vectors", 3) {
            val c = 5 * i(1, 6) * sign(); val x1 = i(-5, 5); val y1 = i(-5, 5)
            val v = 3 * x1 + 4 * y1 + c
            Q("طول العمود المرسوم من النقطة ${m("($x1 , $y1)")} على المستقيم ${m("3x + 4y ${sgnC(c)} = 0")} = ", num(abs(v) / 5.0),
                listOf(num(abs(v).toDouble()), num(abs(v) / 7.0), num(abs(v) / 25.0)), m("|3($x1) + 4($y1) ${sgnC(c)}| ÷ √(3² + 4²) = ${abs(v)} ÷ 5"))
        }
        t("g10", "geometry") {
            val r = i(2, 9); val d = r + i(1, 8)
            Q("نقطة تبعد ${m("$d")} سم عن مركز دائرة نصف قطرها ${m("$r")} سم. قوة النقطة بالنسبة للدائرة = ", "${d * d - r * r}",
                listOf("${r * r - d * d}", "${d - r}", "${d * d + r * r}"), m("P = d² − r² = $d² − $r² = ${d * d - r * r}"))
        }
        t("g10", "geometry") {
            val pa = i(2, 8); val pb = pa + i(2, 10)
            val pt2 = pa * pb
            val pt = sqrt(pt2.toDouble())
            Q("رُسم من P مماس PT وقاطع يقطع الدائرة في A و B ، حيث ${m("PA = $pa ، PB = $pb")}. فإن ${m("(PT)²")} = ", "$pt2",
                listOf("${pa + pb}", "${pb - pa}", "${pb * pb}"), m("(PT)² = PA × PB = $pa × $pb = $pt2") + if (abs(pt - Math.round(pt)) < 1e-9) " ⇐ PT = ${Math.round(pt)}" else "")
        }

        // =================================================== تانية ثانوي
        t("g11", "induction", 1) {
            val a = i(-10, 20); val d = nz(-5, 7); val n = i(5, 30)
            Q("الحد رقم ${m("$n")} في المتتابعة الحسابية التي حدها الأول ${m("$a")} وأساسها ${m("$d")} = ",
                "${a + (n - 1) * d}", listOf("${a + n * d}", "${a * n + d}", "${a + (n - 1) * d + d}"), m("T$n = $a + ($n − 1)($d) = ${a + (n - 1) * d}"))
        }
        t("g11", "induction") {
            val a = i(1, 10); val d = i(1, 6); val n = i(5, 20)
            val s = n * (2 * a + (n - 1) * d) / 2
            Q("مجموع أول ${m("$n")} حدود من المتتابعة الحسابية ${m("($a , ${a + d} , ${a + 2 * d} , …)")} = ", "$s",
                listOf("${n * (a + (n - 1) * d)}", "${s + a}", "${n * (2 * a + n * d) / 2}"), m("S = $n/2 (2×$a + ${n - 1}×$d) = $s"))
        }
        t("g11", "induction") {
            val a = p(1, 2, 3, 5); val r = p(2, 3); val n = i(4, 7)
            var tn = a.toLong(); repeat(n - 1) { tn *= r }
            Q("الحد رقم ${m("$n")} في المتتابعة الهندسية ${m("($a , ${a * r} , ${a * r * r} , …)")} = ", "$tn",
                listOf("${tn * r}", "${tn / r}", "${a * r * n}"), m("Tₙ = a rⁿ⁻¹ = $a × $r${sup(n - 1)} = $tn"))
        }
        t("g11", "induction", 3) {
            val a = i(2, 30) * 2; val den = p(2, 3, 4)
            val sInf = Frac.of(a.toLong() * den, (den - 1).toLong())
            Q("مجموع ما لا نهاية لمتتابعة هندسية حدها الأول ${m("$a")} وأساسها ${m("1/$den")} = ", sInf.toString(),
                listOf("$a", Frac.of(a.toLong(), den.toLong()).toString(), "${a * den}"), m("S∞ = a ÷ (1 − r) = $a ÷ (1 − 1/$den) = $sInf"))
        }
        t("g11", "induction", 1) {
            val n = i(10, 100)
            Q("${m("1 + 2 + 3 + … + $n")} = ", "${n * (n + 1) / 2}", listOf("${n * n / 2}", "${n * (n - 1) / 2}", "${n * (n + 1)}"),
                m("n(n + 1) ÷ 2 = $n × ${n + 1} ÷ 2"))
        }
        t("g11", "proofs", 1) {
            val (s, ans, w) = p(
                listOf(
                    Triple("مجموع عددين فرديين يكون دائمًا", "زوجيًا", listOf("فرديًا", "أوليًا", "سالبًا")),
                    Triple("حاصل ضرب عددين فرديين يكون دائمًا", "فرديًا", listOf("زوجيًا", "أوليًا", "مربعًا كاملًا")),
                    Triple("مجموع عدد زوجي وعدد فردي يكون دائمًا", "فرديًا", listOf("زوجيًا", "صفرًا", "أوليًا")),
                    Triple("لنفي العبارة \"كل عدد أولي فردي\" يكفي", "مثال مضاد واحد (العدد 2)", listOf("برهان بالاستقراء", "عشرة أمثلة", "برهان مباشر")),
                    Triple("في البرهان بالتناقض نبدأ بـ", "افتراض عكس المطلوب", listOf("المطلوب نفسه", "مثال عددي", "حالة n = 1"))
                )
            )
            Q(s, ans, w, "الصورة العامة: الزوجي 2k والفردي 2k + 1")
        }
        t("g11", "trig") {
            val a = i(1, 6) * 4; val b = i(2, 12)
            Q("مثلث فيه ${m("a = $a ، b = $b")} سم وقياس الزاوية المحصورة ${m("C = 30°")}. مساحته = ", "${a * b / 4} سم²",
                listOf("${a * b / 2} سم²", "${a * b} سم²", "${a * b / 8} سم²"), m("½ × $a × $b × sin 30° = ${a * b / 4}"))
        }
        t("g11", "distance", 1) {
            val x = i(-9, 9); val y = i(-9, 9)
            val (name, ans) = p(listOf("محور السينات" to "($x , ${-y})", "محور الصادات" to "(${-x} , $y)", "نقطة الأصل" to "(${-x} , ${-y})", "المستقيم y = x" to "($y , $x)"))
            Q("صورة النقطة ${m("($x , $y)")} بالتماثل حول $name هي", m(ans),
                listOf("($x , ${-y})", "(${-x} , $y)", "(${-x} , ${-y})", "($y , $x)").map { m(it) }.filter { it != m(ans) }, "")
        }
        t("g11", "distance") {
            val ax = i(-6, 6); val ay = i(-6, 6); val mx = i(-6, 6); val my = i(-6, 6)
            Q("صورة النقطة ${m("A($ax , $ay)")} بالتماثل حول النقطة ${m("M($mx , $my)")} هي", m("(${2 * mx - ax} , ${2 * my - ay})"),
                listOf(m("(${(ax + mx) / 2} , ${(ay + my) / 2})"), m("(${ax - 2 * mx} , ${ay - 2 * my})"), m("(${mx - ax} , ${my - ay})")),
                m("A′ = 2M − A"))
        }
        t("g11", "distance") {
            val (a, b, c) = p(listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(4, 5, 6), Triple(5, 5, 8), Triple(6, 6, 6), Triple(2, 3, 4)))
            val kind = when {
                a == b && b == c -> "متساوي الأضلاع"
                a * a + b * b == c * c -> "قائم الزاوية"
                a == b || b == c -> "متساوي الساقين"
                a * a + b * b > c * c -> "حاد الزوايا"
                else -> "منفرج الزاوية"
            }
            Q("المثلث الذي أطوال أضلاعه ${m("$a ، $b ، $c")} يكون", kind,
                listOf("متساوي الأضلاع", "قائم الزاوية", "متساوي الساقين", "منفرج الزاوية", "حاد الزوايا").filter { it != kind },
                m("$c² ؟ $a² + $b²  ⇐  ${c * c} ؟ ${a * a + b * b}"))
        }

        // =================================================== تالتة ثانوي إحصاء
        t("g12s", "probability", 1) {
            val total = p(6, 10, 20, 52); val fav = i(1, total - 1)
            Q("صندوق فيه ${m("$total")} كرة منها ${m("$fav")} حمراء. سُحبت كرة عشوائيًا، احتمال أن تكون حمراء = ", Frac.of(fav.toLong(), total.toLong()).toString(),
                listOf(Frac.of((total - fav).toLong(), total.toLong()).toString(), Frac.of(1, total.toLong()).toString(), Frac.of(fav.toLong(), (total - fav).toLong()).toString()),
                m("P = $fav ÷ $total"))
        }
        t("g12s", "probability", 1) {
            val pa = i(1, 9) / 10.0
            Q("إذا كان ${m("P(A) = ${num(pa)}")} فإن ${m("P(A′)")} = ", num(1 - pa), listOf(num(pa), "1", num(pa / 2)), m("1 − ${num(pa)}"))
        }
        t("g12s", "probability") {
            val pa = i(2, 6) / 10.0; val pb = i(1, 4) / 10.0; val pab = i(0, 1) / 10.0
            Q("إذا كان ${m("P(A) = ${num(pa)} ، P(B) = ${num(pb)} ، P(A ∩ B) = ${num(pab)}")} فإن ${m("P(A ∪ B)")} = ", num(pa + pb - pab),
                listOf(num(pa + pb), num(pa * pb), num(pa + pb + pab)), m("${num(pa)} + ${num(pb)} − ${num(pab)}"))
        }
        t("g12s", "probability") {
            val n = i(4, 9); val r = i(2, 3)
            Q("${m("${n}C$r")} = ", "${nCr(n, r)}", listOf("${nPr(n, r)}", "${n * r}", "${nCr(n, r - 1)}"), m("$n! ÷ ($r! × ${n - r}!) = ${nCr(n, r)}"))
        }
        t("g12s", "measures") {
            val mean = i(4, 20) * 5; val sd = i(1, 9)
            Q("مجموعة وسطها ${m("$mean")} وانحرافها المعياري ${m("$sd")}. معامل الاختلاف = ", "${num(sd * 100.0 / mean)}%",
                listOf("${num(mean * 100.0 / sd)}%", "${sd * mean}%", "${num(sd.toDouble() / mean)}%"), m("$sd ÷ $mean × 100%"))
        }
        t("g12s", "measures") {
            val mu = i(40, 80); val sd = i(2, 10); val z = i(-3, 3)
            Q("في توزيع وسطه ${m("$mu")} وانحرافه ${m("$sd")} ، الدرجة المعيارية للقيمة ${m("${mu + z * sd}")} = ", "$z",
                listOf("${-z}", "${z * sd}", "${mu + z}"), m("(${mu + z * sd} − $mu) ÷ $sd = $z"))
        }
        t("g12s", "correlation") {
            val n = p(5, 6, 7, 8, 9, 10); val sd2 = 2 * i(1, 20)
            val r = 1.0 - 6.0 * sd2 / (n * (n * n - 1))
            Q("إذا كان ${m("Σd² = $sd2")} لعدد ${m("n = $n")} من الأزواج ، فإن معامل ارتباط الرتب = ", num(r),
                listOf(num(-r), num(6.0 * sd2 / (n * (n * n - 1))), num(1 - sd2.toDouble() / n)), m("1 − 6×$sd2 ÷ ($n($n² − 1))"))
        }
        t("g12s", "correlation") {
            val b = nz(-4, 4); val xb = i(2, 10); val yb = i(10, 40)
            Q("إذا كان ميل خط الانحدار ${m("b = $b")} و ${m("x̄ = $xb ، ȳ = $yb")} فإن الجزء المقطوع ${m("a")} = ", "${yb - b * xb}",
                listOf("${yb + b * xb}", "${xb - b * yb}", "${yb * b}"), m("a = ȳ − b x̄ = $yb − ($b)($xb)"))
        }

        // =================================================== تالتة ثانوي رياضة
        t("g12", "algebra", 1) {
            val n = i(5, 10); val r = i(2, 4)
            Q("${m("${n}P$r")} = ", "${nPr(n, r)}", listOf("${nCr(n, r)}", "${n * r}", "${nPr(n, r - 1)}"), m("$n! ÷ ${n - r}!"))
        }
        t("g12", "algebra", 1) {
            val n = i(4, 15)
            Q("عدد حدود مفكوك ${m("(x + a)${sup(n)}")} = ", "${n + 1}", listOf("$n", "${n - 1}", "${2 * n}"), "عدد الحدود = n + 1")
        }
        t("g12", "algebra") {
            val (a, b, c) = p(listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(8, 15, 17), Triple(6, 8, 10)))
            Q("مقياس العدد المركب ${m("${sign() * a} ${sgnC(sign() * b)}i")} = ", "$c", listOf("${a + b}", "${c * c}", "${a * b}"), m("√($a² + $b²) = $c"))
        }
        t("g12", "algebra", 1) {
            val a = i(-9, 9); val b = i(-9, 9); val c = i(-9, 9); val d = i(-9, 9)
            Q("قيمة المحدد ${m("| $a  $b ; $c  $d |")} = ", "${a * d - b * c}", listOf("${a * d + b * c}", "${a * c - b * d}", "${b * c - a * d}"),
                m("($a)($d) − ($b)($c)"))
        }
        t("g12", "calculus", 1) {
            val a = nz(-5, 5); val n = i(2, 6); val x0 = i(-3, 3)
            var pw = 1L; repeat(n - 1) { pw *= x0 }
            Q("إذا كانت ${m("f(x) = ${a}x${sup(n)}")} فإن ${m("f′($x0)")} = ", "${a * n * pw}", listOf("${a * pw * x0}", "${a * (n - 1) * pw}", "${-a * n * pw}"),
                m("f′(x) = ${a * n}x${sup(n - 1)} ⇒ f′($x0) = ${a * n * pw}"))
        }
        t("g12", "calculus") {
            val a = nz(-4, 4); val b = i(-9, 9); val x0 = i(-3, 3)
            val m0 = 2 * a * x0 + b
            Q("ميل المماس لمنحنى ${m("y = ${quad(a, b, 0)}")} عند ${m("x = $x0")} = ", "$m0", listOf("${a * x0 * x0 + b * x0}", "${-m0}", "${2 * a + b}"),
                m("dy/dx = ${2 * a}x ${sgnC(b)} = $m0"))
        }
        t("g12", "calculus") {
            val a = i(1, 4) * 3; val up = i(1, 3)
            val res = a / 3 * up * up * up
            Q("${m("∫₀${sup(up)} ${a}x² dx")} = ", "$res", listOf("${a * up * up}", "${a * up * up * up}", "${res * 2}"), m("[${a / 3}x³]₀${sup(up)} = $res"))
        }
        t("g12", "dynamics", 1) {
            val u = i(0, 20); val a = i(1, 6); val tt = i(2, 10)
            Q("جسم بدأ بسرعة ${m("$u")} م/ث وعجلة ${m("$a")} م/ث². سرعته بعد ${m("$tt")} ثوانٍ = ", "${u + a * tt} م/ث",
                listOf("${u * tt + a} م/ث", "${a * tt} م/ث", "${u + a * tt * tt / 2} م/ث"), m("v = u + at = $u + $a × $tt"))
        }
        t("g12", "dynamics") {
            val u = 2 * i(0, 10); val a = 2 * i(1, 4); val tt = i(2, 8)
            Q("المسافة التي يقطعها جسم سرعته الابتدائية ${m("$u")} م/ث وعجلته ${m("$a")} م/ث² في ${m("$tt")} ث = ", "${u * tt + a * tt * tt / 2} م",
                listOf("${u * tt + a * tt * tt} م", "${(u + a * tt) * tt} م", "${u * tt} م"), m("s = ut + ½at² = $u×$tt + ½×$a×$tt²"))
        }
        t("g12", "dynamics", 1) {
            val mass = i(2, 50); val a = i(1, 10)
            Q("القوة اللازمة لتحريك جسم كتلته ${m("$mass")} كجم بعجلة ${m("$a")} م/ث² = ", "${mass * a} نيوتن",
                listOf("${mass + a} نيوتن", "${mass * 10} نيوتن", "${a * 10} نيوتن"), m("F = ma = $mass × $a"))
        }
        t("g12", "statics", 1) {
            val (a, b, c) = p(listOf(Triple(3, 4, 5), Triple(6, 8, 10), Triple(5, 12, 13), Triple(9, 12, 15)))
            Q("محصلة قوتين متعامدتين مقدارهما ${m("$a")} و ${m("$b")} نيوتن = ", "$c نيوتن", listOf("${a + b} نيوتن", "${b - a} نيوتن", "${a * b} نيوتن"),
                m("R = √($a² + $b²) = $c"))
        }
        t("g12", "statics", 1) {
            val f = i(2, 20); val d = i(1, 10)
            Q("عزم قوة مقدارها ${m("$f")} نيوتن حول نقطة تبعد عن خط عملها ${m("$d")} م = ", "${f * d} نيوتن.م", listOf("${f + d} نيوتن.م", "${f / d.coerceAtLeast(1)} نيوتن.م", "${f * d * 2} نيوتن.م"),
                m("M = F × d = $f × $d"))
        }
        registerTerm2Templates()
        registerQatarTemplates()
    }

    /** 12 -> ¹² */
    fun sup(v: Int): String = v.toString().map { c ->
        when (c) { '-' -> '⁻'; '0' -> '⁰'; '1' -> '¹'; '2' -> '²'; '3' -> '³'; '4' -> '⁴'; '5' -> '⁵'; '6' -> '⁶'; '7' -> '⁷'; '8' -> '⁸'; '9' -> '⁹'; else -> c }
    }.joinToString("")

    /** Signed term after the first one: "+ 3x", "− x", "" for 0. */
    internal fun tm(c: Int, v: String): String = when {
        c == 0 -> ""
        v.isEmpty() -> if (c > 0) " + $c" else " − ${-c}"
        c == 1 -> " + $v"
        c == -1 -> " − $v"
        c > 0 -> " + $c$v"
        else -> " − ${-c}$v"
    }
    /** Leading term: "x²", "−x²", "3x²". */
    internal fun lead(c: Int, v: String) = when (c) { 1 -> v; -1 -> "−$v"; else -> "$c$v" }
    /** ax² + bx + c written properly. */
    fun quad(a: Int, b: Int, c: Int, x: String = "x") = lead(a, "$x²") + tm(b, x) + tm(c, "")
    internal fun par(v: Int) = if (v < 0) "($v)" else "$v"

    private fun sgn(v: Int) = if (v >= 0) "+ $v" else "− ${-v}"
    internal fun sgnC(v: Int) = if (v >= 0) "+ $v" else "− ${-v}"

    fun nCr(n: Int, r: Int): Long { var res = 1L; for (k in 1..r) res = res * (n - r + k) / k; return res }
    fun nPr(n: Int, r: Int): Long { var res = 1L; for (k in 0 until r) res *= (n - k); return res }
}

package com.example.math

import com.example.math.QuestionGenerators.Q

private fun pt(x: Int, y: Int) = m("($x , $y)")
private fun pt3(x: Int, y: Int, z: Int) = m("($x , $y , $z)")
private fun fr(n: Int, d: Int) = Frac.of(n.toLong(), d.toLong()).toString()
private fun ipow(b: Int, e: Int): Int { var r = 1; repeat(e) { r *= b }; return r }
private fun xp(e: Int) = when (e) { 0 -> ""; 1 -> "x"; else -> "x${QuestionGenerators.sup(e)}" }
/** c·x^e, writing a plain number when e = 0. */
private fun ct(c: Int, e: Int) = if (e == 0) "$c" else QuestionGenerators.lead(c, xp(e))
private fun sub(v: Int) = v.toString().map { "₀₁₂₃₄₅₆₇₈₉"[it - '0'] }.joinToString("")
/** k·π/d written as "kπ/d", "π/d", "kπ". */
private fun piFrac(n: Int, d: Int): String {
    val f = Frac.of(n.toLong(), d.toLong())
    val top = when (f.n) { 1L -> "π"; -1L -> "−π"; else -> "${f.n}π" }
    return if (f.d == 1L) top else "$top/${f.d}"
}

private val PYTH = listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(8, 15, 17), Triple(7, 24, 25), Triple(6, 8, 10), Triple(9, 12, 15))
/** (a, b, c, d) with a² + b² + c² = d² */
private val QUAD4 = listOf(listOf(1, 2, 2, 3), listOf(2, 3, 6, 7), listOf(1, 4, 8, 9), listOf(4, 4, 7, 9), listOf(2, 6, 9, 11), listOf(2, 4, 4, 6))

// ===================================================================== مصر: الترم الثاني
internal fun QuestionGenerators.registerTerm2Templates() {
    // ---------------- أولى إعدادي
    t("g7", "transform", 1) {
        val x = nz(-9, 9); val y = nz(-9, 9)
        val (name, ans) = p(listOf("محور السينات" to (x to -y), "محور الصادات" to (-x to y), "نقطة الأصل" to (-x to -y)))
        val wrong = listOf(x to -y, -x to y, -x to -y, y to x).filter { it != ans }
        Q("صورة النقطة ${pt(x, y)} بالانعكاس في $name هي", pt(ans.first, ans.second), wrong.map { pt(it.first, it.second) },
            "الانعكاس في $name: ${pt(x, y)} ← ${pt(ans.first, ans.second)}")
    }
    t("g7", "transform", 1) {
        val x = i(-9, 9); val y = i(-9, 9); val a = nz(-6, 6); val b = nz(-6, 6)
        Q("صورة النقطة ${pt(x, y)} بالانتقال ${pt(a, b)} هي", pt(x + a, y + b),
            listOf(pt(x - a, y - b), pt(x + b, y + a), pt(a, b)), m("($x + ${par(a)} , $y + ${par(b)}) = (${x + a} , ${y + b})"))
    }
    t("g7", "transform") {
        val x = nz(-8, 8); var y = nz(-8, 8); if (y == x || y == -x) y = if (x > 0) x + 1 else x - 1
        val deg = p(90, 180, 270)
        val ans = when (deg) { 90 -> -y to x; 180 -> -x to -y; else -> y to -x }
        val all = listOf(-y to x, -x to -y, y to -x, y to x)
        Q("صورة النقطة ${pt(x, y)} بالدوران حول نقطة الأصل بزاوية ${m("$deg°")} في الاتجاه الموجب هي", pt(ans.first, ans.second),
            all.filter { it != ans }.map { pt(it.first, it.second) },
            when (deg) { 90 -> m("(x , y) → (−y , x)"); 180 -> m("(x , y) → (−x , −y)"); else -> m("(x , y) → (y , −x)") })
    }
    t("g7", "solids", 1) {
        val l = i(2, 12)
        if (rnd.nextBoolean())
            Q("حجم مكعب طول حرفه ${m("$l")} سم = ", "${l * l * l} سم³", listOf("${l * l} سم³", "${6 * l * l} سم³", "${3 * l} سم³"), m("V = $l³ = ${l * l * l}"))
        else
            Q("المساحة الكلية لمكعب طول حرفه ${m("$l")} سم = ", "${6 * l * l} سم²", listOf("${4 * l * l} سم²", "${l * l * l} سم²", "${6 * l} سم²"), m("6 × $l² = ${6 * l * l}"))
    }
    t("g7", "solids", 1) {
        val a = i(2, 15); val b = i(2, 10); val h = i(2, 12)
        Q("حجم متوازي مستطيلات أبعاده ${m("$a")} ، ${m("$b")} ، ${m("$h")} سم = ", "${a * b * h} سم³",
            listOf("${a + b + h} سم³", "${2 * (a + b) * h} سم³", "${a * b} سم³"), m("V = $a × $b × $h = ${a * b * h}"))
    }
    t("g7", "solids") {
        val a = i(2, 15); val b = i(2, 10); val h = i(2, 12)
        Q("المساحة الجانبية لمتوازي مستطيلات بُعدا قاعدته ${m("$a")} و ${m("$b")} سم وارتفاعه ${m("$h")} سم = ", "${2 * (a + b) * h} سم²",
            listOf("${a * b * h} سم²", "${(a + b) * h} سم²", "${2 * (a * b + b * h + a * h)} سم²"), m("2($a + $b) × $h = ${2 * (a + b) * h}"))
    }
    t("g7", "prob", 1) {
        val k = p(1, 2, 4, 5)
        val red = if (fr(6 - k, 6) == "${6 - k}/6") "" else " = ${fr(6 - k, 6)}"
        Q("عند إلقاء حجر نرد مرة واحدة ، احتمال ظهور عدد أكبر من ${m("$k")} = ", m(fr(6 - k, 6)),
            listOf(m(fr(k, 6)), m(fr(7 - k, 6)), m(fr(6 - k, 12))), "الأعداد الأكبر من $k عددها ${6 - k} ⇐ ${m("${6 - k}/6$red")}")
    }
    t("g7", "prob", 1) {
        val r = i(1, 9); val b = i(1, 9); val w = i(1, 9); val n = r + b + w
        Q("كيس به ${m("$r")} كرات حمراء و ${m("$b")} زرقاء و ${m("$w")} بيضاء. سُحبت كرة عشوائيًا ، احتمال أن تكون حمراء = ", m(fr(r, n)),
            listOf(m(fr(b, n)), m(fr(w, n)), m(fr(r, b + w))), m("$r ÷ $n = ${fr(r, n)}"))
    }
    t("g7", "prob", 1) {
        val p10 = i(1, 9)
        Q("إذا كان احتمال وقوع حدث ${m("0.$p10")} فإن احتمال عدم وقوعه = ", m(num((10 - p10) / 10.0)),
            listOf(m("0.$p10"), m("1.$p10"), m(num(p10 / 100.0))), m("1 − 0.$p10 = ${num((10 - p10) / 10.0)}"))
    }
    // ---------------- تانية إعدادي
    t("g8", "powers", 1) {
        val b = i(2, 5); val n = i(1, 3)
        Q("${m("$b${sup(-n)}")} = ", m("1/${ipow(b, n)}"), listOf(m("${-ipow(b, n)}"), m("${-b * n}"), m("${ipow(b, n)}")),
            m("$b${sup(-n)} = 1 ÷ $b${sup(n)} = 1/${ipow(b, n)}"))
    }
    t("g8", "powers") {
        val mant = i(11, 99); val e = i(3, 7)
        val whole = mant.toLong() * Math.pow(10.0, (e - 1).toDouble()).toLong()
        val ms = num(mant / 10.0)
        Q("الصيغة العلمية للعدد ${m(String.format(java.util.Locale.US, "%,d", whole))} هي", m("$ms × 10${sup(e)}"),
            listOf(m("$ms × 10${sup(e + 1)}"), m("$ms × 10${sup(e - 1)}"), m("$ms × 10${sup(-e)}")),
            "نحرك العلامة العشرية $e منازل ⇐ ${m("$ms × 10${sup(e)}")}")
    }
    t("g8", "powers", 1) {
        val a = p("x", "a", "y"); val mm = i(3, 9); val n = i(1, mm - 1)
        fun pw(e: Int) = if (e == 1) a else "$a${sup(e)}"
        Q("${m("$a${sup(mm)} × $a${sup(-n)}")} = ", m(pw(mm - n)),
            listOf(m("$a${sup(mm + n)}"), m("$a${sup(-mm * n)}"), m("$a${sup(n - mm)}")), "نجمع الأسس: ${m("$mm + (−$n) = ${mm - n}")}")
    }
    t("g8", "prob", 1) {
        val v = i(0, 2)
        val (txt, ans) = listOf("ظهور صورتين" to "1/4", "ظهور صورة واحدة على الأقل" to "3/4", "ظهور صورة وكتابة" to "1/2")[v]
        Q("عند إلقاء قطعتي نقود مرة واحدة ، احتمال $txt = ", m(ans), listOf("1/4", "3/4", "1/2", "1").filter { it != ans }.map { m(it) },
            "فضاء العينة 4 نواتج: ${m("{(ص,ص) , (ص,ك) , (ك,ص) , (ك,ك)}")}")
    }
    t("g8", "prob") {
        val n = i(10, 30); val k = p(2, 3, 5)
        val c = n / k
        Q("بطاقات مرقمة من ${m("1")} إلى ${m("$n")} ، سُحبت بطاقة عشوائيًا. احتمال أن يكون العدد من مضاعفات ${m("$k")} = ", m(fr(c, n)),
            listOf(m(fr(k, n)), m(fr(n - c, n)), m(fr(1, k + 1))), "مضاعفات $k من 1 إلى $n عددها ${m("$c")} ⇐ ${m("$c/$n = ${fr(c, n)}")}")
    }
    t("g8", "areas", 1) {
        val a = i(3, 40) * 2
        Q("مثلث ومتوازي أضلاع مشتركان في القاعدة ومحصوران بين مستقيمين متوازيين ، مساحة متوازي الأضلاع ${m("$a")} سم². مساحة المثلث = ", "${a / 2} سم²",
            listOf("$a سم²", "${2 * a} سم²", "${num(a / 4.0)} سم²"), "مساحة المثلث = ½ مساحة متوازي الأضلاع = ${a / 2}")
    }
    t("g8", "areas") {
        val a = i(2, 5); var b = i(2, 6); if (b == a) b++
        val bd = a * a; val bc = b * b; val ab = a * b
        if (bd < bc)
            Q("ABC مثلث قائم في A ، ${m("AD ⊥ BC")} ، ${m("AB = $ab")} سم ، ${m("BC = $bc")} سم. طول مسقط AB على BC = ", "$bd سم",
                listOf("${bc - bd} سم", "$ab سم", "${bd * 2} سم"), m("(AB)² = BD × BC ⇒ BD = ${ab * ab} ÷ $bc = $bd"))
        else
            Q("ABC مثلث قائم في A ، ${m("AD ⊥ BC")} ، ${m("BD = $bc")} سم ، ${m("DC = $bd")} سم. طول AD = ", "$ab سم",
                listOf("${bc + bd} سم", "${bd * bc} سم", "${(bd + bc) / 2} سم"), m("(AD)² = BD × DC = $bc × $bd = ${ab * ab} ⇒ AD = $ab"))
    }
    t("g8", "areas", 1) {
        val d1 = i(2, 15) * 2; val d2 = i(3, 20)
        Q("معين طولا قطريه ${m("$d1")} سم و ${m("$d2")} سم ، مساحته = ", "${d1 * d2 / 2} سم²",
            listOf("${d1 * d2} سم²", "${d1 + d2} سم²", "${2 * (d1 + d2)} سم²"), m("½ × $d1 × $d2 = ${d1 * d2 / 2}"))
    }
    // ---------------- تالتة إعدادي
    t("g9", "fractions", 1) {
        val a = nz(-9, 9); val b = nz(-9, 9)
        Q("مجال الدالة ${m("n(x) = (x ${sgnC(a)}) / (x ${sgnC(-b)})")} هو", m("R − {$b}"),
            listOf(m("R − {${-b}}"), m("R − {${-a}}"), m("R")), "صفر المقام: ${m("x ${sgnC(-b)} = 0 ⇒ x = $b")}")
    }
    t("g9", "fractions") {
        val a = i(1, 9)
        Q("أبسط صورة للكسر ${m("(x² − ${a * a}) / (x − $a)")} هي", m("x + $a"),
            listOf(m("x − $a"), m("x² + $a"), m("x + ${a * a}")), m("(x − $a)(x + $a) ÷ (x − $a) = x + $a ، x ≠ $a"))
    }
    t("g9", "fractions") {
        val a = i(2, 9)
        Q("مجال الدالة ${m("n(x) = 5 / (x² − ${a * a})")} هو", m("R − {$a , −$a}"),
            listOf(m("R − {$a}"), m("R − {${a * a}}"), m("R − {−$a}")), m("x² − ${a * a} = 0 ⇒ x = ±$a"))
    }
    t("g9", "prob") {
        val pa = i(3, 6); val pb = i(2, 5); val pab = i(1, minOf(pa, pb) - 1)
        Q("إذا كان ${m("P(A) = 0.$pa")} ، ${m("P(B) = 0.$pb")} ، ${m("P(A ∩ B) = 0.$pab")} فإن ${m("P(A ∪ B)")} = ", m(num((pa + pb - pab) / 10.0)),
            listOf(m(num((pa + pb) / 10.0)), m(num(pa * pb / 100.0)), m(num((pa + pb + pab) / 10.0))),
            m("0.$pa + 0.$pb − 0.$pab = ${num((pa + pb - pab) / 10.0)}"))
    }
    t("g9", "prob", 1) {
        val pa = i(1, 5); val pb = i(1, 9 - pa)
        Q("إذا كان A و B حدثين متنافيين ، ${m("P(A) = 0.$pa")} ، ${m("P(B) = 0.$pb")} فإن ${m("P(A ∪ B)")} = ", m(num((pa + pb) / 10.0)),
            listOf(m("0"), m(num(pa * pb / 100.0)), m(num(kotlin.math.abs(pa - pb) / 10.0))), "متنافيان ⇐ ${m("P(A ∩ B) = 0")}")
    }
    t("g9", "prob") {
        val pa = i(4, 9); val pab = i(1, pa - 1)
        Q("إذا كان ${m("P(A) = 0.$pa")} ، ${m("P(A ∩ B) = 0.$pab")} فإن ${m("P(A − B)")} = ", m(num((pa - pab) / 10.0)),
            listOf(m(num((pa + pab) / 10.0)), m(num(pab / 10.0)), m(num((10 - pa) / 10.0))), m("P(A) − P(A ∩ B) = ${num((pa - pab) / 10.0)}"))
    }
    t("g9", "circle") {
        val (a, b, c) = p(PYTH); val k = i(1, 2)
        Q("دائرة طول نصف قطرها ${m("${c * k}")} سم ، رُسم وتر على بعد ${m("${a * k}")} سم من مركزها. طول الوتر = ", "${2 * b * k} سم",
            listOf("${b * k} سم", "${(c - a) * k} سم", "${2 * (c - a) * k} سم"), m("½ الوتر = √(${c * k}² − ${a * k}²) = ${b * k} ⇒ الوتر = ${2 * b * k}"))
    }
    t("g9", "circle") {
        val (a, b, c) = p(PYTH)
        Q("نقطة تبعد ${m("$c")} سم عن مركز دائرة طول نصف قطرها ${m("$a")} سم. طول المماس المرسوم منها = ", "$b سم",
            listOf("${c - a} سم", "${c + a} سم", "$c سم"), m("L = √($c² − $a²) = $b"))
    }
    t("g9", "circle", 1) {
        val x = i(5, 34) * 5
        Q("ABCD شكل رباعي دائري فيه ${m("m(∠A) = $x°")} ، فإن ${m("m(∠C)")} = ", m("${180 - x}°"),
            listOf(m("$x°"), m("${360 - x}°"), m("${x / 5 * 2}°")), "المتقابلتان في الرباعي الدائري متكاملتان: ${m("180° − $x° = ${180 - x}°")}")
    }
    // ---------------- أولى ثانوي
    t("g10", "matrices", 1) {
        val a = nz(-6, 6); val b = nz(-6, 6); val c = nz(-6, 6); val d = nz(-6, 6)
        Q("قيمة المحدد ${m("| $a  $b ; $c  $d |")} = ", "${a * d - b * c}",
            listOf("${a * d + b * c}", "${a * c - b * d}", "${b * c - a * d}"), m("($a)($d) − ($b)($c) = ${a * d - b * c}"))
    }
    t("g10", "matrices", 1) {
        val mm = i(1, 4); val n = i(2, 5); var k = i(1, 5); if (k == mm) k = mm % 5 + 1
        Q("إذا كانت A على النظم ${m("$mm × $n")} و B على النظم ${m("$n × $k")} فإن نظم ${m("AB")} = ", m("$mm × $k"),
            listOf(m("$n × $n"), m("$k × $mm"), "غير معرّف"), "عدد أعمدة A = عدد صفوف B ⇐ النظم ${m("$mm × $k")}")
    }
    t("g10", "matrices") {
        val a = i(1, 9); val b = i(1, 9); val px = i(2, 9); val qy = i(2, 9); val rx = i(1, px - 1); val sy = i(1, qy - 1)
        val v = listOf(0 to 0, px to 0, 0 to qy, rx to sy)
        val vals = v.map { a * it.first + b * it.second }
        val mx = vals.max()
        Q("رؤوس منطقة الحل ${v.joinToString(" ، ") { pt(it.first, it.second) }}. القيمة العظمى لدالة الهدف ${m("P = ${a}x + ${b}y")} = ", "$mx",
            vals.filter { it != mx }.map { "$it" } + "${a + b}", "نعوض بالرؤوس: ${m(vals.joinToString(" ، "))} ⇐ العظمى $mx")
    }
    t("g10", "trig2", 1) {
        val (a, b, c) = p(PYTH.take(4))
        val askCos = rnd.nextBoolean()
        Q("إذا كان ${m("sin θ = $a/$c")} حيث θ زاوية حادة ، فإن ${m(if (askCos) "cos θ" else "tan θ")} = ",
            m(if (askCos) "$b/$c" else "$a/$b"), listOf(m("$c/$a"), m(if (askCos) "$a/$b" else "$b/$c"), m("$b/$a")),
            "المجاور = ${m("√($c² − $a²) = $b")}")
    }
    t("g10", "trig2") {
        val deg = p(30, 45, 60, 90, 120, 180); val r = i(2, 12)
        Q("طول القوس في دائرة نصف قطرها ${m("$r")} سم ويقابل زاوية مركزية ${m("$deg°")} = ", "${m(piFrac(deg * r, 180))} سم",
            listOf("${m(piFrac(deg * r, 360))} سم", "${m("${deg * r}")} سم", "${m(piFrac(deg, 180))} سم"),
            m("l = θ r = (${piFrac(deg, 180)}) × $r = ${piFrac(deg * r, 180)}"))
    }
    t("g10", "trig2") {
        val r = i(1, 6) * 2; val th = i(1, 3)
        Q("مساحة قطاع دائري نصف قطره ${m("$r")} سم وقياس زاويته ${m("$th")} راديان = ", "${r * r * th / 2} سم²",
            listOf("${r * r * th} سم²", "${r * th} سم²", "${r * th / 2} سم²"), m("½ × $r² × $th = ${r * r * th / 2}"))
    }
    // ---------------- تانية ثانوي
    t("g11", "explog", 1) {
        val b = p(2, 3, 5, 10); val n = i(1, if (b == 2) 6 else 3)
        Q("${m("log${sub(b)} ${ipow(b, n)}")} = ", "$n", listOf("${n + 1}", "${ipow(b, n) / b}", "${b * n}"), m("$b${sup(n)} = ${ipow(b, n)}"))
    }
    t("g11", "explog") {
        val b = p(2, 3); val x = i(1, 3); val y = i(1, 3)
        Q("${m("log${sub(b)} ${ipow(b, x)} + log${sub(b)} ${ipow(b, y)}")} = ", "${x + y}",
            listOf("${x * y}", "${ipow(b, x) + ipow(b, y)}", "${x + y + 1}"), m("log${sub(b)} ${ipow(b, x + y)} = ${x + y}"))
    }
    t("g11", "explog") {
        val b = p(2, 3, 5); val n = i(2, if (b == 2) 6 else 4); val k = nz(-3, 3)
        Q("حل المعادلة ${m("$b^(x ${sgnC(k)}) = ${ipow(b, n)}")} هو", m("x = ${n - k}"),
            listOf(m("x = ${n + k}"), m("x = $n"), m("x = ${ipow(b, n) - k}")), "${m("x ${sgnC(k)} = $n")} ⇐ ${m("x = ${n - k}")}")
    }
    t("g11", "limits", 1) {
        val a = nz(-9, 9)
        Q("${m("lim(x→$a) (x² − ${a * a}) / (x − ${par(a)})")} = ", "${2 * a}",
            listOf("0", "$a", "غير موجودة"), m("(x − ${par(a)})(x + ${par(a)}) ÷ (x − ${par(a)}) = x + ${par(a)} → ${2 * a}"))
    }
    t("g11", "limits", 1) {
        val a = i(-4, 4); val b = i(-6, 6); val c = i(-9, 9)
        Q("${m("lim(x→$a) (${quad(1, b, c)})")} = ", "${a * a + b * a + c}",
            listOf("${a * a - b * a + c}", "$c", "${a * a + b + c}"), m("${par(a)}² ${sgnC(b)} × ${par(a)} ${sgnC(c)} = ${a * a + b * a + c}"))
    }
    t("g11", "limits") {
        val a = nz(-8, 8); val b = nz(1, 8); val c = i(-9, 9); val d = i(-9, 9)
        Q("${m("lim(x→∞) (${quad(a, c, 1)}) / (${quad(b, d, 2)})")} = ", m(fr(a, b)),
            listOf("0", "∞", m(fr(b, a))), "نقسم على ${m("x²")} ⇐ ${m("$a ÷ $b = ${fr(a, b)}")}")
    }
    // ---------------- تالتة ثانوي: فراغية
    t("g12", "solid", 1) {
        val qd = p(QUAD4); val d = qd[3]; val dx = qd.take(3).shuffled(rnd)
        val x1 = i(-5, 5); val y1 = i(-5, 5); val z1 = i(-5, 5)
        val sx = sign(); val sy = sign(); val sz = sign()
        val (a, b, c) = Triple(dx[0] * sx, dx[1] * sy, dx[2] * sz)
        Q("البعد بين النقطتين ${pt3(x1, y1, z1)} و ${pt3(x1 + a, y1 + b, z1 + c)} = ", "$d",
            listOf("${kotlin.math.abs(a) + kotlin.math.abs(b) + kotlin.math.abs(c)}", "${d * d}", "${d + 1}"),
            m("√(${a * a} + ${b * b} + ${c * c}) = √${d * d} = $d"))
    }
    t("g12", "solid", 1) {
        val a1 = i(-5, 5); val a2 = i(-5, 5); val a3 = i(-5, 5); val b1 = i(-5, 5); val b2 = i(-5, 5); val b3 = i(-5, 5)
        val dot = a1 * b1 + a2 * b2 + a3 * b3
        Q("إذا كان ${m("A = ($a1 , $a2 , $a3)")} ، ${m("B = ($b1 , $b2 , $b3)")} فإن ${m("A · B")} = ", "$dot",
            listOf("${a1 * b1 - a2 * b2 + a3 * b3}", "${a1 + b1 + a2 + b2 + a3 + b3}", "${-dot + 1}"),
            m("($a1)($b1) + ($a2)($b2) + ($a3)($b3) = $dot"))
    }
    t("g12", "solid") {
        val x1 = i(-9, 9) * 2; val y1 = i(-9, 9) * 2; val z1 = i(-9, 9) * 2; val x2 = i(-9, 9) * 2; val y2 = i(-9, 9) * 2; val z2 = i(-9, 9) * 2
        Q("منتصف القطعة المستقيمة بين ${pt3(x1, y1, z1)} و ${pt3(x2, y2, z2)} هو", pt3((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2),
            listOf(pt3(x2 - x1, y2 - y1, z2 - z1), pt3((x2 - x1) / 2, (y2 - y1) / 2, (z2 - z1) / 2), pt3(x1 + x2, y1 + y2, z1 + z2)),
            "نجمع الإحداثيات المتناظرة ونقسم على 2")
    }
}

// ===================================================================== قطر
internal fun QuestionGenerators.registerQatarTemplates() {
    t("q7", "integers", 1) {
        val a = nz(-20, 20); val b = nz(-20, 20)
        Q("${m("$a − ${par(b)}")} = ", "${a - b}", listOf("${a + b}", "${b - a}", "${-a - b}"), m("$a − ${par(b)} = $a + ${par(-b)} = ${a - b}"))
    }
    t("q7", "integers", 1) {
        val a = nz(-12, 12); val b = nz(-12, 12)
        Q("${m("${par(a)} × ${par(b)}")} = ", "${a * b}", listOf("${-a * b}", "${a + b}", "${a - b}"), "إشارتان ${if ((a > 0) == (b > 0)) "متشابهتان ⇐ موجب" else "مختلفتان ⇐ سالب"}")
    }
    t("q7", "integers") {
        val a = i(1, 5); val b = i(2, 9); val c = i(1, 5); var d = i(2, 9); if (d == b) d++
        Q("${m("$a/$b + $c/$d")} = ", m(fr(a * d + b * c, b * d)), listOf(m(fr(a + c, b + d)), m(fr(a * c, b * d)), m(fr(a + c, b * d))),
            m("($a × $d + $b × $c) ÷ ($b × $d) = ${a * d + b * c}/${b * d}" + if (fr(a * d + b * c, b * d) == "${a * d + b * c}/${b * d}") "" else " = ${fr(a * d + b * c, b * d)}"))
    }
    t("q7", "integers", 1) {
        val a = i(2, 20); val b = i(2, 9); val c = i(2, 9)
        Q("${m("$a + $b × $c")} = ", "${a + b * c}", listOf("${(a + b) * c}", "${a * b + c}", "${a + b + c}"), "الضرب قبل الجمع: ${m("$a + ${b * c} = ${a + b * c}")}")
    }
    alias("q7/expr", "g7/algebra")
    alias("q7/ratio", "g7/ratio")
    alias("q7/geo", "g7/geometry")
    alias("q7/stats", "g7/stats", "g7/prob")

    alias("q8/powers", "g8/powers", "g8/real")
    alias("q8/linear", "g9/analytic")
    t("q8", "linear", 1) {
        val mm = nz(-6, 6); val b = i(-9, 9); val x = i(-5, 5)
        Q("إذا كانت ${m("f(x) = ${lead(mm, "x")}${tm(b, "")}")} فإن ${m("f($x)")} = ", "${mm * x + b}",
            listOf("${mm * x - b}", "${mm + x + b}", "${mm * b + x}"), m("$mm × ${par(x)} ${sgnC(b)} = ${mm * x + b}"))
    }
    t("q8", "pyth", 1) {
        val (a, b, c) = p(PYTH)
        Q("مثلث قائم طول وتره ${m("$c")} سم وأحد ضلعي القائمة ${m("$a")} سم. طول الضلع الآخر = ", "$b سم",
            listOf("${c - a} سم", "${c + a} سم", "${b + 1} سم"), m("√($c² − $a²) = √${b * b} = $b"))
    }
    t("q8", "pyth") {
        val (a, b, c) = p(PYTH); val right = rnd.nextBoolean(); val cc = if (right) c else c + 1
        Q("مثلث أطوال أضلاعه ${m("$a")} ، ${m("$b")} ، ${m("$cc")} سم. هذا المثلث", if (right) "قائم الزاوية" else "ليس قائم الزاوية",
            listOf(if (right) "ليس قائم الزاوية" else "قائم الزاوية", "متساوي الأضلاع", "متساوي الساقين"),
            m("$a² + $b² = ${a * a + b * b}") + " و " + m("$cc² = ${cc * cc}") + if (right) " ⇐ متساويان" else " ⇐ غير متساويين")
    }
    t("q8", "pyth", 1) {
        val (a, b, c) = p(PYTH); val k = i(1, 3)
        Q("مثلث قائم طولا ضلعي القائمة ${m("${a * k}")} و ${m("${b * k}")} سم. طول الوتر = ", "${c * k} سم",
            listOf("${(a + b) * k} سم", "${(b - a) * k + c} سم", "${c * k * c * k} سم"), m("√(${a * k}² + ${b * k}²) = ${c * k}"))
    }
    t("q8", "pyth") {
        val (a, b, c) = p(PYTH); val x1 = i(-5, 5); val y1 = i(-5, 5)
        Q("المسافة بين النقطتين ${pt(x1, y1)} و ${pt(x1 + a, y1 + b)} = ", "$c", listOf("${a + b}", "${c * c}", "${b - a}"), m("√($a² + $b²) = $c"))
    }
    alias("q8/transform", "g7/transform")
    t("q8", "transform", 1) {
        val x = nz(-6, 6); val y = nz(-6, 6); val k = p(2, 3, 4)
        Q("صورة النقطة ${pt(x, y)} بالتمدد الذي مركزه نقطة الأصل ومعامله ${m("$k")} هي", pt(k * x, k * y),
            listOf(pt(x + k, y + k), pt(k * x, y), pt(x, k * y)), m("($k × ${par(x)} , $k × ${par(y)})"))
    }
    t("q8", "transform") {
        val k = p(2, 3, 4, 5); val a = i(2, 12)
        Q("شكلان متشابهان معامل التشابه بينهما ${m("$k")} ومساحة الأصغر ${m("$a")} سم². مساحة الأكبر = ", "${a * k * k} سم²",
            listOf("${a * k} سم²", "${a * k * k * k} سم²", "${a + k} سم²"), m("$a × $k² = ${a * k * k}"))
    }
    alias("q8/volume", "g7/solids")
    t("q8", "volume") {
        val r = i(1, 6); val h = i(1, 4) * 3
        Q("حجم مخروط نصف قطر قاعدته ${m("$r")} سم وارتفاعه ${m("$h")} سم = ", "${m("${r * r * h / 3}π")} سم³",
            listOf("${m("${r * r * h}π")} سم³", "${m("${r * h}π")} سم³", "${m("${2 * r * h / 3}π")} سم³"), m("⅓ π × $r² × $h = ${r * r * h / 3}π"))
    }
    t("q8", "volume") {
        val r = i(1, 3) * 3
        Q("حجم كرة نصف قطرها ${m("$r")} سم = ", "${m("${4 * r * r * r / 3}π")} سم³",
            listOf("${m("${4 * r * r}π")} سم³", "${m("${r * r * r}π")} سم³", "${m("${4 * r * r * r}π")} سم³"), m("⁴⁄₃ π × $r³ = ${4 * r * r * r / 3}π"))
    }
    t("q8", "volume", 1) {
        val r = i(1, 7); val h = i(2, 12)
        Q("حجم أسطوانة نصف قطر قاعدتها ${m("$r")} سم وارتفاعها ${m("$h")} سم = ", "${m("${r * r * h}π")} سم³",
            listOf("${m("${2 * r * h}π")} سم³", "${m("${r * h}π")} سم³", "${m("${2 * r * r * h}π")} سم³"),
            m("π × $r² × $h = ${r * r * h}π"))
    }

    alias("q9/poly", "g8/algebra")
    t("q9", "systems") {
        val x = nz(-6, 6); val y = nz(-6, 6); val a = nz(1, 3); val b = nz(1, 3)
        Q("حل النظام ${m("x + y = ${x + y}")} ، ${m("${lead(a, "x")}${tm(-b, "y")} = ${a * x - b * y}")} هو", pt(x, y),
            listOf(pt(y, x), pt(-x, y), pt(x, -y)), "من الأولى ${m("y = ${x + y} − x")} ونعوض في الثانية ⇐ ${m("x = $x ، y = $y")}")
    }
    t("q9", "systems", 1) {
        val a = nz(1, 5); val b = nz(-9, 9); val v = i(0, 2)
        val (second, ans) = when (v) {
            0 -> "y = ${lead(a, "x")}${tm(b + 3, "")}" to "لا يوجد حل"
            1 -> "y = ${lead(-a, "x")}${tm(b, "")}" to "حل وحيد"
            else -> "${lead(2, "y")} = ${lead(2 * a, "x")}${tm(2 * b, "")}" to "عدد لا نهائي من الحلول"
        }
        Q("عدد حلول النظام ${m("y = ${lead(a, "x")}${tm(b, "")}")} ، ${m(second)} :", ans,
            listOf("لا يوجد حل", "حل وحيد", "عدد لا نهائي من الحلول", "حلان فقط").filter { it != ans },
            when (v) { 0 -> "الميلان متساويان والمقطعان مختلفان ⇐ متوازيان"; 1 -> "الميلان مختلفان ⇐ متقاطعان"; else -> "المعادلة الثانية هي الأولى مضروبة في 2 ⇐ منطبقان" })
    }
    t("q9", "quad") {
        val r1 = nz(-8, 8); var r2 = nz(-8, 8); if (r2 == r1) r2 = -r1 + 1
        Q("حلول المعادلة ${m("${quad(1, -(r1 + r2), r1 * r2)} = 0")} هي", m("x = $r1 ، x = $r2"),
            listOf(m("x = ${-r1} ، x = ${-r2}"), m("x = $r1 ، x = ${-r2}"), m("x = ${r1 + r2} ، x = ${r1 * r2}")), m("(x ${sgnC(-r1)})(x ${sgnC(-r2)}) = 0"))
    }
    t("q9", "quad", 1) {
        val a = nz(-3, 3); val h = nz(-5, 5); val k = i(-9, 9)
        Q("رأس منحنى الدالة ${m("f(x) = ${quad(a, -2 * a * h, a * h * h + k)}")} هو", pt(h, k),
            listOf(pt(-h, k), pt(h, -k), pt(k, h)), m("x = −b ÷ 2a = $h ⇒ f($h) = $k"))
    }
    t("q9", "quad") {
        val a = nz(1, 4); val b = i(-9, 9); val c = i(-9, 9)
        val d = b * b - 4 * a * c
        val ans = when { d > 0 -> "حلان حقيقيان مختلفان"; d == 0 -> "حل حقيقي واحد (مكرر)"; else -> "لا توجد حلول حقيقية" }
        Q("المعادلة ${m("${quad(a, b, c)} = 0")} لها", ans,
            listOf("حلان حقيقيان مختلفان", "حل حقيقي واحد (مكرر)", "لا توجد حلول حقيقية", "ثلاثة حلول").filter { it != ans },
            m("b² − 4ac = ${par(b)}² − 4($a)(${c}) = $d"))
    }
    alias("q9/trig", "g9/trig")
    alias("q9/prob", "g9/prob", "g9/stats")

    t("q10", "functions") {
        val a = nz(-4, 4); val b = i(-6, 6); val c = nz(-4, 4); val d = i(-6, 6); val x = i(-3, 3)
        val g = c * x + d; val ans = a * g + b
        Q("إذا كانت ${m("f(x) = ${lead(a, "x")}${tm(b, "")}")} ، ${m("g(x) = ${lead(c, "x")}${tm(d, "")}")} فإن ${m("(f ∘ g)($x)")} = ", "$ans",
            listOf("${c * (a * x + b) + d}", "${(a * x + b) * g}", "${a * x + b + g}"), m("g($x) = $g ⇒ f($g) = $ans"))
    }
    t("q10", "functions", 1) {
        val h = nz(-6, 6); val k = nz(-6, 6)
        Q("رأس منحنى الدالة ${m("f(x) = (x ${sgnC(-h)})² ${sgnC(k)}")} هو", pt(h, k),
            listOf(pt(-h, k), pt(h, -k), pt(-h, -k)), "إزاحة ${m("y = x²")} أفقيًا ${m("$h")} ورأسيًا ${m("$k")}")
    }
    t("q10", "functions") {
        val a = nz(2, 5); val b = i(-9, 9)
        Q("الدالة العكسية لـ ${m("f(x) = ${a}x${tm(b, "")}")} هي", m("f⁻¹(x) = (x ${sgnC(-b)}) / $a"),
            listOf(m("f⁻¹(x) = (x ${sgnC(b)}) / $a"), m("f⁻¹(x) = ${a}x ${sgnC(-b)}"), m("f⁻¹(x) = 1 / (${a}x${tm(b, "")})")),
            "نبدّل x و y ونحل: ${m("x = ${a}y${tm(b, "")} ⇒ y = (x ${sgnC(-b)}) / $a")}")
    }
    alias("q10/seq", "g11/induction")
    alias("q10/trig", "g10/trig", "g10/trig2")
    alias("q10/vectors", "g10/vectors", "g9/analytic")
    alias("q10/stats", "g9/stats", "g12s/measures")

    alias("q11/explog", "g11/explog")
    alias("q11/polyrat", "g9/fractions")
    t("q11", "polyrat", 1) {
        val a = nz(-4, 4); val b = i(-5, 5); val c = i(-9, 9); val x = i(-3, 3)
        Q("باقي قسمة ${m("p(x) = ${quad(a, b, c)}")} على ${m("(x ${sgnC(-x)})")} = ", "${a * x * x + b * x + c}",
            listOf("${a * x * x - b * x + c}", "$c", "${a + b + c}"), "الباقي = ${m("p($x) = ${a * x * x + b * x + c}")}")
    }
    alias("q11/identities", "g11/trig")
    t("q11", "identities") {
        val (a, b, c) = p(PYTH.take(4))
        if (rnd.nextBoolean())
            Q("إذا كان ${m("sin θ = $a/$c")} حيث θ حادة ، فإن ${m("sin 2θ")} = ", m(fr(2 * a * b, c * c)),
                listOf(m(fr(2 * a, c)), m(fr(a * b, c * c)), m(fr(c * c - 2 * a * a, c * c))), m("2 × $a/$c × $b/$c = ${fr(2 * a * b, c * c)}"))
        else
            Q("إذا كان ${m("sin θ = $a/$c")} حيث θ حادة ، فإن ${m("cos 2θ")} = ", m(fr(c * c - 2 * a * a, c * c)),
                listOf(m(fr(2 * a * b, c * c)), m(fr(2 * a, c)), m(fr(c * c - a * a, c * c))), m("1 − 2 × ($a/$c)² = ${fr(c * c - 2 * a * a, c * c)}"))
    }
    t("q11", "complex", 1) {
        val n = i(5, 60)
        val vals = listOf("1", "i", "−1", "−i")
        val ans = vals[n % 4]
        Q("${m("i${sup(n)}")} = ", m(ans), vals.filter { it != ans }.map { m(it) }, "باقي قسمة $n على 4 = ${n % 4} ⇐ ${m("i${sup(n % 4)} = $ans")}")
    }
    t("q11", "complex", 1) {
        val a = i(-9, 9); val b = nz(-9, 9); val c = i(-9, 9); val d = nz(-9, 9)
        fun z(x: Int, y: Int) = when { y == 0 -> "$x"; x == 0 -> lead(y, "i"); else -> "$x${tm(y, "i")}" }
        if (b + d == 0) return@t Q("${m("(${z(a, b)}) − (${z(c, d)})")} = ", m(z(a - c, b - d)), listOf(m(z(a + c, b + d)), m(z(a - c, b + d)), m(z(c - a, d - b))), "نطرح الحقيقي من الحقيقي والتخيلي من التخيلي")
        Q("${m("(${z(a, b)}) + (${z(c, d)})")} = ", m(z(a + c, b + d)), listOf(m(z(a - c, b - d)), m(z(a + d, b + c)), m(z(a * c, b * d))),
            "نجمع الحقيقي مع الحقيقي والتخيلي مع التخيلي")
    }
    t("q11", "complex") {
        val (a, b, c) = p(PYTH)
        Q("مقياس العدد المركب ${m("$a ${tm(b, "i").trim()}")} = ", "$c", listOf("${a + b}", "${c * c}", "${b - a}"), m("√($a² + $b²) = $c"))
    }
    t("q11", "complex") {
        val a = nz(1, 9); val b = nz(1, 9)
        Q("${m("($a + ${lead(b, "i")})($a − ${lead(b, "i")})")} = ", "${a * a + b * b}", listOf("${a * a - b * b}", "${a * a}", "${(a + b) * (a - b) + 1}"), m("$a² + $b² = ${a * a + b * b}"))
    }
    alias("q11/series", "g11/induction")

    alias("q12/limits", "g11/limits")
    t("q12", "deriv") {
        val a = nz(-4, 4); val b = i(-6, 6); val c = i(-9, 9); val x = i(-3, 3)
        Q("ميل المماس لمنحنى ${m("y = ${quad(a, b, c)}")} عند ${m("x = $x")} = ", "${2 * a * x + b}",
            listOf("${a * x * x + b * x + c}", "${2 * a * x}", "${a * x + b}"), m("y′ = ${lead(2 * a, "x")}${tm(b, "")} ⇒ y′($x) = ${2 * a * x + b}"))
    }
    t("q12", "deriv") {
        val a = nz(1, 4); val n = i(2, 4); val x = p(-2, -1, 1, 2)
        val ans = a * n * ipow(x, n - 1)
        Q("إذا كانت ${m("f(x) = ${lead(a, xp(n))}")} فإن ${m("f′(${x})")} = ", "$ans",
            listOf("${a * ipow(x, n)}", "${a * n * ipow(x, n)}", "${-ans + 1}"), m("f′(x) = ${lead(a * n, xp(n - 1))} ⇒ f′($x) = $ans"))
    }
    t("q12", "deriv", 1) {
        val a = nz(-6, 6); val n = i(2, 6); val b = i(-9, 9)
        Q("إذا كانت ${m("f(x) = ${lead(a, xp(n))}${tm(b, "x")}")} فإن ${m("f′(x)")} = ", m("${lead(a * n, xp(n - 1))}${tm(b, "")}"),
            listOf(m("${lead(a * n, xp(n))}${tm(b, "")}"), m(lead(a, xp(n - 1)) + tm(b, "")), m("${lead(a * n, xp(n - 1))}${tm(b, "x")}")),
            "مشتقة القوة: ${m("n xⁿ⁻¹")}")
    }
    t("q12", "integral", 1) {
        val n = i(1, 3); val k = i(1, 3)
        Q("${m("∫₀^$k ${lead(n + 1, xp(n))} dx")} = ",
            "${ipow(k, n + 1)}", listOf("${(n + 1) * ipow(k, n)}", "${ipow(k, n)}", "${(n + 1) * ipow(k, n + 1)}"),
            m("[x${sup(n + 1)}]₀^$k = ${ipow(k, n + 1)}"))
    }
    t("q12", "integral") {
        val n = i(1, 4); val a = (n + 1) * nz(-4, 4)
        val c = a / (n + 1)
        Q("${m("∫ ${lead(a, xp(n))} dx")} = ", m("${lead(c, xp(n + 1))} + C"),
            listOf(m("${lead(a, xp(n + 1))} + C"), m("${ct(a * n, n - 1)} + C"), m("${lead(c, xp(n))} + C")),
            m("$a × x${sup(n + 1)} ÷ ${n + 1} = ${lead(c, "x${sup(n + 1)}")}"))
    }
    t("q12", "integral", 1) {
        val b = i(1, 6); val c = i(0, 9)
        Q("${m("∫₀^$b (2x${tm(c, "")}) dx")} = ", "${b * b + c * b}", listOf("${b * b}", "${2 * b + c}", "${b * b + c}"), m("[x²${tm(c, "x")}]₀^$b = ${b * b + c * b}"))
    }
    alias("q12/prob", "g12s/probability")
}

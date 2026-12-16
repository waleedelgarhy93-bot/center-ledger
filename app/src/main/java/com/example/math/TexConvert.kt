package com.example.math

/**
 * Turns the library's plain formulas ("aᵐ × aⁿ = aᵐ⁺ⁿ", "√(b² − 4ac)", "a/b = c/d") into LaTeX for KaTeX,
 * so roots, fractions and powers look like the textbook.
 *
 * A formula the teacher writes himself can be LaTeX directly: if it has a backslash or is wrapped in $…$
 * it is used as is.
 */
object TexConvert {

    /** One display line: either math (LaTeX) or a mostly-Arabic sentence kept as plain right-to-left text. */
    data class Line(val tex: String?, val text: String?)

    fun lines(body: String): List<Line> {
        val b = body.trim()
        if (isTex(b)) return b.removeSurrounding("$$").removeSurrounding("$").split("\n").filter { it.isNotBlank() }.map { Line(it.trim(), null) }
        // wide gaps (4+ spaces) separate independent formulas: one per line, so they fit a phone screen
        return b.split("\n").filter { it.isNotBlank() }
            .flatMap { line -> if (mostlyArabic(line)) listOf(line) else line.split(Regex(" {4,}")) }
            // a long line breaks before "⇒ / ⇔" and before a condition in brackets
            .flatMap { line ->
                if (line.length < 26 || mostlyArabic(line)) listOf(line)
                else line.replace(Regex(" {2,}([⇒⇔]) {2,}"), "\n$1 ").replace(Regex(" {3,}\\("), "\n(").split("\n")
            }
            .map { it.trim() }.filter { it.isNotEmpty() && it != "،" && it != "," && it != "؛" }
            .map { line -> if (mostlyArabic(line)) Line(null, line) else Line(toTex(line), null) }
    }

    fun isTex(s: String) = s.contains('\\') || (s.startsWith("$") && s.endsWith("$") && s.length > 2)

    private fun isArabic(c: Char) = c in '؀'..'ۿ' || c in 'ݐ'..'ݿ' || c in 'ﭐ'..'﷿' || c in 'ﹰ'..'﻿'

    fun mostlyArabic(s: String): Boolean {
        val ar = s.count { isArabic(it) && it.isLetter() }
        val other = s.count { (it.isLetterOrDigit() && !isArabic(it)) || it in SUP || it in SUB }
        return ar > 0 && ar >= other * 1.2
    }

    private const val SUP = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿⁱᵐˣʸᵃᵇᶜᵈᵉᶠᵍʰʲᵏˡᵒᵖʳˢᵗᵘᵛʷᶻ"
    private const val SUP_PLAIN = "0123456789+-=()nimxyabcdefghjkloprstuvwz"
    private const val SUB = "₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎ₙₐₑₒₓᵢⱼₖₘₚₛₜₕₗᵣᵤᵥ"
    private const val SUB_PLAIN = "0123456789+-=()naeoxijkmpsthlruv"

    private val SYMBOLS = linkedMapOf(
        "×" to "\\times ", "÷" to "\\div ", "≠" to "\\neq ", "≤" to "\\le ", "≥" to "\\ge ", "±" to "\\pm ", "∓" to "\\mp ",
        "∞" to "\\infty ", "π" to "\\pi ", "θ" to "\\theta ", "α" to "\\alpha ", "β" to "\\beta ", "γ" to "\\gamma ",
        "δ" to "\\delta ", "Δ" to "\\Delta ", "λ" to "\\lambda ", "μ" to "\\mu ", "σ" to "\\sigma ", "Σ" to "\\sum ",
        "∑" to "\\sum ", "ω" to "\\omega ", "φ" to "\\varphi ", "ϕ" to "\\phi ", "ρ" to "\\rho ", "ε" to "\\varepsilon ",
        "∫" to "\\int ", "∈" to "\\in ", "∉" to "\\notin ", "∪" to "\\cup ", "∩" to "\\cap ", "∅" to "\\varnothing ",
        "⇒" to "\\Rightarrow ", "⇔" to "\\Leftrightarrow ", "⇐" to "\\Leftarrow ", "→" to "\\to ", "←" to "\\leftarrow ",
        "↔" to "\\leftrightarrow ", "≈" to "\\approx ", "≡" to "\\equiv ", "∠" to "\\angle ", "°" to "^{\\circ}",
        "⊥" to "\\perp ", "∥" to "\\parallel ", "‖" to "\\parallel ", "△" to "\\triangle ", "∆" to "\\triangle ",
        "′" to "'", "″" to "''", "·" to "\\cdot ", "∙" to "\\cdot ", "∴" to "\\therefore ", "∵" to "\\because ",
        "∀" to "\\forall ", "∃" to "\\exists ", "⊂" to "\\subset ", "⊆" to "\\subseteq ", "⊄" to "\\not\\subset ",
        "ℝ" to "\\mathbb{R}", "ℕ" to "\\mathbb{N}", "ℤ" to "\\mathbb{Z}", "ℚ" to "\\mathbb{Q}", "ℂ" to "\\mathbb{C}",
        "…" to "\\ldots ", "−" to "-", "–" to "-", "∝" to "\\propto ", "≅" to "\\cong ", "∼" to "\\sim ", "~" to "\\sim ",
        "⟂" to "\\perp ", "⌊" to "\\lfloor ", "⌋" to "\\rfloor ", "⌈" to "\\lceil ", "⌉" to "\\rceil ", "∘" to "\\circ ",
        "≫" to "\\gg ", "≪" to "\\ll ", "⊕" to "\\oplus ", "∂" to "\\partial ", "∇" to "\\nabla ", "℃" to "^{\\circ}C",
        "ˉ" to "", "⃗" to "", "¬" to "\\neg ", "∧" to "\\wedge ", "∨" to "\\vee ", "⊃" to "\\supset ", "∋" to "\\ni ",
        "½" to "\\frac{1}{2}", "⅓" to "\\frac{1}{3}", "¼" to "\\frac{1}{4}", "¾" to "\\frac{3}{4}", "⅔" to "\\frac{2}{3}",
        "√" to "√", "∛" to "∛", "∜" to "∜"
    )

    /** Escapes, then builds groups. Output is one LaTeX string. */
    fun toTex(src: String): String {
        // 0. things written in a plain way: log_b, lim(h→0), x̄, ‖v‖
        var pre = src
            .replace(Regex("lim\\s*\\(([^()]*)\\)"), "LIMSUB<$1>")
            .replace(Regex("_([A-Za-z0-9])"), "SUBMARK$1")
        // 1. normalise / escape characters that mean something in TeX
        val sb = StringBuilder()
        for (c in pre) sb.append(
            when (c) {
                '{' -> "\\{"; '}' -> "\\}"; '%' -> "\\%"; '#' -> "\\#"; '&' -> "\\&"; '$' -> "\\$"; '_' -> "\\_"; '^' -> "\\hat{}"
                '\\' -> "\\backslash "
                else -> c.toString()
            }
        )
        var s = sb.toString()
            .replace(Regex("SUBMARK([A-Za-z0-9])"), "_{$1}")
            .replace(Regex("LIMSUB<([^>]*)>"), "\\\\lim_{$1}")
            .replace(Regex("([A-Za-z])\u0304"), "\\\\bar{$1}")
            .replace(Regex("([A-Za-z])\u20D7"), "\\\\vec{$1}")
        s = norms(s)
        s = s.replace(Regex("(?<![A-Za-z\\\\])(sin|cos|tan|cot|sec|csc|log|ln|exp|max|min)(?![A-Za-z]) ?")) { "\\" + it.groupValues[1] + " " }
        // 2. super / subscripts -> ^{..} _{..}
        s = scripts(s, SUP, SUP_PLAIN, '^')
        s = scripts(s, SUB, SUB_PLAIN, '_')
        // 3. Arabic words -> \text{..} (kept together with the spaces between them)
        s = arabicToText(s)
        // 4. roots, then fractions, then symbols
        s = roots(s)
        s = fractions(s)
        s = divisions(s)
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\') { // copy a command untouched
                val j = commandEnd(s, i)
                out.append(s, i, j); i = j; continue
            }
            val sym = SYMBOLS[c.toString()]
            when {
                sym != null -> out.append(sym)
                c == ' ' -> {
                    var j = i; while (j < s.length && s[j] == ' ') j++
                    out.append(if (j - i >= 2) "\\quad " else " "); i = j; continue
                }
                c == '،' || c == '؛' -> out.append(",\\;")
                c == '؟' -> out.append("\\text{$c}")
                c == '|' -> out.append("|")
                else -> out.append(c)
            }
            i++
        }
        return out.toString().trim().replace(Regex(" +"), " ")
    }

    private fun commandEnd(s: String, i: Int): Int {
        var j = i + 1
        if (j < s.length && !s[j].isLetter()) return j + 1
        while (j < s.length && s[j].isLetter()) j++
        // \text{...} / \sqrt[..]{..} / \frac{..}{..}: the braces are copied as ordinary characters later
        return j
    }

    private fun scripts(s: String, set: String, plain: String, mark: Char): String {
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            if (s[i] in set) {
                val g = StringBuilder()
                while (i < s.length && s[i] in set) { g.append(plain[set.indexOf(s[i])]); i++ }
                out.append(mark).append('{').append(g).append('}')
            } else { out.append(s[i]); i++ }
        }
        return out.toString()
    }

    private fun arabicToText(s: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            if (isArabic(s[i]) && s[i] != '،' && s[i] != '؛' && s[i] != '؟') {
                var j = i
                // extend over Arabic letters and single spaces between Arabic words
                while (j < s.length) {
                    if (isArabic(s[j]) && s[j] != '،' && s[j] != '؛' && s[j] != '؟') j++
                    else if (s[j] == ' ' && j + 1 < s.length && isArabic(s[j + 1])) j++
                    else break
                }
                out.append("\\text{ ").append(s, i, j).append(" }")
                i = j
            } else { out.append(s[i]); i++ }
        }
        return out.toString()
    }

    /** Index just after the balanced group that starts at [i] (s[i] is '(' or '{' or '['). */
    private fun closeOf(s: String, i: Int): Int {
        val open = s[i]
        val close = when (open) { '(' -> ')'; '{' -> '}'; else -> ']' }
        var depth = 0
        var k = i
        while (k < s.length) {
            if (s[k] == '\\' && k + 1 < s.length && (s[k + 1] == '{' || s[k + 1] == '}')) { k += 2; continue }
            if (s[k] == open) depth++
            else if (s[k] == close) { depth--; if (depth == 0) return k + 1 }
            k++
        }
        return -1
    }

    /** End of a simple operand starting at [i]: letters/digits/dots plus attached ^{..}/_{..}, or a group. */
    private fun atomEnd(s: String, i: Int): Int {
        if (i >= s.length) return -1
        var j = i
        FUNCS.firstOrNull { s.startsWith(it, j) && (j + it.length >= s.length || !s[j + it.length].isLetter()) }?.let { fn ->
            var k = j + fn.length
            if (k < s.length && s[k] == '_' && k + 1 < s.length && s[k + 1] == '{') { k = closeOf(s, k + 1); if (k < 0) return -1 }
            while (k < s.length && s[k] == ' ') k++
            return atomEnd(s, k)
        }
        when {
            s[j] == '(' -> { j = closeOf(s, j); if (j < 0) return -1 }
            s.startsWith("\\sqrt", j) -> {
                j += 5
                if (j < s.length && s[j] == '[') { j = closeOf(s, j); if (j < 0) return -1 }
                if (j < s.length && s[j] == '{') { j = closeOf(s, j); if (j < 0) return -1 } else return -1
            }
            s.startsWith("\\text{", j) -> { j = closeOf(s, j + 5); if (j < 0) return -1 }
            s[j] == '-' && j + 1 < s.length && (s[j + 1].isLetterOrDigit()) -> { j++; while (j < s.length && (s[j].isLetterOrDigit() && !isArabic(s[j]) || s[j] == '.')) j++ }
            s[j].isLetterOrDigit() && !isArabic(s[j]) || s[j] == 'π' || s[j] == 'θ' -> {
                while (j < s.length && ((s[j].isLetterOrDigit() && !isArabic(s[j])) || s[j] == '.' || s[j] == 'π' || s[j] == 'θ')) j++
            }
            else -> return -1
        }
        while (j < s.length && (s[j] == '^' || s[j] == '_') && j + 1 < s.length && s[j + 1] == '{') {
            j = closeOf(s, j + 1); if (j < 0) return -1
        }
        while (j < s.length && s[j] == '!') j++
        return j
    }

    private fun atomStart(s: String, end: Int): Int {
        // walk back over attached scripts
        var j = end
        while (j > 0 && s[j - 1] == '}') {
            var depth = 0; var k = j - 1
            while (k >= 0) {
                if (s[k] == '}' && !(k > 0 && s[k - 1] == '\\')) depth++
                else if (s[k] == '{' && !(k > 0 && s[k - 1] == '\\')) { depth--; if (depth == 0) break }
                k--
            }
            if (k <= 0) return -1
            if (s[k - 1] == '^' || s[k - 1] == '_') { j = k - 1; continue }
            // \sqrt{..} or \sqrt[..]{..} or \text{..}
            val before = s.substring(0, k)
            return when {
                before.endsWith("\\sqrt") -> k - 5
                before.endsWith("]") -> { val o = before.lastIndexOf('['); if (o >= 5 && before.substring(0, o).endsWith("\\sqrt")) o - 5 else -1 }
                before.endsWith("\\text") -> k - 5
                else -> -1
            }
        }
        if (j > 0 && s[j - 1] == ')') {
            var depth = 0; var k = j - 1
            while (k >= 0) { if (s[k] == ')') depth++ else if (s[k] == '(') { depth--; if (depth == 0) break }; k-- }
            return if (k >= 0) k else -1
        }
        var k = j
        while (k > 0 && ((s[k - 1].isLetterOrDigit() && !isArabic(s[k - 1])) || s[k - 1] == '.' || s[k - 1] == 'π' || s[k - 1] == 'θ')) k--
        return if (k < j) k else -1
    }

    /** ‖v‖ -> \lVert v \rVert (opening and closing alternate). */
    private fun norms(s: String): String {
        if (s.count { it == '‖' } < 2) return s
        val out = StringBuilder(); var open = true
        for (c in s) if (c == '‖') { out.append(if (open) "\\lVert{}" else "\\rVert{}"); open = !open } else out.append(c)
        return out.toString()
    }

    private val FUNCS = listOf("\\sin", "\\cos", "\\tan", "\\cot", "\\sec", "\\csc", "\\log", "\\ln")

    private fun stripParens(a: String) =
        if (a.startsWith("(") && a.endsWith(")") && closeOf(a, 0) == a.length) a.substring(1, a.length - 1) else a

    private fun roots(input: String): String {
        var s = input
        for ((sym, idx) in listOf("∛" to "[3]", "∜" to "[4]", "√" to "")) {
            while (true) {
                val p = s.indexOf(sym)
                if (p < 0) break
                var q = p + 1
                while (q < s.length && s[q] == ' ') q++
                val end = atomEnd(s, q)
                val inner = if (end > q) stripParens(s.substring(q, end)) else ""
                s = s.substring(0, p) + "\\sqrt$idx{" + inner + "}" + (if (end > q) s.substring(end) else s.substring(q))
            }
        }
        return s
    }

    /** "(…) ÷ x" -> \frac{…}{x}: a bracketed top over the divisor, like the textbook. Plain "a ÷ b" stays. */
    private fun divisions(input: String): String {
        var s = input
        var from = 0
        while (true) {
            val p = s.indexOf('÷', from)
            if (p < 0) break
            var le = p; while (le > 0 && s[le - 1] == ' ') le--
            var rs = p + 1; while (rs < s.length && s[rs] == ' ') rs++
            val ls = if (le > 0 && s[le - 1] == ')') atomStart(s, le) else -1
            val groupOk = ls >= 0 && s[ls] == '(' && (ls == 0 || !(s[ls - 1].isLetterOrDigit() || s[ls - 1] == ')' || s[ls - 1] == '}'))
            val re = if (groupOk) atomEnd(s, rs) else -1
            if (!groupOk || re < 0) { from = p + 1; continue }
            val rep = "\\frac{" + stripParens(s.substring(ls, le)) + "}{" + stripParens(s.substring(rs, re)) + "}"
            s = s.substring(0, ls) + rep + s.substring(re)
            from = ls + rep.length
        }
        return s
    }

    private fun fractions(input: String): String {
        var s = input
        var from = 0
        while (true) {
            val p = s.indexOf('/', from)
            if (p < 0) break
            // allow "a / b" with single spaces
            var le = p; while (le > 0 && s[le - 1] == ' ' && le > p - 1) le--
            var rs = p + 1; while (rs < s.length && s[rs] == ' ' && rs < p + 2) rs++
            val ls = atomStart(s, le)
            val re = atomEnd(s, rs)
            if (ls < 0 || re < 0) { from = p + 1; continue }
            val num = stripParens(s.substring(ls, le))
            val den = stripParens(s.substring(rs, re))
            val rep = "\\frac{$num}{$den}"
            s = s.substring(0, ls) + rep + s.substring(re)
            from = ls + rep.length
        }
        return s
    }
}

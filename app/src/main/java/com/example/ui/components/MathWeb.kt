package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.example.math.Formula
import com.example.math.TexConvert
import org.json.JSONArray
import org.json.JSONObject

/** One unit of formulas for the math page. */
data class MathUnitView(val id: String, val name: String, val items: List<Pair<Formula, Boolean>>)

private const val PAGE = "file:///android_asset/katex/formulas.html"

private fun hex(c: Color) = String.format("#%06X", 0xFFFFFF and c.toArgb())

fun mathColors(cs: ColorScheme): JSONObject = JSONObject()
    .put("bg", hex(cs.background)).put("card", hex(cs.surface))
    .put("soft", hex(cs.surfaceVariant.copy(alpha = 0.6f).compositeOver(cs.surface)))
    .put("text", hex(cs.onSurface)).put("muted", hex(cs.onSurfaceVariant))
    .put("line", hex(cs.outlineVariant)).put("primary", hex(cs.primary)).put("tag", hex(cs.tertiary))

fun mathData(units: List<MathUnitView>, colors: JSONObject?, extra: JSONObject.() -> Unit = {}): String {
    val arr = JSONArray()
    for (u in units) {
        val items = JSONArray()
        for ((f, edited) in u.items) {
            val lines = JSONArray()
            for (l in TexConvert.lines(f.body)) {
                lines.put(JSONObject().apply {
                    if (l.tex != null) put("tex", l.tex).put("raw", f.body) else put("text", l.text)
                })
            }
            items.put(JSONObject().put("key", f.key).put("title", f.title).put("note", f.note).put("edited", edited).put("lines", lines))
        }
        arr.put(JSONObject().put("id", u.id).put("name", u.name).put("items", items))
    }
    return JSONObject().put("units", arr).apply { if (colors != null) put("colors", colors) }.apply(extra).toString()
}

private class Bridge(
    private val onReady: () -> Unit,
    private val onEdit: (String, String) -> Unit,
    private val onAdd: (String) -> Unit,
    private val onPdf: (String) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())
    @JavascriptInterface fun ready() { main.post(onReady) }
    @JavascriptInterface fun edit(unitId: String, key: String) { main.post { onEdit(unitId, key) } }
    @JavascriptInterface fun add(unitId: String) { main.post { onAdd(unitId) } }
    @JavascriptInterface fun pdf(unitId: String) { main.post { onPdf(unitId) } }
}

@SuppressLint("SetJavaScriptEnabled")
private fun newWebView(context: Context, bridge: Bridge) = WebView(context).apply {
    settings.javaScriptEnabled = true
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    setBackgroundColor(android.graphics.Color.TRANSPARENT)
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest) = true
    }
    addJavascriptInterface(bridge, "Android")
    loadUrl(PAGE)
}

/** The formulas, drawn with KaTeX like a textbook (roots, fractions, powers). */
@Composable
fun MathFormulasView(
    units: List<MathUnitView>,
    footer: String,
    emptyText: String,
    onEdit: (unitId: String, key: String) -> Unit,
    onAdd: (unitId: String) -> Unit,
    onPdf: (unitId: String) -> Unit,
    modifier: Modifier = Modifier,
    bare: Boolean = false
) {
    val colors = mathColors(MaterialTheme.colorScheme)
    val json = remember(units, footer, colors.toString()) {
        mathData(units, colors) { put("footer", footer).put("emptyText", emptyText).put("bare", bare).put("keepScroll", true) }
    }
    val edit by rememberUpdatedState(onEdit)
    val add by rememberUpdatedState(onAdd)
    val pdf by rememberUpdatedState(onPdf)
    var ready by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<WebView?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            newWebView(ctx, Bridge({ ready = true }, { u, k -> edit(u, k) }, { add(it) }, { pdf(it) })).also { view = it }
        },
        update = { wv -> if (ready) wv.evaluateJavascript("show($json)", null) }
    )
    DisposableEffect(Unit) { onDispose { view?.destroy() } }
}

/** Sends formulas to the phone's print screen, where "Save as PDF" keeps the math looking right. */
object MathPrinter {
    private var keep: WebView? = null

    fun print(context: Context, jobName: String, title: String, subtitle: String, units: List<MathUnitView>) {
        val data = mathData(units, null) { put("title", title).put("subtitle", subtitle).put("print", true) }
        lateinit var wv: WebView
        val bridge = Bridge(onReady = {
            wv.evaluateJavascript("show($data)") {
                Handler(Looper.getMainLooper()).postDelayed({
                    val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                    pm.print(jobName, wv.createPrintDocumentAdapter(jobName),
                        PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
                }, 300)
            }
        }, onEdit = { _, _ -> }, onAdd = {}, onPdf = {})
        wv = newWebView(context, bridge)
        keep = wv
    }
}

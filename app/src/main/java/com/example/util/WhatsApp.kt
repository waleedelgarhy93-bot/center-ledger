package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Opens a WhatsApp chat with a ready message (the teacher presses Send himself). */
object WhatsApp {

    /**
     * Phone in international form without "+": Egyptian 01xxxxxxxxx -> 201xxxxxxxxx,
     * Qatari 8 digits -> 974xxxxxxxx, numbers with + or 00 are kept. null if it doesn't look like a phone.
     */
    fun international(raw: String): String? {
        val arabicDigits = "٠١٢٣٤٥٦٧٨٩"
        var s = raw.map { c -> arabicDigits.indexOf(c).let { if (it >= 0) ('0' + it) else c } }.joinToString("")
        val plus = s.trim().startsWith("+")
        s = s.filter { it.isDigit() }
        if (s.isEmpty()) return null
        return when {
            plus -> s
            s.startsWith("00") -> s.drop(2)
            s.length == 11 && s.startsWith("01") -> "2$s"
            s.length == 10 && s.startsWith("1") -> "20$s"
            s.length == 8 -> "974$s"
            s.length >= 11 -> s
            else -> null
        }.takeIf { it != null && it.length in 10..15 }
    }

    /** true if WhatsApp (or the browser) was opened. */
    fun send(context: Context, phone: String, text: String): Boolean {
        val number = international(phone) ?: return false
        val uri = Uri.parse("https://wa.me/$number?text=" + Uri.encode(text))
        return runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
            .getOrDefault(false)
    }

    const val LATE_TEMPLATE =
        "السلام عليكم ورحمة الله وبركاته 🌷\n" +
            "ولي أمر الطالب/ة {الاسم}\n" +
            "بنفكّر حضرتك بلطف إن مصاريف شهر {الشهر} ({المبلغ}) لسه ماتدفعتش.\n" +
            "لو حضرتك دفعت بالفعل يا ريت تتجاهل الرسالة دي، ومتشكرين جدًا على تعاون حضرتك 🙏\n" +
            "{المدرس}"

    fun fill(template: String, name: String, month: String, amount: String, teacher: String): String =
        template.replace("{الاسم}", name).replace("{الشهر}", month).replace("{المبلغ}", amount)
            .replace("{المدرس}", teacher).trim()
}

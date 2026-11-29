package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import android.util.Base64
import com.example.BuildConfig
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

sealed interface LicenseState {
    /** Personal edition: never asks for a code. */
    data object NotNeeded : LicenseState
    data class Trial(val daysLeft: Int) : LicenseState
    data object TrialOver : LicenseState
    data class Active(val untilLabel: String, val daysLeft: Int) : LicenseState
    data class Expired(val untilLabel: String) : LicenseState
    /** The phone's date was moved backwards after the last use. */
    data object ClockProblem : LicenseState
}

/**
 * Offline activation, same system as Lopital Scan: the owner signs "device + plan + end date"
 * with a private key that stays on his PC; the app only holds the public key.
 * Accepted plans: 2 = all store apps, 3 = Lopital Center.
 *
 * Code = base64url( version(1) | plan(1) | endDay(2, days since 2025-01-01) | signature(64, r||s) )
 */
object License {

    private const val PUBLIC_KEY =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEdCFeiyn0UbEvdiCVtD/j6ktsFAbB7xhF3SY1f99xy+KryUT5VHle5MdEwHoqjcLoxhDX4C+EtMxdMnMyJ8cVIg=="

    private val ACCEPTED_PLANS = setOf(2, 3)
    const val TRIAL_DAYS = 14

    /** 2025-01-01 as days since 1970-01-01 (UTC). */
    private const val EPOCH_DAY = 20089L
    private const val DAY_MS = 86_400_000L
    private const val PREFS = "license"

    /** SHA-256 of the store's release signing certificate (same key as Lopital Scan). */
    private const val RELEASE_CERT_SHA256 =
        "7DEFEAD3AB0DE70693A11307AF5290C582740D3D029D68C3A02C70944E482FB3"

    private fun todayDay(): Long = (System.currentTimeMillis() + TimeZone.getDefault().getOffset(System.currentTimeMillis())) / DAY_MS

    private fun label(epochDay: Long): String =
        SimpleDateFormat("yyyy/M/d", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(epochDay * DAY_MS))

    @SuppressLint("HardwareIds")
    fun deviceId(context: Context): String {
        val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        return raw.lowercase().padStart(16, '0').takeLast(16)
    }

    /** Device code shown to the customer: XXXX-XXXX-XXXX-XXXX */
    fun displayDeviceCode(context: Context): String = deviceId(context).uppercase().chunked(4).joinToString("-")

    private fun message(deviceId: String, plan: Int, endDay: Int) = "LS|$deviceId|$plan|$endDay".toByteArray(Charsets.UTF_8)

    /** Pulls the code out of a pasted WhatsApp message. */
    fun extractCode(text: String): String =
        Regex("""code=([A-Za-z0-9_\-]+)""").find(text)?.groupValues?.get(1)
            ?: Regex("""[A-Za-z0-9_\-]{80,}""").find(text)?.value
            ?: text.trim()

    /** End day (days since 1970) if the code is valid for this phone, else null. */
    private fun verify(context: Context, rawCode: String): Long? = runCatching {
        val bytes = Base64.decode(extractCode(rawCode), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        if (bytes.size != 68 || bytes[0].toInt() != 1) return null
        val plan = bytes[1].toInt()
        if (plan !in ACCEPTED_PLANS) return null
        val endDay = ((bytes[2].toInt() and 0xFF) shl 8) or (bytes[3].toInt() and 0xFF)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)))
        val ok = Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(message(deviceId(context), plan, endDay))
            verify(rawToDer(bytes.copyOfRange(4, 68)))
        }
        if (ok) EPOCH_DAY + endDay else null
    }.getOrNull()

    /** Web browsers produce r||s signatures; Java expects DER. */
    private fun rawToDer(raw: ByteArray): ByteArray {
        fun intBytes(b: ByteArray): ByteArray = BigInteger(1, b).toByteArray()
        val r = intBytes(raw.copyOfRange(0, 32))
        val s = intBytes(raw.copyOfRange(32, 64))
        val body = ByteArrayOutputStream().apply {
            write(0x02); write(r.size); write(r)
            write(0x02); write(s.size); write(s)
        }.toByteArray()
        return ByteArrayOutputStream().apply { write(0x30); write(body.size); write(body) }.toByteArray()
    }

    /** Saves a valid code; returns its end date label, or null if the code is wrong. */
    fun activate(context: Context, code: String): String? {
        val end = verify(context, code) ?: return null
        prefs(context).edit().putString("code", extractCode(code)).apply()
        return label(end)
    }

    /** A re-signed (cracked) copy fails this check and is treated as not activated. */
    @Suppress("DEPRECATION")
    private fun signatureOk(context: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        return runCatching {
            val pm = context.packageManager
            val certs: List<ByteArray> = if (android.os.Build.VERSION.SDK_INT >= 28) {
                val info = pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
                val si = info.signingInfo ?: return false
                (if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory)
                    ?.map { it.toByteArray() }.orEmpty()
            } else {
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
                    .signatures?.map { it.toByteArray() }.orEmpty()
            }
            certs.any { cert ->
                java.security.MessageDigest.getInstance("SHA-256").digest(cert)
                    .joinToString("") { "%02X".format(it) } == RELEASE_CERT_SHA256
            }
        }.getOrDefault(false)
    }

    /** Trial starts at first install (survives "clear data"). */
    private fun installDay(context: Context): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime / DAY_MS
    }.getOrDefault(todayDay())

    fun state(context: Context): LicenseState {
        if (!BuildConfig.LICENSED) return LicenseState.NotNeeded
        val p = prefs(context)
        val today = todayDay()
        val lastSeen = p.getLong("lastSeen", 0L)
        if (lastSeen > 0 && today < lastSeen - 1) return LicenseState.ClockProblem
        if (today > lastSeen) p.edit().putLong("lastSeen", today).apply()

        val code = p.getString("code", null)
        val end = if (code != null && signatureOk(context)) verify(context, code) else null
        if (end != null) {
            return if (today <= end) LicenseState.Active(label(end), (end - today).toInt())
            else LicenseState.Expired(label(end))
        }
        val left = TRIAL_DAYS - (today - installDay(context)).toInt()
        return if (left > 0 && signatureOk(context)) LicenseState.Trial(left) else LicenseState.TrialOver
    }

    /** True when the app may be used. */
    fun canUse(state: LicenseState) =
        state is LicenseState.NotNeeded || state is LicenseState.Trial || state is LicenseState.Active

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

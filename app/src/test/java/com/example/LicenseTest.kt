package com.example

import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.util.License
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec

/**
 * Makes codes exactly like the owner's generator page and checks the app accepts them.
 * The private key is read from the owner's PC (never stored in the project); skipped elsewhere.
 */
@RunWith(RobolectricTestRunner::class)
class LicenseTest {

    private val keyFile = File("H:/تطبيقات ذكاء/المفاتيح - سري/2- مفاتيح أكواد التفعيل (سكان + سنتر)/private-key-pkcs8.b64")

    private fun makeCode(device: String, plan: Int, endDay: Int): String {
        val key = KeyFactory.getInstance("EC").generatePrivate(
            PKCS8EncodedKeySpec(java.util.Base64.getDecoder().decode(keyFile.readText().trim()))
        )
        val der = Signature.getInstance("SHA256withECDSA").run {
            initSign(key); update("LS|$device|$plan|$endDay".toByteArray()); sign()
        }
        // DER -> raw r||s (what the browser generator produces)
        var i = 3
        val rLen = der[i].toInt(); val r = der.copyOfRange(i + 1, i + 1 + rLen); i += 1 + rLen + 1
        val sLen = der[i].toInt(); val s = der.copyOfRange(i + 1, i + 1 + sLen)
        fun fixed(b: ByteArray) = BigInteger(1, b).toByteArray().let { if (it.size > 32) it.copyOfRange(it.size - 32, it.size) else ByteArray(32 - it.size) + it }
        val out = byteArrayOf(1, plan.toByte(), (endDay shr 8).toByte(), endDay.toByte()) + fixed(r) + fixed(s)
        return Base64.encodeToString(out, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    @Test
    fun centerAndAllAppsCodesWork_scanCodeDoesNot() {
        assumeTrue(keyFile.exists())
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val device = License.deviceId(ctx)
        val endDay = 800 // 2027-03-12
        assertNotNull(License.activate(ctx, "أهلاً\nكود التفعيل:\n" + makeCode(device, 3, endDay)))
        assertNotNull(License.activate(ctx, makeCode(device, 2, endDay)))
        assertNull(License.activate(ctx, makeCode(device, 1, endDay)))          // Lopital Scan only
        assertNull(License.activate(ctx, makeCode("0123456789abcdef", 3, endDay))) // another phone
    }
}

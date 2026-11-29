package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LedgerStatusColors
import com.example.util.License
import com.example.util.LicenseState

/** Shows the phone code and takes the activation code. [onBack] is null when the app is blocked. */
@Composable
fun ActivationScreen(state: LicenseState, onActivated: () -> Unit, onBack: (() -> Unit)?) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val deviceCode = remember { License.displayDeviceCode(context) }
    var input by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val status = when (state) {
        is LicenseState.Trial -> "نسخة تجريبية: باقي ${state.daysLeft} يوم"
        LicenseState.TrialOver -> "الفترة التجريبية (${License.TRIAL_DAYS} يوم) خلصت. فعّل التطبيق علشان تكمل."
        is LicenseState.Active -> "التطبيق متفعّل لحد ${state.untilLabel} ✓"
        is LicenseState.Expired -> "الاشتراك خلص يوم ${state.untilLabel}. جدّد علشان تكمل."
        LicenseState.ClockProblem -> "تاريخ الموبايل مش مظبوط. ظبط التاريخ والوقت وافتح التطبيق تاني."
        LicenseState.NotNeeded -> ""
    }

    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") }
            } else {
                Spacer(Modifier.height(24.dp))
            }
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp).align(Alignment.CenterHorizontally))
            Text("تفعيل لوبيتال سنتر", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally))
            Text(status, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                color = if (state is LicenseState.Active || state is LicenseState.Trial) LedgerStatusColors.PaidText
                else MaterialTheme.colorScheme.error)
            if (onBack == null) {
                Text("بياناتك كلها محفوظة على الموبايل ومش هتضيع، وهترجع تظهر أول ما تفعّل.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Surface(shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. ابعت كود الموبايل ده للي بيبيعلك التطبيق", style = MaterialTheme.typography.titleSmall)
                    Text(deviceCode, fontFamily = FontFamily.Monospace, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(deviceCode)) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("نسخ")
                        }
                        Button(onClick = {
                            val text = "عايز أفعّل تطبيق لوبيتال سنتر.\nكود الموبايل: $deviceCode"
                            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=" + Uri.encode(text)))
                            runCatching { context.startActivity(i) }.onFailure {
                                context.startActivity(Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "إرسال الكود"))
                            }
                        }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("واتساب")
                        }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("2. الصق رسالة التفعيل اللي هتوصلك", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = input, onValueChange = { input = it; result = null },
                        minLines = 2, maxLines = 4, placeholder = { Text("الصق الرسالة كلها هنا") },
                        modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { clipboard.getText()?.text?.let { input = it; result = null } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("لصق")
                        }
                        Button(enabled = input.isNotBlank(), onClick = {
                            val until = License.activate(context, input)
                            result = if (until != null) true to "تم التفعيل لحد $until ✓" else
                                false to "الكود ده مش شغال على الموبايل ده. اتأكد إنك بعت كود الموبايل صح."
                            if (until != null) onActivated()
                        }, modifier = Modifier.weight(1f)) { Text("تفعيل") }
                    }
                    result?.let { (ok, msg) ->
                        Text(msg, color = if (ok) LedgerStatusColors.PaidText else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

package com.hydro.salimvand.ui.sheets

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyRial

/**
 * افزودن صوتی اقلام فاکتور:
 * میکروفون → تشخیص گفتار فارسی اندروید → جمینی (یا پارسر محلی) → تطبیق با
 * کاتالوگ Room → بازبینی و تأیید دستی کاربر → افزودن به سبد فاکتور.
 */
@Composable
fun VoiceOrderContent(state: AppState) {
    val colors = LocalAppColors.current
    val context = LocalContext.current

    var listening by remember { mutableStateOf(false) }
    var partialText by remember { mutableStateOf("") }
    var micError by remember { mutableStateOf<String?>(null) }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }
    DisposableEffect(Unit) {
        onDispose {
            recognizer?.destroy()
            state.clearVoiceOrder()
        }
    }

    fun startListening() {
        val rec = recognizer ?: run {
            micError = "تشخیص گفتار روی این دستگاه در دسترس نیست."
            return
        }
        micError = null
        partialText = ""
        listening = true
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                listening = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isBlank()) {
                    micError = "چیزی شنیده نشد؛ دوباره تلاش کنید."
                } else {
                    state.processVoiceTranscript(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                partialText = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
            }

            override fun onError(error: Int) {
                listening = false
                micError = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "چیزی شنیده نشد؛ دوباره تلاش کنید."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "دسترسی میکروفون داده نشده است."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "تشخیص گفتار به اینترنت نیاز دارد."
                    else -> "خطای تشخیص گفتار (کد $error)"
                }
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                listening = false
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        rec.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                // مکث طولانی‌تر تا فروشنده بتواند چند قلم را پشت‌سرهم بگوید
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening() else micError = "بدون دسترسی میکروفون، افزودن صوتی ممکن نیست."
    }

    fun micTapped() {
        if (listening) {
            recognizer?.stopListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startListening() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column {
        SheetHeader(
            title = "افزودن صوتی اقلام",
            subtitle = "مثلاً: «دو تا دیسک صفحه ۲۰۶ و سه تا وایر شمع ۴۰۵ بوش»",
            onClose = {
                state.clearVoiceOrder()
                state.closeSheet()
            },
            icon = Icons.Outlined.Mic
        )

        Spacer(modifier = Modifier.height(12.dp))

        // تنظیم کلید Gemini — داخل همین شیت تا نیازی به صفحهٔ تنظیمات جدا نباشد
        var showKeyField by remember { mutableStateOf(!state.geminiKeySet) }
        var keyInput by remember { mutableStateOf("") }
        if (showKeyField) {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (state.geminiKeySet) "تغییر کلید Gemini" else "کلید Gemini تنظیم نشده است",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "بدون کلید هم کار می‌کند (پردازش محلی)، ولی با کلید رایگان aistudio.google.com دقت تشخیص اقلام بیشتر است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    placeholder = "AIza…",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppButton(
                    text = "ذخیره کلید",
                    onClick = {
                        state.saveGeminiKey(keyInput.trim())
                        keyInput = ""
                        showKeyField = false
                    },
                    enabled = keyInput.isNotBlank(),
                    variant = AppButtonVariant.Soft,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        } else {
            Text(
                text = "کلید Gemini ✓ (برای تغییر بزنید)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3,
                modifier = Modifier
                    .clickable { showKeyField = true }
                    .padding(vertical = 2.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        // دکمهٔ میکروفون
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(if (listening) colors.danger else colors.brand500)
                    .clickable { micTapped() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = if (listening) "توقف" else "شروع گفتار",
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                listening && partialText.isNotBlank() -> partialText
                listening -> "در حال شنیدن…"
                state.voiceTranscript.isNotBlank() -> "شنیده شد: ${state.voiceTranscript}"
                else -> "روی میکروفون بزنید و اقلام را بگویید"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (listening) colors.brand700 else colors.text2,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )

        micError?.let {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.danger)
        }
        state.voiceError?.let {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.warn)
        }

        if (state.voiceProcessing) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "در حال تشخیص اقلام…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text2
                )
            }
        }

        // ردیف‌های تطبیق برای بازبینی
        if (state.voiceRows.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            state.voiceRows.forEachIndexed { rowIndex, row ->
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "«${row.spokenQuery}» × ${row.quantity.toString().fa()}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (row.candidates.isEmpty()) {
                        Text(
                            text = "در کاتالوگ پیدا نشد — این قلم اضافه نمی‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.danger
                        )
                    } else {
                        row.candidates.forEachIndexed { candidateIndex, product ->
                            val selected = candidateIndex == row.selectedIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.infoSoft else colors.surface2)
                                    .clickable {
                                        state.setVoiceRowSelection(rowIndex, candidateIndex)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Outlined.Check else Icons.Outlined.Close,
                                    contentDescription = null,
                                    tint = if (selected) colors.ok else colors.text3,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOf(
                                            product.brand,
                                            "${product.sellPrice.moneyRial()} تومان",
                                            "موجودی ${product.stock.toString().fa()}"
                                        ).filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.text3
                                    )
                                }
                            }
                            if (candidateIndex < row.candidates.lastIndex) {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                        // گزینهٔ ردکردن این قلم
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (row.selectedIndex < 0) "این قلم رد شد" else "رد کردن این قلم",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.selectedIndex < 0) colors.danger else colors.text3,
                            modifier = Modifier
                                .clickable { state.setVoiceRowSelection(rowIndex, -1) }
                                .padding(4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    text = "گفتن دوباره",
                    onClick = {
                        state.clearVoiceOrder()
                        micTapped()
                    },
                    icon = Icons.Outlined.Refresh,
                    variant = AppButtonVariant.Outline,
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = "افزودن به فاکتور",
                    onClick = { state.confirmVoiceOrder() },
                    icon = Icons.Outlined.Check,
                    enabled = state.voiceRows.any { it.selectedIndex >= 0 },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

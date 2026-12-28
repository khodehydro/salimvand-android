package com.hydro.salimvand.ui.sheets
import com.hydro.salimvand.ui.icons.DropIcons

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.QuantityStepper
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.bouncyClick
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyRial

/** دو حالت شیت: دیکته (گفتن چند قلم پشت‌سرهم) و ریویو کلی در پایان */
private enum class VoicePhase { DICTATE, REVIEW }

/**
 * افزودن صوتی اقلام فاکتور — سبک دیکته:
 * میکروفون روشن می‌ماند و هر قلمی که گفته شود (به‌همراه تعدادش) همان لحظه به
 * «پیش‌نویس» اضافه می‌شود؛ در پایان یک ریویو کلی گرفته می‌شود و با یک تأیید همه
 * وارد سبد فاکتور می‌شوند.
 */
@Composable
fun VoiceOrderContent(state: AppState) {
    val colors = LocalAppColors.current
    val context = LocalContext.current

    var phase by remember { mutableStateOf(VoicePhase.DICTATE) }
    var micActive by remember { mutableStateOf(false) }
    var partialText by remember { mutableStateOf("") }
    var lastHeard by remember { mutableStateOf("") }
    var micError by remember { mutableStateOf<String?>(null) }
    var speechPrivacyNoticeAccepted by rememberSaveable { mutableStateOf(false) }
    var showSpeechPrivacyNotice by remember { mutableStateOf(false) }
    var showGeminiConsentDialog by remember { mutableStateOf(false) }
    /** ردیفی که لیست کاندیدهایش باز است (برای تغییر کالای انتخاب‌شده) */
    var expandedLine by remember { mutableStateOf<Long?>(null) }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }
    val handler = remember { Handler(Looper.getMainLooper()) }

    fun stopMic() {
        micActive = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.cancel()
    }

    DisposableEffect(Unit) {
        onDispose {
            handler.removeCallbacksAndMessages(null)
            recognizer?.cancel()
            recognizer?.destroy()
            state.clearVoiceOrder()
        }
    }

    /**
     * شروع (یا شروع دوباره) گوش‌دادن. میکروفون پیوسته است: بعد از هر نتیجه تا وقتی
     * کاربر دکمه را نزده دوباره گوش می‌دهد؛ یعنی فروشنده می‌تواند چند قلم را
     * شمرده‌شمرده پشت‌سرهم بگوید و هر کدام فوراً به لیست اضافه شود.
     */
    fun startListening() {
        val rec = recognizer ?: run {
            micActive = false
            micError = "تشخیص گفتار روی این دستگاه در دسترس نیست."
            return
        }
        micError = null
        partialText = ""
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                partialText = ""
                if (text.isNotBlank()) {
                    lastHeard = text
                    state.appendVoiceTranscript(text)
                } else {
                    micError = "چیزی شنیده نشد؛ دوباره بگویید."
                }
                // ادامهٔ خودکار برای قلم بعدی
                if (micActive) handler.postDelayed({ if (micActive) startListening() }, 200)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                partialText = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
            }

            override fun onError(error: Int) {
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // سکوت بین دو قلم: خطا نیست، فقط دوباره گوش بده
                        micError = null
                        if (!micActive) micError = "چیزی شنیده نشد؛ دوباره تلاش کنید."
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        micActive = false
                        micError = "دسترسی میکروفون داده نشده است."
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                        micActive = false
                        micError = "تشخیص گفتار به اینترنت نیاز دارد."
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        handler.postDelayed({ if (micActive) startListening() }, 600)
                        return
                    }
                    else -> {
                        micActive = false
                        micError = "خطای تشخیص گفتار (کد $error)"
                    }
                }
                if (micActive) handler.postDelayed({ if (micActive) startListening() }, 300)
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        micActive = true
        rec.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                // Ask the device recognizer to work offline where available; the provider may ignore it.
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                // مکث لازم بین دو قلم: قلم بعدی زودتر از این قطع نشود
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    2500L
                )
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening() else micError = "بدون دسترسی میکروفون، افزودن صوتی ممکن نیست."
    }

    fun startMicrophoneAfterNotices() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startListening() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun continueAfterSpeechNotice() {
        if (state.geminiKeySet && !state.geminiTranscriptConsentGranted) {
            showGeminiConsentDialog = true
        } else {
            startMicrophoneAfterNotices()
        }
    }

    fun micTapped() {
        if (micActive) {
            micActive = false
            handler.removeCallbacksAndMessages(null)
            recognizer?.stopListening()
            return
        }
        if (!speechPrivacyNoticeAccepted) {
            showSpeechPrivacyNotice = true
        } else {
            continueAfterSpeechNotice()
        }
    }

    // در ریویو، دکمهٔ برگشت دستگاه به مرحلهٔ دیکته برمی‌گردد تا پیش‌نویس از دست نرود
    BackHandler(enabled = phase == VoicePhase.REVIEW) { phase = VoicePhase.DICTATE }

    if (showSpeechPrivacyNotice) {
        AlertDialog(
            onDismissRequest = { showSpeechPrivacyNotice = false },
            title = { Text("پردازش گفتار") },
            text = {
                Text(
                    "برای تبدیل صدا به متن از سرویس تشخیص گفتار دستگاه استفاده می‌شود؛ " +
                        "بسته به ارائه‌دهنده و تنظیمات گوشی، ممکن است صدا خارج از دستگاه پردازش شود. " +
                        "این برنامه فایل صوتی را به Gemini نمی‌فرستد."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSpeechPrivacyNotice = false
                    speechPrivacyNoticeAccepted = true
                    continueAfterSpeechNotice()
                }) { Text("متوجه شدم، ادامه") }
            },
            dismissButton = {
                TextButton(onClick = { showSpeechPrivacyNotice = false }) { Text("انصراف") }
            }
        )
    }

    if (showGeminiConsentDialog) {
        AlertDialog(
            onDismissRequest = { showGeminiConsentDialog = false },
            title = { Text("ارسال متن به Google Gemini؟") },
            text = {
                Text(
                    "متن تشخیص‌داده‌شده (هرچه بگویید) برای استخراج نام و تعداد کالاها به Google Gemini ارسال می‌شود؛ " +
                        "فایل صوتی به Gemini فرستاده نمی‌شود. اطلاعات شخصی یا نام مشتری را دیکته نکنید. " +
                        "با انتخاب «فقط محلی»، متن از دستگاه خارج نمی‌شود و پارسر محلی آن را پردازش می‌کند."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.setGeminiTranscriptConsent(true)
                    showGeminiConsentDialog = false
                    startMicrophoneAfterNotices()
                }) { Text("اجازهٔ ارسال متن") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showGeminiConsentDialog = false
                        startMicrophoneAfterNotices()
                    }) { Text("فقط محلی") }
                    TextButton(onClick = { showGeminiConsentDialog = false }) { Text("انصراف") }
                }
            }
        )
    }

    if (phase == VoicePhase.DICTATE) {
        Column {
            SheetHeader(
                title = "افزودن صوتی اقلام",
                subtitle = "هر قلم را با تعدادش بگویید؛ میکروفون روشن می‌ماند و همین‌جا جمع می‌شود",
                onClose = {
                    stopMic()
                    state.clearVoiceOrder()
                    state.closeSheet()
                },
                icon = DropIcons.Mic
            )
            Spacer(modifier = Modifier.height(10.dp))

            GeminiKeyCard(
                geminiKeySet = state.geminiKeySet,
                transcriptConsentGranted = state.geminiTranscriptConsentGranted,
                onRevokeConsent = { state.setGeminiTranscriptConsent(false) },
                onSave = { state.saveGeminiKey(it) }
            )

            // دکمهٔ میکروفون — پیوسته
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(if (micActive) 92.dp else 76.dp)
                        .clip(CircleShape)
                        .background(if (micActive) colors.danger else colors.primary)
                        .clickable { micTapped() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = DropIcons.Mic,
                        contentDescription = if (micActive) "توقف" else "شروع گفتار",
                        tint = Color.White,
                        modifier = Modifier.size(if (micActive) 40.dp else 32.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    micActive -> "میکروفون باز است — هر قلمی را با تعدادش بگویید («تسمه تایم سمند دو عدد، دینام پژو ۴۰۵ سه عدد»)"
                    else -> "برای شروع دیکته روی میکروفون بزنید"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (micActive) colors.brand300 else colors.text2,
                modifier = Modifier.fillMaxWidth()
            )
            if (micActive && partialText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "… $partialText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (!micActive && lastHeard.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "آخرین شنیده: $lastHeard",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            micError?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.danger)
            }
            state.voiceError?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.warn)
            }
            if (state.voiceParsing) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "در حال تشخیص قلم…",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.text2
                    )
                }
            }

            if (state.voiceLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "${state.voiceLines.size.toString().fa()} قلم در پیش‌نویس" +
                        if (state.voiceNeedsPickCount > 0)
                            " • ${state.voiceNeedsPickCount.toString().fa()} نیاز به انتخاب"
                        else "",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(6.dp))
                state.voiceLines.forEach { line ->
                    DraftRow(line = line, onRemove = { state.removeVoiceLine(line.id) })
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.voiceLines.isNotEmpty()) {
                    AppButton(
                        text = "پاک کردن",
                        onClick = {
                            stopMic()
                            state.clearVoiceOrder()
                        },
                        variant = AppButtonVariant.Outline,
                        modifier = Modifier.weight(1f)
                    )
                }
                AppButton(
                    text = "ریویو نهایی (${state.voiceLines.size.toString().fa()})",
                    onClick = {
                        micActive = false
                        handler.removeCallbacksAndMessages(null)
                        recognizer?.stopListening()
                        phase = VoicePhase.REVIEW
                    },
                    icon = DropIcons.Check,
                    enabled = state.voiceLines.isNotEmpty() && !state.voiceParsing,
                    modifier = Modifier.weight(if (state.voiceLines.isEmpty()) 1f else 1.3f)
                )
            }
        }
    } else {
        Column {
            SheetHeader(
                title = "ریویو نهایی",
                subtitle = "${state.voiceLines.size.toString().fa()} قلم — تعداد و کالا را بررسی کنید، بعد یک‌جا تأیید کنید",
                onClose = { phase = VoicePhase.DICTATE },
                icon = DropIcons.ArrowBack
            )
            Spacer(modifier = Modifier.height(10.dp))

            state.voiceLines.forEach { line ->
                ReviewCard(
                    line = line,
                    expanded = expandedLine == line.id,
                    onToggleCandidates = {
                        expandedLine = if (expandedLine == line.id) null else line.id
                    },
                    onSelect = { index ->
                        state.setVoiceLineSelection(line.id, index)
                        expandedLine = null
                    },
                    onQuantity = { quantity -> state.setVoiceLineQuantity(line.id, quantity) },
                    onRemove = { state.removeVoiceLine(line.id) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (state.voiceNeedsPickCount > 0) {
                Text(
                    text = "${state.voiceNeedsPickCount.toString().fa()} قلم نیاز به انتخاب دارد؛ قلمی که انتخاب نشود وارد فاکتور نمی‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.warn
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppButton(
                    text = "بازگشت به گفتار",
                    onClick = { phase = VoicePhase.DICTATE },
                    icon = DropIcons.Mic,
                    variant = AppButtonVariant.Outline,
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = "افزودن همه (${state.voiceReadyCount.toString().fa()})",
                    onClick = { state.confirmVoiceOrder() },
                    icon = DropIcons.Check,
                    enabled = state.voiceReadyCount > 0,
                    modifier = Modifier.weight(1.3f)
                )
            }
        }
    }
}

/** کارت تنظیم کلید Gemini — داخل همین شیت تا نیازی به صفحهٔ تنظیمات جدا نباشد */
@Composable
private fun GeminiKeyCard(
    geminiKeySet: Boolean,
    transcriptConsentGranted: Boolean,
    onRevokeConsent: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = LocalAppColors.current
    var showField by remember { mutableStateOf(!geminiKeySet) }
    var keyInput by remember { mutableStateOf("") }
    if (showField) {
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .webEnter(
                    entranceKey = "voice-order:gemini-settings",
                    durationMillis = Motion.SlideMillis,
                    fromX = Motion.SlideOffset.dp
                ),
            shape = RoundedCornerShape(Dimens.RadiusControl)
        ) {
            Text(
                text = if (geminiKeySet) "تغییر کلید Gemini" else "کلید Gemini تنظیم نشده است",
                style = MaterialTheme.typography.titleSmall,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "بدون کلید یا بدون رضایت، پارسر محلی استفاده می‌شود. فقط با اجازهٔ جداگانه، متن تشخیص‌داده‌شده به Google Gemini ارسال خواهد شد؛ فایل صوتی به Gemini فرستاده نمی‌شود.",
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
                    onSave(keyInput.trim())
                    keyInput = ""
                    showField = false
                },
                enabled = keyInput.isNotBlank(),
                variant = AppButtonVariant.Soft,
                modifier = Modifier.fillMaxWidth()
            )
            if (transcriptConsentGranted) {
                TextButton(onClick = onRevokeConsent) {
                    Text("لغو اجازهٔ ارسال متن به Gemini")
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    } else {
        Text(
            text = "کلید Gemini ✓ (برای تغییر بزنید)",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3,
            modifier = Modifier
                .clickable { showField = true }
                .padding(vertical = 2.dp)
        )
        if (transcriptConsentGranted) {
            Text(
                text = "لغو اجازهٔ ارسال متن به Gemini",
                style = MaterialTheme.typography.labelSmall,
                color = colors.warn,
                modifier = Modifier.clickable(onClick = onRevokeConsent)
            )
        } else {
            Text(
                text = "متن فقط پس از انتخاب شما ارسال می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

/** ردیف فشردهٔ پیش‌نویس در حالت دیکته: نام کالای تطبیق‌داده‌شده + تعداد + وضعیت */
@Composable
private fun DraftRow(line: AppState.VoiceDraftLine, onRemove: () -> Unit) {
    val colors = LocalAppColors.current
    val product = line.selectedProduct
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "voice-order:draft:${line.id}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            ),
        shape = RoundedCornerShape(Dimens.RadiusControl),
        contentPadding = PaddingValues(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product?.name ?: "«${line.spoken}»",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (product != null) colors.text else colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        product != null ->
                            "× ${line.quantity.toString().fa()}" +
                                if (product.brand.isNotBlank()) " • ${product.brand}" else ""
                        line.notFound -> "در کاتالوگ پیدا نشد — در ریویو نشان داده می‌شود"
                        else -> "نیاز به انتخاب دستی • × ${line.quantity.toString().fa()}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        product != null -> colors.text3
                        line.notFound -> colors.danger
                        else -> colors.warn
                    }
                )
            }
            SquareIconButton(
                icon = DropIcons.Trash,
                onClick = onRemove,
                contentDescription = "حذف این قلم",
                size = 30.dp,
                tint = colors.danger,
                background = colors.dangerSoft
            )
        }
    }
}

/** کارت ریویو نهایی هر قلم: کالای انتخاب‌شده، تغییر کالا، تعداد و حذف */
@Composable
private fun ReviewCard(
    line: AppState.VoiceDraftLine,
    expanded: Boolean,
    onToggleCandidates: () -> Unit,
    onSelect: (Int) -> Unit,
    onQuantity: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalAppColors.current
    val product = line.selectedProduct
    val showCandidates = line.needsPick || (expanded && line.candidates.isNotEmpty())
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "voice-order:review:${line.id}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            ),
        shape = RoundedCornerShape(Dimens.RadiusControl)
    ) {
        Text(
            text = "شنیده شد: «${line.spoken}»",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product?.name
                        ?: if (line.notFound) "در کاتالوگ پیدا نشد" else "کالا را انتخاب کنید",
                    style = MaterialTheme.typography.titleSmall,
                    color = when {
                        product != null -> colors.text
                        line.notFound -> colors.danger
                        else -> colors.warn
                    }
                )
                if (product != null) {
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
            SquareIconButton(
                icon = DropIcons.Trash,
                onClick = onRemove,
                contentDescription = "حذف این قلم",
                size = 30.dp,
                tint = colors.danger,
                background = colors.dangerSoft
            )
        }

        if (product != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "تعداد:",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.width(8.dp))
                QuantityStepper(
                    value = line.quantity,
                    onValueChange = onQuantity,
                    min = 1,
                    max = product.stock.coerceAtLeast(1),
                    buttonSize = 30.dp
                )
                Spacer(modifier = Modifier.weight(1f))
                if (line.candidates.size > 1) {
                    Text(
                        text = if (expanded) "بستن گزینه‌ها" else "تغییر کالا",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.brand300,
                        modifier = Modifier
                            .clickable { onToggleCandidates() }
                            .padding(4.dp)
                    )
                }
            }
        }

        if (showCandidates) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = DropIcons.Search,
                    contentDescription = null,
                    tint = colors.text3,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "کالای درست را انتخاب کنید",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            line.candidates.forEachIndexed { candidateIndex, candidate ->
                val selected = candidateIndex == line.selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.RadiusControl))
                        .background(if (selected) colors.infoSoft else colors.surface2)
                        .border(
                            width = Dimens.Hairline,
                            color = if (selected) colors.brand500 else Color.Transparent,
                            shape = RoundedCornerShape(Dimens.RadiusControl)
                        )
                        .bouncyClick(scale = 0.9f) { onSelect(candidateIndex) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = DropIcons.Check,
                        contentDescription = null,
                        tint = if (selected) colors.ok else colors.text3,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = candidate.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(
                                candidate.brand,
                                "${candidate.sellPrice.moneyRial()} تومان",
                                "موجودی ${candidate.stock.toString().fa()}"
                            ).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                    }
                }
                if (candidateIndex < line.candidates.lastIndex) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        if (line.notFound) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "این قلم در کاتالوگ فعال پیدا نشد؛ با «افزودن کالا» یا ساخت کالای جدید اضافه کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger
            )
        }
    }
}

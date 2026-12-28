package com.hydro.salimvand.ui.scanner

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.Camera
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.graphics.SurfaceTexture
import android.view.Display
import android.view.Surface
import com.hydro.salimvand.data.barcode.BarcodeReader
import com.hydro.salimvand.data.barcode.DecodedBarcode
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * دوربین پیش‌نمایش + حلقهٔ خواندن بارکد.
 *
 * از API قدیمی دوربین (`android.hardware.Camera`) استفاده می‌کند نه CameraX تا
 * برنامه به وابستگی جدیدی نیاز نداشته باشد؛ صفحهٔ Y فریم NV21 مستقیم به ZXing
 * می‌رود. رفتار مثل بارکدخوان فروشگاه: پیوسته نگاه می‌کند، هر بار موفق شد خبر
 * می‌دهد و بلافاصله ادامه می‌دهد.
 *
 * قواعد ضد شمارش اشتباه:
 * - تا وقتی دیکود فریم قبلی تمام نشده، فریم بعدی پردازش نمی‌شود (فریم‌ها دور
 *   ریخته می‌شوند تا پردازنده اشباع نشود)
 * - بعد از هر خواندن موفق حدود [postScanPauseMs] مکث می‌کند (یک اسکن فیزیکی
 *   نباید چند بار شمرده شود)
 * - همان کد تا [duplicateWindowMs] دوباره گزارش نمی‌شود
 * - ورود دستی کد اختیاری از مسیر [submitManualCode] می‌آید که این محدودیت‌ها را
 *   ندارد؛ برای اسکن عادی فقط دوربین موبایل استفاده می‌شود.
 */
class BarcodeCameraController(
    private val context: Context,
    private val listener: Listener
) {

    interface Listener {
        /** کد خوانده شد؛ روی رشتهٔ اصلی فراخوانی می‌شود */
        fun onBarcodeDecoded(code: String, format: String)
        /** دوربین باز نشد یا خطا داد */
        fun onCameraFailed(message: String)
    }

    var torchAvailable: Boolean = false
        private set
    var torchOn: Boolean = false
        private set
    var running: Boolean = false
        private set

    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraThread = HandlerThread("salimvand-barcode-camera").apply { start() }
    private val cameraHandler = Handler(cameraThread.looper)
    private val decodeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "salimvand-barcode-decode").apply { priority = Thread.NORM_PRIORITY }
    }
    private val decoding = AtomicBoolean(false)
    /** یک نمونه برای هر دوربین (تک‌رشته‌ای — بافر چرخش مشترک دارد) */
    private val reader = BarcodeReader()

    private var camera: Camera? = null
    private var surfaceTexture: SurfaceTexture? = null
    private var previewSize: Camera.Size? = null
    private var frameRotationDegrees = 0
    private var lastCode: String? = null
    private var lastCodeAtMs = 0L

    /** فریم عملیاتی دیکود — چون بافر دوربین در همان لحظه پس داده می‌شود */
    private var frameBuffer: ByteArray? = null

    private val previewCallback = Camera.PreviewCallback { data, cam ->
        val size = previewSize ?: return@PreviewCallback
        val buffer = frameBuffer
        if (buffer != null && data != null && !decoding.get()) {
            val yLength = size.width * size.height
            if (data.size >= yLength && buffer.size >= yLength) {
                System.arraycopy(data, 0, buffer, 0, yLength)
                if (decoding.compareAndSet(false, true)) {
                    val width = size.width
                    val height = size.height
                    val rotation = frameRotationDegrees
                    try {
                        decodeExecutor.execute {
                            try {
                                val decoded = reader.decodeYuv(buffer, width, height, rotation)
                                if (decoded != null) deliver(decoded)
                            } finally {
                                decoding.set(false)
                            }
                        }
                    } catch (_: java.util.concurrent.RejectedExecutionException) {
                        // دوربین در حال بسته شدن است
                        decoding.set(false)
                    }
                }
            }
        }
        // بافر باید همیشه برگردد وگرنه callback بعدی نمی‌آید
        cam?.addCallbackBuffer(data)
    }

    /**
     * اتصال بافت (TextureView) به دوربین. TextureView انتخاب شده تا پیش‌نمایش داخل
     * UI بماند: گوشه‌های گرد و خط راهنمای روی تصویر درست دیده می‌شوند (SurfaceView
     * یک سطح جداست و کلیپ/اورلی Compose را نادیده می‌گیرد).
     */
    fun attachSurface(texture: SurfaceTexture) {
        surfaceTexture = texture
        cameraHandler.post {
            val cam = camera ?: return@post
            try {
                cam.setPreviewTexture(texture)
                if (running) cam.startPreview()
            } catch (e: Exception) {
                notifyFailure("اتصال پیش‌نمایش دوربین ناموفق بود.")
            }
        }
    }

    /**
     * جدا کردن بافت. تا پایان کار دوربین منتظر می‌مانیم (حداکثر ۳۰۰ms) چون TextureView
     * بلافاصله بعد از این فراخوانی بافت را آزاد می‌کند و نباید دوربین روی بافت
     * آزادشده فریم بفرستد.
     */
    fun detachSurface() {
        surfaceTexture = null
        val latch = java.util.concurrent.CountDownLatch(1)
        cameraHandler.post {
            surfaceTexture = null
            try {
                camera?.stopPreview()
            } catch (_: Exception) {
                // نادیده
            }
            try {
                camera?.setPreviewTexture(null)
            } catch (_: Exception) {
                // نادیده
            }
            latch.countDown()
        }
        try {
            latch.await(300, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    /** باز کردن دوربین و شروع پیش‌نمایش (بدون نیاز به اجازهٔ کاربر در این لایه) */
    fun start() {
        cameraHandler.post {
            if (running) return@post
            try {
                if (camera == null) {
                    val cam = Camera.open() ?: run {
                        notifyFailure("دوربین در دسترس نیست.")
                        return@post
                    }
                    camera = cam
                    configure(cam)
                }
                val cam = camera ?: return@post
                val size = previewSize
                if (size != null) {
                    if (frameBuffer == null) frameBuffer = ByteArray(size.width * size.height)
                    val bufferSize = size.width * size.height * 3 / 2
                    repeat(2) { cam.addCallbackBuffer(ByteArray(bufferSize)) }
                }
                cam.setPreviewCallbackWithBuffer(previewCallback)
                surfaceTexture?.let { cam.setPreviewTexture(it) }
                cam.startPreview()
                running = true
            } catch (e: Exception) {
                notifyFailure(cameraMessage(e))
                releaseInternal()
            }
        }
    }

    /** توقف پیش‌نمایش بدون بستن دوربین (برای onPause) */
    fun stop() {
        cameraHandler.post {
            running = false
            decoding.set(false)
            try {
                val cam = camera ?: return@post
                cam.setPreviewCallbackWithBuffer(null)
                cam.stopPreview()
            } catch (_: Exception) {
                // نادیده — دوربین ممکن است از قبل بسته شده باشد
            }
        }
    }

    fun release() {
        cameraHandler.post { releaseInternal() }
    }

    private fun releaseInternal() {
        running = false
        decoding.set(false)
        frameBuffer = null
        previewSize = null
        lastCode = null
        val cam = camera
        camera = null
        if (cam != null) {
            try {
                cam.setPreviewCallbackWithBuffer(null)
                cam.stopPreview()
            } catch (_: Exception) {
                // نادیده
            }
            try {
                cam.release()
            } catch (_: Exception) {
                // نادیده
            }
        }
    }

    /** فراخوانی از رشتهٔ اصلی برنامه؛ کار تمام‌شدن با دوربین در پس‌زمینه انجام می‌شود */
    fun shutdown() {
        release()
        decodeExecutor.shutdown()
        cameraThread.quitSafely()
    }

    fun toggleTorch(): Boolean {
        val cam = camera ?: return false
        if (!torchAvailable) return false
        return try {
            val parameters = cam.parameters
            torchOn = !torchOn
            parameters.flashMode = if (torchOn) Camera.Parameters.FLASH_MODE_TORCH
            else Camera.Parameters.FLASH_MODE_OFF
            cam.parameters = parameters
            torchOn
        } catch (_: Exception) {
            torchOn = false
            false
        }
    }

    /** ورود دستی کد اختیاری — بدون محدودیت تکرار؛ مسیر اصلی اسکن دوربین است. */
    fun submitManualCode(code: String) {
        val text = code.trim()
        if (text.isEmpty()) return
        deliver(DecodedBarcode(text = text, format = "MANUAL"), force = true)
    }

    private fun deliver(decoded: DecodedBarcode, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force) {
            if (decoded.text == lastCode && now - lastCodeAtMs < duplicateWindowMs) return
        }
        lastCode = decoded.text
        lastCodeAtMs = now
        mainHandler.post { listener.onBarcodeDecoded(decoded.text, decoded.format) }
        if (!force) {
            // مکث کوتاه بعد از خواندن موفق تا یک اسکن، دو بار شمرده نشود
            cameraHandler.postDelayed({ decoding.set(false) }, postScanPauseMs)
            decoding.set(true)
        }
    }

    private fun configure(cam: Camera) {
        val parameters = cam.parameters
        val size = choosePreviewSize(parameters)
        previewSize = size
        parameters.setPreviewSize(size.width, size.height)
        try {
            parameters.previewFormat = ImageFormat.NV21
        } catch (_: Exception) {
            // برخی دستگاه‌ها فقط فرمت پیش‌فرض را می‌پذیرند
        }
        parameters.focusMode = chooseFocusMode(parameters)
        torchAvailable = parameters.supportedFlashModes?.contains(Camera.Parameters.FLASH_MODE_TORCH) == true
        if (torchAvailable) parameters.flashMode = Camera.Parameters.FLASH_MODE_OFF
        cam.parameters = parameters
        // دوربین ۰ = دوربین پشت (شناسهٔ پیش‌فرض همهٔ گوشی‌ها)
        val info = Camera.CameraInfo().also { Camera.getCameraInfo(0, it) }
        val orientation = info.orientation
        val displayRotation = displayRotationDegrees()
        val displayOrientation = (orientation - displayRotation + 360) % 360
        cam.setDisplayOrientation(displayOrientation)
        frameRotationDegrees = displayOrientation
    }

    private fun choosePreviewSize(parameters: Camera.Parameters): Camera.Size {
        val supported = parameters.supportedPreviewSizes.orEmpty()
        if (supported.isEmpty()) return parameters.previewSize ?: supported.first()
        // هدف: ۱۲۸۰×۷۲۰ — برای خواندن بارکد کافی است و پردازش فریم سنگین نمی‌شود
        val targetW = 1280
        val targetH = 720
        return supported
            .filter { it.width >= 640 && it.height >= 480 }
            .minByOrNull { size ->
                kotlin.math.abs(size.width - targetW).toDouble() / targetW +
                    kotlin.math.abs(size.height - targetH).toDouble() / targetH
            }
            ?: supported.first()
    }

    private fun chooseFocusMode(parameters: Camera.Parameters): String {
        val modes = parameters.supportedFocusModes.orEmpty()
        return when {
            modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE) ->
                Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO) ->
                Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
            modes.contains(Camera.Parameters.FOCUS_MODE_AUTO) -> Camera.Parameters.FOCUS_MODE_AUTO
            else -> parameters.focusMode ?: Camera.Parameters.FOCUS_MODE_AUTO
        }
    }

    private fun displayRotationDegrees(): Int {
        val rotation = try {
            val manager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            manager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        } catch (_: Exception) {
            Surface.ROTATION_0
        }
        return when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    private fun notifyFailure(message: String) {
        mainHandler.post { listener.onCameraFailed(message) }
    }

    private fun cameraMessage(error: Exception): String = when {
        error is RuntimeException && error.message?.contains("Fail to connect") == true ->
            "دوربین در اختیار برنامهٔ دیگری است."
        else -> "خطای دوربین: ${error.message ?: error::class.java.simpleName}"
    }

    private companion object {
        /** یک اسکن فیزیکی نباید چند بار شمرده شود */
        const val duplicateWindowMs = 1200L
        const val postScanPauseMs = 350L
    }
}

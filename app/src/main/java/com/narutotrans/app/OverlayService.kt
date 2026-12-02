package com.narutotrans.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class OverlayService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val ACTION_STOP = "com.narutotrans.app.STOP"

        const val PREFS_NAME = "naruto_trans_prefs"
        const val KEY_API_KEY = "gemini_api_key"
        const val KEY_MODEL = "gemini_model"
        const val KEY_INTERVAL_MS = "scan_interval_ms"
        const val DEFAULT_MODEL = "gemini-2.5-flash"
        const val DEFAULT_INTERVAL_MS = 400L

        private const val CHANNEL_ID = "naruto_overlay_channel"
        private const val NOTIF_ID = 1007

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private val networkExecutor = Executors.newSingleThreadExecutor()

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var recognizer: TextRecognizer? = null
    private var reusableCropBitmap: Bitmap? = null

    private var regionView: RegionBoxView? = null
    private var regionParams: WindowManager.LayoutParams? = null
    private var subtitleView: TextView? = null
    private var subtitleParams: WindowManager.LayoutParams? = null
    private var pillView: LinearLayout? = null
    private var pillParams: WindowManager.LayoutParams? = null

    private var btnAuto: TextView? = null
    private var btnEdit: TextView? = null

    private var realScreenW = 1920
    private var realScreenH = 1080
    private var screenDpi = 320

    @Volatile
    private var autoEnabled = true

    @Volatile
    private var manualForcePending = false

    private val isBusy = AtomicBoolean(false)
    private var scanIntervalMs = DEFAULT_INTERVAL_MS

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            mainHandler.post { stopSelf() }
        }
    }

    private val scanTick = object : Runnable {
        override fun run() {
            try {
                processFrameIfNeeded()
            } catch (_: Throwable) {
            } finally {
                captureHandler?.postDelayed(this, scanIntervalMs)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

        val thread = HandlerThread("NarutoFrameScan").apply { start() }
        captureThread = thread
        captureHandler = Handler(thread.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        // Android 14+ requires foreground mediaProjection service BEFORE getMediaProjection()
        startForegroundCompat()

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val resultData: Intent? = if (intent != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }
        } else null

        if (resultData == null || resultCode == 0) {
            stopSelf()
            return START_NOT_STICKY
        }

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        scanIntervalMs = prefs.getLong(KEY_INTERVAL_MS, DEFAULT_INTERVAL_MS).coerceIn(250L, 2000L)

        teardownCaptureOnly()
        NativeEngine.reset()

        val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mpManager.getMediaProjection(resultCode, resultData)
        if (projection == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Mandatory on Android 14+ before createVirtualDisplay
        projection.registerCallback(projectionCallback, mainHandler)
        mediaProjection = projection

        refreshDisplayMetrics()
        setupVirtualDisplay(isResize = false)
        setupOverlaysIfNeeded()
        applyOrientationRegion()

        captureHandler?.removeCallbacks(scanTick)
        captureHandler?.postDelayed(scanTick, 300L)

        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val oldW = realScreenW
        val oldH = realScreenH
        refreshDisplayMetrics()
        if (oldW != realScreenW || oldH != realScreenH) {
            NativeEngine.reset()
            setupVirtualDisplay(isResize = true)
            applyOrientationRegion()
            hideSubtitle()
        }
    }

    private fun refreshDisplayMetrics() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            realScreenW = bounds.width()
            realScreenH = bounds.height()
            screenDpi = resources.configuration.densityDpi
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            realScreenW = dm.widthPixels
            realScreenH = dm.heightPixels
            screenDpi = dm.densityDpi
        }
    }

    private fun setupVirtualDisplay(isResize: Boolean) {
        val projection = mediaProjection ?: return
        val oldReader = imageReader
        val newReader = ImageReader.newInstance(realScreenW, realScreenH, PixelFormat.RGBA_8888, 2)
        imageReader = newReader

        val vd = virtualDisplay
        if (isResize && vd != null) {
            vd.resize(realScreenW, realScreenH, screenDpi)
            vd.surface = newReader.surface
        } else {
            vd?.release()
            virtualDisplay = projection.createVirtualDisplay(
                "NarutoTransCapture",
                realScreenW,
                realScreenH,
                screenDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                newReader.surface,
                null,
                captureHandler
            )
        }
        oldReader?.close()
    }

    private fun isLandscape(): Boolean = realScreenW > realScreenH

    private fun loadSavedOrDefaultBox(): IntArray {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefix = if (isLandscape()) "land_" else "port_"

        // Default landscape box sits directly over Naruto Mobile's story dialogue area
        val defW = if (isLandscape()) (realScreenW * 0.68f).toInt() else (realScreenW * 0.84f).toInt()
        val defH = if (isLandscape()) (realScreenH * 0.23f).toInt() else (realScreenH * 0.18f).toInt()
        val defX = (realScreenW - defW) / 2
        val defY = if (isLandscape()) (realScreenH * 0.71f).toInt() else (realScreenH * 0.66f).toInt()

        val x = prefs.getInt("${prefix}x", defX).coerceIn(0, max(0, realScreenW - 120))
        val y = prefs.getInt("${prefix}y", defY).coerceIn(0, max(0, realScreenH - 60))
        val w = prefs.getInt("${prefix}w", defW).coerceIn(120, max(120, realScreenW - x))
        val h = prefs.getInt("${prefix}h", defH).coerceIn(50, max(50, realScreenH - y))
        return intArrayOf(x, y, w, h)
    }

    private fun saveCurrentBox(x: Int, y: Int, w: Int, h: Int) {
        val prefix = if (isLandscape()) "land_" else "port_"
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("${prefix}x", x)
            .putInt("${prefix}y", y)
            .putInt("${prefix}w", w)
            .putInt("${prefix}h", h)
            .apply()
    }

    private fun createOverlayParams(
        w: Int,
        h: Int,
        x: Int,
        y: Int,
        touchable: Boolean
    ): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!touchable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()

    private fun setupOverlaysIfNeeded() {
        if (regionView != null) return

        // 1. Fixed Region Box (touch pass-through when locked)
        val box = loadSavedOrDefaultBox()
        val rView = RegionBoxView(this) { nx, ny, nw, nh ->
            val rp = regionParams ?: return@RegionBoxView
            rp.x = nx
            rp.y = ny
            rp.width = nw
            rp.height = nh
            safeUpdateView(regionView, rp)
            syncSubtitlePosition()
        }.apply {
            screenW = realScreenW
            screenH = realScreenH
            boxX = box[0]
            boxY = box[1]
            boxW = box[2]
            boxH = box[3]
        }
        val rParams = createOverlayParams(box[2], box[3], box[0], box[1], touchable = false)
        windowManager.addView(rView, rParams)
        regionView = rView
        regionParams = rParams

        // 2. Subtitle View (ALWAYS touch pass-through; docked outside RegionBoxView to prevent self-OCR loop)
        val sView = TextView(this).apply {
            setTextColor(Color.rgb(255, 248, 225))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.DEFAULT_BOLD
            setLineSpacing(0f, 1.15f)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            setShadowLayer(3f, 0f, 1f, Color.BLACK)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8f).toFloat()
                setColor(Color.argb(222, 14, 19, 28))
                setStroke(dp(1f), Color.argb(120, 255, 167, 38))
            }
            visibility = View.GONE
        }
        val sParams = createOverlayParams(
            box[2],
            WindowManager.LayoutParams.WRAP_CONTENT,
            box[0],
            max(dp(8f), box[1] - dp(64f)),
            touchable = false
        )
        windowManager.addView(sView, sParams)
        subtitleView = sView
        subtitleParams = sParams

        // 3. Compact Draggable Control Pill (only small touchable control on screen)
        val pill = buildControlPill()
        val pParams = createOverlayParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            dp(28f),
            dp(14f),
            touchable = true
        )
        windowManager.addView(pill, pParams)
        pillView = pill
        pillParams = pParams
    }

    private fun applyOrientationRegion() {
        val rView = regionView ?: return
        val rParams = regionParams ?: return
        val box = loadSavedOrDefaultBox()
        rView.screenW = realScreenW
        rView.screenH = realScreenH
        rView.boxX = box[0]
        rView.boxY = box[1]
        rView.boxW = box[2]
        rView.boxH = box[3]

        rParams.x = box[0]
        rParams.y = box[1]
        rParams.width = box[2]
        rParams.height = box[3]
        safeUpdateView(rView, rParams)
        syncSubtitlePosition()

        pillParams?.let { pp ->
            pp.x = pp.x.coerceIn(0, max(0, realScreenW - dp(180f)))
            pp.y = pp.y.coerceIn(0, max(0, realScreenH - dp(44f)))
            safeUpdateView(pillView, pp)
        }
    }

    private fun syncSubtitlePosition() {
        val rp = regionParams ?: return
        val sp = subtitleParams ?: return
        val sv = subtitleView ?: return
        sp.width = rp.width
        sp.x = rp.x
        val estimatedH = if (sv.height > 0) sv.height else dp(56f)
        // Place above region box when space permits; otherwise place right below region box
        sp.y = if (rp.y >= estimatedH + dp(10f)) {
            rp.y - estimatedH - dp(8f)
        } else {
            min(realScreenH - dp(44f), rp.y + rp.height + dp(8f))
        }
        safeUpdateView(sv, sp)
    }

    private fun buildControlPill(): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18f).toFloat()
                setColor(Color.argb(225, 18, 22, 32))
                setStroke(dp(1f), Color.argb(150, 255, 152, 0))
            }
        }

        fun makeChip(label: String, textColor: Int, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                setTextColor(textColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
                setOnClickListener { onClick() }
            }
        }

        val dragGrip = TextView(this).apply {
            text = "⋮⋮"
            setTextColor(Color.argb(180, 200, 205, 215))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(4f), dp(4f), dp(6f), dp(4f))
        }

        val autoBtn = makeChip("● Tự dịch", Color.rgb(0, 230, 118)) {
            autoEnabled = !autoEnabled
            updatePillState()
            if (autoEnabled) {
                NativeEngine.forceTrigger()
            }
        }
        btnAuto = autoBtn

        val forceBtn = makeChip("Dịch", Color.rgb(255, 213, 79)) {
            manualForcePending = true
            NativeEngine.forceTrigger()
        }

        val editBtn = makeChip("Khung", Color.WHITE) {
            toggleEditRegion()
        }
        btnEdit = editBtn

        val closeBtn = makeChip("✕", Color.rgb(255, 110, 110)) {
            stopSelf()
        }

        container.addView(dragGrip)
        container.addView(autoBtn)
        container.addView(forceBtn)
        container.addView(editBtn)
        container.addView(closeBtn)

        // Allow dragging the pill by its grip (or anywhere before click threshold)
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        val slop = dp(8f)

        dragGrip.setOnTouchListener { _, ev ->
            val pp = pillParams ?: return@setOnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startX = pp.x
                    startY = pp.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downRawX).toInt()
                    val dy = (ev.rawY - downRawY).toInt()
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                    }
                    if (dragging) {
                        pp.x = (startX + dx).coerceIn(0, max(0, realScreenW - container.width))
                        pp.y = (startY + dy).coerceIn(0, max(0, realScreenH - container.height))
                        safeUpdateView(container, pp)
                    }
                    true
                }
                else -> true
            }
        }

        return container
    }

    private fun toggleEditRegion() {
        val rv = regionView ?: return
        val rp = regionParams ?: return
        val nextEdit = !rv.isEditing
        rv.isEditing = nextEdit

        if (nextEdit) {
            rp.flags = rp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            btnEdit?.text = "Khóa"
            btnEdit?.setTextColor(Color.rgb(255, 171, 64))
            hideSubtitle()
        } else {
            rp.flags = rp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            btnEdit?.text = "Khung"
            btnEdit?.setTextColor(Color.WHITE)
            saveCurrentBox(rv.boxX, rv.boxY, rv.boxW, rv.boxH)
            NativeEngine.reset()
            NativeEngine.forceTrigger()
        }
        safeUpdateView(rv, rp)
    }

    private fun updatePillState() {
        val btn = btnAuto ?: return
        if (autoEnabled) {
            btn.text = "● Tự dịch"
            btn.setTextColor(Color.rgb(0, 230, 118))
        } else {
            btn.text = "❚❚ Dừng"
            btn.setTextColor(Color.rgb(176, 190, 197))
        }
    }

    private fun showSubtitle(text: String) {
        mainHandler.post {
            val sv = subtitleView ?: return@post
            if (text.isBlank()) {
                sv.visibility = View.GONE
                return@post
            }
            sv.text = text
            if (sv.visibility != View.VISIBLE) {
                sv.visibility = View.VISIBLE
            }
            sv.post { syncSubtitlePosition() }
        }
    }

    private fun hideSubtitle() {
        mainHandler.post {
            subtitleView?.visibility = View.GONE
        }
    }

    private fun setBusyUi(busy: Boolean) {
        mainHandler.post {
            regionView?.isBusyTranslating = busy
        }
    }

    private fun processFrameIfNeeded() {
        val rv = regionView ?: return
        if (rv.isEditing) return

        val forceNow = manualForcePending
        if (!autoEnabled && !forceNow) return
        if (!isBusy.compareAndSet(false, true)) return

        val reader = imageReader
        if (reader == null) {
            isBusy.set(false)
            return
        }

        val image = try {
            reader.acquireLatestImage()
        } catch (_: Throwable) {
            null
        }
        if (image == null) {
            isBusy.set(false)
            return
        }

        var croppedBitmap: Bitmap? = null
        try {
            val planes = image.planes
            if (planes.isEmpty()) {
                isBusy.set(false)
                return
            }
            val plane = planes[0]
            val buf = plane.buffer

            // Map hardware screen coordinates of RegionBoxView to ImageReader buffer coordinates
            val loc = IntArray(2)
            rv.getLocationOnScreen(loc)
            val scaleX = image.width.toFloat() / max(1, realScreenW).toFloat()
            val scaleY = image.height.toFloat() / max(1, realScreenH).toFloat()

            val inset = 4
            val cx = ((loc[0] * scaleX).toInt() + inset).coerceIn(0, max(0, image.width - 16))
            val cy = ((loc[1] * scaleY).toInt() + inset).coerceIn(0, max(0, image.height - 16))
            val cw = ((rv.width * scaleX).toInt() - inset * 2).coerceIn(12, max(12, image.width - cx))
            val ch = ((rv.height * scaleY).toInt() - inset * 2).coerceIn(12, max(12, image.height - cy))

            val triggered = NativeEngine.shouldTrigger(
                buf, image.width, image.height, plane.rowStride, plane.pixelStride, cx, cy, cw, ch
            )
            if (!triggered && !forceNow) {
                isBusy.set(false)
                return
            }
            manualForcePending = false

            var bmp = reusableCropBitmap
            if (bmp == null || bmp.isRecycled || bmp.width != cw || bmp.height != ch) {
                bmp?.recycle()
                bmp = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
                reusableCropBitmap = bmp
            }

            val copied = NativeEngine.cropIntoBitmap(
                buf, image.width, image.height, plane.rowStride, plane.pixelStride, cx, cy, bmp
            )
            if (copied) {
                croppedBitmap = bmp
            }
        } finally {
            image.close()
        }

        val targetBitmap = croppedBitmap
        val ocrClient = recognizer
        if (targetBitmap == null || ocrClient == null) {
            isBusy.set(false)
            return
        }

        val inputImage = InputImage.fromBitmap(targetBitmap, 0)
        ocrClient.process(inputImage)
            .addOnSuccessListener { visionText ->
                // Sort blocks top-to-bottom, left-to-right so Naruto speaker name precedes dialogue line
                val sortedText = visionText.textBlocks
                    .sortedWith(compareBy({ (it.boundingBox?.top ?: 0) / 24 }, { it.boundingBox?.left ?: 0 }))
                    .joinToString("\n") { it.text }

                handleOcrResult(sortedText, forceNow)
            }
            .addOnFailureListener {
                isBusy.set(false)
                setBusyUi(false)
            }
            .addOnCanceledListener {
                isBusy.set(false)
                setBusyUi(false)
            }
    }

    private fun handleOcrResult(rawText: String, forceNow: Boolean) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val apiKey = prefs.getString(KEY_API_KEY, "")?.trim().orEmpty()
        val model = prefs.getString(KEY_MODEL, DEFAULT_MODEL)?.trim().takeUnless { it.isNullOrEmpty() } ?: DEFAULT_MODEL

        val plan = NativeEngine.prepareTranslation(rawText, model, forceNow)
        when (plan.action) {
            NativeEngine.ACTION_SKIP -> {
                // If dialogue box closed (no Chinese text left in region), clear stale subtitle
                if (plan.normalizedZh.isEmpty()) {
                    hideSubtitle()
                }
                isBusy.set(false)
                setBusyUi(false)
            }
            NativeEngine.ACTION_HIT_LOCAL -> {
                showSubtitle(plan.payloadOrVi)
                isBusy.set(false)
                setBusyUi(false)
            }
            NativeEngine.ACTION_CALL_API -> {
                if (apiKey.isEmpty()) {
                    showSubtitle("[Chưa nhập Gemini API Key trong app Naruto Dịch]")
                    isBusy.set(false)
                    setBusyUi(false)
                    return
                }
                setBusyUi(true)
                networkExecutor.execute {
                    try {
                        val (code, body) = postGeminiGenerate(apiKey, model, plan.payloadOrVi)
                        val committed = NativeEngine.commitApiResponse(plan.normalizedZh, code, body)
                        showSubtitle(committed.displayText)
                    } catch (e: Exception) {
                        showSubtitle("[Lỗi kết nối Gemini: ${e.javaClass.simpleName}]")
                    } finally {
                        setBusyUi(false)
                        isBusy.set(false)
                    }
                }
            }
        }
    }

    private fun postGeminiGenerate(apiKey: String, model: String, jsonPayload: String): Pair<Int, String> {
        val encodedModel = URLEncoder.encode(model, "UTF-8")
        val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 9000
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        return try {
            conn.outputStream.use { out ->
                out.write(jsonPayload.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            Pair(code, resp)
        } finally {
            conn.disconnect()
        }
    }

    private fun safeUpdateView(view: View?, params: WindowManager.LayoutParams?) {
        if (view == null || params == null) return
        try {
            if (view.isAttachedToWindow) {
                windowManager.updateViewLayout(view, params)
            }
        } catch (_: Throwable) {
        }
    }

    private fun safeRemoveView(view: View?) {
        if (view == null) return
        try {
            if (view.isAttachedToWindow) {
                windowManager.removeView(view)
            }
        } catch (_: Throwable) {
        }
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Khung dịch Naruto Mobile",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)

        val stopIntent = Intent(this, OverlayService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this,
            2,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Naruto Dịch đang chạy")
            .setContentText("Theo dõi hộp thoại game • Chạm để mở cài đặt")
            .setContentIntent(openPending)
            .addAction(Notification.Action.Builder(null as Icon?, "Tắt dịch", stopPending).build())
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun teardownCaptureOnly() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null
    }

    override fun onDestroy() {
        isRunning = false
        captureHandler?.removeCallbacksAndMessages(null)
        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null
        networkExecutor.shutdownNow()

        safeRemoveView(regionView)
        safeRemoveView(subtitleView)
        safeRemoveView(pillView)
        regionView = null
        subtitleView = null
        pillView = null

        teardownCaptureOnly()
        recognizer?.close()
        recognizer = null
        reusableCropBitmap?.recycle()
        reusableCropBitmap = null
        super.onDestroy()
    }
}

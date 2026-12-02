package com.narutotrans.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val REQ_OVERLAY = 2001
        private const val REQ_MEDIA_PROJECTION = 2002
    }

    private lateinit var apiKeyInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var intervalInput: EditText
    private lateinit var actionBtn: Button
    private lateinit var statusLabel: TextView

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(14, 18, 26)
        window.navigationBarColor = Color.rgb(14, 18, 26)

        val prefs = getSharedPreferences(OverlayService.PREFS_NAME, Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(14, 18, 26))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(28f), dp(20f), dp(28f))
        }

        val title = TextView(this).apply {
            text = "NARUTO MOBILE DỊCH"
            setTextColor(Color.rgb(255, 167, 38))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
        }

        val subtitle = TextView(this).apply {
            text = "Nhân C++ NDK • ML Kit OCR Trung • Gemini Ngữ Cảnh Naruto"
            setTextColor(Color.rgb(158, 170, 188))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(4f), 0, dp(20f))
        }

        statusLabel = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            background = roundedBox(Color.rgb(22, 29, 42), Color.rgb(45, 58, 80), 10f)
        }

        fun makeFieldLabel(textStr: String): TextView = TextView(this).apply {
            text = textStr
            setTextColor(Color.rgb(220, 226, 236))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(16f), 0, dp(6f))
        }

        fun makeInput(hintStr: String, initial: String, secret: Boolean = false, numeric: Boolean = false): EditText {
            return EditText(this).apply {
                hint = hintStr
                setText(initial)
                setTextColor(Color.WHITE)
                setHintTextColor(Color.rgb(110, 122, 140))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
                background = roundedBox(Color.rgb(24, 31, 44), Color.rgb(62, 76, 102), 8f)
                inputType = when {
                    secret -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    numeric -> InputType.TYPE_CLASS_NUMBER
                    else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                }
                setSingleLine(true)
            }
        }

        apiKeyInput = makeInput(
            "Dán mã AIza... từ Google AI Studio",
            prefs.getString(OverlayService.KEY_API_KEY, "").orEmpty(),
            secret = true
        )

        val getKeyLink = TextView(this).apply {
            text = "Lấy Gemini API Key miễn phí tại aistudio.google.com/apikey"
            setTextColor(Color.rgb(100, 181, 246))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(0, dp(6f), 0, 0)
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
            }
        }

        modelInput = makeInput(
            OverlayService.DEFAULT_MODEL,
            prefs.getString(OverlayService.KEY_MODEL, OverlayService.DEFAULT_MODEL).orEmpty()
        )

        intervalInput = makeInput(
            "400",
            prefs.getLong(OverlayService.KEY_INTERVAL_MS, OverlayService.DEFAULT_INTERVAL_MS).toString(),
            numeric = true
        )

        actionBtn = Button(this).apply {
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(14, 18, 26))
            setPadding(dp(16f), dp(13f), dp(16f), dp(13f))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(24f) }
            layoutParams = lp
            setOnClickListener { onPrimaryActionClicked() }
        }

        val guideCard = TextView(this).apply {
            text = "Cách dùng trong Naruto Mobile:\n" +
                    "1. Bấm 'Bật Khung Dịch' và cấp quyền hiển thị trên ứng dụng khác + ghi màn hình.\n" +
                    "2. Mở game Naruto Mobile (xoay ngang tự khớp khung thoại dưới màn hình).\n" +
                    "3. Bấm 'Khung' trên thanh nổi để kéo/chỉnh cỡ vùng chữ Trung, xong bấm 'Khóa'.\n" +
                    "4. Khi khóa, chạm xuyên 100% qua khung để bấm qua thoại và tung chiêu bình thường."
            setTextColor(Color.rgb(176, 190, 208))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setLineSpacing(0f, 1.25f)
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            background = roundedBox(Color.rgb(20, 26, 38), Color.rgb(42, 52, 70), 10f)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(22f) }
            layoutParams = lp
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusLabel)
        root.addView(makeFieldLabel("Gemini API Key"))
        root.addView(apiKeyInput)
        root.addView(getKeyLink)
        root.addView(makeFieldLabel("Model Gemini (mặc định: gemini-2.5-flash)"))
        root.addView(modelInput)
        root.addView(makeFieldLabel("Chu kỳ quét chữ thay đổi (ms, khuyên dùng 350 - 500)"))
        root.addView(intervalInput)
        root.addView(actionBtn)
        root.addView(guideCard)

        scroll.addView(root)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refreshUiState()
    }

    private fun refreshUiState() {
        if (OverlayService.isRunning) {
            statusLabel.text = "● Đang chạy khung dịch nổi"
            statusLabel.setTextColor(Color.rgb(0, 230, 118))
            actionBtn.text = "Tắt Khung Dịch"
            actionBtn.background = roundedBox(Color.rgb(239, 83, 80), Color.rgb(239, 83, 80), 10f)
        } else {
            statusLabel.text = "○ Đang tắt • Sẵn sàng khởi động"
            statusLabel.setTextColor(Color.rgb(255, 183, 77))
            actionBtn.text = "Bật Khung Dịch"
            actionBtn.background = roundedBox(Color.rgb(255, 167, 38), Color.rgb(255, 167, 38), 10f)
        }
    }

    private fun saveSettings(): Boolean {
        val key = apiKeyInput.text.toString().trim()
        if (key.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập Gemini API Key trước!", Toast.LENGTH_SHORT).show()
            return false
        }
        val model = modelInput.text.toString().trim().ifEmpty { OverlayService.DEFAULT_MODEL }
        val interval = (intervalInput.text.toString().trim().toLongOrNull() ?: OverlayService.DEFAULT_INTERVAL_MS)
            .coerceIn(250L, 2000L)

        getSharedPreferences(OverlayService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(OverlayService.KEY_API_KEY, key)
            .putString(OverlayService.KEY_MODEL, model)
            .putLong(OverlayService.KEY_INTERVAL_MS, interval)
            .apply()
        return true
    }

    private fun onPrimaryActionClicked() {
        if (OverlayService.isRunning) {
            val stopIntent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_STOP
            }
            startService(stopIntent)
            actionBtn.postDelayed({ refreshUiState() }, 250L)
            return
        }

        if (!saveSettings()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 100)
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Hãy bật quyền 'Hiển thị trên ứng dụng khác'", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, REQ_OVERLAY)
            return
        }

        requestScreenCapture()
    }

    private fun requestScreenCapture() {
        val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpManager.createScreenCaptureIntent(), REQ_MEDIA_PROJECTION)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_OVERLAY) {
            if (Settings.canDrawOverlays(this)) {
                requestScreenCapture()
            } else {
                Toast.makeText(this, "Chưa cấp quyền vẽ đè màn hình", Toast.LENGTH_SHORT).show()
            }
            return
        }

        if (requestCode == REQ_MEDIA_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                val svc = Intent(this, OverlayService::class.java).apply {
                    putExtra(OverlayService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(OverlayService.EXTRA_RESULT_DATA, data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svc)
                } else {
                    startService(svc)
                }
                moveTaskToBack(true)
            } else {
                Toast.makeText(this, "Đã hủy cấp quyền chụp màn hình", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun roundedBox(fillColor: Int, strokeColor: Int, radiusDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fillColor)
            setStroke(dp(1f), strokeColor)
        }
    }
}

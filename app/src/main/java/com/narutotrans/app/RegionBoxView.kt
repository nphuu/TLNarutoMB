package com.narutotrans.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

class RegionBoxView(
    context: Context,
    private val onGeometryChanged: (x: Int, y: Int, w: Int, h: Int) -> Unit
) : View(context) {

    private val density = context.resources.displayMetrics.density
    private val cornerLen = 18f * density
    private val handleTouchRadius = 40f * density
    private val minWidthPx = (110f * density).toInt()
    private val minHeightPx = (44f * density).toInt()

    var isEditing: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var isBusyTranslating: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var boxX: Int = 0
    var boxY: Int = 0
    var boxW: Int = (260 * density).toInt()
    var boxH: Int = (90 * density).toInt()
    var screenW: Int = 1920
    var screenH: Int = 1080

    private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        strokeCap = Paint.Cap.ROUND
    }

    private val editFillPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.argb(45, 255, 152, 0)
    }

    private val editBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = Color.argb(210, 255, 179, 0)
    }

    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(255, 152, 0)
    }

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 12.5f * density
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 0f, 1f, Color.BLACK)
    }

    private var dragMode = 0 // 0=none, 1=move, 2=resize
    private var startRawX = 0f
    private var startRawY = 0f
    private var origX = 0
    private var origY = 0
    private var origW = 0
    private var origH = 0

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = 1.5f * density

        if (isEditing) {
            canvas.drawRect(pad, pad, w - pad, h - pad, editFillPaint)
            canvas.drawRect(pad, pad, w - pad, h - pad, editBorderPaint)
            val r = 8f * density
            canvas.drawCircle(w - r - pad, h - r - pad, r, handlePaint)
            val hint = "Kéo giữa: Di chuyển • Kéo góc phải dưới: Đổi cỡ"
            canvas.drawText(hint, w / 2f, h / 2f + 4f * density, hintPaint)
            return
        }

        // Locked mode: transparent interior + 4 thin corner brackets only (zero OCR interference)
        bracketPaint.color = if (isBusyTranslating) {
            Color.argb(220, 0, 230, 118)
        } else {
            Color.argb(175, 255, 152, 0)
        }

        val cl = min(cornerLen, min(w, h) * 0.35f)
        // Top-left
        canvas.drawLine(pad, pad, pad + cl, pad, bracketPaint)
        canvas.drawLine(pad, pad, pad, pad + cl, bracketPaint)
        // Top-right
        canvas.drawLine(w - pad - cl, pad, w - pad, pad, bracketPaint)
        canvas.drawLine(w - pad, pad, w - pad, pad + cl, bracketPaint)
        // Bottom-left
        canvas.drawLine(pad, h - pad - cl, pad, h - pad, bracketPaint)
        canvas.drawLine(pad, h - pad, pad + cl, h - pad, bracketPaint)
        // Bottom-right
        canvas.drawLine(w - pad - cl, h - pad, w - pad, h - pad, bracketPaint)
        canvas.drawLine(w - pad, h - pad - cl, w - pad, h - pad, bracketPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEditing) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startRawX = event.rawX
                startRawY = event.rawY
                origX = boxX
                origY = boxY
                origW = boxW
                origH = boxH
                val nearBottomRight = (width - event.x) <= handleTouchRadius && (height - event.y) <= handleTouchRadius
                dragMode = if (nearBottomRight) 2 else 1
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - startRawX).toInt()
                val dy = (event.rawY - startRawY).toInt()
                if (dragMode == 1) {
                    boxX = (origX + dx).coerceIn(0, max(0, screenW - boxW))
                    boxY = (origY + dy).coerceIn(0, max(0, screenH - boxH))
                } else if (dragMode == 2) {
                    boxW = (origW + dx).coerceIn(minWidthPx, max(minWidthPx, screenW - boxX))
                    boxH = (origH + dy).coerceIn(minHeightPx, max(minHeightPx, screenH - boxY))
                }
                onGeometryChanged(boxX, boxY, boxW, boxH)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragMode = 0
                return true
            }
        }
        return false
    }
}

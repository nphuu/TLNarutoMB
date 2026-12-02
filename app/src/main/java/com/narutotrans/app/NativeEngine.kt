package com.narutotrans.app

import android.graphics.Bitmap
import java.nio.ByteBuffer

object NativeEngine {
    init {
        System.loadLibrary("naruto_native")
    }

    const val ACTION_SKIP = 0
    const val ACTION_HIT_LOCAL = 1
    const val ACTION_CALL_API = 2

    data class PrepareResult(
        val action: Int,
        val normalizedZh: String,
        val payloadOrVi: String
    )

    data class CommitResult(
        val ok: Boolean,
        val displayText: String
    )

    fun shouldTrigger(
        planeBuffer: ByteBuffer,
        bufW: Int,
        bufH: Int,
        rowStride: Int,
        pixelStride: Int,
        cropX: Int,
        cropY: Int,
        cropW: Int,
        cropH: Int
    ): Boolean = nativeShouldTrigger(planeBuffer, bufW, bufH, rowStride, pixelStride, cropX, cropY, cropW, cropH)

    fun cropIntoBitmap(
        planeBuffer: ByteBuffer,
        bufW: Int,
        bufH: Int,
        rowStride: Int,
        pixelStride: Int,
        cropX: Int,
        cropY: Int,
        outBitmap: Bitmap
    ): Boolean = nativeCropIntoBitmap(planeBuffer, bufW, bufH, rowStride, pixelStride, cropX, cropY, outBitmap)

    fun forceTrigger() = nativeForceTrigger()

    fun reset() = nativeReset()

    fun prepareTranslation(rawOcr: String, model: String, force: Boolean): PrepareResult {
        val raw = nativePrepareTranslation(
            rawOcr.toByteArray(Charsets.UTF_8),
            model.toByteArray(Charsets.UTF_8),
            force
        )
        val action = if (raw.isNotEmpty() && raw[0].isNotEmpty()) raw[0][0].toInt() else ACTION_SKIP
        val zh = if (raw.size > 1) String(raw[1], Charsets.UTF_8) else ""
        val third = if (raw.size > 2) String(raw[2], Charsets.UTF_8) else ""
        return PrepareResult(action, zh, third)
    }

    fun commitApiResponse(normalizedZh: String, httpCode: Int, responseBody: String): CommitResult {
        val packed = nativeCommitApiResponse(
            normalizedZh.toByteArray(Charsets.UTF_8),
            httpCode,
            responseBody.toByteArray(Charsets.UTF_8)
        )
        if (packed.isEmpty()) return CommitResult(false, "[Lỗi nội bộ]")
        val ok = packed[0].toInt() == 1
        val text = String(packed, 1, packed.size - 1, Charsets.UTF_8)
        return CommitResult(ok, text)
    }

    @JvmStatic
    private external fun nativeShouldTrigger(
        planeBuffer: ByteBuffer,
        bufW: Int,
        bufH: Int,
        rowStride: Int,
        pixelStride: Int,
        cropX: Int,
        cropY: Int,
        cropW: Int,
        cropH: Int
    ): Boolean

    @JvmStatic
    private external fun nativeCropIntoBitmap(
        planeBuffer: ByteBuffer,
        bufW: Int,
        bufH: Int,
        rowStride: Int,
        pixelStride: Int,
        cropX: Int,
        cropY: Int,
        outBitmap: Bitmap
    ): Boolean

    @JvmStatic
    private external fun nativeForceTrigger()

    @JvmStatic
    private external fun nativeReset()

    @JvmStatic
    private external fun nativePrepareTranslation(
        ocrUtf8: ByteArray,
        modelUtf8: ByteArray,
        force: Boolean
    ): Array<ByteArray>

    @JvmStatic
    private external fun nativeCommitApiResponse(
        normalizedZhUtf8: ByteArray,
        httpCode: Int,
        responseUtf8: ByteArray
    ): ByteArray
}

package com.example.parcelfinder

import android.graphics.Bitmap

/** OCR 识别出的单个文本项，box 为四点坐标 [x1,y1,x2,y2,x3,y3,x4,y4]。 */
data class OcrItem(
    val box: FloatArray,
    val text: String,
    val confidence: Float,
)

/** 一次 OCR 的结果。 */
data class OcrResult(
    val items: List<OcrItem>,
    val totalTimeMs: Long = 0,
    val engineName: String = "",
)

/**
 * OCR 引擎抽象。端侧 PaddleOCR 与云端兜底都实现此接口，
 * ViewModel 只依赖接口，方便切换/降级。
 */
interface OcrEngine {
    suspend fun initialize()
    suspend fun recognize(bitmap: Bitmap): OcrResult
    fun release()
    val name: String
}

/** 最终定位结果（UI 直接消费）。 */
data class LocateResult(
    val found: Boolean,
    val location: String,
    val matchedText: String?,
    val confidence: Float,
    val bbox: IntArray?,          // [x1,y1,x2,y2]
    val annotatedBitmap: Bitmap?, // 画框后的图
    val allTexts: List<String>,
    val elapsedMs: Long,
    val engineName: String,
    /** 包裹在图片中的相对位置描述，如"右下方"、"正中央"（仅在 found 时有值）。 */
    val positionText: String = "",
    val message: String = "",
)

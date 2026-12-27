package com.example.parcelfinder

import android.content.Context
import android.graphics.Bitmap
import com.paddle.ocr.PaddleOCR
import com.paddle.ocr.PaddleOCRConfig
import com.paddle.ocr.OpenCVUtils

/**
 * 端侧 OCR 引擎（PP-OCRv6，基于官方 ppocr-sdk，纯离线）。
 *
 * ⚠️ 集成说明：本文件依赖 PaddleOCR 官方 Android SDK。
 *   1) 按 README 将官方 deploy/ppocr-android/ppocr-sdk 拷入项目根目录，
 *      并在 settings.gradle.kts / app/build.gradle.kts 启用 :ppocr-sdk 依赖；
 *   2) 将 PP-OCRv6 tiny 模型放入 ppocr-sdk/src/main/assets/models/{det,rec}/；
 *   3) 若尚未集成，可临时用 CloudOcrEngine 或注释本文件，UI 与业务代码不受影响。
 *
 * API 严格对照官方文档：PaddleOCR.create / recognize / release 均为 suspend，
 * 调用前需先 OpenCVUtils.init(context)。
 */
class PaddleOcrEngine(private val context: Context) : OcrEngine {

    private var ocr: PaddleOCR? = null

    override val name: String = "端侧 PP-OCRv6"

    override suspend fun initialize() {
        OpenCVUtils.init(context)
        ocr = PaddleOCR.create(
            context = context,
            config = PaddleOCRConfig(
                detThresh = 0.3f,
                detBoxThresh = 0.6f,
                recScoreThresh = 0.0f,
                recBatchSize = 1,
            ),
            engineConfig = com.paddle.ocr.EngineConfig(numThreads = 4),
            detModelAssetPath = "models/det/inference.onnx",
            recModelAssetPath = "models/rec/inference.onnx",
            recConfigAssetPath = "models/rec/inference.yml",
        )
    }

    override suspend fun recognize(bitmap: Bitmap): OcrResult {
        val engine = ocr ?: throw IllegalStateException("OCR 引擎未初始化")
        val result = engine.recognize(bitmap)   // suspend
        val items = result.results.map { r ->
            OcrItem(
                box = floatArrayOf(
                    r.box.points[0].x, r.box.points[0].y,
                    r.box.points[1].x, r.box.points[1].y,
                    r.box.points[2].x, r.box.points[2].y,
                    r.box.points[3].x, r.box.points[3].y,
                ),
                text = r.text,
                confidence = r.confidence,
            )
        }
        return OcrResult(items, result.totalTimeMs, name)
    }

    override fun release() {
        ocr?.release()
        ocr = null
    }

    companion object {
        /** 供 MainViewModel 通过反射调用，避免默认构建对 SDK 的编译期依赖。 */
        @JvmStatic
        fun create(context: Context): OcrEngine = PaddleOcrEngine(context)
    }
}

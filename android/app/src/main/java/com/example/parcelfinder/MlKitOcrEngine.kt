package com.example.parcelfinder

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * ML Kit 端侧 OCR 引擎（首选）。
 *
 * 特点：
 *  - bundled 中文模型随 APK 分发（text-recognition-chinese:16.0.1），无需首次联网下载；
 *  - 支持中文 + 拉丁字母 + 数字混合，行级 boundingBox 可直接用于画框；
 *  - 在 Find X8 Ultra 这类旗舰上通常 100~300ms 完成整图识别。
 *
 * 若 ML Kit 在个别设备上不可用或置信度过低，ViewModel 会按引擎链继续降级到 PaddleOCR / 云端。
 */
class MlKitOcrEngine : OcrEngine {

    private val recognizer: TextRecognizer =
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    override val name: String = "ML Kit 端侧"

    override suspend fun initialize() {
        // bundled 模型已随包，无需额外初始化。
    }

    override suspend fun recognize(bitmap: Bitmap): OcrResult {
        val t0 = System.currentTimeMillis()
        val image = InputImage.fromBitmap(bitmap, 0)
        val text = recognizer.process(image).await()   // suspend via play-services-ktx

        val items = ArrayList<OcrItem>()
        for (block in text.textBlocks) {
            for (line in block.lines) {
                val r = line.boundingBox ?: continue
                items.add(
                    OcrItem(
                        // 转成与 PaddleOCR 一致的 8 点（四点 xy）格式
                        box = floatArrayOf(
                            r.left.toFloat(), r.top.toFloat(),
                            r.right.toFloat(), r.top.toFloat(),
                            r.right.toFloat(), r.bottom.toFloat(),
                            r.left.toFloat(), r.bottom.toFloat(),
                        ),
                        text = line.text,
                        confidence = line.confidence ?: 0.85f,
                    )
                )
            }
        }
        return OcrResult(items, System.currentTimeMillis() - t0, name)
    }

    override fun release() {
        recognizer.close()
    }
}

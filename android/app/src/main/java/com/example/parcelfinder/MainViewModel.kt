package com.example.parcelfinder

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** UI 状态。 */
sealed interface UiState {
    data object Idle : UiState
    data object Initializing : UiState
    data object Analyzing : UiState
    data class Success(val result: LocateResult) : UiState
    data class Error(val message: String) : UiState
}

/**
 * 识别策略：端侧多引擎链 + 云端可选兜底。
 *
 *   1) ML Kit（端侧，首选，最快）
 *   2) PaddleOCR（端侧离线，集成 SDK 后启用；ML Kit 不可信时升级）
 *   3) 云端 RapidOCR（可选，仅配置了服务器地址时启用）
 *
 * 任一引擎给出"高置信度"结果即直接返回；都不够可信时返回端侧最佳候选并提示重拍。
 */
class MainViewModel(private val appContext: Context) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _engineLabel = MutableStateFlow("正在初始化识别引擎…")
    val engineLabel: StateFlow<String> = _engineLabel.asStateFlow()

    private val localEngines = mutableListOf<OcrEngine>()
    private val cloudLocator = CloudLocator()
    private var paddleAvailable = false

    /** 当前识别任务；输入变化或换图自动重新识别时取消上一次，避免旧结果覆盖新结果。 */
    private var locateJob: Job? = null

    init {
        viewModelScope.launch {
            _uiState.value = UiState.Initializing

            // 1) ML Kit（bundled，首选）
            try {
                val mlkit = MlKitOcrEngine()
                mlkit.initialize()
                localEngines.add(mlkit)
            } catch (t: Throwable) {
                Log.w(TAG, "ML Kit 初始化失败", t)
            }

            // 2) PaddleOCR（可选第二端侧引擎；集成官方 ppocr-sdk 并用
            //    -PincludePaddle=true 构建后，通过反射实例化，避免默认构建因缺 SDK 而编译失败）
            if (PADDLE_SDK_INTEGRATED) {
                try {
                    val cls = Class.forName("com.example.parcelfinder.PaddleOcrEngine")
                    val factory = cls.getDeclaredMethod("create", Context::class.java)
                    val paddle = factory.invoke(null, appContext) as OcrEngine
                    paddle.initialize()
                    localEngines.add(paddle)
                    paddleAvailable = true
                } catch (t: Throwable) {
                    Log.w(TAG, "PaddleOCR 初始化失败，跳过", t)
                }
            }

            updateEngineLabel()
            _uiState.value = UiState.Idle
        }
    }

    private fun updateEngineLabel() {
        val names = mutableListOf<String>()
        localEngines.forEach { names.add(it.name) }
        names.add("云端兜底(可选)")
        _engineLabel.value = "引擎链：" + names.joinToString(" → ")
    }

    fun setServerUrl(url: String) {
        cloudLocator.setServerUrl(url)
    }

    /** 主入口：输入取件码 + 照片 -> 定位结果。 */
    fun locate(codeText: String, bitmap: Bitmap) {
        if (codeText.isBlank()) {
            _uiState.value = UiState.Error("请先输入取件码")
            return
        }
        // 取消正在进行的上一次识别（自动触发场景下用户改码/换图会连续触发）
        locateJob?.cancel()
        locateJob = viewModelScope.launch {
            _uiState.value = UiState.Analyzing
            val t0 = System.currentTimeMillis()
            val code = parsePickupCode(codeText)
            val targetSerial = code.serial.orEmpty()

            var bestCandidate: LocateResult? = null
            var bestScore = -1f
            var lastError: Throwable? = null

            // 端侧引擎按优先级逐个尝试；结果足够可信就直接返回
            for (engine in localEngines) {
                try {
                    val ocr = engine.recognize(bitmap)
                    val result = buildResult(engine.name, code, targetSerial, ocr.items, bitmap, System.currentTimeMillis() - t0)
                    // 必须用 bestCandidate == null 判断：完全没匹配时 confidence 也是 0，
                    // 若用 result.confidence > 0 比较会漏记候选，把"没找到文字"误报成"识别失败"
                    if (bestCandidate == null || result.confidence > bestScore) {
                        bestScore = result.confidence
                        bestCandidate = result
                    }
                    Log.i(TAG, "${engine.name}: confidence=${result.confidence}, found=${result.found}")
                    if (result.found && result.confidence >= TRUST_THRESHOLD) {
                        _uiState.value = UiState.Success(result)
                        return@launch
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    lastError = t
                    Log.w(TAG, "${engine.name} 识别失败，尝试下一个引擎", t)
                }
            }

            // 端侧都不够可信 → 云端兜底（若配置了服务器）
            if (cloudLocator.isConfigured()) {
                try {
                    val r = cloudLocator.locate(code.raw, bitmap)
                    _uiState.value = UiState.Success(r)
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w(TAG, "云端兜底失败", t)
                }
            }

            // 无更优结果：返回端侧最佳候选（可能是未找到）
            val candidate = bestCandidate
            _uiState.value = when {
                candidate != null -> UiState.Success(candidate)
                localEngines.isEmpty() -> UiState.Error("端侧识别引擎初始化失败，请重启应用")
                else -> UiState.Error("识别出错：${lastError?.message ?: "未知错误"}")
            }
        }
    }

    private fun buildResult(
        engineName: String,
        code: PickupCode,
        targetSerial: String,
        items: List<OcrItem>,
        bitmap: Bitmap,
        elapsedMs: Long,
    ): LocateResult {
        var bestSheet: OcrItem? = null
        var bestScore = 0f
        for (item in items) {
            val m = matchScore(targetSerial, item.text)
            val weighted = m.score * (0.9f + 0.1f * item.confidence.coerceIn(0f, 1f))
            if (weighted > bestScore) {
                bestScore = weighted
                bestSheet = item
            }
        }
        val found = bestSheet != null && bestScore >= MATCH_THRESHOLD

        if (!found) {
            val msg = if (items.isEmpty()) {
                "照片里没有识别到任何文字，请把取件码标签放进取景框、正对拍清楚后重拍"
            } else {
                "照片里没找到 $targetSerial，换个角度正对标签重拍试试"
            }
            return LocateResult(
                found = false,
                location = code.describe(),
                matchedText = null,
                confidence = bestScore,
                bbox = null,
                annotatedBitmap = null,
                allTexts = items.map { it.text },
                elapsedMs = elapsedMs,
                engineName = engineName,
                message = msg,
            )
        }

        val b = bestSheet!!
        val xs = listOf(b.box[0], b.box[2], b.box[4], b.box[6])
        val ys = listOf(b.box[1], b.box[3], b.box[5], b.box[7])
        val box = intArrayOf(
            xs.min().toInt(), ys.min().toInt(), xs.max().toInt(), ys.max().toInt(),
        )
        return LocateResult(
            found = true,
            location = code.describe(),
            matchedText = b.text,
            confidence = bestScore,
            bbox = box,
            annotatedBitmap = drawTargetBox(bitmap, box, targetSerial),
            allTexts = items.map { it.text },
            elapsedMs = elapsedMs,
            engineName = engineName,
            positionText = describePositionInImage(box, bitmap.width, bitmap.height),
        )
    }

    fun reset() { _uiState.value = UiState.Idle }

    override fun onCleared() {
        super.onCleared()
        localEngines.forEach { runCatching { it.release() } }
    }

    companion object {
        private const val TAG = "ParcelFinder"

        /** 集成 PaddleOCR 官方 SDK 后置为 true，启用第二端侧引擎。 */
        private const val PADDLE_SDK_INTEGRATED = false

        /** 匹配分数达到该值才算"找到"。 */
        private const val MATCH_THRESHOLD = 0.55f

        /** 端侧结果达到该置信度即直接返回，不再升级到后续引擎。 */
        private const val TRUST_THRESHOLD = 0.72f

        fun factory(context: Context) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(context.applicationContext) as T
            }
        }
    }
}

package com.example.parcelfinder

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * 云端兜底定位器：把整张照片 + 取件码发给自建 FastAPI（server/），
 * 后端用 RapidOCR 识别并返回"已画好框"的结果图。
 *
 * 仅在端侧引擎都不可信时才调用，避免网络往返拖慢常见路径。
 */
class CloudLocator(serverBaseUrl: String = "") {

    private var baseUrl: String = serverBaseUrl.trim().trimEnd('/')
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun setServerUrl(url: String) { baseUrl = url.trim().trimEnd('/') }

    fun isConfigured(): Boolean = baseUrl.isNotEmpty()

    suspend fun locate(code: String, bitmap: Bitmap): LocateResult = withContext(Dispatchers.IO) {
        if (baseUrl.isEmpty()) throw IllegalStateException("未配置云端服务器地址")
        val t0 = System.currentTimeMillis()
        val bytes = ByteArrayOutputStream().use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)
            it.toByteArray()
        }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("code", code)
            .addFormDataPart("mode", "fast")
            .addFormDataPart("draw", "1")
            .addFormDataPart("image", "photo.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
            .build()
        val request = Request.Builder().url("$baseUrl/api/v1/locate").post(body).build()
        val resp = client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw RuntimeException("云端返回 ${r.code}")
            r.body?.string() ?: throw RuntimeException("云端空响应")
        }
        val json = JSONObject(resp)
        val found = json.optBoolean("found", false)

        val annotated = json.optString("annotated_image", "").takeIf { it.isNotEmpty() }?.let { b64 ->
            val raw = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(raw, 0, raw.size)
        }
        val bboxArr = json.optJSONArray("bbox")
        val bbox = if (bboxArr != null) IntArray(bboxArr.length()) { bboxArr.getInt(it) } else null
        val allTexts = mutableListOf<String>()
        json.optJSONArray("all_texts")?.let { arr ->
            for (i in 0 until arr.length()) allTexts.add(arr.getString(i))
        }

        LocateResult(
            found = found,
            location = json.optString("location", code),
            matchedText = json.optString("matched_text", "").takeIf { it.isNotEmpty() },
            confidence = json.optDouble("confidence", 0.0).toFloat(),
            bbox = bbox,
            annotatedBitmap = annotated,
            allTexts = allTexts,
            elapsedMs = System.currentTimeMillis() - t0,
            engineName = "云端 RapidOCR",
            message = if (found) "" else "照片里没找到，换个角度重拍试试",
        )
    }
}

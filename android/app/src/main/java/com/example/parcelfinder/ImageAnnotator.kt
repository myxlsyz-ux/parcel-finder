package com.example.parcelfinder

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/**
 * 在图上把目标包裹框出来，返回新 Bitmap。
 *
 * 框的尺寸按图片短边自适应：手机照片通常 3000~4000px，
 * 固定线宽在缩略图里几乎看不见，所以线宽/字号都随分辨率缩放。
 */
fun drawTargetBox(
    source: Bitmap,
    box: IntArray,
    label: String,
): Bitmap {
    val out = source.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(out)

    // OCR 框紧贴文字边缘，适当外扩让框把整个取件码标签包住、更醒目
    val rawW = (box[2] - box[0]).coerceAtLeast(1)
    val rawH = (box[3] - box[1]).coerceAtLeast(1)
    val padX = (rawW * 0.12f).toInt()
    val padY = (rawH * 0.22f).toInt()
    val x1 = (box[0] - padX).coerceAtLeast(0).toFloat()
    val y1 = (box[1] - padY).coerceAtLeast(0).toFloat()
    val x2 = (box[2] + padX).coerceAtMost(out.width).toFloat()
    val y2 = (box[3] + padY).coerceAtMost(out.height).toFloat()

    val shortSide = minOf(out.width, out.height).toFloat()
    val strokeW = (shortSide / 160f).coerceIn(10f, 44f)
    val textSize = (shortSide / 34f).coerceIn(34f, 120f)

    val rect = RectF(x1, y1, x2, y2)

    // 半透明红色高亮填充
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(56, 255, 59, 48)
        style = Paint.Style.FILL
    }
    canvas.drawRect(rect, fill)

    // 深色外描边：保证在浅色/花色背景上都有足够对比度
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(130, 0, 0, 0)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 1.7f
    }
    canvas.drawRect(rect, shadow)

    // 红色主描边
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 45, 45)
        style = Paint.Style.STROKE
        strokeWidth = strokeW
    }
    canvas.drawRect(rect, stroke)

    // 顶部标签："取件码 1254"
    val text = "取件码 $label"
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        this.textSize = textSize
        typeface = Typeface.DEFAULT_BOLD
    }
    val padH = textSize * 0.5f
    val padV = textSize * 0.26f
    val tw = textPaint.measureText(text)
    val labelW = tw + padH * 2
    val labelH = textSize + padV * 2
    val margin = strokeW * 0.6f

    val labelLeft = x1.coerceAtMost((out.width - labelW).coerceAtLeast(0f)).coerceAtLeast(0f)
    val labelTop = if (y1 - labelH - margin >= 0f) {
        y1 - labelH - margin
    } else {
        (y2 + margin).coerceAtMost((out.height - labelH).coerceAtLeast(0f))
    }
    val radius = textSize * 0.35f

    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(211, 47, 47) }
    canvas.drawRoundRect(
        RectF(labelLeft, labelTop, labelLeft + labelW, labelTop + labelH),
        radius, radius, bg,
    )
    canvas.drawText(text, labelLeft + padH, labelTop + labelH / 2f + textSize * 0.36f, textPaint)

    return out
}

/**
 * 描述目标框在图片中的相对位置（按九宫格划分），返回如"右下方"、"正中央"的中文描述。
 *
 * @param bbox [x1, y1, x2, y2] 目标框（像素坐标）
 * @param imageWidth 图片宽
 * @param imageHeight 图片高
 */
fun describePositionInImage(bbox: IntArray, imageWidth: Int, imageHeight: Int): String {
    val w = imageWidth.coerceAtLeast(1).toFloat()
    val h = imageHeight.coerceAtLeast(1).toFloat()
    val cx = ((bbox[0] + bbox[2]) / 2f) / w
    val cy = ((bbox[1] + bbox[3]) / 2f) / h

    val oneThird = 1f / 3f
    val twoThirds = 2f / 3f
    val col = when {
        cx < oneThird -> 0
        cx > twoThirds -> 2
        else -> 1
    }
    val row = when {
        cy < oneThird -> 0
        cy > twoThirds -> 2
        else -> 1
    }
    return when (row) {
        0 -> when (col) { 0 -> "左上方"; 1 -> "上方"; else -> "右上方" }
        2 -> when (col) { 0 -> "左下方"; 1 -> "下方"; else -> "右下方" }
        else -> when (col) { 0 -> "左侧"; 2 -> "右侧"; else -> "正中央" }
    }
}

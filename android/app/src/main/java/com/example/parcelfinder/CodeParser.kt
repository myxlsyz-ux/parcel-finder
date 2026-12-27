package com.example.parcelfinder

/**
 * 取件码解析与容错匹配（端侧）。
 * 编码型取件码：货架号-层号-序号，如 8-2-5726。
 * 与服务端 code_parser.py 逻辑保持一致。
 */

data class PickupCode(
    val raw: String,
    val shelf: String? = null,
    val layer: String? = null,
    val serial: String? = null,
    val parts: List<String> = emptyList(),
) {
    val isStructured: Boolean get() = shelf != null && layer != null && serial != null

    fun describe(): String = if (isStructured) {
        "${shelf} 号货架 · ${layer} 层 · 序号 $serial"
    } else raw
}

fun parsePickupCode(raw: String): PickupCode {
    val normalized = raw.trim()
        .replace(Regex("[\\s/\\\\.·—_]"), "-")
        .replace(Regex("-+"), "-")
        .trim('-')
    val parts = normalized.split("-").filter { it.isNotEmpty() }

    val shelf: String?
    val layer: String?
    val serial: String?
    when {
        parts.size >= 3 -> { shelf = parts[0]; layer = parts[1]; serial = parts[2] }
        parts.size == 2 -> { shelf = parts[0]; layer = parts[1]; serial = null }
        parts.size == 1 && parts[0].matches(Regex("\\d{5,8}")) -> {
            shelf = parts[0][0].toString(); layer = parts[0][1].toString(); serial = parts[0].substring(2)
        }
        parts.size == 1 -> { shelf = null; layer = null; serial = parts[0] }
        else -> { shelf = null; layer = null; serial = null }
    }
    return PickupCode(raw.trim(), shelf, layer, serial, parts)
}

/**
 * 取件码单输入框的格式化规则（结构：货架 - 层 - 序号，货架 2 位 / 层 1 位 / 序号 4 位）。
 *
 *  - 只保留数字和 "-"，某段输满后多余数字丢弃（不自动跨段），最多两处横杠；
 *  - 开头 / 连续 / 空段后的多余 "-" 会被忽略；
 *  - 第一段（货架）只输入了 1 位就出现第一个 "-" 时，自动补前导 0：`1-` → `01-`；
 *  - 幂等：对已规范的字符串再次调用结果不变。
 */
fun formatPickupCodeInput(raw: String): String {
    val limits = intArrayOf(2, 1, 4)
    val out = StringBuilder()
    var seg = 0
    var count = 0
    for (ch in raw) {
        if (ch.isDigit()) {
            if (count < limits[seg]) {
                out.append(ch)
                count++
            }
        } else if (ch == '-') {
            if (count == 0 || seg >= 2) continue
            if (seg == 0 && count == 1) out.insert(0, '0')
            out.append('-')
            seg++
            count = 0
        }
    }
    return out.toString()
}

private val digitConfusions = mapOf(
    '0' to "oOQ", '1' to "lI|", '2' to "zZ", '3' to "eE", '4' to "hA",
    '5' to "sS", '6' to "bG", '7' to "tT", '8' to "B", '9' to "gq",
)
private val confusionToDigit = buildMap {
    digitConfusions.forEach { (d, chars) -> chars.forEach { c -> put(c, d) } }
}

private fun normalizeOcr(text: String): String = text.replace(Regex("[^0-9A-Za-z]"), "").uppercase()

private fun digitVariants(text: String): List<String> {
    val set = mutableSetOf(text)
    if (text.length > 6) return set.toList()
    val chars = text.toCharArray()
    for (i in chars.indices) {
        digitConfusions[chars[i]]?.forEach { conf ->
            val v = chars.clone(); v[i] = conf; set.add(String(v))
        }
        confusionToDigit[chars[i]]?.let { d ->
            val v = chars.clone(); v[i] = d; set.add(String(v))
        }
    }
    return set.toList()
}

private fun similarity(a: String, b: String): Float {
    if (a.isEmpty() || b.isEmpty()) return 0f
    // Levenshtein 归一相似度（比 difflib 更轻量）
    val m = a.length; val n = b.length
    val dp = Array(m + 1) { IntArray(n + 1) }
    for (i in 0..m) dp[i][0] = i
    for (j in 0..n) dp[0][j] = j
    for (i in 1..m) for (j in 1..n) {
        dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
    }
    return 1f - dp[m][n].toFloat() / maxOf(m, n)
}

data class MatchResult(val score: Float, val reason: String)

/** 计算目标序号与 OCR 文本的匹配分数（0~1）。 */
fun matchScore(targetSerial: String, ocrText: String): MatchResult {
    val norm = normalizeOcr(ocrText)
    val target = normalizeOcr(targetSerial)
    if (norm.isEmpty() || target.isEmpty()) return MatchResult(0f, "empty")
    if (norm == target) return MatchResult(1f, "exact")

    val variants = digitVariants(target)
    if (norm in variants) return MatchResult(0.90f, "confusion-exact")
    if (target in norm) return MatchResult(0.97f, "contains")
    if (variants.any { it.isNotEmpty() && it in norm }) return MatchResult(0.85f, "confusion-contains")

    val best = variants.maxOf { similarity(norm, it) }
    if (best >= 0.6f) return MatchResult(best * 0.8f, "fuzzy")
    return MatchResult(0f, "no-match")
}

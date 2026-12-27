# -*- coding: utf-8 -*-
"""取件码解析与容错匹配。

编码型取件码格式: 货架号-层号-序号，例如 8-2-5726
  - 货架号 shelf : 第 1 段
  - 层号   layer : 第 2 段
  - 序号   serial: 第 3 段（通常是 4 位数字，是包裹标签上最关键的匹配目标）

设计目标（针对弱 CPU 的 EC2 免费实例）：
  1. 纯 Python 实现，无额外依赖，零推理成本。
  2. 对 OCR 常见误识别做容错（0/O、5/S、1/l 等），提升匹配召回。
  3. 返回置信度分数，供上层决定是否触发"请求重拍"或"人工确认"。
"""

import re
from dataclasses import dataclass, field
from difflib import SequenceMatcher
from typing import List, Optional, Tuple


# OCR 对数字的常见混淆字符映射。key 为数字，value 为可能被误识别成的字符集合。
DIGIT_CONFUSIONS = {
    "0": "oOQ",
    "1": "lI|",
    "2": "zZ",
    "3": "eE",
    "4": "hA",
    "5": "sS",
    "6": "bG",
    "7": "tT",
    "8": "B",
    "9": "gq",
}

# 反向映射：混淆字符 -> 标准数字
CONFUSION_TO_DIGIT = {}
for _digit, _chars in DIGIT_CONFUSIONS.items():
    for _c in _chars:
        CONFUSION_TO_DIGIT[_c] = _digit


@dataclass
class PickupCode:
    """解析后的取件码结构。"""
    raw: str
    shelf: Optional[str] = None
    layer: Optional[str] = None
    serial: Optional[str] = None
    parts: List[str] = field(default_factory=list)

    @property
    def is_structured(self) -> bool:
        return self.shelf is not None and self.layer is not None and self.serial is not None

    def describe(self) -> str:
        if self.is_structured:
            return f"{self.shelf} 号货架 · {self.layer} 层 · 序号 {self.serial}"
        return self.raw


def parse_pickup_code(raw: str) -> PickupCode:
    """解析取件码。支持 '8-2-5726'、'8 2 5726'、'8/2/5726'、'8225726' 等写法。

    优先按分隔符切分；若整串是纯数字且长度 >= 5，按 货架1位 + 层1位 + 序号剩余 切分。
    """
    text = (raw or "").strip()
    # 统一常见分隔符为 '-'
    normalized = re.sub(r"[\s/\\.·—_]", "-", text)
    normalized = re.sub(r"-+", "-", normalized).strip("-")

    parts = [p for p in normalized.split("-") if p]
    result = PickupCode(raw=text, parts=parts)

    if len(parts) >= 3:
        result.shelf, result.layer, result.serial = parts[0], parts[1], parts[2]
    elif len(parts) == 2:
        result.shelf, result.layer = parts[0], parts[1]
    elif len(parts) == 1 and re.fullmatch(r"\d{5,8}", parts[0]):
        # 无分隔符的纯数字串，如 825726 -> 8 号架 2 层 5726
        s = parts[0]
        result.shelf, result.layer, result.serial = s[0], s[1], s[2:]
    elif len(parts) == 1:
        result.serial = parts[0]

    return result


def normalize_ocr_text(text: str) -> str:
    """把 OCR 文本规整化：去掉所有非字母数字字符并转大写。"""
    return re.sub(r"[^0-9A-Za-z]", "", (text or "")).upper()


def _to_digit_variants(text: str) -> List[str]:
    """生成数字串的容错变体：把每个数字替换成其常见误识别字符。

    只对短串（<= 6 位）展开，避免组合爆炸。返回去重后的变体列表。
    """
    variants = {text}
    if len(text) > 6:
        return list(variants)
    chars = list(text)
    # 逐位产生"标准数字 -> 混淆字符"的替换（单字符替换已覆盖绝大多数 OCR 错误）
    for i, ch in enumerate(chars):
        for conf in DIGIT_CONFUSIONS.get(ch, ""):
            v = chars.copy()
            v[i] = conf
            variants.add("".join(v))
        # 也兼容反向：OCR 把混淆字符读成其它字符的情况（较少，取第一个）
        if ch in CONFUSION_TO_DIGIT:
            v = chars.copy()
            v[i] = CONFUSION_TO_DIGIT[ch]
            variants.add("".join(v))
    return list(variants)


def similarity(a: str, b: str) -> float:
    """返回 0~1 的序列相似度。"""
    if not a or not b:
        return 0.0
    return SequenceMatcher(None, a, b).ratio()


def match_score(target_serial: str, ocr_text: str) -> Tuple[float, str]:
    """计算目标序号与一段 OCR 文本的匹配分数。

    返回 (score, reason)，score 越高越可信。
    匹配优先级：
      1. OCR 文本恰好等于目标序号 -> 1.0
      2. OCR 文本包含目标序号作为子串 -> 0.97
      3. OCR 文本等于目标的某个容错变体 -> 0.9
      4. OCR 文本包含容错变体 -> 0.85
      5. 序列相似度（>=0.6 才计入）
    """
    norm = normalize_ocr_text(ocr_text)
    target = normalize_ocr_text(target_serial)
    if not norm or not target:
        return 0.0, "empty"

    if norm == target:
        return 1.0, "exact"

    variants = _to_digit_variants(target)
    if norm in variants:
        return 0.90, "confusion-exact"

    if target in norm:
        # 序号是 OCR 文本的一部分（例如标签上写了 '货架8-2-5726'）
        return 0.97, "contains"

    for v in variants:
        if v and v in norm:
            return 0.85, "confusion-contains"

    # 与任意一个变体做相似度，取最高
    best = max(similarity(norm, v) for v in variants)
    if best >= 0.6:
        return best * 0.8, "fuzzy"

    return 0.0, "no-match"

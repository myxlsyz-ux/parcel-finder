# -*- coding: utf-8 -*-
"""识别核心：RapidOCR 读码 + 目标匹配 + 画框标注。

针对弱 CPU（EC2 免费实例）的优化：
  - OCR 引擎单例复用，避免每次请求重复加载模型（模型加载是最大的一次性开销）。
  - 上传图片在服务端二次缩放，限制长边，减少 OCR 计算量。
  - 只做一次 OCR；匹配在 Python 内完成，零额外推理成本。
"""

import cv2
import numpy as np
from rapidocr_onnxruntime import RapidOCR

from code_parser import PickupCode, match_score

# 服务端图片长边上限。端侧已压缩一次，这里兜底。
MAX_IMAGE_SIDE = 1600
# 低于该匹配分数的结果视为"未找到"，返回给客户端提示重拍。
MATCH_THRESHOLD = 0.55


class Recognizer:
    """线程安全的识别器。RapidOCR 实例在构造时加载一次，全局复用。"""

    def __init__(self):
        # RapidOCR 默认使用 CPU EP；可用 use_det/use_cls/use_rec 控制子模块
        self.engine = RapidOCR()

    @staticmethod
    def _load_image(image_bytes: bytes) -> np.ndarray:
        """从字节流解码图片，并按长边缩放。"""
        arr = np.frombuffer(image_bytes, dtype=np.uint8)
        img = cv2.imdecode(arr, cv2.IMREAD_COLOR)
        if img is None:
            raise ValueError("无法解码图片，请确认上传的是有效 JPEG/PNG")
        h, w = img.shape[:2]
        longest = max(h, w)
        if longest > MAX_IMAGE_SIDE:
            scale = MAX_IMAGE_SIDE / longest
            img = cv2.resize(img, (int(w * scale), int(h * scale)), interpolation=cv2.INTER_AREA)
        return img

    def recognize(self, image_bytes: bytes) -> list:
        """运行 OCR，返回识别结果列表。

        每项: {"box": [[x1,y1],[x2,y2],[x3,y3],[x4,y4]], "text": str, "score": float}
        """
        img = self._load_image(image_bytes)
        result, _ = self.engine(img)
        items = []
        if not result:
            return items
        for box, text, conf in result:
            items.append({
                "box": [[float(p[0]), float(p[1])] for p in box],
                "text": text,
                "score": float(conf),
            })
        return items, img

    def find_target(
        self,
        image_bytes: bytes,
        code: PickupCode,
        threshold: float = MATCH_THRESHOLD,
        draw: bool = True,
    ) -> dict:
        """在主图上找到目标取件码的位置并返回标注结果。

        返回 dict:
          found      : 是否找到
          location   : 人类可读位置描述
          matched_text: 命中的 OCR 文本
          confidence : 匹配置信度 0~1
          bbox       : [x1,y1,x2,y2] 命中框（原图坐标）
          annotated_image: 画框后的 JPEG 字节（draw=True 时）
          all_texts  : 全部 OCR 文本（调试/兜底用）
        """
        items, img = self.recognize(image_bytes)

        target_serial = code.serial or (code.parts[-1] if code.parts else "")
        best = None
        best_score = 0.0
        best_reason = ""

        for it in items:
            s, reason = match_score(target_serial, it["text"])
            # 结合 OCR 自身置信度做轻微加权，抑制低质量识别
            s = s * (0.9 + 0.1 * min(it["score"], 1.0))
            if s > best_score:
                best_score, best, best_reason = s, it, reason

        found = best is not None and best_score >= threshold
        response = {
            "found": found,
            "location": code.describe(),
            "matched_text": best["text"] if best else None,
            "confidence": round(best_score, 3),
            "match_reason": best_reason,
            "bbox": None,
            "annotated_image": None,
            "all_texts": [it["text"] for it in items],
        }

        if not found:
            return response

        # bbox 取四点外接矩形
        xs = [p[0] for p in best["box"]]
        ys = [p[1] for p in best["box"]]
        x1, y1, x2, y2 = int(min(xs)), int(min(ys)), int(max(xs)), int(max(ys))
        response["bbox"] = [x1, y1, x2, y2]

        if draw:
            annotated = self._draw_box(img, x1, y1, x2, y2, target_serial)
            response["annotated_image"] = annotated

        return response

    @staticmethod
    def _draw_box(img: np.ndarray, x1: int, y1: int, x2: int, y2: int, label: str) -> bytes:
        """在原图上画醒目的框和标签，返回 JPEG 字节。"""
        out = img.copy()
        # 画粗边框（红色，BGR）
        cv2.rectangle(out, (x1, y1), (x2, y2), (0, 0, 255), 4)
        # 画半透明填充，增强视觉定位
        overlay = out.copy()
        cv2.rectangle(overlay, (x1, y1), (x2, y2), (0, 0, 255), -1)
        cv2.addWeighted(overlay, 0.18, out, 0.82, 0, out)
        # 标签背景（放在框上方，若越界则放到框内）
        text = f"TARGET {label}"
        font = cv2.FONT_HERSHEY_SIMPLEX
        scale = 0.9
        thickness = 2
        (tw, th), _ = cv2.getTextSize(text, font, scale, thickness)
        ty = y1 - 10 if y1 - 10 > th else y1 + th + 10
        cv2.rectangle(out, (x1, ty - th - 6), (x1 + tw + 12, ty + 4), (0, 0, 255), -1)
        cv2.putText(out, text, (x1 + 6, ty), font, scale, (255, 255, 255), thickness, cv2.LINE_AA)

        ok, buf = cv2.imencode(".jpg", out, [int(cv2.IMWRITE_JPEG_QUALITY), 88])
        if not ok:
            raise RuntimeError("标注图编码失败")
        return buf.tobytes()

# -*- coding: utf-8 -*-
"""取件找件识别服务 (FastAPI)。

接口:
  GET  /health              健康检查
  POST /api/v1/locate        上传取件码 + 照片，返回标注结果图

请求 (multipart/form-data):
  code  : 取件码字符串，如 8-2-5726
  image : 照片文件 (JPEG/PNG)
  mode  : optional, 'fast'(默认) 只走 OCR；'strict' 提高匹配阈值
  draw  : optional, '1'(默认) 返回画框图；'0' 只返回坐标

响应 (JSON):
  found, location, matched_text, confidence, bbox, annotated_image(base64),
  all_texts, elapsed_ms, engine
"""

import base64
import time
from contextlib import asynccontextmanager

from fastapi import FastAPI, UploadFile, File, Form, HTTPException
from fastapi.responses import JSONResponse

from code_parser import parse_pickup_code
from recognizer import Recognizer

# 全局单例：服务启动时加载一次 OCR 模型
_recognizer: Recognizer | None = None


@asynccontextmanager
async def lifespan(app: FastAPI):
    global _recognizer
    print("[startup] 正在加载 RapidOCR 模型（首次约需数秒）...")
    _recognizer = Recognizer()
    print("[startup] 模型加载完成")
    yield
    print("[shutdown] 服务退出")


app = FastAPI(title="Parcel Finder API", version="1.0.0", lifespan=lifespan)


@app.get("/health")
async def health():
    return {"status": "ok", "engine": "rapidocr-onnxruntime (CPU)"}


@app.post("/api/v1/locate")
async def locate(
    code: str = Form(...),
    image: UploadFile = File(...),
    mode: str = Form("fast"),
    draw: str = Form("1"),
):
    if _recognizer is None:
        raise HTTPException(status_code=503, detail="识别引擎尚未就绪")

    if not code.strip():
        raise HTTPException(status_code=400, detail="取件码不能为空")

    image_bytes = await image.read()
    if len(image_bytes) > 12 * 1024 * 1024:
        raise HTTPException(status_code=413, detail="图片过大，请压缩到 12MB 以内")

    parsed = parse_pickup_code(code)
    threshold = 0.72 if mode == "strict" else 0.55
    do_draw = draw != "0"

    t0 = time.time()
    try:
        result = _recognizer.find_target(
            image_bytes=image_bytes,
            code=parsed,
            threshold=threshold,
            draw=do_draw,
        )
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"识别失败: {e}")

    elapsed = int((time.time() - t0) * 1000)

    # 把标注图编码为 base64 返回（端侧直接渲染）
    annotated_b64 = None
    if result.get("annotated_image"):
        annotated_b64 = base64.b64encode(result["annotated_image"]).decode("ascii")

    return JSONResponse({
        "found": result["found"],
        "location": result["location"],
        "parsed": {
            "shelf": parsed.shelf,
            "layer": parsed.layer,
            "serial": parsed.serial,
        },
        "matched_text": result["matched_text"],
        "confidence": result["confidence"],
        "match_reason": result["match_reason"],
        "bbox": result["bbox"],
        "annotated_image": annotated_b64,
        "all_texts": result["all_texts"],
        "elapsed_ms": elapsed,
        "engine": "rapidocr-onnxruntime (CPU)",
    })


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000, workers=1)

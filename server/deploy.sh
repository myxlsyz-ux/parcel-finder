#!/usr/bin/env bash
# 云端兜底服务一键部署（Ubuntu / EC2 免费实例）
set -euo pipefail

cd "$(dirname "$0")"

echo "[1/3] 创建虚拟环境并安装依赖..."
python3 -m venv .venv
.venv/bin/pip install --upgrade pip -q
.venv/bin/pip install -r requirements.txt -q

echo "[2/3] 启动 FastAPI (0.0.0.0:8000, 单 worker 适配弱 CPU)..."
# --workers 1：弱实例避免多进程争抢内存与 CPU；OCR 模型单例常驻
exec .venv/bin/python -m uvicorn main:app --host 0.0.0.0 --port 8000 --workers 1

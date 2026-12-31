# 找件助手（Parcel Finder）

[![License: GPL-3.0](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

输入取件码，拍一张（或上传一张）货架照片，**自动**用红框把包裹在照片里的位置圈出来，并描述它在图片中的方位（如「右下方」）。

界面基于 [prism_ui](https://github.com/chen08209/prism_ui) 0.2.0 构建（iOS 风格、液态玻璃、弹簧动效、单一颜色生成完整主题，明暗双模式）。

---

## 🧠 核心思路

取件码形如 `01-2-1234`（货架 - 层 - 序号），结构化解析后直接锁定目标序号；OCR 读出行级文本框及其坐标，与序号做容错匹配，命中即在原图上画出自适应粗细的红框，并按九宫格给出「左上方 / 右侧 / 正中央」等相对位置描述。

识别链路：

1. **ML Kit Text Recognition v2（中文 bundled 模型）**：端侧离线首选，模型随包，无需联网下载；置信度 ≥0.72 直接返回
2. **可选云端 RapidOCR 兜底**：仅在端侧结果不可信且配置了服务器地址时调用

照片里没有任何文字时，明确提示「照片里没有识别到任何文字」，不会把「没找到」误报成「识别出错」。

---

## 📁 目录结构

```
.
├── lib/
│   ├── main.dart                 # PrismApp、单种子色主题、ViewScope
│   ├── l10n.dart                 # prism_ui 组件中文文案
│   ├── code_parser.dart          # 取件码格式化、解析、容错匹配、九宫格方位
│   ├── image_utils.dart          # EXIF 方向归一化、红框标注
│   ├── mlkit_ocr.dart            # ML Kit 端侧 OCR
│   ├── cloud_locator.dart        # 可选云端兜底
│   ├── locator_controller.dart   # 自动识别与结果调度
│   └── ui/                       # prism_ui 界面（主页 / 关于 / 缩放 / 设置 / Glyph 图标）
├── packages/prism_ui/            # vendored prism_ui 0.2.0（含 LICENSE、NOTICE）
├── server/                       # 可选 FastAPI 云端兜底服务
├── assets/avatar.jpg
├── LICENSE                       # GNU GPL-3.0
├── NOTICE                        # 第三方组件许可声明
└── README.md
```

---

## 📱 使用方式

1. 取件码输入框下点「输入横杠 -」分段，数字键盘不收起；货架只输 1 位时遇横杠自动前补 `0`（`1-2-1234` → `01-2-1234`）
2. 点击「拍照」或「上传图片」；取件码完整且图片就绪后**自动开始识别**
3. 找到后展示带红框的结果大图与方位描述，点击图片可全屏缩放
4. 右上角滑块图标可配置云端兜底地址；头像图标进入关于页

返回使用系统返回手势 / prism_ui 的 drag-back，界面不自绘返回按钮。

---

## 🛠️ 构建

环境要求：Flutter ≥3.47、Dart ≥3.10、JDK 17、Android SDK 36，minSdk 26。

```bash
flutter pub get
flutter analyze
flutter build apk --release
# 产物：build/app/outputs/flutter-apk/app-release.apk
adb install -r build/app/outputs/flutter-apk/app-release.apk
```

APK 仅打包 `arm64-v8a`，已内置 ML Kit 中文离线 OCR 模型。

---

## ☁️ 可选云端兜底

`server/` 下是 FastAPI + RapidOCR 服务，部署示例：

```bash
cd server
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
.venv/bin/python -m uvicorn main:app --host 0.0.0.0 --port 8000
```

在 App 右上角设置填入 `http://<服务器>:8000` 即启用兜底。

---

## 📄 开源许可

本项目基于 [prism_ui](https://github.com/chen08209/prism_ui) 0.2.0 构建界面，按 **GNU General Public License v3.0（GPL-3.0）** 开源并公开全部源码。详见 [LICENSE](LICENSE) 与 [NOTICE](NOTICE)。

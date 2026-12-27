# 找件助手（Parcel Finder）

[![Android CI](https://github.com/myxlsyz-ux/parcel-finder/actions/workflows/android-build.yml/badge.svg)](https://github.com/myxlsyz-ux/parcel-finder/actions/workflows/android-build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

输入取件码，拍一张（或上传一张）货架照片，**自动**用红框把包裹在照片里的位置圈出来，并告诉你它在图片的哪个方位（如"右下方"）。

面向 **OPPO Find X8 Ultra（骁龙 8 Elite，有 GMS）** 优化，识别以**端侧为主**，追求最快识别速度和最高识别准确率。

> 开发者：[Val.](docs/avatar.jpg) · 由 **WorkBuddy 辅助完成** · 开源许可：[MIT License](LICENSE)

---

## ✨ 功能特性

| 功能 | 说明 |
|---|---|
| 📷 拍照 / 上传自动识别 | 拍完照或选好图片，**立即自动开始识别**，无需再手动点"开始"；取件码没输完时，输入完整的瞬间自动触发 |
| 🖼️ 相机图标即上传 | 首页相机图标区域点一下直接打开系统照片选择器；下方另有「拍照」「上传图片」双按钮 |
| 🎯 红框图 + 位置描述 | 识别成功后返回**带粗红框的结果图**（框线按图片分辨率自适应加粗），点击可全屏双指缩放；同时给出「包裹在图片中的位置：右下方」等中文方位描述 |
| 🔢 取件码智能补全 | 单输入框 + 「输入横杠 -」按钮：只弹数字键盘，点按钮补 `-` 且**键盘不收起**；货架号只输 1 位就按 `-` 自动补前导 0（`1-2-1234` → `01-2-1234`） |
| 🚀 三级引擎链 | ML Kit（端侧首选）→ PaddleOCR（端侧可选）→ RapidOCR 云端兜底，置信度足够即秒回 |
| 🎨 Material Design 3 | 动态取色（Material You），**无自绘返回按钮**，全部交互交给系统返回手势 |
| ℹ️ 关于页 | 右上角头像按钮进入：开发者 Val.、签名"苦命高三牲"、由 WorkBuddy 辅助完成、版本与许可信息 |

---

## 🧠 核心思路

取件码是**编码型**结构：`货架(2位) - 层(1位) - 序号(4位)`，如 `01-2-5726` = 01 号货架 · 2 层 · 序号 5726。

1. **结构化解析**：输入后立刻知道"几号架、几层、几号"，直接给出文字位置引导；
2. **大幅缩小匹配范围**：拍照后只在 OCR 结果里找目标序号，无需理解整张图；
3. **视觉定位**：命中后在原图上画框 + 九宫格方位描述（上/下/左/右/正中组合）。

---

## 🔍 识别引擎链（三级自动降级）

| 优先级 | 引擎 | 位置 | 说明 |
|---|---|---|---|
| 1 | **ML Kit Text Recognition v2（中文）** | 端侧 | 首选。bundled 模型随包，无需联网下载；中文+数字混合；单图通常 100~300ms |
| 2 | **PaddleOCR PP-OCRv6** | 端侧 | 第二方案。纯离线；需按 §5 集成官方 SDK 后打开开关 |
| 3 | **RapidOCR（FastAPI 后端）** | 云端 | 最后兜底。仅当端侧都不可信、且你在 ⚙ 里配置了服务器地址时才上传照片 |

**降级规则**（`MainViewModel.locate`）：

- 端侧引擎识别后做容错匹配，置信度 ≥ `0.72` 且命中 → 立即返回，不走后续引擎（保证速度）；
- 端侧都不够可信 → 若配置了服务器地址，上传云端兜底；
- 都不行 → 返回端侧最佳候选并提示重拍，**绝不硬猜坐标**（指错位置比"没找到"更耽误事）；
- 自动重新识别（改码/换图）时会取消上一次未完成的任务，避免旧结果覆盖新结果。

---

## 📁 目录结构

```
parcel-finder/
├── android/                              # Android 客户端（Kotlin + Jetpack Compose + Material 3）
│   └── app/src/main/
│       ├── java/com/example/parcelfinder/
│       │   ├── MainActivity.kt           # 入口（enableEdgeToEdge，系统返回手势）
│       │   ├── MainViewModel.kt          # 引擎链调度、自动识别、匹配、画框、位置描述
│       │   ├── OcrEngine.kt              # 引擎接口 + 数据模型（LocateResult 等）
│       │   ├── MlKitOcrEngine.kt         # ① ML Kit（首选，离线）
│       │   ├── paddle/…/PaddleOcrEngine.kt # ② PaddleOCR（条件编译，集成 SDK 后启用）
│       │   ├── CloudLocator.kt           # ③ 云端兜底
│       │   ├── CodeParser.kt             # 取件码解析、输入格式化（自动补 0）、容错匹配
│       │   ├── ImageAnnotator.kt         # 自适应粗红框绘制 + 九宫格方位描述
│       │   └── ui/ParcelFinderScreen.kt  # Material 3 界面（输入/拍照/上传/结果/关于页）
│       └── res/
│           ├── drawable-nodpi/avatar.jpg # 关于页头像
│           └── …
├── server/                               # 可选云端兜底（Python FastAPI + RapidOCR）
│   ├── main.py                           # /api/v1/locate
│   ├── recognizer.py                     # OCR + 匹配 + 画框
│   ├── code_parser.py                    # 取件码解析 + 容错匹配（Python）
│   ├── requirements.txt
│   └── deploy.sh                         # EC2 一键部署脚本
├── docs/avatar.jpg                       # README 用头像
├── .github/workflows/android-build.yml   # GitHub Actions：自动编译 APK / 发布 Release
├── LICENSE                               # MIT License
├── .gitignore
└── README.md
```

---

## 📱 使用方式

1. 输入取件码：纯数字键盘输入 `01` → 点「输入横杠 -」（或直接粘贴 `1-2-5726`，自动规范为 `01-2-5726`）→ 继续输 `2` → 点 `-` → 输 `5726`；
2. 拍照或上传：
   - 点相机图标区域 / 「上传图片」→ 从相册选图；
   - 点「拍照」→ 系统相机拍摄；
   - *也可以先拍照选图再输取件码——输完整的瞬间同样自动开始识别*；
3. 秒级返回结果图：红框圈出包裹标签，下方显示「包裹在图片中的位置：×××」与「取件码位置：01 号货架 · 2 层 · 序号 5726」；
4. 点击结果图全屏查看，双指缩放 / 拖动 / 双击放大或复位，系统返回手势或 × 退出。

---

## 🛠️ 构建 Android App

环境要求：Android Studio Ladybug+、JDK 17、Android SDK 35，手机 minSdk 26（Android 8.0+）。

```bash
cd android
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**GitHub Actions 自动构建**（`.github/workflows/android-build.yml`）：

- 推送 `v*` 标签 → 自动编译 Debug APK，创建/更新对应 GitHub Release 并上传 `parcel-finder-debug.apk`；
- 在 Actions 页面手动触发 `workflow_dispatch` → 构建并把 APK 上传为 artifact（`parcel-finder-debug-apk`）。

> 界面遵循 Material Design 3（动态取色 Material You），**不自绘返回按钮**，返回完全交给系统返回手势。
> APK 只打包 `arm64-v8a`（适配 Find X8 Ultra 等现代手机）。

---

## 🧩 （可选）集成 PaddleOCR 作为第二端侧引擎

ML Kit 默认即可用（项目开箱可编译运行）。想再加一层纯离线兜底：

1. 克隆官方仓库并拷贝 SDK：
   ```bash
   git clone https://github.com/PaddlePaddle/PaddleOCR.git
   cp -r PaddleOCR/deploy/ppocr-android/ppocr-sdk parcel-finder/android/
   ```
2. 下载 **PP-OCRv6_tiny** ONNX 模型，放到：
   ```
   android/ppocr-sdk/src/main/assets/models/det/inference.onnx
   android/ppocr-sdk/src/main/assets/models/rec/inference.onnx
   android/ppocr-sdk/src/main/assets/models/rec/inference.yml
   ```
3. 打开开关并构建：
   - `MainViewModel.kt`：把 `PADDLE_SDK_INTEGRATED` 改为 `true`
   - `./gradlew :app:assembleDebug -PincludePaddle=true`（自动 `include(":ppocr-sdk")` 并把 `src/paddle/java` 加入源集）

---

## ☁️ （可选）部署云端兜底到 EC2

即使不部署，App 的端侧识别也完全可用。需要兜底时：

```bash
# 在 EC2 (Ubuntu) 上
sudo apt update && sudo apt install -y python3 python3-venv python3-pip
cd parcel-finder/server
bash deploy.sh          # 建 venv、装依赖、启动 uvicorn :8000
```

EC2 免费实例内存紧张，`deploy.sh` 已做针对性配置（单 worker、限制图片长边、模型常驻单例）。
若 1GB 内存不够，建议加 1~2GB swap：

```bash
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
sudo mkswap /swapfile && sudo swapon /swapfile
```

启动后在 App 右上角 ⚙ 填入 `http://<你的EC2公网IP>:8000` 即可启用云端兜底（安全组放行 TCP 8000）。

### 接口

`POST /api/v1/locate`（multipart/form-data）

| 字段 | 说明 |
|---|---|
| code | 取件码，如 `01-2-5726` |
| image | 照片文件 |
| mode | `fast`（默认）/ `strict` |
| draw | `1` 返回画框图 / `0` 只返回坐标 |

返回 JSON：`found / location / matched_text / confidence / bbox / annotated_image(base64) / all_texts / elapsed_ms`。

---

## 🎯 准确率与速度的来源

- **容错匹配**（`CodeParser.kt`）：纠正 OCR 常见误识别（0↔O、5↔S、1↔l、8↔B…），「精确 → 包含 → 混淆变体 → 相似度」四级打分；
- **结构化先验**：取件码已解析出货架/层/序号，只在识别文本里找序号，噪声文本天然排除；
- **不硬猜**：低于阈值明确报「没找到」，提示重拍或核对取件码；
- **端侧优先**：省掉上传/下载照片的网络往返，这是实际体验里最大的速度瓶颈；
- **结果可读**：粗红框 + 「右下方」等方位文字，手机上秒懂位置。

---

## 📄 开源许可

本项目基于 [MIT License](LICENSE) 开源。

```
MIT License · Copyright (c) 2026 Val.
```

---

## 🙏 致谢

- 开发者：**Val.**（简介："苦命高三牲"）
- 本项目由 **WorkBuddy 辅助完成**
- [Google ML Kit](https://developers.google.com/ml-kit) · [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) · [RapidOCR](https://github.com/RapidAI/RapidOCR) · [Jetpack Compose](https://developer.android.com/jetpack/compose)

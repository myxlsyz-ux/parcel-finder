/// 识别数据模型与 UI 状态。
library;

import 'dart:typed_data';

class OcrItem {
  const OcrItem({
    required this.text,
    required this.confidence,
    required this.box,
  });

  /// 识别出的文本行（用于画框的那一块）。
  final String text;
  final double confidence;

  /// 8 个坐标 [x1,y1, x2,y2, x3,y3, x4,y4]，与 ML Kit 行框一致。
  final List<double> box;
}

class LocateResult {
  const LocateResult({
    required this.found,
    required this.location,
    required this.matchedText,
    required this.confidence,
    required this.bbox,
    required this.annotatedBytes,
    required this.allTexts,
    required this.elapsedMs,
    required this.engineName,
    required this.message,
    this.positionText,
  });

  final bool found;
  final String location;
  final String? matchedText;
  final double confidence;
  final List<double>? bbox;
  final Uint8List? annotatedBytes;
  final List<String> allTexts;
  final int elapsedMs;
  final String engineName;
  final String message;
  final String? positionText;
}

sealed class UiState {
  const UiState();
}

class UiIdle extends UiState {
  const UiIdle();
}

class UiAnalyzing extends UiState {
  const UiAnalyzing();
}

class UiSuccess extends UiState {
  const UiSuccess(this.result);
  final LocateResult result;
}

class UiError extends UiState {
  const UiError(this.message);
  final String message;
}

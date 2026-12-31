/// 识别调度：拍照/选图或取件码输入完整后自动识别，端侧优先、云端兜底。
library;

import 'dart:ui' as ui;

import 'package:flutter/foundation.dart';

import 'cloud_locator.dart';
import 'code_parser.dart';
import 'image_utils.dart';
import 'mlkit_ocr.dart';
import 'models.dart';

class LocatorController extends ChangeNotifier {
  UiState _state = const UiIdle();
  UiState get state => _state;

  String _engineLabel = '引擎链：ML Kit 中文 → 云端兜底(可选)';
  String get engineLabel => _engineLabel;

  final MlKitOcrEngine _mlkit = MlKitOcrEngine();
  final CloudLocator _cloud = CloudLocator();

  String? _photoPath;
  Uint8List? _photoBytes;
  String _code = '';

  /// 递增序号，用于丢弃已经过期的异步识别结果。
  int _generation = 0;

  static const double _matchThreshold = 0.55;
  static const double _trustThreshold = 0.72;

  Future<void> initialize() async {
    try {
      await _mlkit.initialize();
    } catch (e) {
      debugPrint('ML Kit 初始化失败: $e');
      _engineLabel = '引擎链：云端兜底（端侧引擎不可用）';
      notifyListeners();
    }
  }

  String get serverUrl => _cloud.baseUrl;

  void setServerUrl(String url) {
    _cloud.setServerUrl(url);
    _engineLabel = _cloud.isConfigured
        ? '引擎链：ML Kit 中文 → 云端 RapidOCR'
        : '引擎链：ML Kit 中文 → 云端兜底(可选)';
    notifyListeners();
    maybeAutoLocate();
  }

  void setCode(String value) {
    final formatted = formatPickupCodeInput(value);
    if (formatted == _code) return;
    _code = formatted;
    notifyListeners();
    maybeAutoLocate();
  }

  String get code => _code;
  bool get codeComplete => pickupCodeRegex.hasMatch(_code);
  Uint8List? get photoBytes => _photoBytes;

  void setPhoto(String path, Uint8List bytes) {
    _photoPath = path;
    _photoBytes = bytes;
    notifyListeners();
    maybeAutoLocate();
  }

  void clearPhoto() {
    _generation++;
    _photoPath = null;
    _photoBytes = null;
    _state = const UiIdle();
    notifyListeners();
  }

  /// 取件码完整且已有照片时自动开始识别。
  void maybeAutoLocate() {
    if (_photoPath != null && _photoBytes != null && codeComplete) {
      locate();
    }
  }

  Future<void> locate() async {
    final path = _photoPath;
    final rawBytes = _photoBytes;
    if (path == null || rawBytes == null) return;
    if (!codeComplete) return;

    final myGen = ++_generation;
    _state = const UiAnalyzing();
    notifyListeners();
    final t0 = DateTime.now().millisecondsSinceEpoch;
    final parsed = parsePickupCode(_code);
    final targetSerial = parsed.serial ?? '';

    List<OcrItem>? items;
    LocateResult? candidate;
    Object? lastError;

    try {
      final image = await decodeNormalizedImage(rawBytes);
      if (myGen != _generation) {
        image.dispose();
        return;
      }
      items = await _mlkit.recognize(path);
      if (myGen != _generation) {
        image.dispose();
        return;
      }
      candidate = await _buildResult(
        engineName: _mlkit.name,
        code: parsed,
        targetSerial: targetSerial,
        items: items,
        image: image,
        elapsedMs: DateTime.now().millisecondsSinceEpoch - t0,
      );
      image.dispose();
      if (candidate.found && candidate.confidence >= _trustThreshold) {
        _state = UiSuccess(candidate);
        notifyListeners();
        return;
      }
    } catch (e) {
      lastError = e;
      debugPrint('ML Kit 识别失败: $e');
    }

    if (myGen != _generation) return;

    if (_cloud.isConfigured) {
      try {
        final cloudResult = await _cloud.locate(_code, rawBytes);
        if (myGen != _generation) return;
        _state = UiSuccess(cloudResult);
        notifyListeners();
        return;
      } catch (e) {
        lastError = e;
        debugPrint('云端兜底失败: $e');
      }
    }

    if (myGen != _generation) return;
    if (candidate != null) {
      _state = UiSuccess(candidate);
    } else {
      _state = UiError('识别出错：${lastError ?? '未知错误'}');
    }
    notifyListeners();
  }

  Future<LocateResult> _buildResult({
    required String engineName,
    required PickupCode code,
    required String targetSerial,
    required List<OcrItem> items,
    required ui.Image image,
    required int elapsedMs,
  }) async {
    OcrItem? bestSheet;
    var bestScore = 0.0;
    for (final item in items) {
      final m = matchScore(targetSerial, item.text);
      final weighted = m.score * (0.9 + 0.1 * item.confidence.clamp(0.0, 1.0));
      if (weighted > bestScore) {
        bestScore = weighted;
        bestSheet = item;
      }
    }
    final found = bestSheet != null && bestScore >= _matchThreshold;
    final allTexts = items.map((e) => e.text).toList();

    if (!found) {
      return LocateResult(
        found: false,
        location: code.describe(),
        matchedText: null,
        confidence: bestScore,
        bbox: null,
        annotatedBytes: null,
        allTexts: allTexts,
        elapsedMs: elapsedMs,
        engineName: engineName,
        message: items.isEmpty
            ? '照片里没有识别到任何文字，请把取件码标签放进取景框、正对拍清楚后重拍'
            : '照片里没找到 $targetSerial，换个角度正对标签重拍试试',
      );
    }

    final b = bestSheet;
    final xs = [b.box[0], b.box[2], b.box[4], b.box[6]];
    final ys = [b.box[1], b.box[3], b.box[5], b.box[7]];
    final box = <double>[
      xs.reduce((a, c) => a < c ? a : c),
      ys.reduce((a, c) => a < c ? a : c),
      xs.reduce((a, c) => a > c ? a : c),
      ys.reduce((a, c) => a > c ? a : c),
    ];
    final annotated = await drawTargetBox(
      source: image,
      box: box,
      label: b.text,
    );
    final position = describePositionInImage(
      x1: box[0],
      y1: box[1],
      x2: box[2],
      y2: box[3],
      imageWidth: image.width,
      imageHeight: image.height,
    );
    return LocateResult(
      found: true,
      location: code.describe(),
      matchedText: b.text,
      confidence: bestScore,
      bbox: box,
      annotatedBytes: annotated,
      allTexts: allTexts,
      elapsedMs: elapsedMs,
      engineName: engineName,
      message: '',
      positionText: position,
    );
  }

  @override
  void dispose() {
    _generation++;
    _mlkit.close();
    super.dispose();
  }
}

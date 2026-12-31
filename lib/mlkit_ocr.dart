/// 端侧首选识别引擎：ML Kit Text Recognition v2（中文 bundled 模型，离线可用）。
library;

import 'package:google_mlkit_text_recognition/google_mlkit_text_recognition.dart';

import 'models.dart';

class MlKitOcrEngine {
  TextRecognizer? _recognizer;

  String get name => 'ML Kit 中文';

  Future<void> initialize() async {
    _recognizer ??= TextRecognizer(script: TextRecognitionScript.chinese);
  }

  Future<List<OcrItem>> recognize(String filePath) async {
    final recognizer = _recognizer ??= TextRecognizer(
      script: TextRecognitionScript.chinese,
    );
    final inputImage = InputImage.fromFilePath(filePath);
    final recognized = await recognizer.processImage(inputImage);
    final items = <OcrItem>[];
    for (final block in recognized.blocks) {
      for (final line in block.lines) {
        if (line.text.trim().isEmpty) continue;
        final r = line.boundingBox;
        items.add(
          OcrItem(
            text: line.text.trim(),
            confidence: line.confidence ?? 0.85,
            box: [
              r.left,
              r.top,
              r.right,
              r.top,
              r.right,
              r.bottom,
              r.left,
              r.bottom,
            ],
          ),
        );
      }
    }
    return items;
  }

  Future<void> close() async {
    await _recognizer?.close();
    _recognizer = null;
  }
}

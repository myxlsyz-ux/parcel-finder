/// 图片解码（含 EXIF 方向归一化）与目标红框标注。
library;

import 'dart:typed_data';
import 'dart:ui' as ui;

import 'package:flutter/painting.dart' as painting;

/// 读取 JPEG 的 EXIF Orientation（1~8），非 JPEG 或无 EXIF 返回 1。
int readExifOrientation(Uint8List bytes) {
  if (bytes.length < 12 || bytes[0] != 0xff || bytes[1] != 0xd8) return 1;
  var offset = 2;
  while (offset + 4 < bytes.length) {
    if (bytes[offset] != 0xff) {
      offset++;
      continue;
    }
    while (offset < bytes.length && bytes[offset] == 0xff) {
      offset++;
    }
    if (offset >= bytes.length) break;
    final marker = bytes[offset++];
    if (marker == 0xd9 || marker == 0xda) break; // EOI / SOS
    if (marker == 0xd8 || (marker >= 0xd0 && marker <= 0xd7)) continue;
    if (offset + 2 > bytes.length) break;
    final length = (bytes[offset] << 8) | bytes[offset + 1];
    if (length < 2 || offset + length > bytes.length) break;
    final segmentStart = offset + 2;
    if (marker == 0xe1 &&
        length > 8 &&
        _ascii(bytes, segmentStart, 6) == 'Exif\u0000\u0000') {
      return _readOrientation(bytes, segmentStart + 6, offset + length);
    }
    offset += length;
  }
  return 1;
}

String _ascii(Uint8List b, int start, int len) {
  final out = <int>[];
  for (var i = 0; i < len && start + i < b.length; i++) {
    out.add(b[start + i]);
  }
  return String.fromCharCodes(out);
}

int _readOrientation(Uint8List b, int tiffStart, int limit) {
  if (tiffStart + 8 > limit) return 1;
  final little = b[tiffStart] == 0x49 && b[tiffStart + 1] == 0x49;
  int u16(int p) => little
      ? (b[p] | (b[p + 1] << 8))
      : ((b[p] << 8) | b[p + 1]);
  int u32(int p) => little
      ? (b[p] | (b[p + 1] << 8) | (b[p + 2] << 16) | (b[p + 3] << 24))
      : ((b[p] << 24) |
          (b[p + 1] << 16) |
          (b[p + 2] << 8) |
          b[p + 3]);
  final ifd0 = tiffStart + u32(tiffStart + 4);
  if (ifd0 + 2 > limit) return 1;
  final entries = u16(ifd0);
  for (var i = 0; i < entries; i++) {
    final p = ifd0 + 2 + i * 12;
    if (p + 12 > limit) break;
    if (u16(p) == 0x0112) return u16(p + 8);
  }
  return 1;
}

/// 解码图片并按 EXIF 方向旋转，保证显示、OCR 与画框坐标一致。
Future<ui.Image> decodeNormalizedImage(Uint8List bytes) async {
  final orientation = readExifOrientation(bytes);
  final codec = await ui.instantiateImageCodec(bytes);
  final frame = await codec.getNextFrame();
  codec.dispose();
  final decoded = frame.image;
  final quarterTurns = switch (orientation) {
    6 => 1,
    3 => 2,
    8 => 3,
    5 => 1,
    7 => 3,
    _ => 0,
  };
  if (quarterTurns == 0) return decoded;
  return rotateImage(decoded, quarterTurns);
}

Future<ui.Image> rotateImage(ui.Image src, int quarterTurns) async {
  final turns = ((quarterTurns % 4) + 4) % 4;
  final swapped = turns.isOdd;
  final w = swapped ? src.height : src.width;
  final h = swapped ? src.width : src.height;
  final recorder = ui.PictureRecorder();
  final canvas = ui.Canvas(recorder);
  canvas.translate(w / 2, h / 2);
  canvas.rotate(turns * 1.5707963267948966);
  final paint = ui.Paint()..filterQuality = ui.FilterQuality.high;
  canvas.drawImage(src, ui.Offset(-src.width / 2, -src.height / 2), paint);
  final picture = recorder.endRecording();
  final out = await picture.toImage(w, h);
  picture.dispose();
  return out;
}

/// 在目标框周围绘制自适应粗细的红框与顶部标签，返回 PNG 字节。
Future<Uint8List> drawTargetBox({
  required ui.Image source,
  required List<double> box,
  required String label,
}) async {
  final w = source.width;
  final h = source.height;
  final recorder = ui.PictureRecorder();
  final canvas = ui.Canvas(recorder);
  final paint = ui.Paint()..filterQuality = ui.FilterQuality.high;
  canvas.drawImage(source, ui.Offset.zero, paint);

  final rawW = (box[2] - box[0]).abs() < 1 ? 1.0 : (box[2] - box[0]).abs();
  final rawH = (box[3] - box[1]).abs() < 1 ? 1.0 : (box[3] - box[1]).abs();
  final padX = rawW * 0.12;
  final padY = rawH * 0.22;
  final x1 = (box[0] - padX).clamp(0.0, w.toDouble());
  final y1 = (box[1] - padY).clamp(0.0, h.toDouble());
  final x2 = (box[2] + padX).clamp(0.0, w.toDouble());
  final y2 = (box[3] + padY).clamp(0.0, h.toDouble());

  final shortSide = (w < h ? w : h).toDouble();
  final strokeW = (shortSide / 160).clamp(10.0, 44.0);
  final textSize = (shortSide / 34).clamp(34.0, 120.0);

  final rect = ui.Rect.fromLTRB(x1, y1, x2, y2);

  // 半透明红色高亮填充
  canvas.drawRect(
    rect,
    ui.Paint()..color = const ui.Color(0x38FF3B30)..style = ui.PaintingStyle.fill,
  );
  // 深色外描边，保证任何背景下都清晰
  canvas.drawRect(
    rect,
    ui.Paint()
      ..color = const ui.Color(0x82000000)
      ..style = ui.PaintingStyle.stroke
      ..strokeWidth = strokeW * 1.7,
  );
  // 红色主描边
  canvas.drawRect(
    rect,
    ui.Paint()
      ..color = const ui.Color(0xFFFF2D2D)
      ..style = ui.PaintingStyle.stroke
      ..strokeWidth = strokeW,
  );

  // 顶部标签 "取件码 5726"
  final text = '取件码 $label';
  final textPainter = painting.TextPainter(
    text: painting.TextSpan(
      text: text,
      style: painting.TextStyle(
        color: const ui.Color(0xFFFFFFFF),
        fontSize: textSize,
        fontWeight: ui.FontWeight.bold,
      ),
    ),
    maxLines: 1,
    textDirection: ui.TextDirection.ltr,
  )..layout();
  final padH = textSize * 0.5;
  final padV = textSize * 0.26;
  final labelW = textPainter.width + padH * 2;
  final labelH = textSize + padV * 2;
  final margin = strokeW * 0.6;
  final labelLeft = x1.clamp(0.0, (w - labelW).clamp(0.0, w.toDouble()));
  final labelTop = (y1 - labelH - margin >= 0)
      ? y1 - labelH - margin
      : (y2 + margin).clamp(0.0, (h - labelH).clamp(0.0, h.toDouble()));
  final labelRect = ui.Rect.fromLTWH(labelLeft, labelTop, labelW, labelH);
  final radius = textSize * 0.35;

  canvas.drawRRect(
    ui.RRect.fromRectAndRadius(labelRect, ui.Radius.circular(radius)),
    ui.Paint()..color = const ui.Color(0xFFD32F2F),
  );
  textPainter.paint(
    canvas,
    ui.Offset(labelLeft + padH, labelTop + labelH / 2 - textPainter.height / 2),
  );
  textPainter.dispose();

  final picture = recorder.endRecording();
  final annotated = await picture.toImage(w, h);
  picture.dispose();
  final byteData = await annotated.toByteData(format: ui.ImageByteFormat.png);
  annotated.dispose();
  return Uint8List.sublistView(byteData!.buffer.asUint8List());
}


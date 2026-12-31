/// 取件码解析、输入格式化、容错匹配与图片内相对位置描述。
library;

class PickupCode {
  const PickupCode({
    required this.raw,
    this.shelf,
    this.layer,
    this.serial,
    this.parts = const [],
  });

  final String raw;
  final String? shelf;
  final String? layer;
  final String? serial;
  final List<String> parts;

  bool get isStructured => shelf != null && layer != null && serial != null;

  String describe() => isStructured
      ? '$shelf 号货架 · $layer 层 · 序号 $serial'
      : raw;
}

PickupCode parsePickupCode(String raw) {
  final normalized = raw
      .trim()
      .replaceAll(RegExp(r'[\s/\\.·—_]'), '-')
      .replaceAll(RegExp(r'-+'), '-')
      .replaceAll(RegExp(r'^-|-$'), '');
  final parts = normalized.split('-').where((s) => s.isNotEmpty).toList();

  String? shelf;
  String? layer;
  String? serial;
  if (parts.length >= 3) {
    shelf = parts[0];
    layer = parts[1];
    serial = parts[2];
  } else if (parts.length == 2) {
    shelf = parts[0];
    layer = parts[1];
  } else if (parts.length == 1 && RegExp(r'^\d{5,8}$').hasMatch(parts[0])) {
    shelf = parts[0][0];
    layer = parts[0][1];
    serial = parts[0].substring(2);
  } else if (parts.length == 1) {
    serial = parts[0];
  }
  return PickupCode(
    raw: raw.trim(),
    shelf: shelf,
    layer: layer,
    serial: serial,
    parts: parts,
  );
}

/// 结构固定为「货架(1~2位) - 层(1位) - 序号(4位)」。
///
/// 只保留数字与横杠，每段限长，横杠由框下按钮输入；
/// 第一段仅有 1 位时遇到第一个横杠自动补前导 0（`1-` → `01-`）；幂等。
String formatPickupCodeInput(String raw) {
  const limits = [2, 1, 4];
  final out = <String>[];
  var seg = 0;
  var count = 0;
  for (final ch in raw.codeUnits) {
    if (ch >= 48 && ch <= 57) {
      if (count < limits[seg]) {
        out.add(String.fromCharCode(ch));
        count++;
      }
    } else if (ch == 45) {
      if (count == 0 || seg >= 2) continue;
      if (seg == 0 && count == 1) out.insert(0, '0');
      out.add('-');
      seg++;
      count = 0;
    }
  }
  return out.join();
}

/// 完整取件码格式：2 位货架 - 1 位层 - 4 位序号。
final RegExp pickupCodeRegex = RegExp(r'^\d{2}-\d-\d{4}$');

const Map<String, String> _digitConfusions = {
  '0': 'oOQ',
  '1': 'lLI|',
  '2': 'zZ',
  '3': 'eE',
  '4': 'hA',
  '5': 'sS',
  '6': 'bG',
  '7': 'tT',
  '8': 'B',
  '9': 'gq',
};

final Map<String, String> _confusionToDigit = () {
  final m = <String, String>{};
  _digitConfusions.forEach((digit, chars) {
    for (final c in chars.codeUnits) {
      m[String.fromCharCode(c)] = digit;
    }
  });
  return m;
}();

String _normalizeOcr(String text) =>
    text.replaceAll(RegExp(r'[^0-9A-Za-z]'), '').toUpperCase();

List<String> _digitVariants(String text) {
  final set = <String>{text};
  if (text.length > 6) return set.toList();
  for (var i = 0; i < text.length; i++) {
    final c = text[i];
    // 数字 -> 易混字母（如 1 -> l、5 -> S），覆盖 OCR 把数字读成字母的情况
    for (final conf in _digitConfusions[c]?.codeUnits ?? const <int>[]) {
      final chars = text.codeUnits.toList()..[i] = conf;
      set.add(String.fromCharCodes(chars));
    }
    // 字母 -> 数字（如 O -> 0、S -> 5），覆盖 OCR 把字母读成数字的情况
    final digit = _confusionToDigit[c];
    if (digit != null) {
      final chars = text.codeUnits.toList()..[i] = digit.codeUnitAt(0);
      set.add(String.fromCharCodes(chars));
    }
  }
  return set.toList();
}

double _similarity(String a, String b) {
  if (a.isEmpty || b.isEmpty) return 0;
  final m = a.length;
  final n = b.length;
  var prev = List<int>.generate(n + 1, (j) => j);
  for (var i = 1; i <= m; i++) {
    final cur = List<int>.filled(n + 1, 0)..[0] = i;
    for (var j = 1; j <= n; j++) {
      cur[j] = min3(
        prev[j] + 1,
        cur[j - 1] + 1,
        prev[j - 1] + (a.codeUnitAt(i - 1) == b.codeUnitAt(j - 1) ? 0 : 1),
      );
    }
    prev = cur;
  }
  return 1 - prev[n] / (m > n ? m : n);
}

int min3(int a, int b, int c) => a < b ? (a < c ? a : c) : (b < c ? b : c);

class MatchResult {
  const MatchResult(this.score, this.reason);

  final double score;
  final String reason;
}

/// 计算目标序号与 OCR 文本的匹配分数（0~1）。
MatchResult matchScore(String targetSerial, String ocrText) {
  final norm = _normalizeOcr(ocrText);
  final target = _normalizeOcr(targetSerial);
  if (norm.isEmpty || target.isEmpty) return const MatchResult(0, 'empty');
  if (norm == target) return const MatchResult(1, 'exact');

  final variants = _digitVariants(target);
  if (variants.contains(norm)) return const MatchResult(0.90, 'confusion-exact');
  if (norm.contains(target)) return const MatchResult(0.97, 'contains');
  if (variants.any((v) => v.isNotEmpty && norm.contains(v))) {
    return const MatchResult(0.85, 'confusion-contains');
  }

  var best = 0.0;
  for (final v in variants) {
    final s = _similarity(norm, v);
    if (s > best) best = s;
  }
  if (best >= 0.6) return MatchResult(best * 0.8, 'fuzzy');
  return const MatchResult(0, 'no-match');
}

/// 按九宫格描述目标框在图片中的相对位置，如「右下方」「正中央」。
String describePositionInImage({
  required double x1,
  required double y1,
  required double x2,
  required double y2,
  required int imageWidth,
  required int imageHeight,
}) {
  final w = imageWidth < 1 ? 1 : imageWidth;
  final h = imageHeight < 1 ? 1 : imageHeight;
  final cx = ((x1 + x2) / 2) / w;
  final cy = ((y1 + y2) / 2) / h;

  final col = cx < 1 / 3 ? 0 : (cx > 2 / 3 ? 2 : 1);
  final row = cy < 1 / 3 ? 0 : (cy > 2 / 3 ? 2 : 1);
  return switch (row) {
    0 => switch (col) {
      0 => '左上方',
      1 => '上方',
      _ => '右上方',
    },
    2 => switch (col) {
      0 => '左下方',
      1 => '下方',
      _ => '右下方',
    },
    _ => switch (col) {
      0 => '左侧',
      2 => '右侧',
      _ => '正中央',
    },
  };
}

/// 可选云端兜底：把取件码与照片发给自建 FastAPI（server/），拿回已画框的结果图。
library;

import 'dart:convert';
import 'dart:typed_data';

import 'package:http/http.dart' as http;

import 'code_parser.dart';
import 'image_utils.dart';
import 'models.dart';

class CloudLocator {
  String _baseUrl = '';

  String get baseUrl => _baseUrl;
  bool get isConfigured => _baseUrl.isNotEmpty;

  void setServerUrl(String url) => _baseUrl = url.trim().replaceAll(RegExp(r'/+$'), '');

  Future<LocateResult> locate(String code, Uint8List imageBytes) async {
    if (!isConfigured) throw StateError('未配置云端服务器地址');
    final t0 = DateTime.now().millisecondsSinceEpoch;
    final uri = Uri.parse('$_baseUrl/api/v1/locate');
    final req = http.MultipartRequest('POST', uri)
      ..fields['code'] = code
      ..fields['mode'] = 'fast'
      ..fields['draw'] = '1'
      ..files.add(
        http.MultipartFile.fromBytes('image', imageBytes, filename: 'photo.jpg'),
      );
    final streamed = await req.send().timeout(const Duration(seconds: 35));
    final resp = await http.Response.fromStream(streamed);
    if (resp.statusCode != 200) {
      throw StateError('云端返回 ${resp.statusCode}');
    }
    final json = jsonDecode(resp.body) as Map<String, dynamic>;
    final found = json['found'] == true;
    final b64 = json['annotated_image'] as String?;
    Uint8List? annotated;
    if (b64 != null && b64.isNotEmpty) {
      annotated = base64Decode(b64);
    }
    final rawBox = json['bbox'] as List<dynamic>?;
    final bbox = rawBox?.map((e) => (e as num).toDouble()).toList();
    final allTexts = (json['all_texts'] as List<dynamic>? ?? const [])
        .map((e) => e.toString())
        .toList();
    final matched = json['matched_text'] as String?;

    String? positionText;
    if (found && annotated != null && bbox != null && bbox.length >= 4) {
      final decoded = await decodeNormalizedImage(annotated);
      positionText = describePositionInImage(
        x1: bbox[0],
        y1: bbox[1],
        x2: bbox[2],
        y2: bbox[3],
        imageWidth: decoded.width,
        imageHeight: decoded.height,
      );
    }

    return LocateResult(
      found: found,
      location: (json['location'] as String?) ?? code,
      matchedText: (matched == null || matched.isEmpty) ? null : matched,
      confidence: (json['confidence'] as num?)?.toDouble() ?? 0,
      bbox: bbox,
      annotatedBytes: annotated,
      allTexts: allTexts,
      elapsedMs: DateTime.now().millisecondsSinceEpoch - t0,
      engineName: '云端 RapidOCR',
      message: found ? '' : '照片里没找到，换个角度正对标签重拍试试',
      positionText: positionText,
    );
  }
}

import 'package:flutter_test/flutter_test.dart';
import 'package:parcel_finder/code_parser.dart';

void main() {
  group('formatPickupCodeInput', () {
    test('货架一位遇横杠自动补零', () {
      expect(formatPickupCodeInput('1-'), '01-');
      expect(formatPickupCodeInput('1-2-1234'), '01-2-1234');
    });

    test('货架两位保持原样并限制段长', () {
      expect(formatPickupCodeInput('12-3-5678'), '12-3-5678');
      expect(formatPickupCodeInput('123-99-123456'), '12-9-1234');
    });

    test('幂等与非法字符过滤', () {
      const code = '01-2-5726';
      expect(formatPickupCodeInput(code), code);
      expect(formatPickupCodeInput('--01--2--5726'), code);
      expect(formatPickupCodeInput('01-2-5726abc'), code);
    });
  });

  group('matchScore', () {
    test('精确与包含', () {
      expect(matchScore('5726', '5726').score, 1.0);
      expect(matchScore('5726', '取件码 5726').score, 1.0);
    });

    test('常见 OCR 混淆容错', () {
      expect(matchScore('5726', 'S726').score, greaterThan(0.8));
      expect(matchScore('1254', '125A').score, greaterThan(0.8));
      expect(matchScore('1254', 'L254').score, greaterThan(0.8));
    });

    test('无关文本得零分', () {
      expect(matchScore('5726', '欢迎光临').score, 0.0);
    });
  });

  group('describePositionInImage', () {
    String pos(double cx, double cy) => describePositionInImage(
          x1: cx * 1000 - 10,
          y1: cy * 1000 - 10,
          x2: cx * 1000 + 10,
          y2: cy * 1000 + 10,
          imageWidth: 1000,
          imageHeight: 1000,
        );

    test('九宫格方位', () {
      expect(pos(0.8, 0.8), '右下方');
      expect(pos(0.2, 0.2), '左上方');
      expect(pos(0.5, 0.5), '正中央');
      expect(pos(0.5, 0.1), '上方');
    });
  });
}

/// 应用专属图标，全部用 prism_ui 的描边 Glyph 引擎绘制（不引入图标字体）。
library;

import 'package:prism_ui/icons/glyph.dart';

abstract final class AppGlyphs {
  static const camera = Glyph([
    GlyphPath(
      'M4 8.5 A2 2 0 0 1 6 6.5 H8.2 L9.4 4.5 H14.6 L15.8 6.5 H18 A2 2 0 0 1 20 8.5 V17 A2 2 0 0 1 18 19 H6 A2 2 0 0 1 4 17 Z',
    ),
    GlyphCircle(12, 12.7, 3.2),
  ]);

  static const photo = Glyph([
    GlyphBox(3.5, 4.5, 20.5, 19.5, 2.8),
    GlyphCircle(8.5, 9, 1.3, solid: true),
    GlyphPolyline([
      GlyphVertex(5, 17.5),
      GlyphVertex(10, 12.5),
      GlyphVertex(13.5, 15.8),
      GlyphVertex(16, 13.5),
      GlyphVertex(19.5, 17.5),
    ], role: GlyphRole.line),
  ]);

  static const person = Glyph([
    GlyphCircle(12, 8, 3.5),
    GlyphArc(12, 20.5, 6.5, 180, 180),
  ]);

  static const minus = Glyph([
    GlyphPolyline([
      GlyphVertex(5, 12),
      GlyphVertex(19, 12),
    ], role: GlyphRole.line),
  ]);

  static const package = Glyph([
    GlyphBox(4, 7, 20, 19, 2),
    GlyphPolyline([
      GlyphVertex(4, 11),
      GlyphVertex(20, 11),
    ], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(12, 11),
      GlyphVertex(12, 19),
    ], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(8, 7),
      GlyphVertex(12, 4),
      GlyphVertex(16, 7),
    ], role: GlyphRole.line),
  ]);

  static const sliders = Glyph([
    GlyphPolyline([GlyphVertex(4, 7), GlyphVertex(20, 7)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(4, 12), GlyphVertex(20, 12)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(4, 17), GlyphVertex(20, 17)], role: GlyphRole.line),
    GlyphCircle(9, 7, 2, solid: true),
    GlyphCircle(15, 12, 2, solid: true),
    GlyphCircle(10, 17, 2, solid: true),
  ]);

  static const zoom = Glyph([
    GlyphCircle(10.5, 10.5, 6),
    GlyphPolyline([GlyphVertex(15, 15), GlyphVertex(20, 20)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(8, 10.5), GlyphVertex(13, 10.5)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(10.5, 8), GlyphVertex(10.5, 13)], role: GlyphRole.line),
  ]);
}

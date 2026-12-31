import 'dart:typed_data';

import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';

import 'app_scaffold.dart';

/// 全屏查看红框结果图：双指缩放、拖动，返回由系统返回手势 / drag-back 处理。
class ResultViewerPage extends StatelessWidget {
  const ResultViewerPage({super.key, required this.bytes});

  final Uint8List bytes;

  @override
  Widget build(BuildContext context) => PrismPage(
        title: Text(
          '标注结果',
          style: AppTextStyle.pageTitle.of(context, emphasized: true),
        ),
        body: ColoredBox(
          color: const Color(0xFF000000),
          child: Center(
            child: InteractiveViewer(
              minScale: 1,
              maxScale: 6,
              child: Image.memory(bytes, fit: BoxFit.contain),
            ),
          ),
        ),
      );
}

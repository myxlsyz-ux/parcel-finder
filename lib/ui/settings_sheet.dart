import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';

import '../locator_controller.dart';

/// 可选云端兜底服务器地址设置。
class SettingsSheet extends StatefulWidget {
  const SettingsSheet({super.key, required this.controller});

  final LocatorController controller;

  @override
  State<SettingsSheet> createState() => _SettingsSheetState();
}

class _SettingsSheetState extends State<SettingsSheet> {
  late final TextEditingController _urlController;

  @override
  void initState() {
    super.initState();
    _urlController = TextEditingController(text: widget.controller.serverUrl);
  }

  @override
  void dispose() {
    _urlController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colorScheme;
    // SnapSheet 档位固定（默认 9/16 屏高），内容少时底部会留白；
    // 用可滚动内容 + 顶部留白保证任何字体缩放下都不溢出、不贴边。
    return SingleChildScrollView(
      padding: EdgeInsets.only(
        top: 24,
        left: 20,
        right: 20,
        bottom: MediaQuery.viewInsetsOf(context).bottom + 24,
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            '云端兜底设置',
            style: AppTextStyle.title2.of(context, emphasized: true),
          ),
          const SizedBox(height: 8),
          Text(
            '默认完全端侧离线识别。若端侧置信度不足，可填写自建 FastAPI 地址作为兜底。',
            style: AppTextStyle.footnote
                .of(context)
                .copyWith(color: colors.onSurfaceVariant),
          ),
          const SizedBox(height: 18),
          TextField(
            controller: _urlController,
            keyboardType: TextInputType.url,
            decoration: InputDecoration(
              hintText: 'http://your-server:8000',
              border: AppShape.input,
              contentPadding:
                  const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
            ),
          ),
          const SizedBox(height: 16),
          Row(
            children: [
              Expanded(
                child: TextButton(
                  onPressed: () {
                    _urlController.clear();
                    widget.controller.setServerUrl('');
                    context.safeNestedPop();
                  },
                  child: const Text('清空'),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: FilledButton(
                  onPressed: () {
                    widget.controller.setServerUrl(_urlController.text);
                    context.safeNestedPop();
                  },
                  child: const Text('保存'),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

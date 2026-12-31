import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';

import 'app_scaffold.dart';

/// 关于页：返回交给系统返回手势 / prism_ui drag-back，不自绘返回按钮。
class AboutPage extends StatelessWidget {
  const AboutPage({super.key});

  @override
  Widget build(BuildContext context) {
    final colors = context.colorScheme;
    return PrismPage(
      title: Text(
        '关于',
        style: AppTextStyle.pageTitle.of(context, emphasized: true),
      ),
      body: SingleChildScrollView(
        // 顶部让位由 PrismPage 统一处理（contentTopPadding）
        padding: const EdgeInsets.fromLTRB(20, 0, 20, 32),
        child: Column(
          children: [
            const SizedBox(height: 20),
            DecoratedBox(
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                image: const DecorationImage(
                  image: AssetImage('assets/avatar.jpg'),
                  fit: BoxFit.cover,
                ),
                border: Border.fromBorderSide(
                  BorderSide(color: colors.outlineVariant, width: 2),
                ),
              ),
              child: const SizedBox.square(dimension: 108),
            ),
            const SizedBox(height: 18),
            Text(
              'Val.',
              style: AppTextStyle.largeTitle.of(context, emphasized: true),
            ),
            const SizedBox(height: 6),
            Text(
              '苦命高三牲',
              style: AppTextStyle.body
                  .of(context)
                  .copyWith(color: colors.onSurfaceVariant),
            ),
            const SizedBox(height: 14),
            TonalChip(
              label: '由 WorkBuddy 辅助完成',
              color: colors.secondaryContainer,
              foregroundColor: colors.onSecondaryContainer,
            ),
            const SizedBox(height: 30),

            // 分组信息列表
            Card(
              child: Padding(
                padding: const EdgeInsets.symmetric(vertical: 4),
                child: Column(
                  children: [
                    ListRow(
                      title: const Text('版本'),
                      trailing: Text(
                        '2.0.2',
                        style: context.listValueStyle,
                      ),
                    ),
                    ListRow(
                      title: const Text('识别引擎'),
                      trailing: Text(
                        'ML Kit 中文离线',
                        style: context.listValueStyle,
                      ),
                    ),
                    ListRow(
                      title: const Text('界面组件'),
                      trailing: Text(
                        'prism_ui 0.2.0',
                        style: context.listValueStyle,
                      ),
                    ),
                    ListRow(
                      title: const Text('开源许可'),
                      trailing: Text(
                        'GPL-3.0',
                        style: context.listValueStyle,
                      ),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 16),
            Text(
              '本项目使用 prism_ui（GPL-3.0）构建界面，按 GPL-3.0 开源并公开全部源码。',
              style: AppTextStyle.footnote
                  .of(context)
                  .copyWith(color: colors.onSurfaceVariant),
              textAlign: TextAlign.center,
            ),
          ],
        ),
      ),
    );
  }
}
